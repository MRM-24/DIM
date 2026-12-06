package com.dim.android.gemini

import com.dim.android.audio.AudioDsp
import com.dim.android.data.DictationSettings
import com.dim.android.data.TranscriptionMode
import com.dim.android.security.SecurityGuards
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import java.io.IOException
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

class GeminiLiveException(message: String, cause: Throwable? = null) :
  Exception(message, cause)

class GeminiLiveClient {
  private val http =
    OkHttpClient.Builder()
      .connectTimeout(10, TimeUnit.SECONDS)
      .readTimeout(0, TimeUnit.SECONDS)
      .writeTimeout(15, TimeUnit.SECONDS)
      .pingInterval(20, TimeUnit.SECONDS)
      .build()

  val sharedHttpClient: OkHttpClient
    get() = http

  fun startLiveSession(
    settings: DictationSettings,
    onInterim: (String) -> Unit,
  ): LiveSessionHandle {
    val handle = LiveSessionHandle(http, settings, onInterim)
    handle.connect()
    return handle
  }

  suspend fun transcribeBatch(
    rawSamples: FloatArray,
    settings: DictationSettings,
    sampleRate: Int = 16000,
  ): String =
    withContext(Dispatchers.IO) {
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
      val pcmBytes = AudioDsp.floatToPcm16LeBytes(boosted)
      val wavBytes = AudioDsp.encodeWavBytes(pcmBytes, sampleRate)
      val bodyJson =
        GeminiProtocol.buildBatchTranscribeBody(
          model = settings.batchFallbackModel,
          wavBytes = wavBytes,
          mode = settings.transcriptionMode,
          languageCodes = settings.languagePreset.codes,
          customVocabulary = settings.customVocabulary,
        )

      val req =
        Request.Builder()
          .url("https://generativelanguage.googleapis.com/v1beta/interactions")
          .addHeader("x-goog-api-key", settings.apiKey)
          .post(bodyJson.toRequestBody("application/json; charset=utf-8".toMediaType()))
          .build()

      http.newCall(req).execute().use { resp ->
        val rawBody = resp.body?.string().orEmpty()
        if (!resp.isSuccessful) {
          throw IOException(
            SecurityGuards.sanitizeErrorMessage("Gemini HTTP ${resp.code}: ${rawBody.take(200)}"),
          )
        }
        GeminiProtocol.parseBatchTranscribeResponse(rawBody)
      }
    }
}

