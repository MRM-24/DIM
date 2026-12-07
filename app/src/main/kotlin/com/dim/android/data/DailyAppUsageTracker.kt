package com.dim.android.data

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import android.provider.Settings
import androidx.core.content.edit
import androidx.core.net.toUri
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class UsageIntervalEvent(
  val packageName: String,
  val eventType: Int,
  val timestampMs: Long,
)

class LocalDailyUsageStore(
  private val prefs: SharedPreferences,
  private val clock: () -> Long = System::currentTimeMillis,
  private val zoneProvider: () -> ZoneId = ZoneId::systemDefault,
) {
  private val lock = Any()
  private val json = Json { ignoreUnknownKeys = true }
  private val accumulatedMs = LinkedHashMap<String, Long>()
  private var dayKey: String = ""
  private var activePkg: String? = null
  private var activeEnteredAtMs: Long = 0L

  private val _dailyUsageMs = MutableStateFlow<Map<String, Long>>(emptyMap())
  val dailyUsageMs: StateFlow<Map<String, Long>> = _dailyUsageMs.asStateFlow()

  init {
    loadInitialLocked()
  }

  private fun loadInitialLocked() {
    val today = currentDayKey(clock())
    val savedDay = prefs.getString(KEY_DAY_KEY, "") ?: ""
    if (savedDay == today) {
      dayKey = today
      val raw = prefs.getString(KEY_DAILY_TOTALS_JSON, null)
      if (!raw.isNullOrBlank()) {
        val parsed = runCatching { json.decodeFromString<Map<String, Long>>(raw) }.getOrNull()
        if (parsed != null) {
          parsed.forEach { (k, v) -> if (k.isNotBlank() && v > 0L) accumulatedMs[k] = v }
        }
      }
    } else {
      dayKey = today
      accumulatedMs.clear()
      persistLocked()
    }
    _dailyUsageMs.value = accumulatedMs.toMap()
  }

  fun onAppEntered(packageName: String, nowMs: Long = clock()) {
    val pkg = packageName.trim()
    if (pkg.isEmpty()) return
    synchronized(lock) {
      ensureTodayLocked(nowMs)
      if (activePkg == pkg) {
        _dailyUsageMs.value = snapshotLocked(nowMs)
        return
      }
      commitActiveLocked(nowMs)
      activePkg = pkg
      activeEnteredAtMs = nowMs
      _dailyUsageMs.value = snapshotLocked(nowMs)
    }
  }

  fun onAppExitedOrScreenOff(nowMs: Long = clock()) {
    synchronized(lock) {
      ensureTodayLocked(nowMs)
      val hadActive = activePkg != null
      commitActiveLocked(nowMs)
      if (hadActive) {
        persistLocked()
      }
      _dailyUsageMs.value = accumulatedMs.toMap()
    }
  }

  fun getPackageDailyUsageMs(packageName: String, nowMs: Long = clock()): Long {
    val pkg = packageName.trim()
    if (pkg.isEmpty()) return 0L
    synchronized(lock) {
      ensureTodayLocked(nowMs)
      val base = accumulatedMs[pkg] ?: 0L
      val activeDelta =
        if (activePkg == pkg && activeEnteredAtMs > 0L) {
          (nowMs - activeEnteredAtMs).coerceAtLeast(0L)
        } else {
          0L
        }
      return base + activeDelta
    }
  }

  fun snapshot(nowMs: Long = clock()): Map<String, Long> {
    synchronized(lock) {
      ensureTodayLocked(nowMs)
      val copy = snapshotLocked(nowMs)
      _dailyUsageMs.value = copy
      return copy
    }
  }

  private fun ensureTodayLocked(nowMs: Long) {
    val today = currentDayKey(nowMs)
    if (dayKey == today) return

    dayKey = today
    accumulatedMs.clear()
    if (activePkg != null) {
      val dayStartMs = startOfDayMillis(nowMs)
      activeEnteredAtMs = maxOf(activeEnteredAtMs, dayStartMs)
    }
    persistLocked()
  }

  private fun commitActiveLocked(nowMs: Long) {
    val currentPkg = activePkg ?: return
    val entered = activeEnteredAtMs
    activePkg = null
    activeEnteredAtMs = 0L
    if (entered <= 0L) return
    val dayStartMs = startOfDayMillis(nowMs)
    val effectiveStart = maxOf(entered, dayStartMs)
    val delta = (nowMs - effectiveStart).coerceAtLeast(0L)
    if (delta > 0L) {
      accumulatedMs[currentPkg] = (accumulatedMs[currentPkg] ?: 0L) + delta
    }
  }

  private fun snapshotLocked(nowMs: Long): Map<String, Long> {
    val map = LinkedHashMap(accumulatedMs)
    val currentPkg = activePkg
    if (currentPkg != null && activeEnteredAtMs > 0L) {
      val dayStartMs = startOfDayMillis(nowMs)
      val effectiveStart = maxOf(activeEnteredAtMs, dayStartMs)
      val delta = (nowMs - effectiveStart).coerceAtLeast(0L)
      if (delta > 0L) {
        map[currentPkg] = (map[currentPkg] ?: 0L) + delta
      }
    }
    return map
  }

  private fun currentDayKey(nowMs: Long): String =
    Instant.ofEpochMilli(nowMs).atZone(zoneProvider()).toLocalDate().toString()

  private fun startOfDayMillis(nowMs: Long): Long {
    val zone = zoneProvider()
    val date = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
    return date.atStartOfDay(zone).toInstant().toEpochMilli()
  }

  private fun persistLocked() {
    val encoded = json.encodeToString(accumulatedMs.toMap())
    prefs.edit(commit = true) {
      putString(KEY_DAY_KEY, dayKey)
      putString(KEY_DAILY_TOTALS_JSON, encoded)
    }
  }

  companion object {
    private const val KEY_DAY_KEY = "usage_day_key"
    private const val KEY_DAILY_TOTALS_JSON = "usage_totals_json"
  }
}

