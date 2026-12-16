package com.dim.android.service

import java.util.Locale

/**
 * Pure, unit-testable helper that distinguishes real user-typed text from grayed-out
 * placeholder/hint text returned by Android AccessibilityNodeInfo on apps like WhatsApp
 * ("Message"), Gemini ("What's next"), and web inputs.
 */
object EditableTextSanitizer {

  data class NodeTextSnapshot(
    val rawText: String,
    val isShowingHintText: Boolean,
    val hintText: String? = null,
    val contentDescription: String? = null,
    val childTexts: List<String> = emptyList(),
    val selectionStart: Int = -1,
    val selectionEnd: Int = -1,
  )

  private val COMMON_PLACEHOLDERS: Set<String> =
    setOf(
      "message",
      "type a message",
      "write a message",
      "send a message",
      "enter a message",
      "enter message",
      "text message",
      "chat",
      "what's next",
      "what's next?",
      "whats next",
      "ask gemini",
      "ask anything",
      "enter a prompt here",
      "enter a prompt",
      "prompt",
      "message chatgpt",
      "ask me anything",
      "what's on your mind",
      "what's on your mind?",
      "search",
      "search or type url",
      "search or type web address",
      "search google or type a url",
      "add a comment",
      "write a comment",
      "comment",
      "reply",
      "write a reply",
      "say something",
      "type here",
      "enter text",
      "write here",
      "note",
      "take a note",
      "title",
      "subject",
      "মেসেজ",
      "লিখুন",
      "কিছু লিখুন",
      "খুঁজুন",
    )

  /**
   * Returns true when [snapshot] is clearly showing placeholder/hint text rather than
   * real user-entered content.
   */
  fun isPlaceholderText(snapshot: NodeTextSnapshot): Boolean {
    val trimmed = snapshot.rawText.trim()
    if (trimmed.isEmpty()) return true
    if (snapshot.isShowingHintText) return true

    val normalizedText = stripTrailingEllipsis(trimmed)
    val hint = snapshot.hintText?.trim().orEmpty()
    if (hint.isNotEmpty()) {
      val normalizedHint = stripTrailingEllipsis(hint)
      if (trimmed.equals(hint, ignoreCase = true) || normalizedText.equals(normalizedHint, ignoreCase = true)) {
        return true
      }
    }

    val cursorAtStartOrUnset = snapshot.selectionStart <= 0 && snapshot.selectionEnd <= 0
    if (cursorAtStartOrUnset) {
      val desc = snapshot.contentDescription?.trim().orEmpty()
      if (desc.isNotEmpty() &&
        (trimmed.equals(desc, ignoreCase = true) || normalizedText.equals(stripTrailingEllipsis(desc), ignoreCase = true))
      ) {
        return true
      }

      if (snapshot.childTexts.any { child ->
          val ct = child.trim()
          ct.isNotEmpty() && trimmed.equals(ct, ignoreCase = true)
        }
      ) {
        return true
      }

      val lower = normalizedText.lowercase(Locale.US)
      if (COMMON_PLACEHOLDERS.contains(lower)) {
        return true
      }

      // Unset cursor (-1, -1) with short ellipsis placeholder like "Write something..."
      if (snapshot.selectionStart < 0 && snapshot.selectionEnd < 0 &&
        (trimmed.endsWith("...") || trimmed.endsWith("…")) &&
        trimmed.length <= 48
      ) {
        return true
      }
    }

    return false
  }

  /**
   * Returns true when a non-empty field has an unset or 0-index cursor and could be an
   * unrecognized website/app custom placeholder. In this case, ACTION_PASTE (when allowed
   * by Clipboard Privacy Guard) is safer because the target app clears its own hint natively
   * while preserving real user text if the cursor is genuinely at index 0.
   */
  fun isAmbiguousStartCursor(snapshot: NodeTextSnapshot): Boolean =
    snapshot.rawText.isNotEmpty() &&
      !isPlaceholderText(snapshot) &&
      snapshot.selectionStart <= 0 &&
      snapshot.selectionEnd <= 0

  /**
   * Returns the real user-entered text in the field, or "" if the field is empty / showing a hint.
   */
  fun resolveRealExistingText(snapshot: NodeTextSnapshot): String =
    if (isPlaceholderText(snapshot)) "" else snapshot.rawText

  private fun stripTrailingEllipsis(s: String): String =
    s.trimEnd('.', '…', ' ')
}
