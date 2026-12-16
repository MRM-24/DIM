package com.dim.android.gemini

import com.dim.android.data.ContextToneMode
import com.dim.android.data.DictationProvider
import com.dim.android.data.DictationSettings
import com.dim.android.data.LanguagePreset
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
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException

object TonePromptBuilder {
  fun buildSystemInstruction(
    toneMode: ContextToneMode,
    customVocabulary: List<String>,
    maxTerms: Int = 1000,
    isBanglish: Boolean = false,
  ): String {
    val modeRule =
      when (toneMode) {
        ContextToneMode.CLEAN ->
          "Clean up grammar, punctuation, and capitalization, remove filler sounds (um, uh, er, like), and apply obvious spoken self-corrections while keeping wording faithful to the speaker."
        ContextToneMode.FORMAL_EMAIL ->
          "Convert the spoken transcript into a polished, formal business email with an appropriate greeting, clear structured paragraphs, and a courteous sign-off. Preserve all facts, names, dates, and requests faithfully without inventing new details."
        ContextToneMode.BULLET_SUMMARY ->
          "Extract the key points from the spoken transcript into concise, scannable bullet points (starting each bullet with '• '). Preserve every concrete detail, action item, name, and number."
        ContextToneMode.CASUAL_CHAT ->
          "Format the spoken transcript in natural, friendly, conversational phrasing suited for messaging apps. Clean filler words and fix punctuation without sounding stiff or robotic."
        ContextToneMode.ACADEMIC ->
          "Rewrite the spoken transcript in clear, structured, formal academic prose with precise phrasing and logical flow while preserving all claims and technical facts accurately."
      }

    val cleanVocab = cleanVocab(customVocabulary, maxTerms)
    val sb = StringBuilder()
    if (isBanglish) {
      sb.append(
        """
You are an expert Bangladeshi Banglish voice-dictation engine (matching Google Pixel Gboard's native Banglish accuracy).
The input is a raw speech-to-text transcript (usually in Bangla script mixed with English words). Follow this strict 2-step internal pipeline:

STEP 1 (Internal only — NEVER output Bangla script):
Silently repair any ASR mishearings, split/merged words, Bengali verb-agreement slips, and punctuation so the underlying Bengali + English sentence is 100% natural, grammatical Bangladeshi speech. Preserve the speaker's exact meaning, tense, and register (Chalito vs Dhaka colloquial) without translating Bengali words into English.

STEP 2 (Final output ONLY):
Convert that clean sentence into natural, everyday Bangladeshi Banglish using ONLY the Latin/English alphabet.
STRICT RULES:
1. NEVER output any Bengali Unicode characters (অ-হ, া-ৌ, ০-৯, ।). Use standard ASCII punctuation (. , ? !).
2. Keep genuine English words in exact standard English spelling (e.g., Banglish, transcribe, direct, check, office, meeting, update, phone, free).
3. SILENT INHERENT 'অ' RULE (CRITICAL): Never insert a fake 'o' inside Bengali verb stems or clusters where the vowel is silent in speech:
   - বুঝতে -> bujhte (NEVER bujhote)
   - করতে -> korte (NEVER korote), বলতে -> bolte (NEVER bolote), দেখতে -> dekhte (NEVER dekhote)
   - শুনতে -> shunte (NEVER shunote), জানতে -> jante (NEVER janote), থাকতে -> thakte (NEVER thakote)
   - রাখতে -> rakhte (NEVER rakhote), লিখতে -> likhte (NEVER likhote), পারতে -> parte (NEVER parote)
4. NATURAL VERB ENDINGS (NO AWKWARD HYBRIDS):
   - If the speaker uses Dhaka colloquial speech: use clean -tesi / -teso / -tese endings (boltesi, bujhteso, parteso, hoitese, ashtese, kortesi, dekhtese) — NEVER hybrid spellings like bolteshi, bujhotecho, partecho, hoiteche, ashtiche.
   - If the speaker uses standard Chalito speech: use clean -chi / -cho / -che endings (bolchi, bujhcho, parcho, hocche, ashche, korchi).
   - Common particles: তো -> toh, না -> na, কি -> ki, যে -> je, আর -> ar, একটু -> ektu, এখন -> ekhon, এগুলো -> egulo, এটা -> eta, হলো -> holo, নাকি -> naki, সব -> shob, ভালো -> bhalo, ভাই -> bhai.
5. Do NOT add commentary, explanations, quotes, or markdown. Return ONLY the final Banglish text.

REFERENCE EXAMPLES:
- "আমি যে কথাগুলো বলতেছি, এগুলো কি তুমি বুঝতে পারতেছো? আর আমি যে কথা বলতেছি, এটা ঠিক কতটুকু তুমি বুঝতেছো? আরেকটা জিনিস হলো, কথাগুলো কি সব বাংলিশে ট্রান্সক্রাইব হইতেছে নাকি ডাইরেক্ট বাংলাতে আসতেছে? এটা একটু চেক দিও তো।"
  -> "Ami je kothagulo boltesi, egulo ki tumi bujhte parteso? Ar ami je kotha boltesi, eta thik kototuku tumi bujhteso? Arekta jinish holo, kothagulo ki shob Banglish e transcribe hoitese naki direct Bangla te ashtese? Eta ektu check dio toh."
- "আমি এখন বাসায় যাচ্ছি, তুমি কি ফ্রি আছো?"
  -> "Ami ekhon basay jachhi, tumi ki free acho?"
- "আজকে অফিস থেকে ফিরতে একটু দেরি হবে, তুমি খেয়ে নিও।"
  -> "Ajke office theke firte ektu deri hobe, tumi kheye nio."
        """.trimIndent(),
      )
      if (toneMode != ContextToneMode.CLEAN) {
        sb.append("\nTone formatting to also apply while staying in natural Banglish: ")
        sb.append(modeRule)
      }
    } else {
      sb.append("You are a strict voice-dictation formatter. ")
      sb.append(modeRule)
      sb.append(
        " Preserve programming identifiers, camelCase/snake_case symbols, CLI commands, file paths, URLs, version numbers, and code syntax verbatim. ",
      )
      sb.append(
        "Do NOT answer questions conversationally, do NOT add meta-commentary, and do NOT wrap output in quotation marks or markdown fences. Return ONLY the formatted text.",
      )
    }
    if (cleanVocab.isNotEmpty()) {
      sb.append("\nCustom Vocabulary (prefer these exact spellings/terms when applicable): ")
      sb.append(cleanVocab.joinToString(", "))
      sb.append(".")
    }
    return sb.toString()
  }

