package com.dim.android.service

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import android.widget.Toast
import androidx.core.content.ContextCompat
import com.dim.android.MainActivity
import com.dim.android.data.DailyAppUsageTracker
import com.dim.android.data.DictationSettings
import com.dim.android.data.FocusScheduleHelper
import java.util.Calendar
import com.dim.android.data.FrictionCooldownManager
import com.dim.android.data.MindfulFrictionDefaults
import com.dim.android.data.OverlayTriggerMode
import com.dim.android.security.SecurityGuards
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.lang.ref.WeakReference

internal object MindfulFrictionFilter {
  val CRITICAL_SYSTEM_PACKAGES =
    setOf(
      "com.android.systemui",
      "com.android.settings",
      "com.android.phone",
      "com.android.server.telecom",
      "com.android.incallui",
      "com.google.android.dialer",
      "com.android.packageinstaller",
      "com.google.android.packageinstaller",
      "com.android.permissioncontroller",
      "com.google.android.permissioncontroller",
    )

  fun shouldInterceptPackage(
    pkg: String?,
    selfPackage: String,
    settings: DictationSettings,
    imePackages: Set<String>,
    launcherPackage: String?,
    nowMs: Long = System.currentTimeMillis(),
  ): Boolean {
    if (!settings.frictionEnabled || pkg.isNullOrBlank()) return false
    if (pkg == selfPackage || pkg == launcherPackage) return false
    if (pkg in CRITICAL_SYSTEM_PACKAGES || pkg in imePackages) return false
    if (pkg !in settings.frictionTargetApps) return false
    return !FrictionCooldownManager.hasActivePass(pkg, nowMs)
  }

  fun isNonActivitySelfWindow(
    pkg: String?,
    eventClassName: String?,
    selfPackage: String,
    mainActivityClassName: String = MainActivity::class.java.name,
  ): Boolean = pkg == selfPackage && eventClassName != mainActivityClassName

  fun shouldHideActiveOverlayOnWindowChange(
    activeOverlayPkg: String?,
    pkg: String?,
    eventClassName: String?,
    selfPackage: String,
    imePackages: Set<String>,
    mainActivityClassName: String = MainActivity::class.java.name,
  ): Boolean {
    if (activeOverlayPkg == null || pkg.isNullOrBlank()) return false
    if (isNonActivitySelfWindow(pkg, eventClassName, selfPackage, mainActivityClassName)) return false
    return activeOverlayPkg != pkg && pkg !in imePackages && pkg != "com.android.systemui"
  }
}

/**
 * Least-privilege AccessibilityService that:
 * - Hosts the floating mic bubble via TYPE_ACCESSIBILITY_OVERLAY so it survives app closures.
 * - Uses interactive windows + bounded BFS focus lookup + IME bounds checks so Messenger,
 *   Chrome, and custom editors work consistently with Gboard after any number of switches.
 * - Automatically hides while DIM Voice Keyboard is active, and supports drag-to-center close.
 * - Optionally intercepts user-selected apps on TYPE_WINDOW_STATE_CHANGED via MindfulFrictionOverlay
 *   inspecting only event.packageName locally (zero screen content inspection).
 */
class DictationAccessibilityService : AccessibilityService() {
  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
  private val mainHandler = Handler(Looper.getMainLooper())
  private var lastEditableRef: WeakReference<AccessibilityNodeInfo>? = null

  private var overlayUi: FloatingOverlayUi? = null
  private var frictionOverlay: MindfulFrictionOverlay? = null
  private var stateJob: Job? = null
  private var settingsJob: Job? = null
  private var currentFocused = false
  private var wasImeOpen = false
  private var dismissedByDrag = false
  private var lastContentCheckUptime = 0L
  private var currentForegroundPkg: String? = null
  private var frictionPromptSeed = 0
  private var cachedLauncherPkg: String? = null
  private var pendingLimitPkg: String? = null
  private var screenOffReceiverRegistered = false

  private val limitCheckRunnable = Runnable {
    onDailyLimitTimerFired()
  }

