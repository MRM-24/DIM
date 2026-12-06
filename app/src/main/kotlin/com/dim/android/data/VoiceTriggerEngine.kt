package com.dim.android.data

import kotlinx.serialization.Serializable

@Serializable
enum class TriggerActionType(val label: String) {
  SNIPPET("Text Snippet"),
  AI_INSTRUCTION("AI Prompt Trigger"),
}

@Serializable
enum class TriggerMatchMode(val label: String) {
  PHRASE("Contains / Phrase"),
  EXACT("Exact Match"),
  PREFIX("Starts With"),
}

@Serializable
data class VoiceTrigger(
  val id: String,
  val phrase: String,
  val actionType: TriggerActionType = TriggerActionType.SNIPPET,
  val content: String,
  val matchMode: TriggerMatchMode = TriggerMatchMode.PHRASE,
  val enabled: Boolean = true,
)

data class MatchedAiTrigger(
  val trigger: VoiceTrigger,
  val payloadText: String,
)

object VoiceTriggerEngine {
  private val SENTENCE_PUNCTUATION = setOf('.', '!', '?', ',', ';', ':')

  fun applyStaticSnippets(text: String, triggers: List<VoiceTrigger>): String {
    if (text.isBlank()) return text
    val snippets =
      triggers
        .asSequence()
        .filter { it.enabled && it.actionType == TriggerActionType.SNIPPET && it.phrase.isNotBlank() }
        .sortedByDescending { it.phrase.trim().length }
        .toList()
    if (snippets.isEmpty()) return text

    var current = text
    for (trigger in snippets) {
      val phrase = trigger.phrase.trim()
      if (phrase.isEmpty()) continue
      current =
        when (trigger.matchMode) {
          TriggerMatchMode.EXACT -> {
            if (matchesExactIgnoringTrailingPunct(current, phrase)) {
              trigger.content
            } else {
              current
            }
          }
          TriggerMatchMode.PREFIX -> {
            val regex = buildPrefixRegex(phrase)
            val match = regex.find(current)
            if (match != null) {
              val tail = current.substring(match.range.last + 1).trimStart()
              if (tail.isEmpty()) trigger.content else "${trigger.content} $tail"
            } else {
              current
            }
          }
          TriggerMatchMode.PHRASE -> {
            val regex = buildBoundaryPhraseRegex(phrase)
            if (regex.containsMatchIn(current)) {
              regex.replace(current) { trigger.content }
            } else {
              current
            }
          }
        }
    }
    return current
  }

  fun matchAiTrigger(text: String, triggers: List<VoiceTrigger>): MatchedAiTrigger? {
    val trimmed = text.trim()
    if (trimmed.isEmpty()) return null

    val aiTriggers =
      triggers
        .asSequence()
        .filter {
          it.enabled &&
            it.actionType == TriggerActionType.AI_INSTRUCTION &&
            it.phrase.isNotBlank() &&
            it.content.isNotBlank()
        }
        .sortedWith(
          compareBy<VoiceTrigger> {
            when (it.matchMode) {
              TriggerMatchMode.EXACT -> 0
              TriggerMatchMode.PREFIX -> 1
              TriggerMatchMode.PHRASE -> 2
            }
          }.thenByDescending { it.phrase.trim().length },
        )
        .toList()
    if (aiTriggers.isEmpty()) return null

    for (trigger in aiTriggers) {
      val phrase = trigger.phrase.trim()
      if (phrase.isEmpty()) continue
      when (trigger.matchMode) {
        TriggerMatchMode.EXACT -> {
          if (matchesExactIgnoringTrailingPunct(trimmed, phrase)) {
            return MatchedAiTrigger(trigger = trigger, payloadText = trimmed)
          }
        }
        TriggerMatchMode.PREFIX -> {
          val match = buildPrefixRegex(phrase).find(trimmed)
          if (match != null) {
            val stripped = cleanRemainingPayload(trimmed.substring(match.range.last + 1))
            val payload = if (stripped.isNotBlank()) stripped else trimmed
            return MatchedAiTrigger(trigger = trigger, payloadText = payload)
          }
        }
        TriggerMatchMode.PHRASE -> {
          val regex = buildBoundaryPhraseRegex(phrase)
          if (regex.containsMatchIn(trimmed)) {
            val stripped = cleanRemainingPayload(regex.replace(trimmed, " "))
            val payload = if (stripped.isNotBlank()) stripped else trimmed
            return MatchedAiTrigger(trigger = trigger, payloadText = payload)
          }
        }
      }
    }
    return null
  }

  private fun matchesExactIgnoringTrailingPunct(candidate: String, phrase: String): Boolean {
    val trimmed = candidate.trim()
    if (trimmed.equals(phrase, ignoreCase = true)) return true
    val phraseEndsPunct = phrase.lastOrNull() in SENTENCE_PUNCTUATION
    if (!phraseEndsPunct) {
      val noTrail = trimmed.dropLastWhile { it in SENTENCE_PUNCTUATION }.trim()
      if (noTrail.equals(phrase, ignoreCase = true)) return true
    }
    return false
  }

  private fun isWordChar(ch: Char): Boolean = ch.isLetterOrDigit() || ch == '_'

  private fun buildBoundaryPhraseRegex(phrase: String): Regex {
    val escaped = Regex.escape(phrase)
    val startBoundary = if (isWordChar(phrase.first())) "(?<![\\p{L}\\p{N}_])" else "(?<!\\S)"
    val endBoundary =
      if (isWordChar(phrase.last())) "(?![\\p{L}\\p{N}_])" else "(?=\\s|$|[.,!?;:])"
    return Regex("$startBoundary$escaped$endBoundary", RegexOption.IGNORE_CASE)
  }

  private fun buildPrefixRegex(phrase: String): Regex {
    val escaped = Regex.escape(phrase)
    val endBoundary =
      if (isWordChar(phrase.last())) "(?![\\p{L}\\p{N}_])" else "(?=\\s|$|[.,!?;:])"
    return Regex("^\\s*$escaped$endBoundary[\\s,:;\\-]*", RegexOption.IGNORE_CASE)
  }

  private fun cleanRemainingPayload(raw: String): String =
    raw
      .replace(Regex("[ \\t]{2,}"), " ")
      .trim()
      .trimStart(',', ':', ';', '-', ' ')
      .trim()
}
