package com.dim.android.studio.export

import com.dim.android.studio.model.ExportFormat
import com.dim.android.studio.model.RecordingSession
import com.dim.android.studio.model.TranscriptSegment
import java.util.Locale

/**
 * Deterministic transcript exporter (.txt, .srt, .md) and time-synced active segment lookup.
 */
object TranscriptExporter {
  fun resolveSpeakerLabel(
    segment: TranscriptSegment,
    speakerAliases: Map<String, String>,
  ): String {
    val key = segment.speakerKey.trim()
    val alias = speakerAliases[key]?.trim()?.takeIf { it.isNotEmpty() }
    if (alias != null) return alias
    val label = segment.speakerLabel.trim()
    if (label.isNotEmpty()) return label
    return key.ifEmpty { "Speaker" }
  }

  fun formatClock(ms: Long): String {
    val safeMs = ms.coerceAtLeast(0L)
    val totalSeconds = safeMs / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
      String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
      String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
  }

  fun formatSrtTimestamp(ms: Long): String {
    val safeMs = ms.coerceAtLeast(0L)
    val hours = safeMs / 3_600_000L
    val minutes = (safeMs % 3_600_000L) / 60_000L
    val seconds = (safeMs % 60_000L) / 1000L
    val millis = safeMs % 1000L
    return String.format(Locale.US, "%02d:%02d:%02d,%03d", hours, minutes, seconds, millis)
  }

  fun toPlainText(session: RecordingSession): String {
    val sb = StringBuilder()
    sb.appendLine(session.title.ifBlank { "Room Recording" })
    sb.appendLine("Duration: ${formatClock(session.durationMs)}")
    val summary = session.summary.trim()
    if (summary.isNotEmpty()) {
      sb.appendLine("Summary: $summary")
    }
    val sortedBookmarks = session.bookmarks.filter { it >= 0L }.sorted()
    if (sortedBookmarks.isNotEmpty()) {
      sb.appendLine("Bookmarks: ${sortedBookmarks.joinToString(", ") { "[${formatClock(it)}]" }}")
    }
    if (session.segments.isNotEmpty()) {
      sb.appendLine()
      session.segments.forEach { seg ->
        val text = seg.text.trim()
        if (text.isNotEmpty()) {
          val speaker = resolveSpeakerLabel(seg, session.speakerAliases)
          sb.appendLine("[${formatClock(seg.startMs)}] $speaker: $text")
        }
      }
    }
    return sb.toString().trimEnd()
  }

  fun toSrt(session: RecordingSession): String {
    val sb = StringBuilder()
    var cueNumber = 1
    session.segments.forEach { seg ->
      val text = seg.text.trim()
      if (text.isNotEmpty()) {
        val start = seg.startMs.coerceAtLeast(0L)
        val end = maxOf(seg.endMs, start)
        val speaker = resolveSpeakerLabel(seg, session.speakerAliases)
        if (cueNumber > 1) {
          sb.appendLine()
        }
        sb.appendLine(cueNumber)
        sb.appendLine("${formatSrtTimestamp(start)} --> ${formatSrtTimestamp(end)}")
        sb.appendLine("$speaker: $text")
        cueNumber++
      }
    }
    return sb.toString().trimEnd()
  }

  fun toMarkdown(session: RecordingSession): String {
    val sb = StringBuilder()
    val title = session.title.ifBlank { "Room Recording" }
    val speakerNames =
      session.distinctSpeakerKeys().map { key -> session.resolvedSpeakerLabel(key) }
    sb.appendLine("# $title")
    sb.appendLine()
    sb.appendLine("- **Duration:** ${formatClock(session.durationMs)}")
    if (speakerNames.isNotEmpty()) {
      sb.appendLine("- **Speakers (${speakerNames.size}):** ${speakerNames.joinToString(", ")}")
    }
    val summary = session.summary.trim()
    if (summary.isNotEmpty()) {
      sb.appendLine()
      sb.appendLine("## Summary")
      sb.appendLine()
      sb.appendLine(summary)
    }
    val sortedBookmarks = session.bookmarks.filter { it >= 0L }.sorted()
    if (sortedBookmarks.isNotEmpty()) {
      sb.appendLine()
      sb.appendLine("## Bookmarks")
      sb.appendLine()
      sortedBookmarks.forEachIndexed { idx, ms ->
        sb.appendLine("- Pin ${idx + 1}: `${formatClock(ms)}`")
      }
    }
    if (session.segments.isNotEmpty()) {
      sb.appendLine()
      sb.appendLine("## Transcript")
      sb.appendLine()
      session.segments.forEach { seg ->
        val text = seg.text.trim()
        if (text.isNotEmpty()) {
          val speaker = resolveSpeakerLabel(seg, session.speakerAliases)
          sb.appendLine("- **[${formatClock(seg.startMs)}] $speaker:** $text")
        }
      }
    }
    return sb.toString().trimEnd()
  }

  fun export(session: RecordingSession, format: ExportFormat): String =
    when (format) {
      ExportFormat.TXT -> toPlainText(session)
      ExportFormat.SRT -> toSrt(session)
      ExportFormat.MD -> toMarkdown(session)
    }

  /**
   * Resolves the currently active segment index for [positionMs].
   * Uses half-open `[startMs, endMs)` first so exact turn boundaries highlight the incoming turn,
   * falls back to inclusive `[startMs, endMs]`, and finally picks the nearest segment across gaps.
   */
  fun findActiveSegmentIndex(
    segments: List<TranscriptSegment>,
    positionMs: Long,
  ): Int {
    if (segments.isEmpty()) return -1
    val pos = positionMs.coerceAtLeast(0L)

    val halfOpenIdx =
      segments.indexOfFirst { seg ->
        val start = seg.startMs.coerceAtLeast(0L)
        val end = maxOf(seg.endMs, start)
        pos >= start && pos < end
      }
    if (halfOpenIdx >= 0) return halfOpenIdx

    val inclusiveIdx =
      segments.indexOfFirst { seg ->
        val start = seg.startMs.coerceAtLeast(0L)
        val end = maxOf(seg.endMs, start)
        pos in start..end
      }
    if (inclusiveIdx >= 0) return inclusiveIdx

    var bestIdx = 0
    var bestDistance = Long.MAX_VALUE
    segments.forEachIndexed { index, seg ->
      val start = seg.startMs.coerceAtLeast(0L)
      val end = maxOf(seg.endMs, start)
      val distance =
        when {
          pos < start -> start - pos
          pos > end -> pos - end
          else -> 0L
        }
      if (distance < bestDistance) {
        bestDistance = distance
        bestIdx = index
      }
    }
    return bestIdx
  }

  fun sanitizeFileName(title: String, format: ExportFormat): String {
    val base =
      title
        .trim()
        .replace(Regex("[^A-Za-z0-9._-]+"), "_")
        .trim('_')
        .ifEmpty { "dim_transcript" }
        .take(64)
    return "$base.${format.extension}"
  }
}