object DailyAppUsageTracker {
  private const val DAILY_USAGE_PREFS_NAME = "dim_daily_app_usage"
  private const val EVENT_ACTIVITY_RESUMED = 1
  private const val EVENT_ACTIVITY_PAUSED = 2
  private const val EVENT_ACTIVITY_STOPPED = 23

  @Volatile private var store: LocalDailyUsageStore? = null

  private val _dailyUsageMs = MutableStateFlow<Map<String, Long>>(emptyMap())
  val dailyUsageMs: StateFlow<Map<String, Long>> = _dailyUsageMs.asStateFlow()

  @Synchronized
  fun init(context: Context) {
    if (store == null) {
      val prefs =
        context.applicationContext.getSharedPreferences(DAILY_USAGE_PREFS_NAME, Context.MODE_PRIVATE)
      val created = LocalDailyUsageStore(prefs)
      store = created
      _dailyUsageMs.value = created.snapshot()
    }
  }

  fun onAppEntered(
    context: Context,
    pkg: String,
    nowMs: Long = System.currentTimeMillis(),
  ) {
    init(context)
    val activeStore = store ?: return
    activeStore.onAppEntered(pkg, nowMs)
    _dailyUsageMs.value = activeStore.dailyUsageMs.value
  }

  fun onAppExitedOrScreenOff(
    context: Context,
    nowMs: Long = System.currentTimeMillis(),
  ) {
    init(context)
    val activeStore = store ?: return
    activeStore.onAppExitedOrScreenOff(nowMs)
    _dailyUsageMs.value = activeStore.dailyUsageMs.value
  }

  fun getEffectiveDailyUsageMs(
    context: Context,
    targetPackages: Set<String>,
    nowMs: Long = System.currentTimeMillis(),
  ): Map<String, Long> {
    init(context)
    val activeStore = store ?: return emptyMap()
    val localMap = activeStore.snapshot(nowMs)
    val merged = LinkedHashMap<String, Long>()
    targetPackages.forEach { pkg ->
      val local = localMap[pkg] ?: 0L
      if (local > 0L) merged[pkg] = local
    }

    if (targetPackages.isNotEmpty() && hasUsageAccessPermission(context)) {
      val osMap = queryOsDailyUsageMs(context, targetPackages, nowMs)
      targetPackages.forEach { pkg ->
        val osMs = osMap[pkg] ?: 0L
        val localMs = merged[pkg] ?: 0L
        val best = maxOf(osMs, localMs)
        if (best > 0L) {
          merged[pkg] = best
        }
      }
    }

    _dailyUsageMs.value = merged
    return merged
  }

  fun getPackageDailyUsageMs(
    context: Context,
    pkg: String,
    nowMs: Long = System.currentTimeMillis(),
  ): Long {
    if (pkg.isBlank()) return 0L
    init(context)
    val activeStore = store ?: return 0L
    val localMs = activeStore.getPackageDailyUsageMs(pkg, nowMs)
    if (!hasUsageAccessPermission(context)) {
      return localMs
    }
    val osMs = queryOsDailyUsageMs(context, setOf(pkg), nowMs)[pkg] ?: 0L
    return maxOf(osMs, localMs)
  }

