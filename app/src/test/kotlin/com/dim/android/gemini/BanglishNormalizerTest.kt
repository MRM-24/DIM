package com.dim.android.gemini

import org.junit.Assert.assertEquals
import org.junit.Test

class BanglishNormalizerTest {
  @Test
  fun fixesColloquialVerbsAndSpuriousVowelInsertions() {
    val raw =
      "Ami je kothagulo bolteshi, egulo ki tumi bujhote partecho? " +
        "Ar ami je kotha bolteshi, eta thik kototuku tumi bujhotecho? " +
        "Arekta jinish holo, kothagulo ki shob banglish e transcribe hoiteche naki direct bangla te ashtiche?"
    val expected =
      "Ami je kothagulo boltesi, egulo ki tumi bujhte parteso? " +
        "Ar ami je kotha boltesi, eta thik kototuku tumi bujhteso? " +
        "Arekta jinish holo, kothagulo ki shob banglish e transcribe hoitese naki direct bangla te ashtese?"
    assertEquals(expected, BanglishNormalizer.normalize(raw))
  }

  @Test
  fun preservesCapitalizationAndReplacesDari() {
    val raw = "Bujhote partecho? Eta korote hobe।"
    assertEquals("Bujhte parteso? Eta korte hobe.", BanglishNormalizer.normalize(raw))
  }

  @Test
  fun appliesCustomUserOverridesWithCasePreservation() {
    val overrides = mapOf("kotha" to "kothaa", "bhalo" to "valo")
    val out = BanglishNormalizer.normalize("Kotha bhalo lagse", overrides)
    assertEquals("Kothaa valo lagse", out)
  }
}
