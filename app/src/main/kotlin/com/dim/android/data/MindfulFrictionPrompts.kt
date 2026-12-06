package com.dim.android.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.WeekFields
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.max

@Serializable
enum class FrictionResetCycle(val label: String) {
  WEEKLY("Weekly"),
  MONTHLY("Monthly"),
}

@Serializable
data class AppFrictionStats(
  val packageName: String,
  val appLabel: String,
  val attempts: Int = 0,
  val resisted: Int = 0,
  val proceeded: Int = 0,
  val currentStreak: Int = 0,
  val bestStreak: Int = 0,
  val lastAttemptMs: Long = 0L,
) {
  val resistRatePercent: Int
    get() = if (attempts <= 0) 100 else ((resisted * 100f) / attempts).toInt().coerceIn(0, 100)
}

@Serializable
data class FrictionWellbeingState(
  val resetCycle: FrictionResetCycle = FrictionResetCycle.WEEKLY,
  val periodKey: String = "",
  val totalAttempts: Int = 0,
  val totalResisted: Int = 0,
  val totalProceeded: Int = 0,
  val currentStreak: Int = 0,
  val bestStreak: Int = 0,
  val estimatedMinutesPerResist: Int = 5,
  val appStats: Map<String, AppFrictionStats> = emptyMap(),
) {
  val focusRatePercent: Int
    get() = if (totalAttempts <= 0) 100 else ((totalResisted * 100f) / totalAttempts).toInt().coerceIn(0, 100)
  val estimatedMinutesSaved: Int
    get() = totalResisted * estimatedMinutesPerResist
}

