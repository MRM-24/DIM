package com.dim.android

import android.text.InputType
import android.view.inputmethod.EditorInfo
import com.dim.android.audio.AudioDsp
import com.dim.android.audio.StreamingGainNormalizer
import com.dim.android.data.AppFilterMode
import com.dim.android.data.ContextToneMode
import com.dim.android.data.DictationProvider
import com.dim.android.data.DictationSettings
import com.dim.android.data.RetentionPolicy
import com.dim.android.data.RetentionPruner
import com.dim.android.data.TranscriptionMode
import com.dim.android.gemini.GeminiProtocol
import com.dim.android.gemini.TonePromptBuilder
import com.dim.android.security.ImeInputSecurity
import com.dim.android.security.SecurityGuards
import com.dim.android.service.CaptionHighlighter
import com.dim.android.service.DictationPhase
import com.dim.android.service.DictationUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

class DictationCoreTest {
  @Test
  fun activeRmsDetectsSoftSpeechInsideLongPauses() {
    val silence = FloatArray(16000 * 5)
    val burst = FloatArray(1600) { i -> (sin(2.0 * PI * 440.0 * i / 16000.0) * 0.004).toFloat() }
    val clip = silence + burst + silence
    assertTrue(AudioDsp.computeRms(clip) < 0.0005)
    assertTrue(AudioDsp.computeActiveRms(clip, 1600) > 0.002)
  }

  @Test
  fun streamingAgcBoostsQuietAudioAndCapsPeaks() {
    val agc = StreamingGainNormalizer(targetRms = 0.15f, maxGain = 20.0f, peakLimit = 0.95f)
    val quiet = FloatArray(1600) { i -> (sin(2.0 * PI * 440.0 * i / 16000.0) * 0.01).toFloat() }
    val out1 = agc.process(quiet)
    val out2 = agc.process(quiet)
    assertTrue(AudioDsp.computeRms(out2) > AudioDsp.computeRms(out1))
    assertTrue(AudioDsp.computeRms(out2) > AudioDsp.computeRms(quiet) * 3.0)

    val loud = FloatArray(1600) { i -> (sin(2.0 * PI * 440.0 * i / 16000.0) * 0.9).toFloat() }
    val limited = agc.process(loud)
    val peak = limited.maxOf { abs(it) }
    assertTrue(peak <= 0.9501f)
  }

  @Test
  fun wavEncoderProducesValidRiffHeader() {
    val pcm = AudioDsp.floatToPcm16LeBytes(floatArrayOf(-1.0f, 0.0f, 1.0f))
    val wav = AudioDsp.encodeWavBytes(pcm, 16000)
    assertEquals("RIFF", String(wav.copyOfRange(0, 4), Charsets.US_ASCII))
    assertEquals("WAVE", String(wav.copyOfRange(8, 12), Charsets.US_ASCII))
    assertEquals(44 + 6, wav.size)
  }

  @Test
  fun geminiProtocolBuildsSetupAndParsesServerUpdates() {
    val setup =
      GeminiProtocol.buildLiveSetupMessage(
        model = "gemini-3.5-transcribe-live",
        mode = TranscriptionMode.SMART,
        languageCodes = listOf("en-US", "bn-BD"),
        customVocabulary = listOf("Wispr Flow", "Antigravity"),
      )
    assertTrue(setup.contains("models/gemini-3.5-transcribe-live"))
    assertTrue(setup.contains("\"disabled\":true"))
    assertTrue(setup.contains("\"mode\":\"SMART\""))
    assertTrue(setup.contains("Wispr Flow"))

    val interim =
      GeminiProtocol.parseLiveServerMessage(
        """{"serverContent":{"interimInputTranscription":{"text":"hello world"}}}"""
      )
    assertEquals("hello world", interim.interimText)
    assertFalse(interim.turnComplete)

    val done =
      GeminiProtocol.parseLiveServerMessage(
        """{"serverContent":{"inputTranscription":{"text":"Hello world."},"generationComplete":true,"turnComplete":true}}"""
      )
    assertEquals("Hello world.", done.finalText)
    assertTrue(done.generationComplete)
    assertTrue(done.turnComplete)
  }