  private val screenOffReceiver =
    object : BroadcastReceiver() {
      override fun onReceive(context: Context?, intent: Intent?) {
        if (intent?.action == Intent.ACTION_SCREEN_OFF) {
          cancelLimitCheck()
          DailyAppUsageTracker.onAppExitedOrScreenOff(this@DictationAccessibilityService)
          frictionOverlay?.hide()
        }
      }
    }

  private val pendingHideRunnable = Runnable {
    if (!hasExternalImeWindowOpen() && findEditableFocusFromEventOrWindows(null, allowBfs = true) == null) {
      setFocusedState(false, reason = "debounced_hide")
    }
  }

  private val recheckFocusRunnable = Runnable {
    evaluateCurrentFocus(null, scheduleFollowUp = false, allowContentEditable = true)
  }

  override fun onServiceConnected() {
    super.onServiceConnected()
    ServiceBridge.init(this)
    FrictionCooldownManager.init(this)
    DailyAppUsageTracker.init(this)
    ServiceBridge.attachAccessibility(this)
    cachedLauncherPkg = resolveDefaultLauncherPackage()
    registerScreenOffReceiver()

    val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
    val coordinator = ServiceBridge.getCoordinator(this)
    val settingsStore = ServiceBridge.getSettingsStore(this)

    overlayUi =
      FloatingOverlayUi(
        context = this,
        windowManager = wm,
        overlayWindowType = WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        onStartTap = { ServiceBridge.requestStartMicDictation(this) },
        onMuteTap = { coordinator.toggleMute() },
        onDoneTap = { coordinator.finishAndDeliver() },
        onCancelTap = { coordinator.cancel() },
        onDismissByDrag = {
          dismissedByDrag = true
          ServiceBridge.recordDiag("overlay_drag_closed")
          Toast.makeText(this, "Floating mic closed", Toast.LENGTH_SHORT).show()
          refreshOverlayVisibility()
        },
      )

    frictionOverlay =
      runCatching {
        MindfulFrictionOverlay(
          context = this,
          windowManager = wm,
          onGoHome = { pkg, label ->
            cancelLimitCheck()
            DailyAppUsageTracker.onAppExitedOrScreenOff(this)
            if (!pkg.isNullOrBlank()) {
              FrictionCooldownManager.recordBlocked(this, pkg, label ?: pkg)
            }
            performGlobalAction(GLOBAL_ACTION_HOME)
          },
          onProceed = { pkg, label ->
            FrictionCooldownManager.recordProceeded(this, pkg, label ?: pkg)
            val cooldownMin = ServiceBridge.getSettingsStore(this).settings.value.frictionCooldownMinutes
            FrictionCooldownManager.allowPackageForMinutes(pkg, cooldownMin)
            DailyAppUsageTracker.onAppEntered(this, pkg)
            ServiceBridge.recordDiag("friction_pass=${cooldownMin}m")
          },
        )
      }.onFailure { err ->
        ServiceBridge.recordDiag("friction_init_err:${err.javaClass.simpleName}")
      }.getOrNull()

    stateJob?.cancel()
    stateJob =
      serviceScope.launch {
        coordinator.state.collectLatest { st ->
          overlayUi?.render(st)
          refreshOverlayVisibility()
        }
      }

    settingsJob?.cancel()
    settingsJob =
      serviceScope.launch {
        settingsStore.settings.collectLatest { st ->
          if (!st.floatingMicEnabled) {
            dismissedByDrag = false
          }
          val activeFrictionPkg = frictionOverlay?.activePackage
          if (!st.frictionEnabled || (activeFrictionPkg != null && activeFrictionPkg !in st.frictionTargetApps)) {
            frictionOverlay?.hide()
          }
          if (!st.frictionEnabled || (pendingLimitPkg != null && pendingLimitPkg !in st.frictionTargetApps)) {
            cancelLimitCheck()
            DailyAppUsageTracker.onAppExitedOrScreenOff(this@DictationAccessibilityService)
          }
          overlayUi?.applyAppearance(st.floatingMicSizeDp, st.floatingMicOpacity)
          refreshOverlayVisibility()
        }
      }

    refreshOverlayVisibility()
    evaluateCurrentFocus(null, scheduleFollowUp = true, allowContentEditable = true)
  }

