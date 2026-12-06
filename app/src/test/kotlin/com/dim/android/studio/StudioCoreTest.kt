package com.dim.android.studio

import com.dim.android.gemini.DiarizedTranscriptResult
import com.dim.android.gemini.DiarizedTurn
import com.dim.android.studio.audio.PlaybackSeekMath
import com.dim.android.studio.data.SessionCipher
import com.dim.android.studio.data.StudioRepository
import com.dim.android.studio.export.TranscriptExporter
import com.dim.android.studio.model.ExportFormat
import com.dim.android.studio.model.RecordingSession
import com.dim.android.studio.model.RecordingStatus
import com.dim.android.studio.model.TranscriptSegment
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class StudioCoreTest {
  @get:Rule
  val tempDir = TemporaryFolder()

  private val sampleSegments =
    listOf(
      TranscriptSegment(
        id = "s0",
        speakerKey = "Speaker 1",
        speakerLabel = "Speaker 1",
        startMs = 0L,
        endMs = 4_000L,
        text = "Welcome everyone to the product review.",
      ),
      TranscriptSegment(
        id = "s1",
        speakerKey = "Speaker 2",
        speakerLabel = "Speaker 2",
        startMs = 6_000L,
        endMs = 12_000L,
        text = "Thanks! Let's inspect the room audio quality first.",
      ),
      TranscriptSegment(
        id = "s2",
        speakerKey = "Speaker 1",
        speakerLabel = "Speaker 1",
        startMs = 12_000L,
        endMs = 24_000L,
        text = "We also shipped time-synced subtitles and local export.",
      ),
      TranscriptSegment(
        id = "s3",
        speakerKey = "Speaker 3",
        speakerLabel = "Speaker 3",
        startMs = 26_000L,
        endMs = 32_000L,
        text = "Great, let's test the ten second seek controls.",
      ),
    )

  @Test
  fun findActiveSegmentIndexHandlesEmptyBoundariesGapsAndSeekJumps() {
    assertEquals(-1, TranscriptExporter.findActiveSegmentIndex(emptyList(), 0L))

    // Exact boundaries on contiguous and gapped turns
    assertEquals(0, TranscriptExporter.findActiveSegmentIndex(sampleSegments, 0L))
    assertEquals(0, TranscriptExporter.findActiveSegmentIndex(sampleSegments, 3_999L))
    assertEquals(0, TranscriptExporter.findActiveSegmentIndex(sampleSegments, 4_000L))
    // Contiguous boundary [6000..12000] -> [12000..24000] prefers incoming turn at 12_000
    assertEquals(2, TranscriptExporter.findActiveSegmentIndex(sampleSegments, 12_000L))

    // Gap [4000..6000] resolves to nearest segment
    assertEquals(0, TranscriptExporter.findActiveSegmentIndex(sampleSegments, 4_400L))
    assertEquals(1, TranscriptExporter.findActiveSegmentIndex(sampleSegments, 5_600L))

    // Exact final end and beyond
    assertEquals(3, TranscriptExporter.findActiveSegmentIndex(sampleSegments, 32_000L))
    assertEquals(3, TranscriptExporter.findActiveSegmentIndex(sampleSegments, 45_000L))

    // Simulated +10s / -10s seek jumps
    val duration = 32_000L
    val jumpedForward = PlaybackSeekMath.seekBy(16_000L, 10_000L, duration)
    assertEquals(26_000L, jumpedForward)
    assertEquals(3, TranscriptExporter.findActiveSegmentIndex(sampleSegments, jumpedForward))

    val jumpedClampedEnd = PlaybackSeekMath.seekBy(28_000L, 10_000L, duration)
    assertEquals(32_000L, jumpedClampedEnd)
    assertEquals(3, TranscriptExporter.findActiveSegmentIndex(sampleSegments, jumpedClampedEnd))

    val jumpedBack = PlaybackSeekMath.seekBy(17_000L, -10_000L, duration)
    assertEquals(7_000L, jumpedBack)
    assertEquals(1, TranscriptExporter.findActiveSegmentIndex(sampleSegments, jumpedBack))

    val jumpedClampedStart = PlaybackSeekMath.seekBy(3_000L, -10_000L, duration)
    assertEquals(0L, jumpedClampedStart)
    assertEquals(0, TranscriptExporter.findActiveSegmentIndex(sampleSegments, jumpedClampedStart))
  }

  @Test
  fun playbackSeekMathClampsAndCyclesSpeeds() {
    assertEquals(0L, PlaybackSeekMath.clampSeekPosition(-500L, 10_000L))
    assertEquals(10_000L, PlaybackSeekMath.clampSeekPosition(15_000L, 10_000L))
    assertEquals(0L, PlaybackSeekMath.clampSeekPosition(5_000L, 0L))

    assertEquals(1.25f, PlaybackSeekMath.nextSpeed(1.0f), 0.001f)
    assertEquals(1.5f, PlaybackSeekMath.nextSpeed(1.25f), 0.001f)
    assertEquals(2.0f, PlaybackSeekMath.nextSpeed(1.5f), 0.001f)
    assertEquals(1.0f, PlaybackSeekMath.nextSpeed(2.0f), 0.001f)
  }

  @Test
  fun exporterAppliesSpeakerAliasesDeterministicallyAcrossTxtSrtAndMarkdown() {
    val session =
      RecordingSession(
        id = "rec_1",
        title = "Weekly Product Sync",
        createdAtMs = 1_700_000_000_000L,
        durationMs = 32_000L,
        audioFileName = "rec_1.m4a",
        summary = "Reviewed room recording quality and subtitle export.",
        segments =
          sampleSegments +
            TranscriptSegment(
              id = "s_blank",
              speakerKey = "Speaker 2",
              speakerLabel = "Speaker 2",
              startMs = 32_000L,
              endMs = 33_000L,
              text = "   ",
            ),
        speakerAliases = mapOf("Speaker 1" to "Alex", "Speaker 3" to "Rafiq"),
        bookmarks = listOf(12_000L, 4_000L),
        status = RecordingStatus.TRANSCRIBED,
      )

    assertEquals(listOf("Speaker 1", "Speaker 2", "Speaker 3"), session.distinctSpeakerKeys())
    assertEquals("Alex", session.resolvedSpeakerLabel("Speaker 1"))
    assertEquals("Speaker 2", session.resolvedSpeakerLabel("Speaker 2"))
    assertEquals("Rafiq", session.resolvedSpeakerLabel("Speaker 3"))

    val txt = TranscriptExporter.toPlainText(session)
    assertTrue(txt.contains("Weekly Product Sync"))
    assertTrue(txt.contains("Duration: 00:32"))
    assertTrue(txt.contains("Summary: Reviewed room recording quality and subtitle export."))
    assertTrue(txt.contains("Bookmarks: [00:04], [00:12]"))
    assertTrue(txt.contains("[00:00] Alex: Welcome everyone to the product review."))
    assertTrue(txt.contains("[00:06] Speaker 2: Thanks! Let's inspect the room audio quality first."))
    assertTrue(txt.contains("[00:12] Alex: We also shipped time-synced subtitles and local export."))
    assertTrue(txt.contains("[00:26] Rafiq: Great, let's test the ten second seek controls."))
    assertFalse(txt.contains("Speaker 1:"))

    val srt = TranscriptExporter.toSrt(session)
    val expectedSrtPrefix =
      """
      1
      00:00:00,000 --> 00:00:04,000
      Alex: Welcome everyone to the product review.

      2
      00:00:06,000 --> 00:00:12,000
      Speaker 2: Thanks! Let's inspect the room audio quality first.
      """.trimIndent()
    assertTrue(srt.startsWith(expectedSrtPrefix))
    assertTrue(srt.contains("00:00:26,000 --> 00:00:32,000\nRafiq: Great, let's test the ten second seek controls."))
    assertFalse(srt.contains("\n5\n"))

    val md = TranscriptExporter.toMarkdown(session)
    assertTrue(md.startsWith("# Weekly Product Sync"))
    assertTrue(md.contains("- **Speakers (3):** Alex, Speaker 2, Rafiq"))
    assertTrue(md.contains("## Summary"))
    assertTrue(md.contains("## Bookmarks"))
    assertTrue(md.contains("- Pin 1: `00:04`"))
    assertTrue(md.contains("- **[00:12] Alex:** We also shipped time-synced subtitles and local export."))

    assertEquals("01:01:05,042", TranscriptExporter.formatSrtTimestamp(3_665_042L))
    assertEquals("1:01:05", TranscriptExporter.formatClock(3_665_042L))
    assertEquals("Weekly_Product_Sync.srt", TranscriptExporter.sanitizeFileName("Weekly / Product: Sync!", ExportFormat.SRT))
  }

  @Test
  fun studioRepositoryEncryptsMetadataRenamesSpeakersAndDeletesFiles() = runTest {
    val dispatcher = StandardTestDispatcher(testScheduler)
    val recordingsDir = File(tempDir.root, "recordings")
    val metaDir = File(tempDir.root, "recordings_meta")
    val cipher =
      object : SessionCipher {
        override fun encrypt(plaintext: String): String =
          "enc_v1:" + plaintext.reversed()

        override fun decrypt(stored: String): String =
          stored.removePrefix("enc_v1:").reversed()
      }

    val repo = StudioRepository(recordingsDir, metaDir, cipher, dispatcher)
    val audioFile = repo.createPendingAudioFile("sess_1")
    audioFile.writeBytes(byteArrayOf(1, 2, 3, 4))

    repo.saveNewRecording(
      id = "sess_1",
      title = "Boardroom Sync",
      createdAtMs = 1_700_000_000_000L,
      durationMs = 20_000L,
      audioFileName = audioFile.name,
      bookmarks = listOf(8_500L, 2_000L, 8_500L),
    )

    val metaFile = File(metaDir, "sess_1.meta")
    assertTrue(metaFile.exists())
    val diskRaw = metaFile.readText(Charsets.UTF_8)
    assertTrue(diskRaw.startsWith("enc_v1:"))
    assertFalse(diskRaw.contains("Boardroom Sync"))

    repo.saveDiarizedResult(
      sessionId = "sess_1",
      result =
        DiarizedTranscriptResult(
          summary = "Quick standup",
          segments =
            listOf(
              DiarizedTurn("Speaker 1", 0L, 5_000L, "Hello team."),
              DiarizedTurn("Speaker 2", 5_000L, 10_000L, "Morning!"),
              DiarizedTurn("Speaker 1", 10_000L, 15_000L, "Let's ship."),
            ),
        ),
    )

    val renamed = repo.renameSpeaker("sess_1", "Speaker 1", "Rafiq")!!
    assertEquals("Rafiq", renamed.speakerAliases["Speaker 1"])
    assertEquals("Rafiq", renamed.segments[0].speakerLabel)
    assertEquals("Speaker 2", renamed.segments[1].speakerLabel)
    assertEquals("Rafiq", renamed.segments[2].speakerLabel)

    // Re-transcribing preserves existing speaker alias mapping
    val retranscribed =
      repo.saveDiarizedResult(
        sessionId = "sess_1",
        result =
          DiarizedTranscriptResult(
            summary = "Updated standup",
            segments = listOf(DiarizedTurn("Speaker 1", 0L, 4_000L, "Updated line.")),
          ),
      )!!
    assertEquals("Rafiq", retranscribed.segments[0].speakerLabel)
    assertEquals("Rafiq", retranscribed.speakerAliases["Speaker 1"])

    repo.renameSession("sess_1", "Architecture Standup")
    repo.addBookmark("sess_1", 14_000L)
    repo.markError("sess_1", "Failed at https://example.com?key=AIzaSecret123456789")

    // Reload from disk via fresh repository instance
    val reloadedRepo = StudioRepository(recordingsDir, metaDir, cipher, dispatcher)
    val loaded = reloadedRepo.refresh()
    assertEquals(1, loaded.size)
    assertEquals("Architecture Standup", loaded[0].title)
    assertEquals(listOf(2_000L, 8_500L, 14_000L), loaded[0].bookmarks)
    assertFalse(loaded[0].errorMessage.orEmpty().contains("AIzaSecret"))

    // Stale TRANSCRIBING resets gracefully on cold reload
    reloadedRepo.markTranscribing("sess_1")
    val afterRestart = StudioRepository(recordingsDir, metaDir, cipher, dispatcher).refresh()
    assertEquals(RecordingStatus.TRANSCRIBED, afterRestart[0].status)

    reloadedRepo.deleteSession("sess_1")
    assertFalse(audioFile.exists())
    assertFalse(metaFile.exists())
    assertTrue(reloadedRepo.sessions.value.isEmpty())
  }

  @Test
  fun speakerRenameBlankResetsAliasAndExporterHandlesHourTimestamps() {
    val session =
      RecordingSession(
        id = "long_rec",
        title = "All Hands",
        createdAtMs = 1_700_000_000_000L,
        durationMs = 3_725_000L,
        audioFileName = "long_rec.m4a",
        segments =
          listOf(
            TranscriptSegment(
              id = "seg_hr",
              speakerKey = "Speaker 1",
              speakerLabel = "Alex",
              startMs = 3_661_500L,
              endMs = 3_665_000L,
              text = "One hour mark reached.",
            ),
          ),
        speakerAliases = mapOf("Speaker 1" to "   "),
        status = RecordingStatus.TRANSCRIBED,
      )

    // Blank alias falls back cleanly to segment label
    assertEquals("Alex", TranscriptExporter.resolveSpeakerLabel(session.segments[0], session.speakerAliases))
    val srt = TranscriptExporter.toSrt(session)
    assertTrue(srt.contains("01:01:01,500 --> 01:01:05,000"))
    assertTrue(srt.contains("Alex: One hour mark reached."))

    val md = TranscriptExporter.toMarkdown(session)
    assertTrue(md.contains("- **Duration:** 1:02:05"))
    assertTrue(md.contains("**[1:01:01] Alex:** One hour mark reached."))
  }
}