class FrictionWellbeingStore(
  private val prefs: SharedPreferences,
  private val clock: () -> Long = System::currentTimeMillis,
  private val zoneProvider: () -> ZoneId = ZoneId::systemDefault,
) {
  private val lock = Any()
  private val json =
    Json {
      ignoreUnknownKeys = true
      encodeDefaults = true
    }

  private val _state = MutableStateFlow(loadInitialState())
  val state: StateFlow<FrictionWellbeingState> = _state.asStateFlow()

  private fun loadInitialState(): FrictionWellbeingState {
    val raw = prefs.getString(KEY_WELLBEING_JSON, null)
    val decoded =
      if (!raw.isNullOrBlank()) {
        runCatching { json.decodeFromString<FrictionWellbeingState>(raw) }.getOrNull()
      } else {
        null
      }
    val base = decoded ?: FrictionWellbeingState()
    val currentKey = computePeriodKey(base.resetCycle, clock())
    val normalized =
      if (base.periodKey.isNotEmpty() && base.periodKey != currentKey) {
        rolledOverState(base, currentKey)
      } else if (base.periodKey.isEmpty()) {
        base.copy(periodKey = currentKey)
      } else {
        base
      }
    if (decoded == null || normalized != decoded) {
      persistLocked(normalized)
    }
    return normalized
  }

  fun checkAndRolloverIfNeeded() {
    synchronized(lock) {
      val current = _state.value
      val currentKey = computePeriodKey(current.resetCycle, clock())
      if (current.periodKey.isNotEmpty() && current.periodKey != currentKey) {
        val next = rolledOverState(current, currentKey)
        persistLocked(next)
        _state.value = next
      } else if (current.periodKey.isEmpty()) {
        val next = current.copy(periodKey = currentKey)
        persistLocked(next)
        _state.value = next
      }
    }
  }

  fun recordResisted(packageName: String, appLabel: String) {
    val pkg = packageName.trim()
    if (pkg.isEmpty()) return
    synchronized(lock) {
      val nowMs = clock()
      val base = ensureCurrentPeriodLocked(nowMs)
      val existingApp = base.appStats[pkg]
      val resolvedLabel = appLabel.trim().ifEmpty { existingApp?.appLabel ?: pkg }

      val nextOverallStreak = base.currentStreak + 1
      val nextOverallBest = max(base.bestStreak, nextOverallStreak)

      val nextAppStreak = (existingApp?.currentStreak ?: 0) + 1
      val updatedApp =
        AppFrictionStats(
          packageName = pkg,
          appLabel = resolvedLabel,
          attempts = (existingApp?.attempts ?: 0) + 1,
          resisted = (existingApp?.resisted ?: 0) + 1,
          proceeded = existingApp?.proceeded ?: 0,
          currentStreak = nextAppStreak,
          bestStreak = max(existingApp?.bestStreak ?: 0, nextAppStreak),
          lastAttemptMs = nowMs,
        )

      val next =
        base.copy(
          totalAttempts = base.totalAttempts + 1,
          totalResisted = base.totalResisted + 1,
          currentStreak = nextOverallStreak,
          bestStreak = nextOverallBest,
          appStats = base.appStats + (pkg to updatedApp),
        )
      persistLocked(next)
      _state.value = next
    }
  }

  fun recordProceeded(packageName: String, appLabel: String) {
    val pkg = packageName.trim()
    if (pkg.isEmpty()) return
    synchronized(lock) {
      val nowMs = clock()
      val base = ensureCurrentPeriodLocked(nowMs)
      val existingApp = base.appStats[pkg]
      val resolvedLabel = appLabel.trim().ifEmpty { existingApp?.appLabel ?: pkg }

      val updatedApp =
        AppFrictionStats(
          packageName = pkg,
          appLabel = resolvedLabel,
          attempts = (existingApp?.attempts ?: 0) + 1,
          resisted = existingApp?.resisted ?: 0,
          proceeded = (existingApp?.proceeded ?: 0) + 1,
          currentStreak = 0,
          bestStreak = existingApp?.bestStreak ?: 0,
          lastAttemptMs = nowMs,
        )

      val next =
        base.copy(
          totalAttempts = base.totalAttempts + 1,
          totalProceeded = base.totalProceeded + 1,
          currentStreak = 0,
          appStats = base.appStats + (pkg to updatedApp),
        )
      persistLocked(next)
      _state.value = next
    }
  }

  fun setResetCycle(cycle: FrictionResetCycle) {
    synchronized(lock) {
      val nowMs = clock()
      val base = ensureCurrentPeriodLocked(nowMs)
      if (base.resetCycle == cycle) return
      val newKey = computePeriodKey(cycle, nowMs)
      val next = base.copy(resetCycle = cycle, periodKey = newKey)
      persistLocked(next)
      _state.value = next
    }
  }

  fun resetNow() {
    synchronized(lock) {
      val current = _state.value
      val currentKey = computePeriodKey(current.resetCycle, clock())
      val next = rolledOverState(current, currentKey)
      persistLocked(next)
      _state.value = next
    }
  }

  private fun ensureCurrentPeriodLocked(nowMs: Long): FrictionWellbeingState {
    val current = _state.value
    val currentKey = computePeriodKey(current.resetCycle, nowMs)
    return if (current.periodKey.isNotEmpty() && current.periodKey != currentKey) {
      rolledOverState(current, currentKey)
    } else if (current.periodKey.isEmpty()) {
      current.copy(periodKey = currentKey)
    } else {
      current
    }
  }

  private fun rolledOverState(
    current: FrictionWellbeingState,
    newPeriodKey: String,
  ): FrictionWellbeingState =
    FrictionWellbeingState(
      resetCycle = current.resetCycle,
      periodKey = newPeriodKey,
      totalAttempts = 0,
      totalResisted = 0,
      totalProceeded = 0,
      currentStreak = 0,
      bestStreak = 0,
      estimatedMinutesPerResist = current.estimatedMinutesPerResist,
      appStats = emptyMap(),
    )

  private fun computePeriodKey(cycle: FrictionResetCycle, nowMs: Long): String {
    val zdt = Instant.ofEpochMilli(nowMs).atZone(zoneProvider())
    return when (cycle) {
      FrictionResetCycle.WEEKLY -> {
        val weekYear = zdt.get(WeekFields.ISO.weekBasedYear())
        val weekNum = zdt.get(WeekFields.ISO.weekOfWeekBasedYear())
        "$weekYear-W${weekNum.toString().padStart(2, '0')}"
      }
      FrictionResetCycle.MONTHLY -> {
        "${zdt.year}-${zdt.monthValue.toString().padStart(2, '0')}"
      }
    }
  }

  private fun persistLocked(state: FrictionWellbeingState) {
    val encoded = json.encodeToString(state)
    prefs.edit(commit = true) { putString(KEY_WELLBEING_JSON, encoded) }
  }

  companion object {
    private const val KEY_WELLBEING_JSON = "friction_wellbeing_state_v1"
  }
}

object MindfulFrictionDefaults {
  val DEFAULT_PROMPTS: List<String> =
    listOf(
      "Oh good, another dopamine slot machine. Surely this scroll fixes your entire life.",
      "Are you actually here for something important, or just dodging your to-do list again?",
      "Your future self just sighed loud enough to register on a seismograph.",
      "Let me guess: 'just 2 minutes' — famous last words of the last two hours.",
      "Breaking news: refreshing this feed a twelfth time won't magically make it interesting.",
      "Is this really urgent, or is your brain just allergic to five seconds of boredom?",
      "Congratulations, you've unlocked another detour from the work you actually care about.",
      "Quick reality check: nobody in this app is paying your rent.",
      "That deadline is watching you open this app with pure, unfiltered disappointment.",
      "Plot twist: closing this right now makes you the main character.",
      "Your battery has better self-control than this tap.",
      "If scrolling burned calories, you'd be an Olympic marathoner by now.",
      "Pause. Breathe. Ask yourself if you'll even remember this post in ten minutes.",
      "Another 'quick check'? Your screen time graph is already filing a restraining order.",
      "Sure, open it. Your unfinished goals love being ghosted.",
      "Reminder: algorithms optimize for keeping you stuck, not keeping you happy.",
      "Five seconds of patience now, or forty minutes of regret later. Your call.",
      "Did you actually mean to tap this, or did muscle memory hijack your thumb?",
      "The algorithm misses your eyeballs. Don't give it the satisfaction for free.",
      "Wait a second — weren't you in the middle of something that actually mattered?",
      "Nothing new happened in the last 90 seconds. Yes, really.",
      "Your attention span called; it would like at least a brief custody visit.",
      "Think of one useful thing you could finish in the time you were about to spend here.",
      "You set up this speed bump on purpose because past-you knew present-you needed backup.",
      "Still clicking through? Respect the stubbornness, question the priorities.",
      "Hot take: boredom is cheaper and healthier than mindless doomscrolling.",
      "Before you dive in: do you have a specific purpose, or just vibes and avoidance?",
      "Imagine explaining this exact tap to the version of you who has their life together.",
      "Alert: distraction detected. Attempting emergency intervention on your behalf.",
      "Take a breath. Look up from the glass. The real world still renders at infinite FPS.",
      "One tap away from focus. Or one tap away from wondering where the evening went.",
      "You literally installed a gatekeeper for this app. Maybe listen to it this once?",
      "Spoiler alert: the bottom of this feed does not exist.",
      "Genuine question: will opening this make tomorrow morning easier or harder?",
    )