  fun hasUsageAccessPermission(context: Context): Boolean =
    runCatching {
      val appOps =
        context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
      val uid = Process.myUid()
      val mode =
        appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, uid, context.packageName)
      mode == AppOpsManager.MODE_ALLOWED
    }.getOrDefault(false)

  fun buildUsageAccessSettingsIntent(context: Context): Intent {
    val withPackage =
      Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, "package:${context.packageName}".toUri())
    val pm = context.packageManager
    val resolved =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        pm.resolveActivity(withPackage, PackageManager.ResolveInfoFlags.of(0L))
      } else {
        @Suppress("DEPRECATION")
        pm.resolveActivity(withPackage, 0)
      }
    return if (resolved != null) {
      withPackage
    } else {
      Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
    }
  }

  fun shouldTriggerFrictionForUsage(usedMs: Long, limitMinutes: Int): Boolean =
    limitMinutes <= 0 || usedMs >= limitMinutes.toLong() * 60_000L

  fun computeDailyUsageFromEvents(
    events: List<UsageIntervalEvent>,
    targetPackages: Set<String>,
    startOfDayMs: Long,
    nowMs: Long,
  ): Map<String, Long> {
    if (targetPackages.isEmpty() || nowMs <= startOfDayMs) return emptyMap()
    val totals = LinkedHashMap<String, Long>()
    val openStart = HashMap<String, Long>()
    val sorted =
      events
        .asSequence()
        .filter { it.packageName in targetPackages && it.timestampMs <= nowMs }
        .sortedBy { it.timestampMs }

    for (ev in sorted) {
      when (ev.eventType) {
        EVENT_ACTIVITY_RESUMED -> {
          if (!openStart.containsKey(ev.packageName)) {
            openStart[ev.packageName] = ev.timestampMs
          }
        }
        EVENT_ACTIVITY_PAUSED, EVENT_ACTIVITY_STOPPED -> {
          val rawStart = openStart.remove(ev.packageName) ?: continue
          val clampedStart = maxOf(rawStart, startOfDayMs)
          val clampedEnd = ev.timestampMs.coerceIn(startOfDayMs, nowMs)
          if (clampedEnd > clampedStart) {
            totals[ev.packageName] =
              (totals[ev.packageName] ?: 0L) + (clampedEnd - clampedStart)
          }
        }
      }
    }

    for ((pkg, rawStart) in openStart) {
      val clampedStart = maxOf(rawStart, startOfDayMs)
      if (nowMs > clampedStart) {
        totals[pkg] = (totals[pkg] ?: 0L) + (nowMs - clampedStart)
      }
    }

    return totals
  }

  private fun queryOsDailyUsageMs(
    context: Context,
    targetPackages: Set<String>,
    nowMs: Long,
  ): Map<String, Long> {
    if (targetPackages.isEmpty()) return emptyMap()
    val usm =
      context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return emptyMap()
    val zone = ZoneId.systemDefault()
    val startOfDayMs = LocalDate.now(zone).atStartOfDay(zone).toInstant().toEpochMilli()
    if (nowMs <= startOfDayMs) return emptyMap()

    return runCatching {
      val usageEvents = usm.queryEvents(startOfDayMs, nowMs) ?: return emptyMap()
      val collected = ArrayList<UsageIntervalEvent>()
      val event = UsageEvents.Event()
      while (usageEvents.hasNextEvent()) {
        usageEvents.getNextEvent(event)
        val pkg = event.packageName ?: continue
        if (pkg !in targetPackages) continue
        val type = event.eventType
        if (
          type == EVENT_ACTIVITY_RESUMED ||
            type == EVENT_ACTIVITY_PAUSED ||
            type == EVENT_ACTIVITY_STOPPED
        ) {
          collected.add(
            UsageIntervalEvent(
              packageName = pkg,
              eventType = type,
              timestampMs = event.timeStamp,
            ),
          )
        }
      }
      computeDailyUsageFromEvents(collected, targetPackages, startOfDayMs, nowMs)
    }.getOrDefault(emptyMap())
  }

  @Synchronized
  fun resetForTesting() {
    store = null
    _dailyUsageMs.value = emptyMap()
  }
}