class LiveSessionHandle(
  private val http: OkHttpClient,
  private val settings: DictationSettings,
  private val onInterim: (String) -> Unit,
) {
  private val pendingAudio = ConcurrentLinkedQueue<ByteArray>()
  private val setupReady = AtomicBoolean(false)
  private val finishRequested = AtomicBoolean(false)
  private val activityEndSent = AtomicBoolean(false)
  private val cancelled = AtomicBoolean(false)
  private val receivedTranscript = AtomicBoolean(false)

  private val resultDeferred = CompletableDeferred<String>()
  private val isSmart = settings.transcriptionMode == TranscriptionMode.SMART
  private val verbatimParts = mutableListOf<String>()
  private var smartText = ""
  private val textLock = Any()

  @Volatile private var socket: WebSocket? = null

  val hasTranscript: Boolean
    get() = receivedTranscript.get()

  fun connect() {
    val url =
      "wss://generativelanguage.googleapis.com/ws/" +
        "google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent" +
        "?key=${settings.apiKey}"

    val request = Request.Builder().url(url).build()
    socket =
      http.newWebSocket(
        request,
        object : WebSocketListener() {
          override fun onOpen(webSocket: WebSocket, response: Response) {
            if (cancelled.get()) {
              webSocket.close(1000, "Cancelled")
              return
            }
            val setupMsg =
              GeminiProtocol.buildLiveSetupMessage(
                model = settings.liveModel,
                mode = settings.transcriptionMode,
                languageCodes = settings.languagePreset.codes,
                customVocabulary = settings.customVocabulary,
              )
            webSocket.send(setupMsg)
          }

          override fun onMessage(webSocket: WebSocket, text: String) {
            handleServerMessage(webSocket, text)
          }

          override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
            handleServerMessage(webSocket, bytes.utf8())
          }

          override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
            if (!cancelled.get() && !resultDeferred.isCompleted) {
              val rawDetail = response?.message?.takeIf { it.isNotBlank() } ?: t.message
              val cleanDetail = SecurityGuards.sanitizeErrorMessage(rawDetail, "WebSocket failure")
              resultDeferred.completeExceptionally(GeminiLiveException(cleanDetail))
            }
          }

          override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
            if (!cancelled.get() && !resultDeferred.isCompleted) {
              if (activityEndSent.get()) {
                resultDeferred.complete(collectFinalText())
              } else {
                resultDeferred.completeExceptionally(
                  GeminiLiveException("Live connection closed ($code)")
                )
              }
            }
          }
        },
      )
  }

  private fun handleServerMessage(webSocket: WebSocket, raw: String) {
    if (cancelled.get()) return
    val update = GeminiProtocol.parseLiveServerMessage(raw)
    if (update.errorMessage != null) {
      if (!resultDeferred.isCompleted) {
        resultDeferred.completeExceptionally(
          GeminiLiveException(SecurityGuards.sanitizeErrorMessage(update.errorMessage, "Live API error")),
        )
      }
      return
    }

    if (update.setupComplete && setupReady.compareAndSet(false, true)) {
      webSocket.send(GeminiProtocol.buildActivityStartMessage())
      flushPending(webSocket)
      if (finishRequested.get() && activityEndSent.compareAndSet(false, true)) {
        webSocket.send(GeminiProtocol.buildActivityEndMessage())
      }
    }

    update.interimText?.takeIf { it.isNotEmpty() }?.let { interim ->
      receivedTranscript.set(true)
      onInterim(interim)
    }

    update.finalText?.let { txt ->
      if (txt.isNotBlank()) receivedTranscript.set(true)
      synchronized(textLock) {
        if (isSmart) {
          smartText = txt
        } else if (txt.isNotEmpty()) {
          verbatimParts.add(txt)
        }
      }
    }

    if (activityEndSent.get() && (update.generationComplete || update.turnComplete)) {
      if (!resultDeferred.isCompleted) {
        resultDeferred.complete(collectFinalText())
      }
      webSocket.close(1000, "Done")
    }
  }

  private fun collectFinalText(): String =
    synchronized(textLock) {
      if (isSmart) smartText else verbatimParts.joinToString(" ")
    }

  private fun flushPending(webSocket: WebSocket) {
    while (true) {
      val chunk = pendingAudio.poll() ?: break
      webSocket.send(GeminiProtocol.buildAudioChunkMessage(chunk, 16000))
    }
  }

  fun pushAudio(pcm16LeBytes: ByteArray) {
    if (cancelled.get() || finishRequested.get() || pcm16LeBytes.isEmpty()) return
    val ws = socket
    if (setupReady.get() && ws != null) {
      flushPending(ws)
      ws.send(GeminiProtocol.buildAudioChunkMessage(pcm16LeBytes, 16000))
    } else {
      pendingAudio.offer(pcm16LeBytes)
    }
  }

  suspend fun finish(timeoutMillis: Long = 10_000L): String {
    if (cancelled.get()) return ""
    finishRequested.set(true)
    val ws = socket
    if (setupReady.get() && ws != null) {
      flushPending(ws)
      if (activityEndSent.compareAndSet(false, true)) {
        ws.send(GeminiProtocol.buildActivityEndMessage())
      }
    }
    return try {
      withTimeout(timeoutMillis) { resultDeferred.await() }
    } finally {
      runCatching { socket?.close(1000, "Finished") }
    }
  }

  fun cancel() {
    cancelled.set(true)
    pendingAudio.clear()
    if (!resultDeferred.isCompleted) {
      resultDeferred.cancel()
    }
    runCatching { socket?.cancel() }
  }
}