  fun onVoiceImeVisibilityChanged(active: Boolean) {
    mainHandler.post {
      if (active) {
        cancelPendingHide()
        cancelRechecks()
        refreshOverlayVisibility()
      } else {
        dismissedByDrag = false
        evaluateCurrentFocus(null, scheduleFollowUp = true, allowContentEditable = true)
      }
    }
  }

  override fun onAccessibilityEvent(event: AccessibilityEvent?) {
    if (event == null) return
    val type = event.eventType
    if (
      type != AccessibilityEvent.TYPE_VIEW_FOCUSED &&
        type != AccessibilityEvent.TYPE_VIEW_CLICKED &&
        type != AccessibilityEvent.TYPE_VIEW_TEXT_SELECTION_CHANGED &&
        type != AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED &&
        type != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
        type != AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED &&
        type != AccessibilityEvent.TYPE_WINDOWS_CHANGED
    ) {
      return
    }

    val pkg = event.packageName?.toString()
    if (type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
      evaluateFrictionLaunch(pkg, event.className?.toString())
    }

    if (type == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) {
      val now = SystemClock.uptimeMillis()
      if (now - lastContentCheckUptime < 140L) return
      lastContentCheckUptime = now
    }

    val isExplicitInputEvent =
      type == AccessibilityEvent.TYPE_VIEW_FOCUSED ||
        type == AccessibilityEvent.TYPE_VIEW_CLICKED ||
        type == AccessibilityEvent.TYPE_VIEW_TEXT_SELECTION_CHANGED ||
        type == AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED

    val shouldFollowUp =
      type == AccessibilityEvent.TYPE_VIEW_CLICKED ||
        type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED ||
        type == AccessibilityEvent.TYPE_WINDOWS_CHANGED

    evaluateCurrentFocus(
      event = event,
      scheduleFollowUp = shouldFollowUp,
      allowContentEditable = isExplicitInputEvent || currentFocused,
    )
  }

  private fun evaluateFrictionLaunch(pkg: String?, eventClassName: String?) {
    if (pkg.isNullOrBlank()) return
    val settings = ServiceBridge.getSettingsStore(this).settings.value
    val imePackages = getImeWindowPackages()
    val launcherPkg = cachedLauncherPkg ?: resolveDefaultLauncherPackage().also { cachedLauncherPkg = it }

    if (MindfulFrictionFilter.isNonActivitySelfWindow(pkg, eventClassName, packageName)) {
      return
    }

    val activeOverlayPkg = frictionOverlay?.activePackage
    if (
      MindfulFrictionFilter.shouldHideActiveOverlayOnWindowChange(
        activeOverlayPkg = activeOverlayPkg,
        pkg = pkg,
        eventClassName = eventClassName,
        selfPackage = packageName,
        imePackages = imePackages,
      )
    ) {
      frictionOverlay?.hide()
    }

    if (pkg in imePackages || pkg == "com.android.systemui" || pkg in MindfulFrictionFilter.CRITICAL_SYSTEM_PACKAGES) {
      return
    }

    if (!settings.frictionEnabled || pkg == packageName || pkg == launcherPkg || pkg !in settings.frictionTargetApps) {
      cancelLimitCheck()
      DailyAppUsageTracker.onAppExitedOrScreenOff(this)
      return
    }

    if (frictionOverlay?.activePackage == pkg) return

    FrictionCooldownManager.init(this)
    DailyAppUsageTracker.init(this)
    val nowMs = System.currentTimeMillis()
    DailyAppUsageTracker.onAppEntered(this, pkg, nowMs)

    if (FrictionCooldownManager.hasActivePass(pkg, nowMs)) {
      cancelLimitCheck()
      return
    }

    val limitMinutes = settings.frictionAppDailyLimitsMinutes[pkg] ?: 0
    val usedMs = DailyAppUsageTracker.getPackageDailyUsageMs(this, pkg, nowMs)
    if (!DailyAppUsageTracker.shouldTriggerFrictionForUsage(usedMs, limitMinutes)) {
      val delayMs = (limitMinutes.toLong() * 60_000L - usedMs).coerceAtLeast(1_000L)
      scheduleLimitCheck(pkg, delayMs)
      return
    }

    cancelLimitCheck()
    showFrictionOverlayForPackage(pkg, settings, usedMs, limitMinutes)
  }

