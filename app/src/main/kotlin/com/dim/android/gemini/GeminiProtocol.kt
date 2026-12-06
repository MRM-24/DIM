package com.dim.android.gemini

import com.dim.android.data.TranscriptionMode
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.util.Base64

data class LiveServerUpdate(
  val setupComplete: Boolean = false,
  val interimText: String? = null,
  val finalText: String? = null,
  val generationComplete: Boolean = false,
  val turnComplete: Boolean = false,
  val errorMessage: String? = null,
)

object GeminiProtocol {
  private val json = Json { ignoreUnknownKeys = true }

  fun buildLiveSetupMessage(
    model: String,
    mode: TranscriptionMode,
    languageCodes: List<String>,
    customVocabulary: List<String>,
  ): String {
    val cleanLangs = languageCodes.map { it.trim() }.filter { it.isNotEmpty() }
    val cleanVocab = customVocabulary.map { it.trim() }.filter { it.isNotEmpty() }.take(1000)

    val root = buildJsonObject {
      put(
        "setup",
        buildJsonObject {
          put("model", "models/$model")
          put(
            "generationConfig",
            buildJsonObject {
              put("responseModalities", buildJsonArray { add(JsonPrimitive("TEXT")) })
            },
          )
          put(
            "realtimeInputConfig",
            buildJsonObject {
              put(
                "automaticActivityDetection",
                buildJsonObject { put("disabled", true) },
              )
            },
          )
          put(
            "inputAudioTranscription",
            buildJsonObject {
              put("mode", mode.apiValue)
              if (cleanLangs.isNotEmpty()) {
                put("languageCodes", buildJsonArray { cleanLangs.forEach { add(JsonPrimitive(it)) } })
              }
              if (cleanVocab.isNotEmpty()) {
                put(
                  "customVocabulary",
                  buildJsonArray { cleanVocab.forEach { add(JsonPrimitive(it)) } },
                )
              }
            },
          )
        },
      )
    }
    return root.toString()
  }

  fun buildActivityStartMessage(): String =
    """{"realtimeInput":{"activityStart":{}}}"""

  fun buildActivityEndMessage(): String =
    """{"realtimeInput":{"activityEnd":{}}}"""

  fun buildAudioChunkMessage(pcm16LeBytes: ByteArray, sampleRate: Int = 16000): String {
    val b64 = Base64.getEncoder().encodeToString(pcm16LeBytes)
    val obj = buildJsonObject {
      put(
        "realtimeInput",
        buildJsonObject {
          put(
            "audio",
            buildJsonObject {
              put("data", b64)
              put("mimeType", "audio/pcm;rate=$sampleRate")
            },
          )
        },
      )
    }
    return obj.toString()
  }

  fun parseLiveServerMessage(rawJson: String): LiveServerUpdate {
    return runCatching {
      val root = json.parseToJsonElement(rawJson).jsonObject
      val errorObj = root["error"]?.jsonObject
      if (errorObj != null) {
        val msg = errorObj["message"]?.jsonPrimitive?.contentOrNull ?: "Gemini Live API error"
        return LiveServerUpdate(errorMessage = msg)
      }

      val setupComplete = root.containsKey("setupComplete")
      val sc = root["serverContent"]?.jsonObject
      val interim =
        sc?.get("interimInputTranscription")?.jsonObject?.get("text")?.jsonPrimitive?.contentOrNull
      val hasFinalObj = sc?.containsKey("inputTranscription") == true
      val finalTxt =
        if (hasFinalObj) {
          sc["inputTranscription"]?.jsonObject?.get("text")?.jsonPrimitive?.contentOrNull ?: ""
        } else {
          null
        }
      val genComplete = sc?.get("generationComplete")?.jsonPrimitive?.booleanOrNull == true
      val turnComplete = sc?.get("turnComplete")?.jsonPrimitive?.booleanOrNull == true

      LiveServerUpdate(
        setupComplete = setupComplete,
        interimText = interim,
        finalText = finalTxt,
        generationComplete = genComplete,
        turnComplete = turnComplete,
      )
    }.getOrElse { exc ->
      LiveServerUpdate(errorMessage = exc.message ?: "Invalid server payload")
    }
  }

