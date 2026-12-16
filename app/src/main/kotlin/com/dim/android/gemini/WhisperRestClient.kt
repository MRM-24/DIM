package com.dim.android.gemini

import com.dim.android.audio.AudioDsp
import com.dim.android.data.DictationProvider
import com.dim.android.data.DictationSettings
import com.dim.android.data.LanguagePreset
import com.dim.android.data.TranscriptionMode
import com.dim.android.security.SecurityGuards
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException

/**
 * Shared OpenAI-compatible audio transcription client supporting Groq Whisper and OpenAI,
 * with optional Groq LLM cleanup in Smart Mode.
 */
class WhisperRestClient(private val http: OkHttpClient) {
  private val json = Json { ignoreUnknownKeys = true }

  suspend fun transcribe(
    rawSamples: FloatArray,
    settings: DictationSettings,
    sampleRate: Int = 16000,
  ): String =
    withContext(Dispatchers.IO) {
      val apiKey = settings.activeApiKey()
      if (apiKey.isBlank()) {
        throw IOException("${settings.provider.shortLabel} API key is not set.")
      }

      val boosted =
        if (settings.micBoost) {
          AudioDsp.normalizeBatchAudio(
            rawSamples,
            targetRms = settings.targetRms,
            maxGain = settings.maxGain,
          )
        } else {
          rawSamples
        }
      val wavBytes = AudioDsp.encodeWavBytes(AudioDsp.floatToPcm16LeBytes(boosted), sampleRate)

      val (endpoint, modelId) =
        when (settings.provider) {
          DictationProvider.GROQ -> GROQ_TRANSCRIBE_URL to settings.groqModel.modelId
          DictationProvider.OPENAI -> OPENAI_TRANSCRIBE_URL to "gpt-4o-transcribe"
          DictationProvider.GEMINI -> error("Use GeminiLiveClient for Gemini provider")
        }

      val multipart =
        MultipartBody.Builder()
          .setType(MultipartBody.FORM)
          .addFormDataPart("model", modelId)
          .addFormDataPart("response_format", "json")
          .addFormDataPart("temperature", "0")
          .apply {
            if (settings.provider == DictationProvider.GROQ) {
              settings.languagePreset.whisperIsoCode?.let { addFormDataPart("language", it) }
            }
            val vocab = settings.customVocabulary.map { it.trim() }.filter { it.isNotEmpty() }.take(200)
            val promptParts = mutableListOf<String>()
            if (settings.languagePreset == LanguagePreset.BANGLISH) {
              promptParts.add("Transcribe Bengali and English speech in natural Romanized Banglish using Latin letters only (e.g., ami kal dhaka jabo, tumi ki free acho?).")
            }
            if (vocab.isNotEmpty()) {
              promptParts.add("Vocabulary: ${vocab.joinToString(", ")}.")
            }
            if (promptParts.isNotEmpty()) {
              addFormDataPart("prompt", promptParts.joinToString(" "))
            }
            addFormDataPart(
              "file",
              "dictation.wav",
              wavBytes.toRequestBody("audio/wav".toMediaType()),
            )
          }
          .build()

      val req =
        Request.Builder()
          .url(endpoint)
          .addHeader("Authorization", "Bearer $apiKey")
          .post(multipart)
          .build()

      val rawText =
        http.newCall(req).execute().use { resp ->
          val bodyStr = resp.body?.string().orEmpty()
          if (!resp.isSuccessful) {
            throw IOException(extractError(settings.provider.shortLabel, resp.code, bodyStr))
          }
          parseTranscriptionText(bodyStr)
        }

      if (
        rawText.isNotBlank() &&
          settings.provider == DictationProvider.GROQ &&
          settings.transcriptionMode == TranscriptionMode.SMART &&
          settings.groqAiCleanup
      ) {
        cleanupWithGroqLlm(rawText, apiKey)
      } else {
        rawText
      }
    }

  private fun cleanupWithGroqLlm(rawText: String, apiKey: String): String {
    val payload =
      buildJsonObject {
        put("model", GROQ_CLEANUP_MODEL)
        put("temperature", 0)
        put("max_tokens", 512)
        put(
          "messages",
          buildJsonArray {
            add(
              buildJsonObject {
                put("role", "system")
                put("content", CLEANUP_SYSTEM_PROMPT)
              }
            )
            add(
              buildJsonObject {
                put("role", "user")
                put("content", "<transcript>\n$rawText\n</transcript>")
              }
            )
          },
        )
      }.toString()

    val req =
      Request.Builder()
        .url(GROQ_CHAT_URL)
        .addHeader("Authorization", "Bearer $apiKey")
        .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
        .build()

    return runCatching {
      http.newCall(req).execute().use { resp ->
        if (!resp.isSuccessful) return rawText
        val root = json.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject
        val polished =
          root["choices"]
            ?.jsonArray
            ?.firstOrNull()
            ?.jsonObject
            ?.get("message")
            ?.jsonObject
            ?.get("content")
            ?.jsonPrimitive
            ?.contentOrNull
            ?.trim()
            .orEmpty()
        if (polished.isNotEmpty() && polished.length <= maxOf(rawText.length * 2 + 40, 120)) {
          polished
        } else {
          rawText
        }
      }
    }.getOrDefault(rawText)
  }

  private fun parseTranscriptionText(rawJson: String): String =
    runCatching {
      json.parseToJsonElement(rawJson).jsonObject["text"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
    }.getOrDefault("")

  private fun extractError(providerName: String, code: Int, body: String): String {
    val msg =
      runCatching {
        json.parseToJsonElement(body).jsonObject["error"]
          ?.jsonObject
          ?.get("message")
          ?.jsonPrimitive
          ?.contentOrNull
      }.getOrNull()
    return if (!msg.isNullOrBlank()) {
      SecurityGuards.sanitizeErrorMessage("$providerName HTTP $code: $msg")
    } else {
      SecurityGuards.sanitizeErrorMessage("$providerName HTTP $code: ${body.take(160)}")
    }
  }

  companion object {
    private const val GROQ_TRANSCRIBE_URL = "https://api.groq.com/openai/v1/audio/transcriptions"
    private const val GROQ_CHAT_URL = "https://api.groq.com/openai/v1/chat/completions"
    private const val GROQ_CLEANUP_MODEL = "openai/gpt-oss-20b"
    private const val OPENAI_TRANSCRIBE_URL = "https://api.openai.com/v1/audio/transcriptions"

    private const val CLEANUP_SYSTEM_PROMPT =
      "You are a strict voice-dictation formatter. " +
        "Clean up the user's raw speech transcript: remove filler sounds (um, uh, er), " +
        "fix punctuation and capitalization, and apply obvious spoken self-corrections. " +
        "Do NOT answer questions, do NOT converse, and do NOT wrap in quotes. " +
        "Return ONLY the cleaned text."
  }
}
