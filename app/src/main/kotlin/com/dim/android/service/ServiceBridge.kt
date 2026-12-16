package com.dim.android.service

import android.accessibilityservice.AccessibilityServiceInfo
import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import android.view.inputmethod.InputMethodManager
import androidx.core.content.ContextCompat
import com.dim.android.data.HistoryRepository
import com.dim.android.data.OverlayTriggerMode
import com.dim.android.data.SettingsStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.lang.ref.WeakReference
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class InsertResult {
  INSERTED,
  BLOCKED_PASSWORD,
  BLOCKED_CLIPBOARD_PRIVACY,
  NO_TARGET,
}

/**
 * In-process coordinator linking Accessibility focus events, Floating Overlay UI,
 * and Voice IME without exposing any exported IPC endpoints to other installed apps.
 */
object ServiceBridge {
  @Volatile private var settingsStore: SettingsStore? = null
  @Volatile private var historyRepo: HistoryRepository? = null
  // Holds only applicationContext via DictationCoordinator for process lifetime.
  @SuppressLint("StaticFieldLeak")
  @Volatile
  private var sharedCoordinator: DictationCoordinator? = null
  @Volatile private var accessibilityRef: WeakReference<DictationAccessibilityService>? = null
  @Volatile private var overlayRef: WeakReference<FloatingDictationService>? = null

  private val _accessibilityConnected = MutableStateFlow(false)
  val accessibilityConnected: StateFlow<Boolean> = _accessibilityConnected.asStateFlow()

  private val _textFieldFocused = MutableStateFlow(false)
  val textFieldFocused: StateFlow<Boolean> = _textFieldFocused.asStateFlow()

  private val _voiceImeActive = MutableStateFlow(false)
  val voiceImeActive: StateFlow<Boolean> = _voiceImeActive.asStateFlow()

  private val _foregroundPackage = MutableStateFlow<String?>(null)
  val foregroundPackage: StateFlow<String?> = _foregroundPackage.asStateFlow()

  private val _diagnostics = MutableStateFlow<List<String>>(emptyList())
  val diagnostics: StateFlow<List<String>> = _diagnostics.asStateFlow()
  private val diagLock = Any()

  fun recordDiag(event: String) {
    val stamp = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
    synchronized(diagLock) {
      val next = (_diagnostics.value + "$stamp $event").takeLast(12)
      _diagnostics.value = next
    }
  }

  fun init(context: Context) {
    val appCtx = context.applicationContext
    if (settingsStore == null) {
      settingsStore = SettingsStore(appCtx)
    }
    if (historyRepo == null) {
      historyRepo = HistoryRepository(appCtx).also { repo ->
        val policy = settingsStore!!.settings.value.retentionPolicy
        repo.pruneExpired(policy)
      }
    }
    if (sharedCoordinator == null) {
      sharedCoordinator = DictationCoordinator(appCtx, settingsStore!!, historyRepo!!)
    }
  }

  fun getSettingsStore(context: Context): SettingsStore {
    init(context)
    return settingsStore!!
  }

  fun getHistoryRepository(context: Context): HistoryRepository {
    init(context)
    return historyRepo!!
  }

  fun getCoordinator(context: Context): DictationCoordinator {
    init(context)
    return sharedCoordinator!!
  }

  fun attachAccessibility(service: DictationAccessibilityService?) {
    accessibilityRef = service?.let { WeakReference(it) }
    _accessibilityConnected.value = service != null
    recordDiag(if (service != null) "a11y_connected" else "a11y_disconnected")
  }

  fun attachOverlay(service: FloatingDictationService?) {
    overlayRef = service?.let { WeakReference(it) }
  }

  fun setVoiceImeActive(active: Boolean) {
    val changed = _voiceImeActive.value != active
    _voiceImeActive.value = active
    if (changed) {
      recordDiag("voice_ime=$active")
      accessibilityRef?.get()?.onVoiceImeVisibilityChanged(active)
      overlayRef?.get()?.onFocusVisibilityChanged(_textFieldFocused.value)
    }
  }

  fun onTextBoxFocusChanged(focused: Boolean) {
    _textFieldFocused.value = focused
    overlayRef?.get()?.onFocusVisibilityChanged(focused)
  }

  fun setForegroundPackage(pkg: String?) {
    if (_foregroundPackage.value != pkg) {
      _foregroundPackage.value = pkg
      overlayRef?.get()?.onFocusVisibilityChanged(_textFieldFocused.value)
    }
  }

  fun insertTextIntoActiveApp(text: String): InsertResult {
    return accessibilityRef?.get()?.insertTextIntoFocusedField(text) ?: InsertResult.NO_TARGET
  }

  fun isPasswordFieldFocusedNow(): Boolean {
    return accessibilityRef?.get()?.isPasswordFocusedPublic() == true
  }

  fun requestStartMicDictation(context: Context) {
    val appCtx = context.applicationContext
    val intent =
      Intent(appCtx, FloatingDictationService::class.java).apply {
        action = FloatingDictationService.ACTION_START_MIC
      }
    runCatching {
      ContextCompat.startForegroundService(appCtx, intent)
    }.onFailure {
      launchMicBridge(appCtx)
    }
  }

  fun launchMicBridge(context: Context) {
    val appCtx = context.applicationContext
    val bridge =
      Intent(appCtx, MicBridgeActivity::class.java).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
      }
    runCatching { appCtx.startActivity(bridge) }
  }

  fun syncOverlayServiceFromForeground(context: Context) {
    val appCtx = context.applicationContext
    val settings = getSettingsStore(appCtx).settings.value
    if (accessibilityRef?.get() != null) return
    if (
      settings.floatingMicEnabled &&
        Settings.canDrawOverlays(appCtx) &&
        settings.overlayTriggerMode == OverlayTriggerMode.ALWAYS_VISIBLE
    ) {
      val intent = Intent(appCtx, FloatingDictationService::class.java)
      runCatching { appCtx.startService(intent) }
    }
  }

  fun isOurImeSelectedAsDefault(context: Context): Boolean {
    val def =
      Settings.Secure.getString(
        context.contentResolver,
        Settings.Secure.DEFAULT_INPUT_METHOD,
      ) ?: return false
    return def.startsWith("${context.packageName}/")
  }

  fun isAccessibilityEnabledInSystem(context: Context): Boolean {
    if (_accessibilityConnected.value) return true
    val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
    val target = ComponentName(context, DictationAccessibilityService::class.java)
    if (am != null) {
      val list = am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
      if (list.any { it.resolveInfo?.serviceInfo?.let { si -> si.packageName == target.packageName && si.name == target.className } == true }) {
        return true
      }
    }
    val raw =
      Settings.Secure.getString(
        context.contentResolver,
        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
      ) ?: return false
    return raw.contains(target.flattenToString()) || raw.contains(target.flattenToShortString())
  }

  fun isImeEnabled(context: Context): Boolean {
    val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
      ?: return false
    return imm.enabledInputMethodList.any { it.packageName == context.packageName }
  }
}
