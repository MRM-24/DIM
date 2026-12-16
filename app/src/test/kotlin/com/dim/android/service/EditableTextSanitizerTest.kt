package com.dim.android.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EditableTextSanitizerTest {

  @Test
  fun stripsWhenIsShowingHintTextIsTrue() {
    val snap =
      EditableTextSanitizer.NodeTextSnapshot(
        rawText = "Message",
        isShowingHintText = true,
      )
    assertTrue(EditableTextSanitizer.isPlaceholderText(snap))
    assertEquals("", EditableTextSanitizer.resolveRealExistingText(snap))
  }

  @Test
  fun stripsWhenRawTextMatchesHintTextEvenIfFlagIsFalse() {
    val snap =
      EditableTextSanitizer.NodeTextSnapshot(
        rawText = "What's next",
        isShowingHintText = false,
        hintText = "What's next",
        selectionStart = 0,
        selectionEnd = 0,
      )
    assertTrue(EditableTextSanitizer.isPlaceholderText(snap))
    assertEquals("", EditableTextSanitizer.resolveRealExistingText(snap))
  }

  @Test
  fun stripsWhatsAppMessagePlaceholderWhenHintTextIsMissing() {
    val snap =
      EditableTextSanitizer.NodeTextSnapshot(
        rawText = "Message",
        isShowingHintText = false,
        hintText = null,
        contentDescription = "Message",
        selectionStart = -1,
        selectionEnd = -1,
      )
    assertTrue(EditableTextSanitizer.isPlaceholderText(snap))
    assertEquals("", EditableTextSanitizer.resolveRealExistingText(snap))
  }

  @Test
  fun stripsGeminiWhatsNextAndEllipsisWebsitePlaceholders() {
    val gemini =
      EditableTextSanitizer.NodeTextSnapshot(
        rawText = "What's next",
        isShowingHintText = false,
        selectionStart = 0,
        selectionEnd = 0,
      )
    assertEquals("", EditableTextSanitizer.resolveRealExistingText(gemini))

    val webEllipsis =
      EditableTextSanitizer.NodeTextSnapshot(
        rawText = "Describe your project idea...",
        isShowingHintText = false,
        selectionStart = -1,
        selectionEnd = -1,
      )
    assertEquals("", EditableTextSanitizer.resolveRealExistingText(webEllipsis))
  }

  @Test
  fun stripsComposeChildPlaceholderNodeWhenCursorAtStart() {
    val composeField =
      EditableTextSanitizer.NodeTextSnapshot(
        rawText = "Type your query",
        isShowingHintText = false,
        childTexts = listOf("Type your query"),
        selectionStart = 0,
        selectionEnd = 0,
      )
    assertEquals("", EditableTextSanitizer.resolveRealExistingText(composeField))
  }

  @Test
  fun preservesRealUserTypedTextIncludingWordMessage() {
    val typed =
      EditableTextSanitizer.NodeTextSnapshot(
        rawText = "Message",
        isShowingHintText = false,
        hintText = null,
        selectionStart = 7,
        selectionEnd = 7,
      )
    assertFalse(EditableTextSanitizer.isPlaceholderText(typed))
    assertEquals("Message", EditableTextSanitizer.resolveRealExistingText(typed))
  }

  @Test
  fun marksUnrecognizedZeroCursorTextAsAmbiguousForSafePaste() {
    val customSite =
      EditableTextSanitizer.NodeTextSnapshot(
        rawText = "Share an update with your team",
        isShowingHintText = false,
        selectionStart = 0,
        selectionEnd = 0,
      )
    assertFalse(EditableTextSanitizer.isPlaceholderText(customSite))
    assertTrue(EditableTextSanitizer.isAmbiguousStartCursor(customSite))
  }
}