  @Test
  fun retentionPrunerComputesExpectedCutoffs() {
    val now = 1_000_000_000L
    assertNull(RetentionPruner.cutoffMillis(RetentionPolicy.FOREVER, now))
    assertEquals(Long.MAX_VALUE, RetentionPruner.cutoffMillis(RetentionPolicy.DONT_SAVE, now))
    assertEquals(
      now - 24L * 60L * 60L * 1000L,
      RetentionPruner.cutoffMillis(RetentionPolicy.TWENTY_FOUR_HOURS, now),
    )
    assertEquals(
      now - 7L * 24L * 60L * 60L * 1000L,
      RetentionPruner.cutoffMillis(RetentionPolicy.SEVEN_DAYS, now),
    )
  }

  @Test
  fun captionHighlighterHighlightsTrailingWords() {
    assertNull(CaptionHighlighter.splitHighlightRange("   "))
    val single = CaptionHighlighter.splitHighlightRange("hello", 3)!!
    assertEquals("hello", "hello".substring(single))

    val sentence = "this is a long live caption scrolling up now"
    val range = CaptionHighlighter.splitHighlightRange(sentence, 3)!!
    assertEquals("scrolling up now", sentence.substring(range))
  }

  @Test
  fun dictationSettingsResolvesProviderKeys() {
    val st =
      DictationSettings(
        provider = DictationProvider.GROQ,
        apiKey = "test-gemini-key",
        groqApiKey = "test-groq-key",
        openaiApiKey = "",
      )
    assertEquals("test-groq-key", st.activeApiKey())
    assertEquals(listOf(DictationProvider.GEMINI, DictationProvider.GROQ), st.configuredProviders())
    assertTrue(st.keyboardReviewBeforeInsert)
    assertTrue(st.floatingMicEnabled)
    assertEquals(50, st.floatingMicSizeDp)
    assertEquals(0.92f, st.floatingMicOpacity, 0.001f)
    assertEquals(0, st.acceptedTermsVersion)
    assertEquals(4, DictationSettings.CURRENT_TERMS_VERSION)
    assertFalse(st.diarizeSpeakers)
    assertTrue(st.voiceTriggers.isEmpty())
    assertFalse(st.frictionEnabled)
    assertTrue(st.frictionTargetApps.isEmpty())
    assertTrue(st.frictionAppDailyLimitsMinutes.isEmpty())
    assertEquals(5, st.frictionWaitSeconds)
    assertEquals(5, st.frictionCooldownMinutes)
    assertTrue(st.frictionPrompts.size >= 30)

    val reviewState = DictationUiState(phase = DictationPhase.REVIEW, reviewText = "hello world")
    assertEquals(DictationPhase.REVIEW, reviewState.phase)
    assertEquals("hello world", reviewState.reviewText)
  }

  @Test
  fun perAppOverlayFilterRespectsBlocklistAndAllowlistModes() {
    val blocklistSettings =
      DictationSettings(
        appFilterMode = AppFilterMode.ALL_EXCEPT_EXCLUDED,
        excludedApps = setOf("com.tencent.ig", "com.activision.callofduty.shooter"),
      )
    assertTrue(blocklistSettings.isOverlayAllowedForPackage(null))
    assertTrue(blocklistSettings.isOverlayAllowedForPackage("com.whatsapp"))
    assertFalse(blocklistSettings.isOverlayAllowedForPackage("com.tencent.ig"))
    assertFalse(blocklistSettings.isOverlayAllowedForPackage("com.activision.callofduty.shooter"))

    val allowlistSettings =
      DictationSettings(
        appFilterMode = AppFilterMode.ONLY_SELECTED,
        allowedApps = setOf("com.whatsapp", "com.discord"),
      )
    assertFalse(allowlistSettings.isOverlayAllowedForPackage(null))
    assertFalse(allowlistSettings.isOverlayAllowedForPackage("   "))
    assertFalse(allowlistSettings.isOverlayAllowedForPackage("com.tencent.ig"))
    assertTrue(allowlistSettings.isOverlayAllowedForPackage("com.whatsapp"))
    assertTrue(allowlistSettings.isOverlayAllowedForPackage("com.discord"))
  }

