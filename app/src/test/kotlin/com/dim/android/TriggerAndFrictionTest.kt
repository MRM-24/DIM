package com.dim.android

import android.content.SharedPreferences
import com.dim.android.data.DailyAppUsageTracker
import com.dim.android.data.DictationSettings
import com.dim.android.data.FrictionCooldownManager
import com.dim.android.data.FrictionResetCycle
import com.dim.android.data.FrictionWellbeingStore
import com.dim.android.data.LocalDailyUsageStore
import com.dim.android.data.MindfulFrictionDefaults
import com.dim.android.data.TriggerActionType
import com.dim.android.data.TriggerMatchMode
import com.dim.android.data.UsageIntervalEvent
import com.dim.android.data.VoiceTrigger
import com.dim.android.data.VoiceTriggerEngine
import com.dim.android.gemini.DiarizationClient
import com.dim.android.gemini.DiarizedTurn
import com.dim.android.service.MindfulFrictionFilter
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class TriggerAndFrictionTest {
  @Before
  fun setUp() {
    FrictionCooldownManager.resetForTesting()
  }

  @After
  fun tearDown() {
    FrictionCooldownManager.resetForTesting()
  }

  @Test
  fun staticSnippetTriggersRespectModesWordBoundariesAndLiteralDollars() {
    val triggers =
      listOf(
        VoiceTrigger(
          id = "t1",
          phrase = "my zoom",
          actionType = TriggerActionType.SNIPPET,
          content = "https://zoom.us/j/12345",
          matchMode = TriggerMatchMode.EXACT,
        ),
        VoiceTrigger(
          id = "t2",
          phrase = "my email",
          actionType = TriggerActionType.SNIPPET,
          content = "founder+\$100@example.com",
          matchMode = TriggerMatchMode.PHRASE,
        ),
        VoiceTrigger(
          id = "t3",
          phrase = "sign off",
          actionType = TriggerActionType.SNIPPET,
          content = "Best regards,",
          matchMode = TriggerMatchMode.PREFIX,
        ),
        VoiceTrigger(
          id = "t4",
          phrase = "disabled phrase",
          actionType = TriggerActionType.SNIPPET,
          content = "SHOULD NOT APPEAR",
          matchMode = TriggerMatchMode.PHRASE,
          enabled = false,
        ),
      )

    assertEquals(
      "https://zoom.us/j/12345",
      VoiceTriggerEngine.applyStaticSnippets("My Zoom.", triggers),
    )
    assertEquals(
      "check my zoom link",
      VoiceTriggerEngine.applyStaticSnippets("check my zoom link", triggers),
    )
    assertEquals(
      "Send to founder+\$100@example.com tomorrow",
      VoiceTriggerEngine.applyStaticSnippets("Send to my email tomorrow", triggers),
    )
    // Ensure word boundary does not replace substrings inside other words.
    assertEquals(
      "dummy emailed them",
      VoiceTriggerEngine.applyStaticSnippets("dummy emailed them", triggers),
    )
    assertEquals(
      "Best regards, Alex",
      VoiceTriggerEngine.applyStaticSnippets("Sign off Alex", triggers),
    )
    assertEquals(
      "disabled phrase stays untouched",
      VoiceTriggerEngine.applyStaticSnippets("disabled phrase stays untouched", triggers),
    )
  }

  @Test
  fun staticSnippetPrioritizesLongestPhraseWhenOverlapping() {
    val triggers =
      listOf(
        VoiceTrigger(
          id = "short",
          phrase = "address",
          actionType = TriggerActionType.SNIPPET,
          content = "SHORT",
          matchMode = TriggerMatchMode.PHRASE,
        ),
        VoiceTrigger(
          id = "long",
          phrase = "office address",
          actionType = TriggerActionType.SNIPPET,
          content = "123 Obsidian Tower",
          matchMode = TriggerMatchMode.PHRASE,
        ),
      )
    assertEquals(
      "Meet at 123 Obsidian Tower",
      VoiceTriggerEngine.applyStaticSnippets("Meet at office address", triggers),
    )
  }

  @Test
  fun aiInstructionTriggersExtractPayloadCleanly() {
    val triggers =
      listOf(
        VoiceTrigger(
          id = "ai_prefix",
          phrase = "reply professionally",
          actionType = TriggerActionType.AI_INSTRUCTION,
          content = "Rewrite into a concise, polite executive email reply.",
          matchMode = TriggerMatchMode.PREFIX,
        ),
        VoiceTrigger(
          id = "ai_exact",
          phrase = "make it punchy",
          actionType = TriggerActionType.AI_INSTRUCTION,
          content = "Rewrite into one punchy high-impact sentence.",
          matchMode = TriggerMatchMode.EXACT,
        ),
        VoiceTrigger(
          id = "ai_phrase",
          phrase = "summarize action items",
          actionType = TriggerActionType.AI_INSTRUCTION,
          content = "Extract crisp bulleted action items.",
          matchMode = TriggerMatchMode.PHRASE,
        ),
      )

    val prefixMatch =
      VoiceTriggerEngine.matchAiTrigger(
        "Reply professionally: sorry I missed the meeting, I will send slides by 4pm",
        triggers,
      )
    assertNotNull(prefixMatch)
    assertEquals("ai_prefix", prefixMatch!!.trigger.id)
    assertEquals(
      "sorry I missed the meeting, I will send slides by 4pm",
      prefixMatch.payloadText,
    )

    val exactEmptyPayload = VoiceTriggerEngine.matchAiTrigger("make it punchy!", triggers)
    assertNotNull(exactEmptyPayload)
    assertEquals("ai_exact", exactEmptyPayload!!.trigger.id)
    assertEquals("make it punchy!", exactEmptyPayload.payloadText)

    val phraseMatch =
      VoiceTriggerEngine.matchAiTrigger(
        "Alice handles QA and summarize action items before Friday",
        triggers,
      )
    assertNotNull(phraseMatch)
    assertEquals("ai_phrase", phraseMatch!!.trigger.id)
    assertEquals("Alice handles QA and before Friday", phraseMatch.payloadText)

    assertNull(VoiceTriggerEngine.matchAiTrigger("just a normal dictation note", triggers))
  }

  @Test
  fun mindfulFrictionDefaultsAndCooldownPassBehaveDeterministically() {
    assertTrue(MindfulFrictionDefaults.DEFAULT_PROMPTS.size >= 30)
    assertTrue(MindfulFrictionDefaults.DEFAULT_PROMPTS.all { it.isNotBlank() })

    assertEquals(
      MindfulFrictionDefaults.DEFAULT_PROMPTS.first(),
      MindfulFrictionDefaults.pickPrompt(emptyList(), 0),
    )
    assertEquals(
      "custom second",
      MindfulFrictionDefaults.pickPrompt(listOf("custom first", "custom second"), -1),
    )

    val t0 = 1_000_000L
    FrictionCooldownManager.recordBlocked()
    assertEquals(1, FrictionCooldownManager.blockedCount.value)
    assertFalse(FrictionCooldownManager.hasActivePass("com.instagram.android", t0))

    FrictionCooldownManager.allowPackageForMinutes("com.instagram.android", minutes = 5, nowMs = t0)
    assertEquals(1, FrictionCooldownManager.proceededCount.value)
    assertTrue(FrictionCooldownManager.hasActivePass("com.instagram.android", t0 + 60_000L))
    assertEquals(
      240_000L,
      FrictionCooldownManager.remainingPassMillis("com.instagram.android", t0 + 60_000L),
    )
    assertFalse(FrictionCooldownManager.hasActivePass("com.instagram.android", t0 + 300_000L))
  }

  @Test
  fun mindfulFrictionFilterBlocksSelfLauncherImesCriticalSystemAndNonTargets() {
    val settingsDisabled =
      DictationSettings(
        frictionEnabled = false,
        frictionTargetApps = setOf("com.instagram.android"),
      )
    assertFalse(
      MindfulFrictionFilter.shouldInterceptPackage(
        pkg = "com.instagram.android",
        selfPackage = "com.dim.android",
        settings = settingsDisabled,
        imePackages = setOf("com.google.android.inputmethod.latin"),
        launcherPackage = "com.google.android.apps.nexuslauncher",
        nowMs = 10_000L,
      ),
    )

    val settingsEnabled =
      DictationSettings(
        frictionEnabled = true,
        frictionTargetApps =
          setOf(
            "com.instagram.android",
            "com.dim.android",
            "com.android.systemui",
            "com.google.android.dialer",
            "com.google.android.inputmethod.latin",
            "com.google.android.apps.nexuslauncher",
          ),
      )

    // Never intercept self, launcher, active IME, system UI, dialer, or unlisted packages
    assertFalse(
      MindfulFrictionFilter.shouldInterceptPackage(
        pkg = "com.dim.android",
        selfPackage = "com.dim.android",
        settings = settingsEnabled,
        imePackages = setOf("com.google.android.inputmethod.latin"),
        launcherPackage = "com.google.android.apps.nexuslauncher",
        nowMs = 10_000L,
      ),
    )
    assertFalse(
      MindfulFrictionFilter.shouldInterceptPackage(
        pkg = "com.google.android.apps.nexuslauncher",
        selfPackage = "com.dim.android",
        settings = settingsEnabled,
        imePackages = emptySet(),
        launcherPackage = "com.google.android.apps.nexuslauncher",
        nowMs = 10_000L,
      ),
    )
    assertFalse(
      MindfulFrictionFilter.shouldInterceptPackage(
        pkg = "com.google.android.inputmethod.latin",
        selfPackage = "com.dim.android",
        settings = settingsEnabled,
        imePackages = setOf("com.google.android.inputmethod.latin"),
        launcherPackage = null,
        nowMs = 10_000L,
      ),
    )
    assertFalse(
      MindfulFrictionFilter.shouldInterceptPackage(
        pkg = "com.android.systemui",
        selfPackage = "com.dim.android",
        settings = settingsEnabled,
        imePackages = emptySet(),
        launcherPackage = null,
        nowMs = 10_000L,
      ),
    )
    assertFalse(
      MindfulFrictionFilter.shouldInterceptPackage(
        pkg = "com.google.android.dialer",
        selfPackage = "com.dim.android",
        settings = settingsEnabled,
        imePackages = emptySet(),
        launcherPackage = null,
        nowMs = 10_000L,
      ),
    )
    assertFalse(
      MindfulFrictionFilter.shouldInterceptPackage(
        pkg = "com.whatsapp",
        selfPackage = "com.dim.android",
        settings = settingsEnabled,
        imePackages = emptySet(),
        launcherPackage = null,
        nowMs = 10_000L,
      ),
    )

    // Intercept configured distracting app unless pass is active
    assertTrue(
      MindfulFrictionFilter.shouldInterceptPackage(
        pkg = "com.instagram.android",
        selfPackage = "com.dim.android",
        settings = settingsEnabled,
        imePackages = emptySet(),
        launcherPackage = null,
        nowMs = 10_000L,
      ),
    )
    FrictionCooldownManager.allowPackageForMinutes("com.instagram.android", minutes = 5, nowMs = 10_000L)
    assertFalse(
      MindfulFrictionFilter.shouldInterceptPackage(
        pkg = "com.instagram.android",
        selfPackage = "com.dim.android",
        settings = settingsEnabled,
        imePackages = emptySet(),
        launcherPackage = null,
        nowMs = 20_000L,
      ),
    )
  }

  @Test
  fun diarizationClientParsesJsonAndNormalizesSpeakersAndTimestamps() {
    val client = DiarizationClient(OkHttpClient())
    val raw =
      """
      ```json
      {
        "summary": "Quick standup sync.",
        "segments": [
          {"speaker": "Alice", "start_ms": 4000, "end_ms": 95000, "text": "Deploying build now."},
          {"speaker": "Bob", "start_ms": 0, "end_ms": 3800, "text": "Did tests pass?"},
          {"speaker": "Alice", "start_ms": 4000, "end_ms": 4000, "text": "Yes all green."}
        ]
      }
      ```
      """.trimIndent()

    val parsed = client.parseAndNormalizeResult(raw, durationMs = 10_000L)
    assertEquals("Quick standup sync.", parsed.summary)
    assertEquals(3, parsed.segments.size)
    // Sorted chronologically (Alice appeared first -> Speaker 1; Bob appeared second -> Speaker 2)
    assertEquals("Did tests pass?", parsed.segments[0].text)
    assertEquals("Speaker 2", parsed.segments[0].speaker)
    assertEquals(0L, parsed.segments[0].startMs)
    assertEquals(3800L, parsed.segments[0].endMs)

    // Zero-length segment extended to +500ms within durationMs
    assertEquals("Yes all green.", parsed.segments[1].text)
    assertEquals("Speaker 1", parsed.segments[1].speaker)
    assertEquals(4500L, parsed.segments[1].endMs)

    // Out-of-bounds end_ms clamped to durationMs
    assertEquals("Deploying build now.", parsed.segments[2].text)
    assertEquals("Speaker 1", parsed.segments[2].speaker)
    assertEquals(10_000L, parsed.segments[2].endMs)

    val directNormalized =
      client.normalizeSegments(
        listOf(
          DiarizedTurn("Speaker 2", 0L, 1200L, "Hello"),
          DiarizedTurn("Guest", 1300L, 2500L, "Hi there"),
        ),
        durationMs = 5_000L,
      )
    assertEquals("Speaker 2", directNormalized[0].speaker)
    assertEquals("Speaker 3", directNormalized[1].speaker)

    val plainFallback =
      client.parseAndNormalizeResult(
        "Speaker 1: First point\nSpeaker 2: Second point",
        durationMs = 4_000L,
      )
    assertEquals(2, plainFallback.segments.size)
    assertEquals("Speaker 1", plainFallback.segments[0].speaker)
    assertEquals("Speaker 2", plainFallback.segments[1].speaker)
  }

  @Test
  fun frictionWellbeingStoreTracks66Attempts55ResistedPerAppAndPersists() {
    val prefs = InMemorySharedPreferences()
    var nowMs =
      ZonedDateTime.of(2026, 12, 2, 10, 0, 0, 0, ZoneId.of("UTC")).toInstant().toEpochMilli()
    val store =
      FrictionWellbeingStore(
        prefs = prefs,
        clock = { nowMs },
        zoneProvider = { ZoneId.of("UTC") },
      )

    repeat(11) {
      nowMs += 1_000L
      store.recordResisted("com.instagram.android", "Instagram")
    }
    repeat(11) {
      nowMs += 1_000L
      store.recordProceeded("com.instagram.android", "Instagram")
    }
    repeat(44) { idx ->
      nowMs += 1_000L
      if (idx % 2 == 0) {
        store.recordResisted("com.instagram.android", "Instagram")
      } else {
        store.recordResisted("com.zhiliaoapp.musically", "TikTok")
      }
    }

    val snap = store.state.value
    assertEquals(FrictionResetCycle.WEEKLY, snap.resetCycle)
    assertEquals("2026-W49", snap.periodKey)
    assertEquals(66, snap.totalAttempts)
    assertEquals(55, snap.totalResisted)
    assertEquals(11, snap.totalProceeded)
    assertEquals(44, snap.currentStreak)
    assertEquals(44, snap.bestStreak)
    assertEquals(83, snap.focusRatePercent)
    assertEquals(275, snap.estimatedMinutesSaved)

    val ig = snap.appStats["com.instagram.android"]!!
    assertEquals(44, ig.attempts)
    assertEquals(33, ig.resisted)
    assertEquals(11, ig.proceeded)
    assertEquals(22, ig.currentStreak)
    assertEquals(22, ig.bestStreak)
    assertEquals(75, ig.resistRatePercent)

    val tt = snap.appStats["com.zhiliaoapp.musically"]!!
    assertEquals(22, tt.attempts)
    assertEquals(22, tt.resisted)
    assertEquals(0, tt.proceeded)
    assertEquals(22, tt.currentStreak)
    assertEquals(22, tt.bestStreak)
    assertEquals(100, tt.resistRatePercent)

    // Verify synchronous persistence across fresh store reload
    val reloaded =
      FrictionWellbeingStore(
        prefs = prefs,
        clock = { nowMs },
        zoneProvider = { ZoneId.of("UTC") },
      )
    assertEquals(snap, reloaded.state.value)
  }

  @Test
  fun frictionWellbeingStoreResetsCurrentStreakOnProceedPreservingBestStreak() {
    val prefs = InMemorySharedPreferences()
    var nowMs =
      ZonedDateTime.of(2026, 12, 3, 9, 0, 0, 0, ZoneId.of("UTC")).toInstant().toEpochMilli()
    val store = FrictionWellbeingStore(prefs, clock = { nowMs }, zoneProvider = { ZoneId.of("UTC") })

    repeat(5) {
      nowMs += 500L
      store.recordResisted("com.reddit.frontpage", "Reddit")
    }
    assertEquals(5, store.state.value.currentStreak)
    assertEquals(5, store.state.value.bestStreak)

    nowMs += 500L
    store.recordProceeded("com.reddit.frontpage", "Reddit")
    assertEquals(0, store.state.value.currentStreak)
    assertEquals(5, store.state.value.bestStreak)
    assertEquals(0, store.state.value.appStats["com.reddit.frontpage"]?.currentStreak)
    assertEquals(5, store.state.value.appStats["com.reddit.frontpage"]?.bestStreak)

    repeat(2) {
      nowMs += 500L
      store.recordResisted("com.reddit.frontpage", "Reddit")
    }
    assertEquals(2, store.state.value.currentStreak)
    assertEquals(5, store.state.value.bestStreak)
  }

  @Test
  fun frictionWellbeingStoreRollsOverWeeklyMonthlyAndResetsNow() {
    val prefs = InMemorySharedPreferences()
    val utc = ZoneId.of("UTC")
    // Sunday Dec 6, 2026 23:55 UTC (ISO week 2026-W49)
    var nowMs = ZonedDateTime.of(2026, 12, 6, 23, 55, 0, 0, utc).toInstant().toEpochMilli()
    val store = FrictionWellbeingStore(prefs, clock = { nowMs }, zoneProvider = { utc })

    repeat(3) { store.recordResisted("com.instagram.android", "Instagram") }
    assertEquals("2026-W49", store.state.value.periodKey)
    assertEquals(3, store.state.value.totalResisted)

    // Cross into Monday Dec 7, 2026 00:05 UTC (ISO week 2026-W50)
    nowMs = ZonedDateTime.of(2026, 12, 7, 0, 5, 0, 0, utc).toInstant().toEpochMilli()
    store.checkAndRolloverIfNeeded()
    assertEquals("2026-W50", store.state.value.periodKey)
    assertEquals(0, store.state.value.totalAttempts)
    assertEquals(0, store.state.value.totalResisted)
    assertEquals(0, store.state.value.currentStreak)
    assertTrue(store.state.value.appStats.isEmpty())

    // Switch to MONTHLY (still Dec 2026 -> 2026-12)
    store.setResetCycle(FrictionResetCycle.MONTHLY)
    assertEquals(FrictionResetCycle.MONTHLY, store.state.value.resetCycle)
    assertEquals("2026-12", store.state.value.periodKey)
    repeat(4) { store.recordResisted("com.twitter.android", "X") }
    assertEquals(4, store.state.value.totalResisted)

    // Cross into Jan 1, 2027 00:01 UTC -> 2027-01
    nowMs = ZonedDateTime.of(2027, 1, 1, 0, 1, 0, 0, utc).toInstant().toEpochMilli()
    store.checkAndRolloverIfNeeded()
    assertEquals(FrictionResetCycle.MONTHLY, store.state.value.resetCycle)
    assertEquals("2027-01", store.state.value.periodKey)
    assertEquals(0, store.state.value.totalAttempts)
    assertEquals(0, store.state.value.totalResisted)
    assertEquals(0, store.state.value.bestStreak)
    assertTrue(store.state.value.appStats.isEmpty())

    // Manual resetNow keeps resetCycle & periodKey while zeroing stats
    repeat(2) { store.recordResisted("com.google.android.youtube", "YouTube") }
    assertEquals(2, store.state.value.totalResisted)
    store.resetNow()
    assertEquals(FrictionResetCycle.MONTHLY, store.state.value.resetCycle)
    assertEquals("2027-01", store.state.value.periodKey)
    assertEquals(0, store.state.value.totalAttempts)
    assertTrue(store.state.value.appStats.isEmpty())
  }

  @Test
  fun dailyUsageFromEventsClampsBoundariesAndIgnoresDuplicateStops() {
    val startOfDayMs = 1_700_000_000_000L
    val nowMs = startOfDayMs + 25L * 60_000L
    val targets = setOf("com.instagram.android", "com.reddit.frontpage")

    val events =
      listOf(
        // Started before midnight, paused 2m after midnight -> should clamp to 2m
        UsageIntervalEvent("com.instagram.android", eventType = 1, timestampMs = startOfDayMs - 60_000L),
        UsageIntervalEvent("com.instagram.android", eventType = 2, timestampMs = startOfDayMs + 120_000L),
        // Trailing ACTIVITY_STOPPED (23) after PAUSED (2) must not double count
        UsageIntervalEvent("com.instagram.android", eventType = 23, timestampMs = startOfDayMs + 120_500L),
        // Still open interval from minute 10 to minute 25 -> 15m
        UsageIntervalEvent("com.instagram.android", eventType = 1, timestampMs = startOfDayMs + 10L * 60_000L),
        // Unrelated package must be ignored
        UsageIntervalEvent("com.whatsapp", eventType = 1, timestampMs = startOfDayMs + 60_000L),
        // Out-of-order events for Reddit: 5m..9m -> 4m
        UsageIntervalEvent("com.reddit.frontpage", eventType = 23, timestampMs = startOfDayMs + 9L * 60_000L),
        UsageIntervalEvent("com.reddit.frontpage", eventType = 1, timestampMs = startOfDayMs + 5L * 60_000L),
      )

    val usage = DailyAppUsageTracker.computeDailyUsageFromEvents(events, targets, startOfDayMs, nowMs)
    assertEquals(17L * 60_000L, usage["com.instagram.android"])
    assertEquals(4L * 60_000L, usage["com.reddit.frontpage"])
    assertFalse(usage.containsKey("com.whatsapp"))
  }

  @Test
  fun localDailyUsageStoreAccumulatesPersistsAndResetsAtMidnight() {
    val prefs = InMemorySharedPreferences()
    val utc = ZoneId.of("UTC")
    // 2026-12-06 23:55:00 UTC
    var nowMs = ZonedDateTime.of(2026, 12, 6, 23, 55, 0, 0, utc).toInstant().toEpochMilli()
    val store = LocalDailyUsageStore(prefs, clock = { nowMs }, zoneProvider = { utc })

    store.onAppEntered("com.instagram.android", nowMs)
    nowMs += 3L * 60_000L // 23:58:00 -> 3m accrued
    store.onAppExitedOrScreenOff(nowMs)
    assertEquals(3L * 60_000L, store.getPackageDailyUsageMs("com.instagram.android", nowMs))

    // Reload persisted state same day
    val sameDayReload = LocalDailyUsageStore(prefs, clock = { nowMs }, zoneProvider = { utc })
    assertEquals(3L * 60_000L, sameDayReload.getPackageDailyUsageMs("com.instagram.android", nowMs))

    // Start new session at 23:59:00 and cross midnight into 00:04:00 (only 4m belongs to new day)
    nowMs = ZonedDateTime.of(2026, 12, 6, 23, 59, 0, 0, utc).toInstant().toEpochMilli()
    sameDayReload.onAppEntered("com.instagram.android", nowMs)
    nowMs = ZonedDateTime.of(2026, 12, 7, 0, 4, 0, 0, utc).toInstant().toEpochMilli()
    assertEquals(4L * 60_000L, sameDayReload.getPackageDailyUsageMs("com.instagram.android", nowMs))

    sameDayReload.onAppExitedOrScreenOff(nowMs)
    val nextDayReload = LocalDailyUsageStore(prefs, clock = { nowMs }, zoneProvider = { utc })
    assertEquals(4L * 60_000L, nextDayReload.getPackageDailyUsageMs("com.instagram.android", nowMs))
  }

  @Test
  fun shouldTriggerFrictionForUsageAndSettingsLimitClampingBehaveCleanly() {
    // 0m (Always ask on every launch) triggers immediately at 0ms
    assertTrue(DailyAppUsageTracker.shouldTriggerFrictionForUsage(usedMs = 0L, limitMinutes = 0))
    assertTrue(DailyAppUsageTracker.shouldTriggerFrictionForUsage(usedMs = 0L, limitMinutes = -5))

    // 30m limit allows <30m, triggers >=30m
    assertFalse(DailyAppUsageTracker.shouldTriggerFrictionForUsage(usedMs = 29L * 60_000L, limitMinutes = 30))
    assertTrue(DailyAppUsageTracker.shouldTriggerFrictionForUsage(usedMs = 30L * 60_000L, limitMinutes = 30))
    assertTrue(DailyAppUsageTracker.shouldTriggerFrictionForUsage(usedMs = 45L * 60_000L, limitMinutes = 30))

    // 60m limit
    assertFalse(DailyAppUsageTracker.shouldTriggerFrictionForUsage(usedMs = 59L * 60_000L + 59_000L, limitMinutes = 60))
    assertTrue(DailyAppUsageTracker.shouldTriggerFrictionForUsage(usedMs = 60L * 60_000L, limitMinutes = 60))

    // Sanitization & clamping 0..720m
    val sanitized =
      DictationSettings.sanitizeDailyLimits(
        mapOf(
          "  " to 30,
          "com.instagram.android" to 0,
          "com.reddit.frontpage" to -10,
          "com.google.android.youtube" to 45,
          "com.zhiliaoapp.musically" to 999,
        ),
      )
    assertEquals(mapOf("com.google.android.youtube" to 45, "com.zhiliaoapp.musically" to 720), sanitized)
  }

  @Test
  fun selfOverlayWindowTransitionDoesNotHideFrictionOverlayWhileMainActivityDoes() {
    val selfPkg = "com.dim.android"
    val mainActivity = "com.dim.android.MainActivity"

    // Accessibility overlay window transition must not hide itself
    assertTrue(
      MindfulFrictionFilter.isNonActivitySelfWindow(
        pkg = selfPkg,
        eventClassName = "com.dim.android.service.MindfulFrictionOverlay\$InterceptingRootLayout",
        selfPackage = selfPkg,
        mainActivityClassName = mainActivity,
      ),
    )
    assertFalse(
      MindfulFrictionFilter.shouldHideActiveOverlayOnWindowChange(
        activeOverlayPkg = "com.instagram.android",
        pkg = selfPkg,
        eventClassName = "com.dim.android.service.MindfulFrictionOverlay\$InterceptingRootLayout",
        selfPackage = selfPkg,
        imePackages = emptySet(),
        mainActivityClassName = mainActivity,
      ),
    )

    // Opening MainActivity or switching to launcher/another app must hide the active overlay
    assertFalse(
      MindfulFrictionFilter.isNonActivitySelfWindow(
        pkg = selfPkg,
        eventClassName = mainActivity,
        selfPackage = selfPkg,
        mainActivityClassName = mainActivity,
      ),
    )
    assertTrue(
      MindfulFrictionFilter.shouldHideActiveOverlayOnWindowChange(
        activeOverlayPkg = "com.instagram.android",
        pkg = selfPkg,
        eventClassName = mainActivity,
        selfPackage = selfPkg,
        imePackages = emptySet(),
        mainActivityClassName = mainActivity,
      ),
    )
    assertTrue(
      MindfulFrictionFilter.shouldHideActiveOverlayOnWindowChange(
        activeOverlayPkg = "com.instagram.android",
        pkg = "com.google.android.apps.nexuslauncher",
        eventClassName = "com.android.launcher3.Launcher",
        selfPackage = selfPkg,
        imePackages = emptySet(),
        mainActivityClassName = mainActivity,
      ),
    )
    // SystemUI/IME must preserve the overlay
    assertFalse(
      MindfulFrictionFilter.shouldHideActiveOverlayOnWindowChange(
        activeOverlayPkg = "com.instagram.android",
        pkg = "com.android.systemui",
        eventClassName = null,
        selfPackage = selfPkg,
        imePackages = emptySet(),
        mainActivityClassName = mainActivity,
      ),
    )
  }
}

