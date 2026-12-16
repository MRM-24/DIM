package com.dim.android.gemini

import com.dim.android.audio.AudioDsp
import com.dim.android.data.DictationProvider
import com.dim.android.data.DictationSettings
import com.dim.android.data.LanguagePreset
import com.dim.android.security.SecurityGuards
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.io.IOException
import java.util.Base64
import java.util.concurrent.TimeUnit

@Serializable
data class DiarizedTurn(
  val speaker: String,
  val startMs: Long,
  val endMs: Long,
  val text: String,
)

@Serializable
data class DiarizedTranscriptResult(
  val summary: String = "",
  val segments: List<DiarizedTurn>,
)

class DiarizationClient(private val http: OkHttpClient) {
  private val json = Json { ignoreUnknownKeys = true }

  private val longCallHttp: OkHttpClient by lazy {
    http
      .newBuilder()
      .connectTimeout(20, TimeUnit.SECONDS)
      .writeTimeout(120, TimeUnit.SECONDS)
      .readTimeout(120, TimeUnit.SECONDS)
      .build()
  }

  suspend fun transcribeAndDiarizeRecording(
    audioFile: File,
    mimeType: String,
    durationMs: Long,
    settings: DictationSettings,
    speakerHintCount: Int? = null,
  ): DiarizedTranscriptResult =
    withContext(Dispatchers.IO) {
      if (!audioFile.exists() || audioFile.length() <= 0L) {
        throw IOException("Audio recording file is empty or missing.")
      }
      val provider = resolveProvider(settings)
      val apiKey = requireApiKey(provider, settings)
      val safeDuration = durationMs.coerceAtLeast(1_000L)

      when (provider) {
        DictationProvider.GEMINI ->
          diarizeRecordingWithGemini(
            audioFile = audioFile,
            mimeType = mimeType,
            durationMs = safeDuration,
            settings = settings,
            apiKey = apiKey,
            speakerHintCount = speakerHintCount,
          )
        DictationProvider.GROQ, DictationProvider.OPENAI ->
          diarizeRecordingWithWhisperAndLlm(
            provider = provider,
            audioFile = audioFile,
            mimeType = mimeType,
            durationMs = safeDuration,
            settings = settings,
            apiKey = apiKey,
            speakerHintCount = speakerHintCount,
          )
      }
    }

  suspend fun transcribeAndDiarizeDictationPcm(
    rawSamples: FloatArray,
    settings: DictationSettings,
    sampleRate: Int = 16000,
  ): String =
    withContext(Dispatchers.IO) {
      if (rawSamples.isEmpty()) return@withContext ""
      val provider = resolveProvider(settings)
      val apiKey = requireApiKey(provider, settings)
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
      val durationMs = ((rawSamples.size * 1000L) / sampleRate).coerceAtLeast(500L)

      when (provider) {
        DictationProvider.GEMINI ->
          diarizeDictationWithGemini(
            wavBytes = wavBytes,
            durationMs = durationMs,
            settings = settings,
            apiKey = apiKey,
          )
        DictationProvider.GROQ, DictationProvider.OPENAI ->
          diarizeDictationWithWhisperAndLlm(
            provider = provider,
            wavBytes = wavBytes,
            durationMs = durationMs,
            settings = settings,
            apiKey = apiKey,
          )
      }
    }

  private suspend fun diarizeRecordingWithGemini(
    audioFile: File,
    mimeType: String,
    durationMs: Long,
    settings: DictationSettings,
    apiKey: String,
    speakerHintCount: Int?,
  ): DiarizedTranscriptResult {
    val useFilesApi = audioFile.length() > INLINE_FILE_LIMIT_BYTES
    var uploadedFileName: String? = null
    return try {
      val uploaded =
        if (useFilesApi) {
          val info = uploadFileResumable(audioFile, mimeType, apiKey)
          uploadedFileName = info.name
          waitForFileActive(info.name, apiKey)
          info
        } else {
          null
        }

      val inlineB64 =
        if (uploaded == null) {
          Base64.getEncoder().encodeToString(audioFile.readBytes())
        } else {
          null
        }

      val prompt = buildDiarizationPrompt(settings, durationMs, speakerHintCount)
      val rawResponse =
        runGeminiAudioStructured(
          prompt = prompt,
          mimeType = mimeType,
          inlineBase64 = inlineB64,
          fileUri = uploaded?.uri,
          apiKey = apiKey,
        )
      parseAndNormalizeResult(rawResponse, durationMs)
    } finally {
      uploadedFileName?.let { deleteRemoteFileQuietly(it, apiKey) }
    }
  }