  fun pickPrompt(prompts: List<String>, indexHint: Int = 0): String {
    val pool = prompts.map { it.trim() }.filter { it.isNotEmpty() }.ifEmpty { DEFAULT_PROMPTS }
    val safeIndex = ((indexHint % pool.size) + pool.size) % pool.size
    return pool[safeIndex]
  }
}

object FrictionCooldownManager {
  private const val WELLBEING_PREFS_NAME = "dim_friction_wellbeing"
  private val allowedUntilMs = ConcurrentHashMap<String, Long>()

  @Volatile private var store: FrictionWellbeingStore? = null

  private val _wellbeingState = MutableStateFlow(FrictionWellbeingState())
  val wellbeingState: StateFlow<FrictionWellbeingState> = _wellbeingState.asStateFlow()

  private val _blockedCount = MutableStateFlow(0)
  val blockedCount: StateFlow<Int> = _blockedCount.asStateFlow()

  private val _proceededCount = MutableStateFlow(0)
  val proceededCount: StateFlow<Int> = _proceededCount.asStateFlow()

  @Synchronized
  fun init(context: Context) {
    val existing = store
    if (existing == null) {
      val prefs =
        context.applicationContext.getSharedPreferences(WELLBEING_PREFS_NAME, Context.MODE_PRIVATE)
      val created = FrictionWellbeingStore(prefs)
      store = created
      syncFromStore(created.state.value)
    } else {
      existing.checkAndRolloverIfNeeded()
      syncFromStore(existing.state.value)
    }
  }

  fun hasActivePass(pkg: String, nowMs: Long = System.currentTimeMillis()): Boolean {
    val expiry = allowedUntilMs[pkg] ?: return false
    if (nowMs < expiry) return true
    allowedUntilMs.remove(pkg, expiry)
    return false
  }

  fun remainingPassMillis(pkg: String, nowMs: Long = System.currentTimeMillis()): Long {
    val expiry = allowedUntilMs[pkg] ?: return 0L
    return (expiry - nowMs).coerceAtLeast(0L)
  }

  fun allowPackageForMinutes(
    pkg: String,
    minutes: Int,
    nowMs: Long = System.currentTimeMillis(),
  ) {
    if (pkg.isBlank()) return
    if (minutes <= 0) {
      allowedUntilMs.remove(pkg)
      return
    }
    allowedUntilMs[pkg] = nowMs + minutes.toLong() * 60_000L
    if (store == null) {
      _proceededCount.value += 1
    }
  }

  fun recordBlocked() {
    _blockedCount.value += 1
  }

  fun recordBlocked(context: Context, pkg: String, label: String) {
    init(context)
    val activeStore = store ?: return
    activeStore.recordResisted(pkg, label)
    syncFromStore(activeStore.state.value)
  }

  fun recordProceeded(context: Context, pkg: String, label: String) {
    init(context)
    val activeStore = store ?: return
    activeStore.recordProceeded(pkg, label)
    syncFromStore(activeStore.state.value)
  }

  fun setResetCycle(context: Context, cycle: FrictionResetCycle) {
    init(context)
    val activeStore = store ?: return
    activeStore.setResetCycle(cycle)
    syncFromStore(activeStore.state.value)
  }

  fun resetWellbeingStats(context: Context) {
    init(context)
    val activeStore = store ?: return
    activeStore.resetNow()
    syncFromStore(activeStore.state.value)
  }

  @Synchronized
  fun resetForTesting() {
    allowedUntilMs.clear()
    store = null
    _wellbeingState.value = FrictionWellbeingState()
    _blockedCount.value = 0
    _proceededCount.value = 0
  }

  private fun syncFromStore(snapshot: FrictionWellbeingState) {
    _wellbeingState.value = snapshot
    _blockedCount.value = snapshot.totalResisted
    _proceededCount.value = snapshot.totalProceeded
  }
}
