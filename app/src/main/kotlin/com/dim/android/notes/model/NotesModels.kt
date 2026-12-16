package com.dim.android.notes.model

import androidx.compose.ui.graphics.Color
import kotlinx.serialization.Serializable

@Serializable
enum class NoteColorTag(val label: String, val accentHex: Long) {
  DEFAULT("Default", 0xFFD4A024),
  GOLD("Amber", 0xFFE5A93B),
  EMERALD("Green", 0xFF2ECC71),
  SKY("Blue", 0xFF38BDF8),
  CORAL("Coral", 0xFFFB7185),
  VIOLET("Violet", 0xFFA78BFA),
  ;

  fun accentColor(): Color = Color(accentHex)
}

@Serializable
enum class NoteFormatMode(val label: String) {
  TEXT("Note"),
  BULLETS("Bullets"),
  CHECKLIST("Checklist"),
}

@Serializable
data class NoteChecklistItem(
  val id: String,
  val text: String,
  val checked: Boolean = false,
)

@Serializable
data class NoteItem(
  val id: String,
  val title: String,
  val content: String = "",
  val formatMode: NoteFormatMode = NoteFormatMode.TEXT,
  val checklist: List<NoteChecklistItem> = emptyList(),
  val colorTag: NoteColorTag = NoteColorTag.DEFAULT,
  val pinned: Boolean = false,
  val category: String = "Personal",
  val createdAtMs: Long = System.currentTimeMillis(),
  val updatedAtMs: Long = System.currentTimeMillis(),
  val sourceLabel: String? = null,
) {
  fun previewText(): String {
    return when (formatMode) {
      NoteFormatMode.CHECKLIST -> {
        if (checklist.isEmpty()) content.trim()
        else checklist.take(4).joinToString("\n") { item ->
          val box = if (item.checked) "☑" else "☐"
          "$box ${item.text}"
        }
      }
      NoteFormatMode.BULLETS -> {
        content
          .lines()
          .map { it.trim().removePrefix("•").removePrefix("-").removePrefix("*").trim() }
          .filter { it.isNotBlank() }
          .take(4)
          .joinToString("\n") { "• $it" }
      }
      NoteFormatMode.TEXT -> content.trim()
    }
  }

  fun exportPlainText(): String {
    val header = if (title.isNotBlank()) "$title\n\n" else ""
    val body =
      when (formatMode) {
        NoteFormatMode.CHECKLIST ->
          checklist.joinToString("\n") { item ->
            "${if (item.checked) "[x]" else "[ ]"} ${item.text}"
          }
        NoteFormatMode.BULLETS ->
          content
            .lines()
            .map { it.trim().removePrefix("•").removePrefix("-").removePrefix("*").trim() }
            .filter { it.isNotBlank() }
            .joinToString("\n") { "• $it" }
        NoteFormatMode.TEXT -> content
      }
    return (header + body).trim()
  }
}

object NoteCategories {
  val DEFAULT_LIST = listOf("Personal", "Work", "Ideas", "Dictated", "Reading")
}