  private fun diarizeDictationWithGemini(
    wavBytes: ByteArray,
    durationMs: Long,
    settings: DictationSettings,
    apiKey: String,
  ): String {
    // 1. Try gemini-3.5-transcribe with speaker diarization_mode (custom_vocabulary intentionally omitted).
    val transcribeResult =
      runCatching {
        callGeminiTranscribeDiarized(wavBytes, settings, apiKey)
      }.getOrNull()
    if (!transcribeResult.isNullOrBlank() && SPEAKER_PREFIX_REGEX.containsMatchIn(transcribeResult)) {
      return transcribeResult.trim()
    }

    // 2. Fallback to structured gemini-3.5-flash / flash-lite diarization so multi-speaker turns are preserved.
    val b64 = Base64.getEncoder().encodeToString(wavBytes)
    val prompt = buildDiarizationPrompt(settings, durationMs, speakerHintCount = null)
    val rawJson =
      runCatching {
        runGeminiAudioStructured(
          prompt = prompt,
          mimeType = "audio/wav",
          inlineBase64 = b64,
          fileUri = null,
          apiKey = apiKey,
        )
      }.getOrNull()

    if (!rawJson.isNullOrBlank()) {
      val parsed = runCatching { parseAndNormalizeResult(rawJson, durationMs) }.getOrNull()
      if (parsed != null && parsed.segments.isNotEmpty()) {
        return formatTurnsAsPlainDialogue(parsed.segments)
      }
    }

    return transcribeResult?.trim().orEmpty()
  }

  private fun callGeminiTranscribeDiarized(
    wavBytes: ByteArray,
    settings: DictationSettings,
    apiKey: String,
  ): String {
    val b64 = Base64.getEncoder().encodeToString(wavBytes)
    val cleanLangs = settings.languagePreset.codes.map { it.trim() }.filter { it.isNotEmpty() }
    val body =
      buildJsonObject {
        put("model", settings.batchFallbackModel)
        put("store", false)
        put(
          "input",
          buildJsonArray {
            add(
              buildJsonObject {
                put("type", "audio")
                put("data", b64)
                put("mime_type", "audio/wav")
              },
            )
          },
        )
        put(
          "generation_config",
          buildJsonObject {
            put(
              "transcription_config",
              buildJsonObject {
                put(
                  "mode",
                  buildJsonObject {
                    put("type", "verbatim")
                    put("diarization_mode", "speaker")
                  },
                )
                if (cleanLangs.isNotEmpty()) {
                  put("language_codes", buildJsonArray { cleanLangs.forEach { add(kotlinx.serialization.json.JsonPrimitive(it)) } })
                }
              },
            )
          },
        )
      }.toString()

    val req =
      Request.Builder()
        .url(GEMINI_INTERACTIONS_URL)
        .addHeader("x-goog-api-key", apiKey)
        .post(body.toRequestBody("application/json; charset=utf-8".toMediaType()))
        .build()

    longCallHttp.newCall(req).execute().use { resp ->
      val rawBody = resp.body?.string().orEmpty()
      if (!resp.isSuccessful) {
        throw IOException(SecurityGuards.sanitizeErrorMessage("Gemini HTTP ${resp.code}: ${rawBody.take(180)}"))
      }
      return GeminiProtocol.parseBatchTranscribeResponse(rawBody)
    }
  }

  private fun runGeminiAudioStructured(
    prompt: String,
    mimeType: String,
    inlineBase64: String?,
    fileUri: String?,
    apiKey: String,
  ): String {
    val models = listOf(GEMINI_DIARIZE_MODEL, GEMINI_DIARIZE_FALLBACK_MODEL)
    var lastError: Throwable? = null

    for (model in models) {
      // First try v1beta/interactions
      val interResult =
        runCatching {
          callGeminiInteractionsAudio(
            model = model,
            prompt = prompt,
            mimeType = mimeType,
            inlineBase64 = inlineBase64,
            fileUri = fileUri,
            apiKey = apiKey,
          )
        }
      val interText = interResult.getOrNull()
      if (!interText.isNullOrBlank()) return interText
      interResult.exceptionOrNull()?.let { exc ->
        if (exc is AuthException) throw exc
        lastError = exc
      }

      // Fallback to v1beta/models/{model}:generateContent
      val genResult =
        runCatching {
          callGeminiGenerateContentAudio(
            model = model,
            prompt = prompt,
            mimeType = mimeType,
            inlineBase64 = inlineBase64,
            fileUri = fileUri,
            apiKey = apiKey,
          )
        }
      val genText = genResult.getOrNull()
      if (!genText.isNullOrBlank()) return genText
      genResult.exceptionOrNull()?.let { exc ->
        if (exc is AuthException) throw exc
        lastError = exc
      }
    }

    throw (lastError ?: IOException("Gemini diarization failed"))
  }

