package com.dim.android.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FocusScheduleHelperTest {
  @Test
  fun handlesOvernightFocusWindow() {
    assertTrue(FocusScheduleHelper.isWithinWindow(hour24 = 22, startHour = 22, endHour = 7))
    assertTrue(FocusScheduleHelper.isWithinWindow(hour24 = 2, startHour = 22, endHour = 7))
    assertTrue(FocusScheduleHelper.isWithinWindow(hour24 = 6, startHour = 22, endHour = 7))
    assertFalse(FocusScheduleHelper.isWithinWindow(hour24 = 7, startHour = 22, endHour = 7))
    assertFalse(FocusScheduleHelper.isWithinWindow(hour24 = 14, startHour = 22, endHour = 7))
  }

  @Test
  fun handlesDaytimeFocusWindow() {
    assertTrue(FocusScheduleHelper.isWithinWindow(hour24 = 9, startHour = 9, endHour = 13))
    assertTrue(FocusScheduleHelper.isWithinWindow(hour24 = 12, startHour = 9, endHour = 13))
    assertFalse(FocusScheduleHelper.isWithinWindow(hour24 = 13, startHour = 9, endHour = 13))
    assertFalse(FocusScheduleHelper.isWithinWindow(hour24 = 8, startHour = 9, endHour = 13))
  }

  @Test
  fun addsExtraWaitOnlyWhenEnabledAndActive() {
    val base =
      DictationSettings(
        frictionWaitSeconds = 5,
        focusScheduleEnabled = true,
        focusScheduleStartHour = 22,
        focusScheduleEndHour = 7,
        focusScheduleExtraWaitSeconds = 10,
      )
    assertEquals(15, FocusScheduleHelper.effectiveWaitSeconds(base, hour24 = 23))
    assertEquals(5, FocusScheduleHelper.effectiveWaitSeconds(base, hour24 = 12))
    assertEquals(5, FocusScheduleHelper.effectiveWaitSeconds(base.copy(focusScheduleEnabled = false), hour24 = 23))
  }

  @Test
  fun defaultsProtectClipboardPrivacyAndEnableFailover() {
    val defaults = DictationSettings()
    assertTrue(defaults.clipboardPrivacyGuard)
    assertTrue(defaults.autoProviderFailover)
  }
}