private class InMemorySharedPreferences : SharedPreferences {
  private val data = LinkedHashMap<String, Any?>()

  override fun getAll(): MutableMap<String, *> = HashMap(data)

  override fun getString(key: String?, defValue: String?): String? =
    (data[key] as? String) ?: defValue

  @Suppress("UNCHECKED_CAST")
  override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? =
    (data[key] as? Set<String>)?.toMutableSet() ?: defValues

  override fun getInt(key: String?, defValue: Int): Int = (data[key] as? Int) ?: defValue

  override fun getLong(key: String?, defValue: Long): Long = (data[key] as? Long) ?: defValue

  override fun getFloat(key: String?, defValue: Float): Float = (data[key] as? Float) ?: defValue

  override fun getBoolean(key: String?, defValue: Boolean): Boolean =
    (data[key] as? Boolean) ?: defValue

  override fun contains(key: String?): Boolean = key != null && data.containsKey(key)

  override fun edit(): SharedPreferences.Editor = InMemoryEditor()

  override fun registerOnSharedPreferenceChangeListener(
    listener: SharedPreferences.OnSharedPreferenceChangeListener?,
  ) = Unit

  override fun unregisterOnSharedPreferenceChangeListener(
    listener: SharedPreferences.OnSharedPreferenceChangeListener?,
  ) = Unit