  private fun onDailyLimitTimerFired() {
    val pkg = pendingLimitPkg ?: return
    pendingLimitPkg = null
    val settings = ServiceBridge.getSettingsStore(this).settings.value
    val imePackages = getImeWindowPackages()
    val launcherPkg = cachedLauncherPkg ?: resolveDefaultLauncherPackage().also { cachedLauncherPkg = it }
    val activeWinPkg = rootInActiveWindow?.packageName?.toString() ?: currentForegroundPkg
    if (activeWinPkg != null && activeWinPkg != pkg && activeWinPkg !in imePackages && activeWinPkg != "com.android.systemui") {
      return
    }
    if (
      !MindfulFrictionFilter.shouldInterceptPackage(
        pkg = pkg,
        selfPackage = packageName,
        settings = settings,
        imePackages = imePackages,
        launcherPackage = launcherPkg,
      )
    ) {
      return
    }
    val nowMs = System.currentTimeMillis()
    val limitMinutes = settings.frictionAppDailyLimitsMinutes[pkg] ?: 0
    val usedMs = DailyAppUsageTracker.getPackageDailyUsageMs(this, pkg, nowMs)
    if (!DailyAppUsageTracker.shouldTriggerFrictionForUsage(usedMs, limitMinutes)) {
      val remainingMs = (limitMinutes.toLong() * 60_000L - usedMs).coerceAtLeast(1_000L)
      scheduleLimitCheck(pkg, remainingMs)
      return
    }
    showFrictionOverlayForPackage(pkg, settings, usedMs, limitMinutes)
  }

  private fun showFrictionOverlayForPackage(
    pkg: String,
    settings: DictationSettings,
    usedMs: Long,
    limitMinutes: Int,
  ) {
    DailyAppUsageTracker.onAppExitedOrScreenOff(this)
    val appInfo = runCatching { packageManager.getApplicationInfo(pkg, 0) }.getOrNull()
    val appLabel =
      appInfo?.let { runCatching { packageManager.getApplicationLabel(it).toString() }.getOrNull() }
        ?.trim()
        ?.takeIf { it.isNotEmpty() }
        ?: pkg
    val appIcon = appInfo?.let { runCatching { packageManager.getApplicationIcon(it) }.getOrNull() }
    val prompt = MindfulFrictionDefaults.pickPrompt(settings.frictionPrompts, frictionPromptSeed++)

    ServiceBridge.recordDiag("friction_pause=$pkg")
    frictionOverlay?.show(
      packageName = pkg,
      appLabel = appLabel,
      appIcon = appIcon,
      prompt = prompt,
      waitSeconds = FocusScheduleHelper.effectiveWaitSeconds(settings, Calendar.getInstance().get(Calendar.HOUR_OF_DAY)),
      cooldownMinutes = settings.frictionCooldownMinutes,
      wellbeing = FrictionCooldownManager.wellbeingState.value,
      dailyUsedMs = usedMs,
      dailyLimitMinutes = limitMinutes,
    )
  }

  private fun scheduleLimitCheck(pkg: String, delayMs: Long) {
    cancelLimitCheck()
    pendingLimitPkg = pkg
    mainHandler.postDelayed(limitCheckRunnable, delayMs)
  }

  private fun cancelLimitCheck() {
    pendingLimitPkg = null
    mainHandler.removeCallbacks(limitCheckRunnable)
  }

  private fun registerScreenOffReceiver() {
    if (screenOffReceiverRegistered) return
    ContextCompat.registerReceiver(
      this,
      screenOffReceiver,
      IntentFilter(Intent.ACTION_SCREEN_OFF),
      ContextCompat.RECEIVER_NOT_EXPORTED,
    )
    screenOffReceiverRegistered = true
  }

  private fun resolveDefaultLauncherPackage(): String? {
    val homeIntent =
      Intent(Intent.ACTION_MAIN).apply {
        addCategory(Intent.CATEGORY_HOME)
      }
    return runCatching {
      val resolved =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
          packageManager.resolveActivity(homeIntent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
          @Suppress("DEPRECATION")
          packageManager.resolveActivity(homeIntent, 0)
        }
      resolved?.activityInfo?.packageName
    }.getOrNull()
  }

