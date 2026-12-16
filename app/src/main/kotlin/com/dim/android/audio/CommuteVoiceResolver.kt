package com.dim.android.audio

import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import com.dim.android.data.CommuteVoiceType
import java.util.Locale

/**
 * Configures Android's default English TextToSpeech engine for Commute Audio Brief
 * with Male, Female, or System Default voice selection.
 */
object CommuteVoiceResolver {
  private val FEMALE_WORD = Regex("(?<![a-z])(female|woman|girl)(?![a-z])")
  private val MALE_WORD = Regex("(?<![a-z])(male|man|boy)(?![a-z])")

  private val KNOWN_FEMALE_IDS =
    listOf(
      "en-us-x-sfg",
      "en-us-x-tpf",
      "en-us-x-tpc",
      "en-us-x-iob",
      "en-us-x-iog",
      "en-gb-x-gba",
      "en-gb-x-gbc",
      "en-gb-x-gbg",
      "en-gb-x-fis",
      "en-in-x-ena",
      "en-in-x-enc",
      "en-au-x-afa",
      "en-au-x-afc",
      "-f-",
      "_f_",
      "f00",
    )

  private val KNOWN_MALE_IDS =
    listOf(
      "en-us-x-tpd",
      "en-us-x-iom",
      "en-us-x-iol",
      "en-gb-x-gbb",
      "en-gb-x-gbd",
      "en-gb-x-rjs",
      "en-in-x-end",
      "en-in-x-ene",
      "en-au-x-afb",
      "en-au-x-afd",
      "-m-",
      "_m_",
      "m00",
    )

  fun applyEnglishVoice(
    engine: TextToSpeech,
    voiceType: CommuteVoiceType,
    speechRate: Float,
  ) {
    val usResult = engine.setLanguage(Locale.US)
    if (usResult == TextToSpeech.LANG_MISSING_DATA || usResult == TextToSpeech.LANG_NOT_SUPPORTED) {
      engine.setLanguage(Locale.ENGLISH)
    }
    engine.setSpeechRate(speechRate.coerceIn(0.75f, 1.5f))

    if (voiceType == CommuteVoiceType.DEFAULT) {
      engine.setPitch(1.0f)
      return
    }

    val matched = findEnglishVoice(engine, wantMale = voiceType == CommuteVoiceType.MALE)
    if (matched != null) {
      runCatching { engine.voice = matched }
      engine.setPitch(1.0f)
    } else {
      // Fallback pitch adjustment when the device only has a single built-in English voice
      engine.setPitch(if (voiceType == CommuteVoiceType.MALE) 0.84f else 1.14f)
    }
  }

  private fun findEnglishVoice(engine: TextToSpeech, wantMale: Boolean): Voice? {
    val englishVoices =
      runCatching { engine.voices.orEmpty() }
        .getOrDefault(emptyList())
        .filter { v ->
          v.locale?.language?.equals("en", ignoreCase = true) == true &&
            !v.features.orEmpty().contains("notInstalled")
        }
    if (englishVoices.isEmpty()) return null

    val genderMatches =
      englishVoices.filter { v ->
        val detected = detectGender(v)
        if (wantMale) detected == Gender.MALE else detected == Gender.FEMALE
      }
    if (genderMatches.isEmpty()) return null

    return genderMatches
      .sortedWith(
        compareByDescending<Voice> { !it.isNetworkConnectionRequired }
          .thenByDescending { it.locale?.country.equals("US", ignoreCase = true) }
          .thenByDescending { it.quality }
          .thenBy { it.name },
      )
      .firstOrNull()
  }

  private enum class Gender { MALE, FEMALE, UNKNOWN }

  private fun detectGender(voice: Voice): Gender {
    val name = voice.name.lowercase(Locale.US)
    val features = voice.features.orEmpty().joinToString(" ").lowercase(Locale.US)
    val combined = "$name $features"

    if (FEMALE_WORD.containsMatchIn(combined) || KNOWN_FEMALE_IDS.any { name.contains(it) }) {
      return Gender.FEMALE
    }
    if (MALE_WORD.containsMatchIn(combined) || KNOWN_MALE_IDS.any { name.contains(it) }) {
      return Gender.MALE
    }
    return Gender.UNKNOWN
  }
}