  private inner class InMemoryEditor : SharedPreferences.Editor {
    private val pending = LinkedHashMap<String, Any?>()
    private val removals = HashSet<String>()
    private var clearAll = false

    override fun putString(key: String?, value: String?): SharedPreferences.Editor {
      if (key != null) pending[key] = value
      return this
    }

    override fun putStringSet(key: String?, values: MutableSet<String>?): SharedPreferences.Editor {
      if (key != null) pending[key] = values?.toSet()
      return this
    }

    override fun putInt(key: String?, value: Int): SharedPreferences.Editor {
      if (key != null) pending[key] = value
      return this
    }

    override fun putLong(key: String?, value: Long): SharedPreferences.Editor {
      if (key != null) pending[key] = value
      return this
    }

    override fun putFloat(key: String?, value: Float): SharedPreferences.Editor {
      if (key != null) pending[key] = value
      return this
    }

    override fun putBoolean(key: String?, value: Boolean): SharedPreferences.Editor {
      if (key != null) pending[key] = value
      return this
    }

    override fun remove(key: String?): SharedPreferences.Editor {
      if (key != null) removals.add(key)
      return this
    }

    override fun clear(): SharedPreferences.Editor {
      clearAll = true
      return this
    }

    override fun commit(): Boolean {
      if (clearAll) data.clear()
      removals.forEach { data.remove(it) }
      pending.forEach { (k, v) ->
        if (v == null) data.remove(k) else data[k] = v
      }
      return true
    }

    override fun apply() {
      commit()
    }
  }
}