  fun buildCustomDirectiveInstruction(
    instruction: String,
    customVocabulary: List<String>,
    maxTerms: Int = 1000,
  ): String {
    val cleanVocab = cleanVocab(customVocabulary, maxTerms)
    val sb = StringBuilder()
    sb.append("You are a precise voice-dictation assistant applying a user-defined voice trigger directive. ")
    sb.append("User Directive: ")
    sb.append(instruction.trim())
    sb.append(
      "\nPreserve concrete user facts, identifiers, numbers, and names unless the directive asks to transform them. " +
        "Return ONLY the final text ready to paste into the user's app—no extra explanations or markdown wrappers unless requested.",
    )
    if (cleanVocab.isNotEmpty()) {
      sb.append("\nCustom Vocabulary (prefer these exact spellings/terms): ")
      sb.append(cleanVocab.joinToString(", "))
      sb.append(".")
    }
    return sb.toString()
  }

  private fun cleanVocab(customVocabulary: List<String>, maxTerms: Int): List<String> =
    customVocabulary
      .asSequence()
      .map { it.trim() }
      .filter { it.isNotEmpty() }
      .distinct()
      .take(maxTerms)
      .toList()
}

class ToneFormatterClient(private val http: OkHttpClient) {
  private val json = Json { ignoreUnknownKeys = true }

  suspend fun formatText(
    rawText: String,
    targetTone: ContextToneMode,
    settings: DictationSettings,
  ): String =
    withContext(Dispatchers.IO) {
      val cleanInput = rawText.trim()
      if (cleanInput.isEmpty()) return@withContext ""
      val activeProvider = resolveProvider(settings)
      val maxTerms = if (activeProvider == DictationProvider.GEMINI) 1000 else 400
      val isBanglish = settings.languagePreset == LanguagePreset.BANGLISH
      val systemInstruction =
        TonePromptBuilder.buildSystemInstruction(targetTone, settings.customVocabulary, maxTerms, isBanglish = isBanglish)
      val rawOut =
        callProvider(
          provider = activeProvider,
          apiKey = requireApiKey(activeProvider, settings),
          systemInstruction = systemInstruction,
          userContent = "<transcript>\n$cleanInput\n</transcript>",
          temperature = if (isBanglish) 0.05 else 0.2,
          maxTokens = 2048,
          useLowThinking = isBanglish,
        )
      if (isBanglish) BanglishNormalizer.normalize(rawOut, settings.banglishOverrides) else rawOut
    }