  private fun evaluateCurrentFocus(
    event: AccessibilityEvent?,
    scheduleFollowUp: Boolean,
    allowContentEditable: Boolean,
  ) {
    updateForegroundAppPackage(event)
    val settings = ServiceBridge.getSettingsStore(this).settings.value
    if (!settings.isOverlayAllowedForPackage(currentForegroundPkg)) {
      cancelPendingHide()
      cancelRechecks()
      if (currentFocused) {
        setFocusedState(false, reason = "app_filtered")
      } else {
        refreshOverlayVisibility()
      }
      return
    }

    val ourImeDefault = ServiceBridge.isOurImeSelectedAsDefault(this)
    if (!ourImeDefault && ServiceBridge.voiceImeActive.value) {
      ServiceBridge.setVoiceImeActive(false)
    }

    val imeBoundsVisible = hasVisibleImeWindow()
    val ourImeOpen = ourImeDefault && (ServiceBridge.voiceImeActive.value || imeBoundsVisible)
    if (ourImeOpen) {
      cancelPendingHide()
      cancelRechecks()
      wasImeOpen = true
      refreshOverlayVisibility()
      return
    }

    val imeOpen = imeBoundsVisible
    val passwordFocused = isPasswordFieldFocused()

    val isWindowTransition =
      event == null ||
        event.eventType == AccessibilityEvent.TYPE_WINDOWS_CHANGED ||
        event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
    if (wasImeOpen && !imeOpen && isWindowTransition) {
      wasImeOpen = false
      cancelRechecks()
      if (currentFocused) {
        setFocusedState(false, reason = "ime_closed")
      }
      return
    }
    wasImeOpen = imeOpen

    if (imeOpen && !passwordFocused) {
      cancelPendingHide()
      if (!currentFocused) {
        dismissedByDrag = false
        setFocusedState(true, reason = "ime_open")
      } else {
        refreshOverlayVisibility()
      }
      return
    }

    if (allowContentEditable) {
      val directFocused = findEditableFocusFromEventOrWindows(event, allowBfs = true)
      if (directFocused != null) {
        val prevNode = lastEditableRef?.get()
        if (prevNode != directFocused && !currentFocused) {
          dismissedByDrag = false
        }
        lastEditableRef = WeakReference(directFocused)
        cancelPendingHide()
        if (!currentFocused) {
          setFocusedState(true, reason = "editable_focus")
        } else {
          refreshOverlayVisibility()
        }
        return
      }
    }

    if (scheduleFollowUp && !currentFocused) {
      scheduleRechecks()
    }

    if (currentFocused) {
      val recentlyShown =
        SystemClock.uptimeMillis() - (overlayUi?.lastShownUptimeMs ?: 0L) < 550L
      if (event?.eventType == AccessibilityEvent.TYPE_WINDOWS_CHANGED && recentlyShown) {
        // Ignore the self-triggered TYPE_WINDOWS_CHANGED fired when our own overlay attaches
        return
      }
      scheduleFastHide()
    }
  }

  private fun setFocusedState(focused: Boolean, reason: String) {
    currentFocused = focused
    if (!focused) dismissedByDrag = false
    ServiceBridge.recordDiag("focus=$focused($reason)")
    ServiceBridge.onTextBoxFocusChanged(focused)
    refreshOverlayVisibility()
  }

  private fun scheduleRechecks() {
    cancelRechecks()
    mainHandler.postDelayed(recheckFocusRunnable, 90L)
    mainHandler.postDelayed(recheckFocusRunnable, 240L)
    mainHandler.postDelayed(recheckFocusRunnable, 480L)
  }

  private fun cancelRechecks() {
    mainHandler.removeCallbacks(recheckFocusRunnable)
  }

  private fun cancelPendingHide() {
    mainHandler.removeCallbacks(pendingHideRunnable)
  }

  private fun scheduleFastHide() {
    mainHandler.removeCallbacks(pendingHideRunnable)
    mainHandler.postDelayed(pendingHideRunnable, 320L)
  }