  fun buildBatchTranscribeBody(
    model: String,
    wavBytes: ByteArray,
    mode: TranscriptionMode,
    languageCodes: List<String>,
    customVocabulary: List<String>,
  ): String {
    val b64 = Base64.getEncoder().encodeToString(wavBytes)
    val cleanLangs = languageCodes.map { it.trim() }.filter { it.isNotEmpty() }
    val cleanVocab = customVocabulary.map { it.trim() }.filter { it.isNotEmpty() }.take(1000)

    val root = buildJsonObject {
      put("model", model)
      put("store", false)
      put(
        "input",
        buildJsonArray {
          add(
            buildJsonObject {
              put("type", "audio")
              put("data", b64)
              put("mime_type", "audio/wav")
            }
          )
        },
      )
      put(
        "generation_config",
        buildJsonObject {
          put(
            "transcription_config",
            buildJsonObject {
              if (mode == TranscriptionMode.SMART) {
                put("mode", "smart")
              } else {
                put("mode", buildJsonObject { put("type", "verbatim") })
              }
              if (cleanLangs.isNotEmpty()) {
                put("language_codes", buildJsonArray { cleanLangs.forEach { add(JsonPrimitive(it)) } })
              }
              if (cleanVocab.isNotEmpty()) {
                put(
                  "custom_vocabulary",
                  buildJsonArray { cleanVocab.forEach { add(JsonPrimitive(it)) } },
                )
              }
            },
          )
        },
      )
    }
    return root.toString()
  }

  fun parseBatchTranscribeResponse(rawJson: String): String {
    val root = runCatching { json.parseToJsonElement(rawJson).jsonObject }.getOrNull() ?: return ""
    val direct = root["output_text"]?.jsonPrimitive?.contentOrNull
    if (!direct.isNullOrBlank()) return direct.trim()

    // Interactions v1 / Api-Revision schema returns steps[] (skipping thought steps).
    val steps: JsonArray? = root["steps"]?.jsonArray
    if (steps != null) {
      val stepParts = mutableListOf<String>()
      for (stepEl in steps) {
        val stepObj = runCatching { stepEl.jsonObject }.getOrNull() ?: continue
        val stepType = stepObj["type"]?.jsonPrimitive?.contentOrNull.orEmpty()
        if (stepType == "thought" || stepType == "user_input") continue
        val contentArr = stepObj["content"]?.jsonArray ?: continue
        for (contentEl in contentArr) {
          val contentObj = runCatching { contentEl.jsonObject }.getOrNull() ?: continue
          val cType = contentObj["type"]?.jsonPrimitive?.contentOrNull
          if (cType == "thought") continue
          val txt = contentObj["text"]?.jsonPrimitive?.contentOrNull
          if (!txt.isNullOrEmpty()) stepParts += txt
        }
      }
      val joinedSteps = stepParts.joinToString("").trim()
      if (joinedSteps.isNotEmpty()) return joinedSteps
    }

    // Legacy / v1beta Interactions schema returns outputs[].
    val outputs: JsonArray? = root["outputs"]?.jsonArray
    if (outputs != null) {
      val outParts = mutableListOf<String>()
      for (el in outputs) {
        val obj: JsonObject = runCatching { el.jsonObject }.getOrNull() ?: continue
        val type = obj["type"]?.jsonPrimitive?.contentOrNull.orEmpty()
        if (type == "thought") continue
        val directText = obj["text"]?.jsonPrimitive?.contentOrNull
        if (!directText.isNullOrEmpty()) {
          outParts += directText
          continue
        }
        val nestedContent = obj["content"]?.jsonArray ?: obj["parts"]?.jsonArray
        if (nestedContent != null) {
          for (nestedEl in nestedContent) {
            val nestedObj = runCatching { nestedEl.jsonObject }.getOrNull() ?: continue
            if (nestedObj["type"]?.jsonPrimitive?.contentOrNull == "thought") continue
            val nestedTxt = nestedObj["text"]?.jsonPrimitive?.contentOrNull
            if (!nestedTxt.isNullOrEmpty()) outParts += nestedTxt
          }
        }
      }
      val joinedOutputs = outParts.joinToString("").trim()
      if (joinedOutputs.isNotEmpty()) return joinedOutputs
    }

    // Classic generateContent candidates[] fallback shape.
    val candidates = root["candidates"]?.jsonArray
    if (candidates != null && candidates.isNotEmpty()) {
      val firstCandidate = runCatching { candidates.first().jsonObject }.getOrNull()
      val candParts = firstCandidate?.get("content")?.jsonObject?.get("parts")?.jsonArray
      if (candParts != null) {
        val texts =
          candParts.mapNotNull { partEl ->
            val partObj = runCatching { partEl.jsonObject }.getOrNull() ?: return@mapNotNull null
            if (partObj["thought"]?.jsonPrimitive?.booleanOrNull == true) return@mapNotNull null
            partObj["text"]?.jsonPrimitive?.contentOrNull
          }
        val joinedCand = texts.joinToString("").trim()
        if (joinedCand.isNotEmpty()) return joinedCand
      }
    }

    return ""
  }

  fun cleanTranscript(
    text: String,
    autoCapitalize: Boolean,
    trailingSpace: Boolean,
  ): String {
    var cleaned = text.trim().replace(Regex("[ \\t]{2,}"), " ")
    if (cleaned.isEmpty()) return ""
    if (autoCapitalize && cleaned[0].code in 0x61..0x7A) {
      cleaned = cleaned[0].uppercaseChar() + cleaned.substring(1)
    }
    if (trailingSpace) cleaned += " "
    return cleaned
  }
}