  private fun callGeminiInteractionsAudio(
    model: String,
    prompt: String,
    mimeType: String,
    inlineBase64: String?,
    fileUri: String?,
    apiKey: String,
  ): String {
    val audioItem =
      buildJsonObject {
        put("type", "audio")
        put("mime_type", mimeType)
        if (fileUri != null) {
          put("uri", fileUri)
        } else if (inlineBase64 != null) {
          put("data", inlineBase64)
        }
      }
    val body =
      buildJsonObject {
        put("model", model)
        put("store", false)
        put(
          "input",
          buildJsonArray {
            add(audioItem)
            add(
              buildJsonObject {
                put("type", "text")
                put("text", prompt)
              },
            )
          },
        )
        put("response_format", buildInteractionsResponseFormat())
        put(
          "generation_config",
          buildJsonObject {
            put("thinking_level", "minimal")
            put("max_output_tokens", 8192)
          },
        )
      }.toString()

    val req =
      Request.Builder()
        .url(GEMINI_INTERACTIONS_URL)
        .addHeader("x-goog-api-key", apiKey)
        .post(body.toRequestBody("application/json; charset=utf-8".toMediaType()))
        .build()

    longCallHttp.newCall(req).execute().use { resp ->
      val bodyStr = resp.body?.string().orEmpty()
      if (!resp.isSuccessful) {
        val msg = SecurityGuards.sanitizeErrorMessage("Gemini HTTP ${resp.code}: ${extractError(bodyStr) ?: bodyStr.take(180)}")
        if (resp.code == 401 || resp.code == 403) throw AuthException(msg)
        throw IOException(msg)
      }
      return GeminiProtocol.parseBatchTranscribeResponse(bodyStr).trim()
    }
  }

  private fun callGeminiGenerateContentAudio(
    model: String,
    prompt: String,
    mimeType: String,
    inlineBase64: String?,
    fileUri: String?,
    apiKey: String,
  ): String {
    val audioPart =
      buildJsonObject {
        if (fileUri != null) {
          put(
            "file_data",
            buildJsonObject {
              put("mime_type", mimeType)
              put("file_uri", fileUri)
            },
          )
        } else if (inlineBase64 != null) {
          put(
            "inline_data",
            buildJsonObject {
              put("mime_type", mimeType)
              put("data", inlineBase64)
            },
          )
        }
      }

    val body =
      buildJsonObject {
        put(
          "contents",
          buildJsonArray {
            add(
              buildJsonObject {
                put("role", "user")
                put(
                  "parts",
                  buildJsonArray {
                    add(audioPart)
                    add(buildJsonObject { put("text", prompt) })
                  },
                )
              },
            )
          },
        )
        put(
          "generationConfig",
          buildJsonObject {
            put("responseMimeType", "application/json")
            put("responseSchema", buildGenerateContentSchema())
            put("maxOutputTokens", 8192)
          },
        )
      }.toString()

    val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent"
    val req =
      Request.Builder()
        .url(url)
        .addHeader("x-goog-api-key", apiKey)
        .post(body.toRequestBody("application/json; charset=utf-8".toMediaType()))
        .build()

    longCallHttp.newCall(req).execute().use { resp ->
      val bodyStr = resp.body?.string().orEmpty()
      if (!resp.isSuccessful) {
        val msg = SecurityGuards.sanitizeErrorMessage("Gemini HTTP ${resp.code}: ${extractError(bodyStr) ?: bodyStr.take(180)}")
        if (resp.code == 401 || resp.code == 403) throw AuthException(msg)
        throw IOException(msg)
      }
      return GeminiProtocol.parseBatchTranscribeResponse(bodyStr).trim()
    }
  }

  private fun diarizeRecordingWithWhisperAndLlm(
    provider: DictationProvider,
    audioFile: File,
    mimeType: String,
    durationMs: Long,
    settings: DictationSettings,
    apiKey: String,
    speakerHintCount: Int?,
  ): DiarizedTranscriptResult {
    val whisperVerbose =
      callWhisperVerbose(
        provider = provider,
        audioBody = audioFile.asRequestBody(mimeType.toMediaType()),
        fileName = audioFile.name,
        settings = settings,
        apiKey = apiKey,
      )
    return refineWhisperVerboseWithLlm(
      provider = provider,
      verbose = whisperVerbose,
      durationMs = durationMs,
      settings = settings,
      apiKey = apiKey,
      speakerHintCount = speakerHintCount,
    )
  }