  suspend fun formatWithCustomInstruction(
    rawText: String,
    instruction: String,
    settings: DictationSettings,
  ): String =
    withContext(Dispatchers.IO) {
      val cleanInput = rawText.trim()
      val cleanInstruction = instruction.trim()
      if (cleanInput.isEmpty() || cleanInstruction.isEmpty()) return@withContext cleanInput
      val activeProvider = resolveProvider(settings)
      val maxTerms = if (activeProvider == DictationProvider.GEMINI) 1000 else 400
      val systemInstruction =
        TonePromptBuilder.buildCustomDirectiveInstruction(
          instruction = cleanInstruction,
          customVocabulary = settings.customVocabulary,
          maxTerms = maxTerms,
        )
      callProvider(
        provider = activeProvider,
        apiKey = requireApiKey(activeProvider, settings),
        systemInstruction = systemInstruction,
        userContent = "<transcript>\n$cleanInput\n</transcript>",
        temperature = 0.3,
        maxTokens = 2048,
      )
    }

  suspend fun draftTriggerInstruction(
    goalDescription: String,
    settings: DictationSettings,
  ): String =
    withContext(Dispatchers.IO) {
      val cleanGoal = goalDescription.trim()
      if (cleanGoal.isEmpty()) return@withContext ""
      val activeProvider = resolveProvider(settings)
      val systemInstruction =
        "You craft concise, high-signal system directives for voice dictation triggers. " +
          "Given a user's plain-language goal, write a 1 to 3 sentence imperative instruction telling an AI formatter exactly how to transform or generate text from spoken input. " +
          "Return ONLY the directive itself with no quotes, titles, or markdown."
      callProvider(
        provider = activeProvider,
        apiKey = requireApiKey(activeProvider, settings),
        systemInstruction = systemInstruction,
        userContent = "User goal: $cleanGoal",
        temperature = 0.4,
        maxTokens = 512,
      )
    }

  suspend fun generateMeetingMinutes(
    transcriptText: String,
    title: String,
    settings: DictationSettings,
  ): String =
    withContext(Dispatchers.IO) {
      val cleanTranscript = transcriptText.trim().take(24_000)
      if (cleanTranscript.isEmpty()) return@withContext ""
      val activeProvider = resolveProvider(settings)
      val systemInstruction =
        "You are an executive assistant converting a diarized audio transcript into crisp, actionable meeting minutes for a Notes app. " +
          "Output plain clean text (no markdown code fences) structured into three short sections:\n" +
          "Summary\n(2-3 concise sentences capturing the purpose and outcome)\n\n" +
          "Key Points\n• Bullet points of concrete facts, decisions, numbers, or topics discussed\n\n" +
          "Action Items\n• [Owner if mentioned] Concrete next step or follow-up\n\n" +
          "Stay 100% faithful to the transcript—never invent names, dates, or commitments."
      val userContent = "Session Title: ${title.ifBlank { "Recorded Session" }}\n\n<transcript>\n$cleanTranscript\n</transcript>"
      callProvider(
        provider = activeProvider,
        apiKey = requireApiKey(activeProvider, settings),
        systemInstruction = systemInstruction,
        userContent = userContent,
        temperature = 0.2,
        maxTokens = 2048,
      )
    }

  suspend fun generateSarcasticPrompts(
    settings: DictationSettings,
    count: Int = 12,
  ): List<String> =
    withContext(Dispatchers.IO) {
      val clampedCount = count.coerceIn(4, 24)
      val activeProvider = resolveProvider(settings)
      val systemInstruction =
        "You write witty, biting, sarcastic, humorous reflection lines for a mindful app-launch pause overlay that stops doomscrolling. " +
          "Each line must be 1-2 punchy sentences (under 150 characters), PG-13, clever, and make the user laugh or pause before opening a distracting app. " +
          "Return ONLY a valid JSON array of $clampedCount distinct strings, with no markdown fences or extra commentary."
      val raw =
        callProvider(
          provider = activeProvider,
          apiKey = requireApiKey(activeProvider, settings),
          systemInstruction = systemInstruction,
          userContent = "Generate $clampedCount fresh sarcastic anti-doomscrolling prompts now.",
          temperature = 0.9,
          maxTokens = 1600,
        )
      val parsed = parsePromptArray(raw).take(clampedCount)
      if (parsed.isEmpty()) {
        throw IOException("AI returned no usable sarcastic prompts.")
      }
      parsed
    }