  @Test
  fun sanitizeErrorMessageStripsApiKeysUrlsAndBearerTokens() {
    val wsError =
      "Failure connecting to wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1alpha.GenerativeService.BidiGenerateContent?key=AIzaSyDummySecretKey12345"
    val sanitizedWs = SecurityGuards.sanitizeErrorMessage(wsError)
    assertFalse(sanitizedWs.contains("AIzaSy"))
    assertFalse(sanitizedWs.contains("key="))
    assertFalse(sanitizedWs.contains("wss://"))

    val authError =
      "HTTP 401 for https://api.groq.com/openai/v1/audio/transcriptions with Authorization: Bearer gsk_secret_token_987654321 and sk-proj-abc123def456"
    val sanitizedAuth = SecurityGuards.sanitizeErrorMessage(authError)
    assertFalse(sanitizedAuth.contains("gsk_"))
    assertFalse(sanitizedAuth.contains("sk-proj-"))
    assertFalse(sanitizedAuth.contains("https://"))

    val blankSanitized = SecurityGuards.sanitizeErrorMessage("   ", fallback = "Fallback error")
    assertTrue(blankSanitized == "Fallback error")
  }

  @Test
  fun imeInputSecurityDetectsPasswordVariantsAndIncognitoFlag() {
    val textPassword = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
    val webPassword = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
    val visiblePassword =
      InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
    val numberPassword = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
    val normalText = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES

    assertTrue(ImeInputSecurity.isPasswordInputType(textPassword))
    assertTrue(ImeInputSecurity.isPasswordInputType(webPassword))
    assertTrue(ImeInputSecurity.isPasswordInputType(visiblePassword))
    assertTrue(ImeInputSecurity.isPasswordInputType(numberPassword))
    assertFalse(ImeInputSecurity.isPasswordInputType(normalText))
    assertFalse(ImeInputSecurity.isPasswordInputType(InputType.TYPE_NULL))

    assertTrue(
      ImeInputSecurity.isNoPersonalizedLearningOptions(
        EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING or EditorInfo.IME_ACTION_DONE
      )
    )
    assertFalse(ImeInputSecurity.isNoPersonalizedLearningOptions(EditorInfo.IME_ACTION_SEND))
  }

  @Test
  fun tonePromptBuilderFormatsAllPresetsAndRespectsVocabularyLimit() {
    val oversizedVocab = (1..1205).map { "Term$it" }
    ContextToneMode.entries.forEach { mode ->
      val instruction = TonePromptBuilder.buildSystemInstruction(mode, oversizedVocab)
      assertTrue(instruction.isNotBlank())
      assertTrue(instruction.contains("Term1"))
      assertTrue(instruction.contains("Term1000"))
      assertFalse(instruction.contains("Term1001"))
    }

    val emailPrompt =
      TonePromptBuilder.buildSystemInstruction(ContextToneMode.FORMAL_EMAIL, listOf("DIM"))
    assertTrue(emailPrompt.contains("formal", ignoreCase = true))
    assertTrue(emailPrompt.contains("DIM"))
  }

  @Test
  fun parseBatchTranscribeResponseExtractsTextAcrossStepsOutputsAndCandidates() {
    val stepsPayload =
      """
      {
        "id": "int_1",
        "status": "completed",
        "steps": [
          {"type": "thought", "summary": [{"type": "text", "text": "Internal reasoning"}]},
          {"type": "model_output", "content": [{"type": "text", "text": "Dear Team,\n\nPlease review."}]}
        ]
      }
      """.trimIndent()
    assertTrue(GeminiProtocol.parseBatchTranscribeResponse(stepsPayload) == "Dear Team,\n\nPlease review.")

    val outputsPayload =
      """
      {
        "outputs": [
          {"type": "thought", "summary": [{"type": "text", "text": "Thinking..."}]},
          {"type": "text", "text": "• Item one\n• Item two"}
        ]
      }
      """.trimIndent()
    assertTrue(GeminiProtocol.parseBatchTranscribeResponse(outputsPayload) == "• Item one\n• Item two")

    val outputTextPayload = """{"output_text": "Direct text result"}"""
    assertTrue(GeminiProtocol.parseBatchTranscribeResponse(outputTextPayload) == "Direct text result")

    val candidatesPayload =
      """
      {
        "candidates": [
          {
            "content": {
              "parts": [
                {"thought": true, "text": "Hidden thought"},
                {"text": "Formatted output"}
              ]
            }
          }
        ]
      }
      """.trimIndent()
    assertTrue(GeminiProtocol.parseBatchTranscribeResponse(candidatesPayload) == "Formatted output")
  }
}