  private fun isOurVoiceImeOpen(): Boolean {
    val ourDefault = ServiceBridge.isOurImeSelectedAsDefault(this)
    if (!ourDefault) return false
    return ServiceBridge.voiceImeActive.value || hasVisibleImeWindow()
  }

  private fun refreshOverlayVisibility() {
    val ui = overlayUi ?: return
    val settings = ServiceBridge.getSettingsStore(this).settings.value
    val coordinator = ServiceBridge.getCoordinator(this)
    val phase = coordinator.state.value.phase
    val activeSession =
      phase == DictationPhase.LISTENING ||
        phase == DictationPhase.MUTED ||
        phase == DictationPhase.FINALIZING

    if (!settings.isOverlayAllowedForPackage(currentForegroundPkg)) {
      ui.hide()
      return
    }

    if (activeSession) {
      ui.show()
      return
    }

    if (!settings.floatingMicEnabled || dismissedByDrag || isOurVoiceImeOpen()) {
      if (isOurVoiceImeOpen()) ServiceBridge.recordDiag("hidden:voice_ime_open")
      ui.hide()
      return
    }

    val shouldShow =
      settings.overlayTriggerMode == OverlayTriggerMode.ALWAYS_VISIBLE || currentFocused
    if (shouldShow) {
      ui.show()
    } else {
      ui.hide()
    }
  }

  private fun updateForegroundAppPackage(event: AccessibilityEvent?) {
    val imePackages = getImeWindowPackages()
    fun isAppPackage(pkg: String?): Boolean {
      if (pkg.isNullOrBlank()) return false
      if (pkg == packageName || pkg == "com.android.systemui") return false
      if (imePackages.contains(pkg)) return false
      return true
    }

    val allWindows = runCatching { windows }.getOrDefault(emptyList())
    val activeAppWin =
      allWindows.firstOrNull {
        it.type == AccessibilityWindowInfo.TYPE_APPLICATION && it.isActive
      } ?: allWindows.firstOrNull { it.type == AccessibilityWindowInfo.TYPE_APPLICATION }

    val candidate =
      activeAppWin?.root?.packageName?.toString()?.takeIf { isAppPackage(it) }
        ?: rootInActiveWindow?.packageName?.toString()?.takeIf { isAppPackage(it) }
        ?: event?.packageName?.toString()?.takeIf { isAppPackage(it) }

    if (candidate != null && candidate != currentForegroundPkg) {
      currentForegroundPkg = candidate
      ServiceBridge.setForegroundPackage(candidate)
    }
  }

  private fun getImeWindowPackages(): Set<String> {
    val result = HashSet<String>()
    val allWindows = runCatching { windows }.getOrDefault(emptyList())
    for (win in allWindows) {
      if (win.type == AccessibilityWindowInfo.TYPE_INPUT_METHOD) {
        win.root?.packageName?.toString()?.let { result.add(it) }
      }
    }
    return result
  }

  private fun findEditableFocusFromEventOrWindows(
    event: AccessibilityEvent?,
    allowBfs: Boolean,
  ): AccessibilityNodeInfo? {
    val src = event?.source
    if (src != null && src.isEditable && !src.isPassword && src.isVisibleToUser) {
      return src
    }
    val activeRoot = rootInActiveWindow
    val rootFocus = activeRoot?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
    if (rootFocus != null && rootFocus.isEditable && !rootFocus.isPassword && rootFocus.isVisibleToUser) {
      return rootFocus
    }
    val allWindows = runCatching { windows }.getOrDefault(emptyList())
    for (win in allWindows) {
      if (win.type != AccessibilityWindowInfo.TYPE_APPLICATION) continue
      val focused = win.root?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
      if (focused != null && focused.isEditable && !focused.isPassword && focused.isVisibleToUser) {
        return focused
      }
    }
    if (allowBfs) {
      if (activeRoot != null) {
        findFocusedEditableBfs(activeRoot)?.let { return it }
      }
      for (win in allWindows) {
        if (win.type != AccessibilityWindowInfo.TYPE_APPLICATION) continue
        val winRoot = win.root ?: continue
        if (winRoot == activeRoot) continue
        findFocusedEditableBfs(winRoot)?.let { return it }
      }
    }
    return null
  }

