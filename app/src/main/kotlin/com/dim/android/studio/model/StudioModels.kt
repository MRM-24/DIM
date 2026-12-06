package com.dim.android.studio.model

import kotlinx.serialization.Serializable

@Serializable
enum class RecordingStatus {
  READY,
  TRANSCRIBING,
  TRANSCRIBED,
  ERROR,
}

@Serializable
data class TranscriptSegment(
  val id: String,
  val speakerKey: String,
  val speakerLabel: String,
  val startMs: Long,
  val endMs: Long,
  val text: String,
)

@Serializable
data class RecordingSession(
  val id: String,
  val title: String,
  val createdAtMs: Long,
  val durationMs: Long,
  val audioFileName: String,
  val summary: String = "",
  val segments: List<TranscriptSegment> = emptyList(),
  val speakerAliases: Map<String, String> = emptyMap(),
  val bookmarks: List<Long> = emptyList(),
  val status: RecordingStatus = RecordingStatus.READY,
  val errorMessage: String? = null,
) {
  /**
   * Returns distinct speaker keys in order of first appearance in [segments].
   */
  fun distinctSpeakerKeys(): List<String> =
    segments.asSequence().map { it.speakerKey.trim() }.filter { it.isNotEmpty() }.distinct().toList()

  /**
   * Resolves the display label for [speakerKey] using [speakerAliases] first, then existing segment label.
   */
  fun resolvedSpeakerLabel(speakerKey: String): String {
    val cleanKey = speakerKey.trim()
    val alias = speakerAliases[cleanKey]?.trim()?.takeIf { it.isNotEmpty() }
    if (alias != null) return alias
    val segLabel =
      segments
        .firstOrNull { it.speakerKey.trim() == cleanKey }
        ?.speakerLabel
        ?.trim()
        ?.takeIf { it.isNotEmpty() }
    return segLabel ?: cleanKey.ifEmpty { "Speaker" }
  }
}

enum class ExportFormat(
  val extension: String,
  val mimeType: String,
  val shareMimeType: String,
  val label: String,
) {
  TXT("txt", "text/plain", "text/plain", "Plain Text (.txt)"),
  SRT("srt", "application/x-subrip", "text/plain", "SubRip Subtitles (.srt)"),
  MD("md", "text/markdown", "text/plain", "Markdown (.md)"),
}