  private fun diarizeDictationWithWhisperAndLlm(
    provider: DictationProvider,
    wavBytes: ByteArray,
    durationMs: Long,
    settings: DictationSettings,
    apiKey: String,
  ): String {
    val verbose =
      callWhisperVerbose(
        provider = provider,
        audioBody = wavBytes.toRequestBody("audio/wav".toMediaType()),
        fileName = "dictation.wav",
        settings = settings,
        apiKey = apiKey,
      )
    if (verbose.segments.isEmpty() && verbose.fullText.isBlank()) return ""
    val result =
      runCatching {
        refineWhisperVerboseWithLlm(
          provider = provider,
          verbose = verbose,
          durationMs = durationMs,
          settings = settings,
          apiKey = apiKey,
          speakerHintCount = null,
        )
      }.getOrNull()
    return if (result != null && result.segments.isNotEmpty()) {
      formatTurnsAsPlainDialogue(result.segments)
    } else {
      verbose.fullText.trim()
    }
  }

  private data class WhisperVerboseOutput(
    val fullText: String,
    val segments: List<DiarizedTurn>,
  )

  private fun callWhisperVerbose(
    provider: DictationProvider,
    audioBody: okhttp3.RequestBody,
    fileName: String,
    settings: DictationSettings,
    apiKey: String,
  ): WhisperVerboseOutput {
    val (endpoint, modelId) =
      when (provider) {
        DictationProvider.GROQ -> GROQ_TRANSCRIBE_URL to settings.groqModel.modelId
        DictationProvider.OPENAI -> OPENAI_TRANSCRIBE_URL to OPENAI_WHISPER_MODEL
        DictationProvider.GEMINI -> error("Gemini uses native audio path")
      }

    val multipart =
      MultipartBody.Builder()
        .setType(MultipartBody.FORM)
        .addFormDataPart("model", modelId)
        .addFormDataPart("response_format", "verbose_json")
        .addFormDataPart("temperature", "0")
        .apply {
          if (provider == DictationProvider.OPENAI) {
            addFormDataPart("timestamp_granularities[]", "segment")
          }
          settings.languagePreset.whisperIsoCode?.let { addFormDataPart("language", it) }
          val vocab = settings.customVocabulary.map { it.trim() }.filter { it.isNotEmpty() }.take(200)
          if (vocab.isNotEmpty()) {
            addFormDataPart("prompt", "Vocabulary: ${vocab.joinToString(", ")}.")
          }
          addFormDataPart("file", fileName, audioBody)
        }
        .build()

    val req =
      Request.Builder()
        .url(endpoint)
        .addHeader("Authorization", "Bearer $apiKey")
        .post(multipart)
        .build()

    longCallHttp.newCall(req).execute().use { resp ->
      val bodyStr = resp.body?.string().orEmpty()
      if (!resp.isSuccessful) {
        val msg = extractError(bodyStr) ?: bodyStr.take(180)
        throw IOException(SecurityGuards.sanitizeErrorMessage("${provider.shortLabel} HTTP ${resp.code}: $msg"))
      }
      val root = runCatching { json.parseToJsonElement(bodyStr).jsonObject }.getOrNull()
        ?: return WhisperVerboseOutput("", emptyList())
      val fullText = root["text"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
      val segArr = root["segments"]?.jsonArray
      val rawSegs =
        segArr?.mapNotNull { el ->
          val obj = runCatching { el.jsonObject }.getOrNull() ?: return@mapNotNull null
          val txt = obj["text"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
          if (txt.isEmpty()) return@mapNotNull null
          val startSec = obj["start"]?.jsonPrimitive?.doubleOrNull ?: 0.0
          val endSec = obj["end"]?.jsonPrimitive?.doubleOrNull ?: startSec
          DiarizedTurn(
            speaker = "Speaker 1",
            startMs = (startSec * 1000.0).toLong().coerceAtLeast(0L),
            endMs = (endSec * 1000.0).toLong().coerceAtLeast(0L),
            text = txt,
          )
        }.orEmpty()
      return WhisperVerboseOutput(fullText = fullText, segments = rawSegs)
    }
  }

  private fun refineWhisperVerboseWithLlm(
    provider: DictationProvider,
    verbose: WhisperVerboseOutput,
    durationMs: Long,
    settings: DictationSettings,
    apiKey: String,
    speakerHintCount: Int?,
  ): DiarizedTranscriptResult {
    if (verbose.segments.isEmpty() && verbose.fullText.isBlank()) {
      return DiarizedTranscriptResult(summary = "", segments = emptyList())
    }
    val (endpoint, modelId) =
      when (provider) {
        DictationProvider.GROQ -> GROQ_CHAT_URL to GROQ_CHAT_MODEL
        DictationProvider.OPENAI -> OPENAI_CHAT_URL to OPENAI_CHAT_MODEL
        DictationProvider.GEMINI -> error("Gemini uses native audio path")
      }

    val transcriptInput =
      if (verbose.segments.isNotEmpty()) {
        verbose.segments.joinToString("\n") { "[${it.startMs}..${it.endMs}ms] ${it.text}" }
      } else {
        "[0..${durationMs}ms] ${verbose.fullText}"
      }

    val hintLine =
      speakerHintCount?.takeIf { it > 0 }?.let { "Expect approximately $it distinct speakers. " }.orEmpty()
    val vocab = settings.customVocabulary.map { it.trim() }.filter { it.isNotEmpty() }.take(300)
    val vocabLine =
      if (vocab.isNotEmpty()) "\nCustom Vocabulary: ${vocab.joinToString(", ")}." else ""

    val systemPrompt =
      "You are a meeting-transcription diarization assistant. ${hintLine}" +
        "Given timestamped speech segments, assign speaker labels (Speaker 1, Speaker 2, ...) based on conversational turns, " +
        "clean minor punctuation without omitting words, preserve start_ms and end_ms timestamps accurately within [0, $durationMs], " +
        "and produce a concise 1-2 sentence summary. " +
        "Return ONLY valid JSON: {\"summary\":\"...\",\"segments\":[{\"speaker\":\"Speaker 1\",\"start_ms\":0,\"end_ms\":2500,\"text\":\"...\"}]}.$vocabLine"

    val payload =
      buildJsonObject {
        put("model", modelId)
        put("temperature", 0.1)
        put("max_tokens", 4096)
        put("response_format", buildJsonObject { put("type", "json_object") })
        put(
          "messages",
          buildJsonArray {
            add(
              buildJsonObject {
                put("role", "system")
                put("content", systemPrompt)
              },
            )
            add(
              buildJsonObject {
                put("role", "user")
                put("content", transcriptInput)
              },
            )
          },
        )
      }.toString()

    val req =
      Request.Builder()
        .url(endpoint)
        .addHeader("Authorization", "Bearer $apiKey")
        .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
        .build()

    val parsed =
      runCatching {
        longCallHttp.newCall(req).execute().use { resp ->
          val bodyStr = resp.body?.string().orEmpty()
          if (!resp.isSuccessful) return@use null
          val root = json.parseToJsonElement(bodyStr).jsonObject
          val content =
            root["choices"]
              ?.jsonArray
              ?.firstOrNull()
              ?.jsonObject
              ?.get("message")
              ?.jsonObject
              ?.get("content")
              ?.jsonPrimitive
              ?.contentOrNull
              .orEmpty()
          if (content.isBlank()) null else parseAndNormalizeResult(content, durationMs)
        }
      }.getOrNull()

    if (parsed != null && parsed.segments.isNotEmpty()) {
      return parsed
    }

    val fallbackSegments =
      if (verbose.segments.isNotEmpty()) {
        normalizeSegments(verbose.segments, durationMs)
      } else {
        listOf(DiarizedTurn("Speaker 1", 0L, durationMs, verbose.fullText.trim()))
      }
    return DiarizedTranscriptResult(summary = "", segments = fallbackSegments)
  }

  private data class UploadedGeminiFile(val name: String, val uri: String)

  private fun uploadFileResumable(
    audioFile: File,
    mimeType: String,
    apiKey: String,
  ): UploadedGeminiFile {
    val startMeta =
      buildJsonObject {
        put("file", buildJsonObject { put("display_name", audioFile.name) })
      }.toString()

    val startReq =
      Request.Builder()
        .url(GEMINI_UPLOAD_URL)
        .addHeader("x-goog-api-key", apiKey)
        .addHeader("X-Goog-Upload-Protocol", "resumable")
        .addHeader("X-Goog-Upload-Command", "start")
        .addHeader("X-Goog-Upload-Header-Content-Length", audioFile.length().toString())
        .addHeader("X-Goog-Upload-Header-Content-Type", mimeType)
        .post(startMeta.toRequestBody("application/json; charset=utf-8".toMediaType()))
        .build()

    val uploadUrl =
      longCallHttp.newCall(startReq).execute().use { resp ->
        if (!resp.isSuccessful) {
          val err = resp.body?.string().orEmpty()
          throw IOException(SecurityGuards.sanitizeErrorMessage("Gemini Files start HTTP ${resp.code}: ${err.take(160)}"))
        }
        resp.header("X-Goog-Upload-URL")
          ?: throw IOException("Gemini Files upload did not return an upload URL.")
      }

    val uploadReq =
      Request.Builder()
        .url(uploadUrl)
        .addHeader("X-Goog-Upload-Offset", "0")
        .addHeader("X-Goog-Upload-Command", "upload, finalize")
        .post(audioFile.asRequestBody(mimeType.toMediaType()))
        .build()

    longCallHttp.newCall(uploadReq).execute().use { resp ->
      val bodyStr = resp.body?.string().orEmpty()
      if (!resp.isSuccessful) {
        throw IOException(SecurityGuards.sanitizeErrorMessage("Gemini Files upload HTTP ${resp.code}: ${bodyStr.take(160)}"))
      }
      val root = json.parseToJsonElement(bodyStr).jsonObject
      val fileObj = root["file"]?.jsonObject ?: root
      val name = fileObj["name"]?.jsonPrimitive?.contentOrNull.orEmpty()
      val uri = fileObj["uri"]?.jsonPrimitive?.contentOrNull.orEmpty()
      if (name.isBlank() || uri.isBlank()) {
        throw IOException("Gemini Files upload response missing file metadata.")
      }
      return UploadedGeminiFile(name = name, uri = uri)
    }
  }

  private suspend fun waitForFileActive(fileName: String, apiKey: String) {
    val cleanName = fileName.removePrefix("/")
    val url = "https://generativelanguage.googleapis.com/v1beta/$cleanName"
    repeat(30) {
      val req = Request.Builder().url(url).addHeader("x-goog-api-key", apiKey).get().build()
      val state =
        longCallHttp.newCall(req).execute().use { resp ->
          if (!resp.isSuccessful) return@use "PROCESSING"
          val root = runCatching { json.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject }.getOrNull()
          val fileObj = root?.get("file")?.jsonObject ?: root
          fileObj?.get("state")?.jsonPrimitive?.contentOrNull ?: "ACTIVE"
        }
      when (state.uppercase()) {
        "ACTIVE" -> return
        "FAILED" -> throw IOException("Gemini could not process the uploaded audio file.")
        else -> delay(1_000L)
      }
    }
    throw IOException("Timed out waiting for Gemini audio file processing.")
  }

  private fun deleteRemoteFileQuietly(fileName: String, apiKey: String) {
    val cleanName = fileName.removePrefix("/")
    if (cleanName.isBlank()) return
    runCatching {
      val req =
        Request.Builder()
          .url("https://generativelanguage.googleapis.com/v1beta/$cleanName")
          .addHeader("x-goog-api-key", apiKey)
          .delete()
          .build()
      longCallHttp.newCall(req).execute().close()
    }
  }

  private fun buildDiarizationPrompt(
    settings: DictationSettings,
    durationMs: Long,
    speakerHintCount: Int?,
  ): String {
    val langs =
      if (settings.languagePreset.codes.isNotEmpty()) {
        if (settings.languagePreset == LanguagePreset.BANGLISH) {
          "Write all Bengali speech in natural Romanized Banglish using Latin letters only (never Bengali script), keeping English words in English. "
        } else {
          "Preferred language codes: ${settings.languagePreset.codes.joinToString(", ")}. "
        }
      } else {
        ""
      }
    val hint =
      speakerHintCount?.takeIf { it > 0 }?.let { "Expect roughly $it distinct speakers. " }.orEmpty()
    val vocab = settings.customVocabulary.map { it.trim() }.filter { it.isNotEmpty() }.take(400)
    val vocabLine =
      if (vocab.isNotEmpty()) "\nCustom Vocabulary (prefer exact spelling): ${vocab.joinToString(", ")}." else ""

    return "Transcribe the audio accurately with speaker diarization and timestamps. $langs$hint" +
      "Identify distinct speakers as 'Speaker 1', 'Speaker 2', etc., and keep each speaker turn with accurate start_ms and end_ms in [0, $durationMs]. " +
      "Also provide a concise 1-2 sentence summary. " +
      "Return ONLY JSON matching {\"summary\":\"...\",\"segments\":[{\"speaker\":\"Speaker 1\",\"start_ms\":0,\"end_ms\":4200,\"text\":\"...\"}]}.$vocabLine"
  }

  private fun buildInteractionsResponseFormat(): JsonObject =
    buildJsonObject {
      put("type", "json_schema")
      put("schema", buildGenerateContentSchema())
    }

  private fun buildGenerateContentSchema(): JsonObject =
    buildJsonObject {
      put("type", "object")
      put(
        "properties",
        buildJsonObject {
          put("summary", buildJsonObject { put("type", "string") })
          put(
            "segments",
            buildJsonObject {
              put("type", "array")
              put(
                "items",
                buildJsonObject {
                  put("type", "object")
                  put(
                    "properties",
                    buildJsonObject {
                      put("speaker", buildJsonObject { put("type", "string") })
                      put("start_ms", buildJsonObject { put("type", "integer") })
                      put("end_ms", buildJsonObject { put("type", "integer") })
                      put("text", buildJsonObject { put("type", "string") })
                    },
                  )
                  put(
                    "required",
                    buildJsonArray {
                      add(kotlinx.serialization.json.JsonPrimitive("speaker"))
                      add(kotlinx.serialization.json.JsonPrimitive("start_ms"))
                      add(kotlinx.serialization.json.JsonPrimitive("end_ms"))
                      add(kotlinx.serialization.json.JsonPrimitive("text"))
                    },
                  )
                },
              )
            },
          )
        },
      )
      put(
        "required",
        buildJsonArray {
          add(kotlinx.serialization.json.JsonPrimitive("summary"))
          add(kotlinx.serialization.json.JsonPrimitive("segments"))
        },
      )
    }

  internal fun parseAndNormalizeResult(
    raw: String,
    durationMs: Long,
  ): DiarizedTranscriptResult {
    val stripped =
      raw
        .trim()
        .removePrefix("```json")
        .removePrefix("```")
        .removeSuffix("```")
        .trim()

    val objStart = stripped.indexOf('{')
    val objEnd = stripped.lastIndexOf('}')
    if (objStart >= 0 && objEnd > objStart) {
      val jsonObj =
        runCatching { json.parseToJsonElement(stripped.substring(objStart, objEnd + 1)).jsonObject }
          .getOrNull()
      if (jsonObj != null) {
        val summary = jsonObj["summary"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        val segArr = jsonObj["segments"]?.jsonArray
        if (segArr != null) {
          val parsedTurns = parseTurnArray(segArr)
          if (parsedTurns.isNotEmpty()) {
            return DiarizedTranscriptResult(
              summary = summary,
              segments = normalizeSegments(parsedTurns, durationMs),
            )
          }
        }
      }
    }

    val arrStart = stripped.indexOf('[')
    val arrEnd = stripped.lastIndexOf(']')
    if (arrStart >= 0 && arrEnd > arrStart) {
      val segArr =
        runCatching { json.parseToJsonElement(stripped.substring(arrStart, arrEnd + 1)).jsonArray }
          .getOrNull()
      if (segArr != null) {
        val parsedTurns = parseTurnArray(segArr)
        if (parsedTurns.isNotEmpty()) {
          return DiarizedTranscriptResult(
            summary = "",
            segments = normalizeSegments(parsedTurns, durationMs),
          )
        }
      }
    }

    val fallbackLines = parseSpeakerLinesFallback(stripped, durationMs)
    if (fallbackLines.isNotEmpty()) {
      return DiarizedTranscriptResult(summary = "", segments = fallbackLines)
    }

    return DiarizedTranscriptResult(summary = "", segments = emptyList())
  }

  private fun parseTurnArray(arr: JsonArray): List<DiarizedTurn> =
    arr.mapNotNull { el: JsonElement ->
      val obj = runCatching { el.jsonObject }.getOrNull() ?: return@mapNotNull null
      val txt = obj["text"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
      if (txt.isEmpty()) return@mapNotNull null
      val speaker = obj["speaker"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty().ifEmpty { "Speaker 1" }
      val start = extractMillis(obj["start_ms"] ?: obj["startMs"] ?: obj["start"])
      val end = extractMillis(obj["end_ms"] ?: obj["endMs"] ?: obj["end"])
      DiarizedTurn(speaker = speaker, startMs = start, endMs = end, text = txt)
    }

  private fun extractMillis(el: JsonElement?): Long {
    val prim = el?.jsonPrimitive ?: return 0L
    prim.longOrNull?.let { return it.coerceAtLeast(0L) }
    prim.doubleOrNull?.let { return it.toLong().coerceAtLeast(0L) }
    return 0L
  }

  internal fun normalizeSegments(
    rawSegments: List<DiarizedTurn>,
    durationMs: Long,
  ): List<DiarizedTurn> {
    val safeDuration = durationMs.coerceAtLeast(1L)
    val speakerMap = LinkedHashMap<String, String>()
    var nextSpeakerIndex = 1

    fun normalizeSpeakerLabel(rawLabel: String): String {
      val clean = rawLabel.trim().replace(Regex("\\s+"), " ")
      val key = clean.lowercase()
      return speakerMap.getOrPut(key) {
        if (CANONICAL_SPEAKER_REGEX.matches(clean)) {
          val num = CANONICAL_SPEAKER_REGEX.find(clean)?.groupValues?.getOrNull(1)?.toIntOrNull()
          if (num != null && num >= 1) {
            if (num >= nextSpeakerIndex) nextSpeakerIndex = num + 1
            "Speaker $num"
          } else {
            "Speaker ${nextSpeakerIndex++}"
          }
        } else {
          "Speaker ${nextSpeakerIndex++}"
        }
      }
    }

    return rawSegments
      .asSequence()
      .filter { it.text.isNotBlank() }
      .map { seg ->
        val start = seg.startMs.coerceIn(0L, safeDuration)
        val rawEnd = seg.endMs.coerceIn(start, safeDuration)
        val end =
          if (rawEnd == start && safeDuration > start) {
            (start + 500L).coerceAtMost(safeDuration)
          } else {
            rawEnd
          }
        DiarizedTurn(
          speaker = normalizeSpeakerLabel(seg.speaker),
          startMs = start,
          endMs = end,
          text = seg.text.trim(),
        )
      }
      .sortedWith(compareBy<DiarizedTurn> { it.startMs }.thenBy { it.endMs })
      .toList()
  }

  private fun parseSpeakerLinesFallback(text: String, durationMs: Long): List<DiarizedTurn> {
    val cleanLines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
    if (cleanLines.isEmpty()) return emptyList()
    val step = (durationMs.coerceAtLeast(1_000L) / cleanLines.size).coerceAtLeast(1L)
    val raw =
      cleanLines.mapIndexed { idx, line ->
        val match = SPEAKER_LINE_CAPTURE_REGEX.find(line)
        val speaker = match?.groupValues?.getOrNull(1)?.trim().orEmpty().ifEmpty { "Speaker 1" }
        val spoken = match?.groupValues?.getOrNull(2)?.trim().orEmpty().ifEmpty { line }
        val start = (idx * step).coerceAtMost(durationMs)
        val end = ((idx + 1) * step).coerceAtMost(durationMs)
        DiarizedTurn(speaker = speaker, startMs = start, endMs = end, text = spoken)
      }
    return normalizeSegments(raw, durationMs)
  }

  private fun formatTurnsAsPlainDialogue(segments: List<DiarizedTurn>): String =
    segments.joinToString("\n") { "${it.speaker}: ${it.text}" }

  private fun resolveProvider(settings: DictationSettings): DictationProvider {
    if (settings.activeApiKey().isNotBlank()) return settings.provider
    return settings.configuredProviders().firstOrNull() ?: settings.provider
  }

  private fun requireApiKey(provider: DictationProvider, settings: DictationSettings): String {
    val key = settings.keyFor(provider)
    if (key.isBlank()) throw IOException("Set an API key in Settings first.")
    return key
  }

  private fun extractError(body: String): String? =
    runCatching {
      json.parseToJsonElement(body).jsonObject["error"]
        ?.jsonObject
        ?.get("message")
        ?.jsonPrimitive
        ?.contentOrNull
    }.getOrNull()

  private class AuthException(message: String) : IOException(message)

  companion object {
    private const val INLINE_FILE_LIMIT_BYTES = 4L * 1024L * 1024L
    private const val GEMINI_INTERACTIONS_URL = "https://generativelanguage.googleapis.com/v1beta/interactions"
    private const val GEMINI_UPLOAD_URL = "https://generativelanguage.googleapis.com/upload/v1beta/files"
    private const val GEMINI_DIARIZE_MODEL = "gemini-3.5-flash"
    private const val GEMINI_DIARIZE_FALLBACK_MODEL = "gemini-3.5-flash-lite"
    private const val GROQ_TRANSCRIBE_URL = "https://api.groq.com/openai/v1/audio/transcriptions"
    private const val GROQ_CHAT_URL = "https://api.groq.com/openai/v1/chat/completions"
    private const val GROQ_CHAT_MODEL = "openai/gpt-oss-20b"
    private const val OPENAI_TRANSCRIBE_URL = "https://api.openai.com/v1/audio/transcriptions"
    private const val OPENAI_WHISPER_MODEL = "whisper-1"
    private const val OPENAI_CHAT_URL = "https://api.openai.com/v1/chat/completions"
    private const val OPENAI_CHAT_MODEL = "gpt-4o-mini"

    private val SPEAKER_PREFIX_REGEX = Regex("(?m)^(?:\\*\\*)?Speaker\\s+\\d+(?:\\*\\*)?\\s*:")
    private val SPEAKER_LINE_CAPTURE_REGEX = Regex("^(?:\\*\\*)?([^:*]{1,28})(?:\\*\\*)?\\s*:\\s*(.+)$")
    private val CANONICAL_SPEAKER_REGEX = Regex("^Speaker\\s+(\\d+)$", RegexOption.IGNORE_CASE)
  }
}