  private fun parsePromptArray(raw: String): List<String> {
    val cleaned =
      raw
        .trim()
        .removePrefix("```json")
        .removePrefix("```")
        .removeSuffix("```")
        .trim()

    val startIdx = cleaned.indexOf('[')
    val endIdx = cleaned.lastIndexOf(']')
    if (startIdx >= 0 && endIdx > startIdx) {
      val jsonSlice = cleaned.substring(startIdx, endIdx + 1)
      val arr = runCatching { json.parseToJsonElement(jsonSlice).jsonArray }.getOrNull()
      if (arr != null) {
        val items =
          arr
            .mapNotNull { el -> runCatching { el.jsonPrimitive.contentOrNull }.getOrNull() }
            .map { it.trim().trim('"') }
            .filter { it.length >= 10 }
            .distinct()
        if (items.isNotEmpty()) return items
      }
    }

    return cleaned
      .lines()
      .map { line ->
        line
          .trim()
          .replace(Regex("^[-*•\\d.)\\s]+"), "")
          .trim('"', ' ', ',')
      }
      .filter { it.length >= 10 }
      .distinct()
  }

  private fun resolveProvider(settings: DictationSettings): DictationProvider {
    if (settings.activeApiKey().isNotBlank()) return settings.provider
    return settings.configuredProviders().firstOrNull() ?: settings.provider
  }

  private fun requireApiKey(
    provider: DictationProvider,
    settings: DictationSettings,
  ): String {
    val key = settings.keyFor(provider)
    if (key.isBlank()) {
      throw IOException("Set an API key in Settings first.")
    }
    return key
  }

  private fun callProvider(
    provider: DictationProvider,
    apiKey: String,
    systemInstruction: String,
    userContent: String,
    temperature: Double,
    maxTokens: Int,
    useLowThinking: Boolean = false,
  ): String =
    when (provider) {
      DictationProvider.GEMINI ->
        callGemini(
          systemInstruction = systemInstruction,
          userContent = userContent,
          apiKey = apiKey,
          temperature = temperature,
          maxTokens = maxTokens,
          useLowThinking = useLowThinking,
        )
      DictationProvider.GROQ ->
        callChatCompletions(
          endpoint = GROQ_CHAT_URL,
          model = GROQ_REFORMAT_MODEL,
          providerLabel = "Groq",
          systemInstruction = systemInstruction,
          userContent = userContent,
          apiKey = apiKey,
          temperature = temperature,
          maxTokens = maxTokens,
        )
      DictationProvider.OPENAI ->
        callChatCompletions(
          endpoint = OPENAI_CHAT_URL,
          model = OPENAI_REFORMAT_MODEL,
          providerLabel = "OpenAI",
          systemInstruction = systemInstruction,
          userContent = userContent,
          apiKey = apiKey,
          temperature = temperature,
          maxTokens = maxTokens,
        )
    }

  private fun callGemini(
    systemInstruction: String,
    userContent: String,
    apiKey: String,
    temperature: Double,
    maxTokens: Int,
    useLowThinking: Boolean = false,
  ): String {
    val payload =
      buildJsonObject {
        put("model", GEMINI_REFORMAT_MODEL)
        put("store", false)
        put("system_instruction", systemInstruction)
        put("input", userContent)
        put(
          "generation_config",
          buildJsonObject {
            put("thinking_level", if (useLowThinking) "low" else "minimal")
            put("temperature", temperature)
            put("max_output_tokens", maxTokens)
          },
        )
      }.toString()

    val req =
      Request.Builder()
        .url(GEMINI_INTERACTIONS_URL)
        .addHeader("x-goog-api-key", apiKey)
        .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
        .build()

    var interactionFailure: String? = null
    http.newCall(req).execute().use { resp ->
      val bodyStr = resp.body?.string().orEmpty()
      if (resp.isSuccessful) {
        val out = GeminiProtocol.parseBatchTranscribeResponse(bodyStr).trim()
        if (out.isNotEmpty()) return out
        interactionFailure = "Empty response from Gemini"
      } else {
        if (resp.code == 401 || resp.code == 403) {
          val msg = extractError(bodyStr) ?: bodyStr.take(180)
          throw IOException(SecurityGuards.sanitizeErrorMessage("Gemini HTTP ${resp.code}: $msg"))
        }
        val msg = extractError(bodyStr) ?: bodyStr.take(180)
        interactionFailure = "Gemini HTTP ${resp.code}: $msg"
      }
    }

    return callGeminiGenerateContent(
      userContent = userContent,
      systemInstruction = systemInstruction,
      apiKey = apiKey,
      temperature = temperature,
      maxTokens = maxTokens,
      priorFailure = interactionFailure,
    )
  }