  private fun findFocusedEditableBfs(root: AccessibilityNodeInfo): AccessibilityNodeInfo? {
    val queue = ArrayDeque<AccessibilityNodeInfo>()
    queue.add(root)
    var visited = 0
    while (queue.isNotEmpty() && visited < 64) {
      val node = queue.removeFirst()
      visited++
      if (node.isEditable && !node.isPassword && node.isFocused && node.isVisibleToUser) {
        return node
      }
      val childCount = node.childCount.coerceAtMost(24)
      for (i in 0 until childCount) {
        node.getChild(i)?.let { queue.addLast(it) }
      }
    }
    return null
  }

  private fun isPasswordFieldFocused(): Boolean {
    val active = rootInActiveWindow?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
    if (active != null && active.isPassword) return true
    val allWindows = runCatching { windows }.getOrDefault(emptyList())
    return allWindows.any { win ->
      win.type == AccessibilityWindowInfo.TYPE_APPLICATION &&
        win.root?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)?.isPassword == true
    }
  }

  private fun hasVisibleImeWindow(): Boolean {
    val allWindows = runCatching { windows }.getOrDefault(emptyList())
    val minHeightPx = (16 * resources.displayMetrics.density).toInt()
    val bounds = Rect()
    for (win in allWindows) {
      if (win.type == AccessibilityWindowInfo.TYPE_INPUT_METHOD) {
        win.getBoundsInScreen(bounds)
        if (win.isActive || bounds.height() >= minHeightPx || bounds.width() >= minHeightPx) {
          return true
        }
      }
    }
    return false
  }

  private fun hasExternalImeWindowOpen(): Boolean {
    if (isOurVoiceImeOpen()) return false
    return hasVisibleImeWindow()
  }

  fun isPasswordFocusedPublic(): Boolean = isPasswordFieldFocused()

  fun insertTextIntoFocusedField(text: String): InsertResult {
    if (text.isEmpty()) return InsertResult.NO_TARGET
    if (isPasswordFieldFocused()) return InsertResult.BLOCKED_PASSWORD
    val target = resolveEditableNode() ?: return InsertResult.NO_TARGET
    if (!target.isEditable) return InsertResult.NO_TARGET
    if (target.isPassword) return InsertResult.BLOCKED_PASSWORD

    runCatching { target.refresh() }
    val snapshot = captureNodeTextSnapshot(target)
    val privacyGuard = ServiceBridge.getSettingsStore(this).settings.value.clipboardPrivacyGuard

    // For unrecognized custom placeholders on websites/apps where cursor is unset or 0,
    // prefer ACTION_PASTE when Clipboard Privacy Guard allows it so the app clears its
    // own hint natively while preserving real text if the user put the cursor at index 0.
    if (!privacyGuard && EditableTextSanitizer.isAmbiguousStartCursor(snapshot)) {
      if (!target.isFocused) {
        runCatching { target.performAction(AccessibilityNodeInfo.ACTION_FOCUS) }
      }
      if (pasteViaClipboardPreservingPrior(target, text)) {
        return InsertResult.INSERTED
      }
    }

    if (insertViaSetText(target, text, snapshot)) {
      return InsertResult.INSERTED
    }
    if (privacyGuard) {
      ServiceBridge.recordDiag("insert_blocked_clipboard_privacy")
      return InsertResult.BLOCKED_CLIPBOARD_PRIVACY
    }
    return if (pasteViaClipboardPreservingPrior(target, text)) {
      InsertResult.INSERTED
    } else {
      InsertResult.NO_TARGET
    }
  }

  private fun captureNodeTextSnapshot(node: AccessibilityNodeInfo): EditableTextSanitizer.NodeTextSnapshot {
    val childTexts = mutableListOf<String>()
    val count = runCatching { node.childCount }.getOrDefault(0).coerceAtMost(8)
    for (i in 0 until count) {
      val child = runCatching { node.getChild(i) }.getOrNull() ?: continue
      if (!child.isEditable) {
        child.text?.toString()?.takeIf { it.isNotBlank() }?.let { childTexts.add(it) }
      }
    }
    return EditableTextSanitizer.NodeTextSnapshot(
      rawText = node.text?.toString().orEmpty(),
      isShowingHintText = runCatching { node.isShowingHintText }.getOrDefault(false),
      hintText = runCatching { node.hintText?.toString() }.getOrNull(),
      contentDescription = node.contentDescription?.toString(),
      childTexts = childTexts,
      selectionStart = node.textSelectionStart,
      selectionEnd = node.textSelectionEnd,
    )
  }

  private fun resolveEditableNode(): AccessibilityNodeInfo? {
    val fromWindows = findEditableFocusFromEventOrWindows(null, allowBfs = true)
    if (fromWindows != null) {
      lastEditableRef = WeakReference(fromWindows)
      return fromWindows
    }
    val cached = lastEditableRef?.get()
    if (cached != null && cached.refresh() && cached.isEditable && !cached.isPassword) {
      return cached
    }
    return null
  }

  private fun pasteViaClipboardPreservingPrior(node: AccessibilityNodeInfo, text: String): Boolean {
    val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return false
    val previousClip = runCatching { clipboard.primaryClip }.getOrNull()
    val setOk =
      runCatching {
        clipboard.setPrimaryClip(SecurityGuards.buildSensitiveClipData("dim", text))
        true
      }.getOrDefault(false)
    if (!setOk) return false

    val pasted = runCatching { node.performAction(AccessibilityNodeInfo.ACTION_PASTE) }.getOrDefault(false)
    mainHandler.postDelayed(
      {
        runCatching {
          if (previousClip != null) {
            clipboard.setPrimaryClip(previousClip)
          } else {
            SecurityGuards.clearClipboardCompat(clipboard)
          }
        }
      },
      80L,
    )
    return pasted
  }

  private fun insertViaSetText(
    node: AccessibilityNodeInfo,
    text: String,
    preCapturedSnapshot: EditableTextSanitizer.NodeTextSnapshot? = null,
  ): Boolean {
    runCatching { node.refresh() }
    if (!node.isFocused) {
      runCatching { node.performAction(AccessibilityNodeInfo.ACTION_FOCUS) }
    }
    val snapshot = preCapturedSnapshot ?: captureNodeTextSnapshot(node)
    val existing = EditableTextSanitizer.resolveRealExistingText(snapshot)
    val rawStart = if (existing.isEmpty()) 0 else snapshot.selectionStart
    val rawEnd = if (existing.isEmpty()) 0 else snapshot.selectionEnd
    val start = if (rawStart < 0) existing.length else rawStart.coerceIn(0, existing.length)
    val end = if (rawEnd < 0) start else rawEnd.coerceIn(start, existing.length)
    val updated = existing.substring(0, start) + text + existing.substring(end)
    val newCursor = (start + text.length).coerceIn(0, updated.length)

    val args =
      Bundle().apply {
        putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, updated)
      }
    val ok =
      runCatching { node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args) }
        .getOrDefault(false)
    if (ok) {
      val selArgs =
        Bundle().apply {
          putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT, newCursor)
          putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT, newCursor)
        }
      runCatching { node.performAction(AccessibilityNodeInfo.ACTION_SET_SELECTION, selArgs) }
    }
    return ok
  }

  override fun onInterrupt() {
    cancelPendingHide()
    cancelRechecks()
    cancelLimitCheck()
    DailyAppUsageTracker.onAppExitedOrScreenOff(this)
    wasImeOpen = false
    setFocusedState(false, reason = "onInterrupt")
    overlayUi?.hide()
    frictionOverlay?.hide()
  }

  override fun onDestroy() {
    cancelPendingHide()
    cancelRechecks()
    cancelLimitCheck()
    DailyAppUsageTracker.onAppExitedOrScreenOff(this)
    if (screenOffReceiverRegistered) {
      runCatching { unregisterReceiver(screenOffReceiver) }
      screenOffReceiverRegistered = false
    }
    overlayUi?.hide()
    overlayUi = null
    frictionOverlay?.hide()
    frictionOverlay = null
    stateJob?.cancel()
    settingsJob?.cancel()
    serviceScope.cancel()
    ServiceBridge.attachAccessibility(null)
    ServiceBridge.onTextBoxFocusChanged(false)
    super.onDestroy()
  }
}