  private fun callGeminiGenerateContent(
    userContent: String,
    systemInstruction: String,
    apiKey: String,
    temperature: Double,
    maxTokens: Int,
    priorFailure: String?,
  ): String {
    val payload =
      buildJsonObject {
        put(
          "system_instruction",
          buildJsonObject {
            put(
              "parts",
              buildJsonArray {
                add(buildJsonObject { put("text", systemInstruction) })
              },
            )
          },
        )
        put(
          "contents",
          buildJsonArray {
            add(
              buildJsonObject {
                put("role", "user")
                put(
                  "parts",
                  buildJsonArray {
                    add(buildJsonObject { put("text", userContent) })
                  },
                )
              },
            )
          },
        )
        put(
          "generationConfig",
          buildJsonObject {
            put("temperature", temperature)
            put("maxOutputTokens", maxTokens)
          },
        )
      }.toString()

    val fallbackUrl =
      "https://generativelanguage.googleapis.com/v1beta/models/$GEMINI_REFORMAT_MODEL:generateContent"
    val req =
      Request.Builder()
        .url(fallbackUrl)
        .addHeader("x-goog-api-key", apiKey)
        .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
        .build()

    return http.newCall(req).execute().use { resp ->
      val bodyStr = resp.body?.string().orEmpty()
      if (!resp.isSuccessful) {
        val msg = extractError(bodyStr) ?: bodyStr.take(180)
        throw IOException(SecurityGuards.sanitizeErrorMessage("Gemini HTTP ${resp.code}: $msg"))
      }
      val out = GeminiProtocol.parseBatchTranscribeResponse(bodyStr).trim()
      if (out.isEmpty()) {
        throw IOException(
          SecurityGuards.sanitizeErrorMessage(priorFailure, "Empty response from Gemini."),
        )
      }
      out
    }
  }

  private fun callChatCompletions(
    endpoint: String,
    model: String,
    providerLabel: String,
    systemInstruction: String,
    userContent: String,
    apiKey: String,
    temperature: Double,
    maxTokens: Int,
  ): String {
    val payload =
      buildJsonObject {
        put("model", model)
        put("temperature", temperature)
        put("max_tokens", maxTokens)
        put(
          "messages",
          buildJsonArray {
            add(
              buildJsonObject {
                put("role", "system")
                put("content", systemInstruction)
              },
            )
            add(
              buildJsonObject {
                put("role", "user")
                put("content", userContent)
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

    return http.newCall(req).execute().use { resp ->
      val bodyStr = resp.body?.string().orEmpty()
      if (!resp.isSuccessful) {
        val msg = extractError(bodyStr)
        val detail = msg ?: bodyStr.take(180)
        throw IOException(SecurityGuards.sanitizeErrorMessage("$providerLabel HTTP ${resp.code}: $detail"))
      }
      val root = json.parseToJsonElement(bodyStr).jsonObject
      val out =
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
      if (out.isEmpty()) throw IOException("Empty response from $providerLabel.")
      out
    }
  }

  private fun extractError(body: String): String? =
    runCatching {
      json.parseToJsonElement(body).jsonObject["error"]
        ?.jsonObject
        ?.get("message")
        ?.jsonPrimitive
        ?.contentOrNull
    }.getOrNull()

  companion object {
    private const val GEMINI_INTERACTIONS_URL = "https://generativelanguage.googleapis.com/v1beta/interactions"
    private const val GEMINI_REFORMAT_MODEL = "gemini-3.5-flash-lite"
    private const val GROQ_CHAT_URL = "https://api.groq.com/openai/v1/chat/completions"
    private const val GROQ_REFORMAT_MODEL = "openai/gpt-oss-20b"
    private const val OPENAI_CHAT_URL = "https://api.openai.com/v1/chat/completions"
    private const val OPENAI_REFORMAT_MODEL = "gpt-4o-mini"
  }
}
