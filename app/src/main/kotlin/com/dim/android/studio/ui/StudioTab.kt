package com.dim.android.studio.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.dim.android.data.DictationSettings
import com.dim.android.studio.audio.RoomPlaybackState
import com.dim.android.studio.export.TranscriptExporter
import com.dim.android.studio.model.ExportFormat
import com.dim.android.studio.model.RecordingSession
import com.dim.android.studio.model.RecordingStatus
import com.dim.android.studio.model.TranscriptSegment
import com.dim.android.studio.service.RoomRecorderState
import com.dim.android.ui.theme.CoralErrorDark
import com.dim.android.ui.theme.EmeraldReadyDark
import com.dim.android.ui.theme.GlassCard
import com.dim.android.ui.theme.GlassDialogSurface
import com.dim.android.ui.theme.GlassOnSurface
import com.dim.android.ui.theme.GlassOnSurfaceVariant
import com.dim.android.ui.theme.GlassRowContainer
import com.dim.android.ui.theme.GlassSecondary
import com.dim.android.ui.theme.GlassSurfaceHighest
import com.dim.android.ui.theme.GlassTertiary
import com.dim.android.ui.theme.GoldenEggAmber
import com.dim.android.ui.theme.GoldenEggBright
import com.dim.android.ui.theme.StatusPill
import com.dim.android.ui.theme.dimColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToLong

private val SPEAKER_PALETTE =
  listOf(
    Color(0xFFE5A100),
    GlassTertiary,
    GlassSecondary,
    Color(0xFFF472B6),
    Color(0xFFA78BFA),
    Color(0xFF10B981),
  )

@Composable
fun StudioTab(
  studioVm: StudioViewModel,
  settings: DictationSettings,
  micGranted: Boolean,
  isGeneratingMinutes: Boolean = false,
  contentPadding: PaddingValues,
  onRequestMic: () -> Unit,
  onOpenApiKeyDialog: () -> Unit,
  onCopyText: (String) -> Unit,
  onGenerateMeetingMinutes: (String, String) -> Unit = { _, _ -> },
  onShowMessage: (String) -> Unit,
) {
  val context = LocalContext.current
  val sessions by studioVm.sessions.collectAsState()
  val recorderState by studioVm.recorderState.collectAsState()
  val playbackState by studioVm.playbackState.collectAsState()
  val selectedSessionId by studioVm.selectedSessionId.collectAsState()
  val autoScrollEnabled by studioVm.autoScrollEnabled.collectAsState()
  val seekJumpSignal by studioVm.seekJumpSignal.collectAsState()

  val selectedSession =
    remember(sessions, selectedSessionId) {
      selectedSessionId?.let { id -> sessions.firstOrNull { it.id == id } }
    }

  var pendingDeleteSession by remember { mutableStateOf<RecordingSession?>(null) }
  var pendingRenameSession by remember { mutableStateOf<RecordingSession?>(null) }
  var pendingSpeakerEdit by remember { mutableStateOf<Pair<RecordingSession, String>?>(null) }
  var pendingExportPayload by remember { mutableStateOf<String?>(null) }

  val saveTxtLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(ExportFormat.TXT.mimeType)) { uri ->
      val content = pendingExportPayload
      pendingExportPayload = null
      if (uri != null && content != null) {
        studioVm.writeExportToUri(uri, content) { _, msg -> onShowMessage(msg) }
      }
    }
  val saveSrtLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(ExportFormat.SRT.mimeType)) { uri ->
      val content = pendingExportPayload
      pendingExportPayload = null
      if (uri != null && content != null) {
        studioVm.writeExportToUri(uri, content) { _, msg -> onShowMessage(msg) }
      }
    }
  val saveMdLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(ExportFormat.MD.mimeType)) { uri ->
      val content = pendingExportPayload
      pendingExportPayload = null
      if (uri != null && content != null) {
        studioVm.writeExportToUri(uri, content) { _, msg -> onShowMessage(msg) }
      }
    }

  LaunchedEffect(recorderState.completedSessionId) {
    val completedId = recorderState.completedSessionId
    if (completedId != null) {
      onShowMessage("Room recording saved")
      studioVm.consumeCompletedRecording()
    }
  }

  LaunchedEffect(recorderState.errorMessage) {
    val err = recorderState.errorMessage
    if (!err.isNullOrBlank()) {
      onShowMessage(err)
      studioVm.clearRecorderError()
    }
  }

  BackHandler(enabled = selectedSession != null) {
    studioVm.closePlayer()
  }

  if (selectedSession != null) {
    SyncedLyricsPlayerView(
      session = selectedSession,
      playbackState = playbackState,
      autoScroll = autoScrollEnabled,
      seekJumpSignal = seekJumpSignal,
      settings = settings,
      contentPadding = contentPadding,
      onBack = studioVm::closePlayer,
      onEditTitle = { pendingRenameSession = selectedSession },
      onEditSpeaker = { speakerKey -> pendingSpeakerEdit = selectedSession to speakerKey },
      onAddBookmark = {
        studioVm.addBookmarkDuringPlayback(selectedSession.id, playbackState.positionMs)
        onShowMessage("Pinned moment at ${TranscriptExporter.formatClock(playbackState.positionMs)}")
      },
      onTranscribe = {
        studioVm.transcribeAndDiarize(
          sessionId = selectedSession.id,
          settings = settings,
          onMissingApiKey = onOpenApiKeyDialog,
          onFeedback = onShowMessage,
        )
      },
      onTogglePlayPause = studioVm::togglePlayPause,
      onSeekTo = studioVm::seekTo,
      onSeekBack10 = studioVm::seekBackward10s,
      onSeekForward10 = studioVm::seekForward10s,
      onCycleSpeed = studioVm::cyclePlaybackSpeed,
      onToggleAutoScroll = studioVm::toggleAutoScroll,
      onTapSegment = studioVm::seekToSegment,
      isGeneratingMinutes = isGeneratingMinutes,
      onGenerateMeetingMinutes = {
        if (selectedSession.segments.isEmpty() && selectedSession.summary.isBlank()) {
          onShowMessage("Transcribe recording first before generating minutes")
        } else {
          val text = studioVm.buildExportContent(selectedSession, ExportFormat.TXT)
          onGenerateMeetingMinutes(selectedSession.title, text)
        }
      },
      onCopyTranscript = {
        if (selectedSession.segments.isEmpty() && selectedSession.summary.isBlank()) {
          onShowMessage("Transcribe recording before copying transcript")
        } else {
          val text = studioVm.buildExportContent(selectedSession, ExportFormat.TXT)
          onCopyText(text)
        }
      },
      onShareFormat = { format ->
        if (selectedSession.segments.isEmpty() && selectedSession.summary.isBlank()) {
          onShowMessage("Transcribe recording before sharing transcript")
        } else {
          runCatching {
            val intent = studioVm.createShareIntent(selectedSession, format)
            context.startActivity(intent)
          }.onFailure {
            onShowMessage("No share target available")
          }
        }
      },
      onSaveFormat = { format ->
        if (selectedSession.segments.isEmpty() && selectedSession.summary.isBlank()) {
          onShowMessage("Transcribe recording before exporting")
        } else {
          pendingExportPayload = studioVm.buildExportContent(selectedSession, format)
          val fileName = studioVm.suggestedExportFileName(selectedSession, format)
          when (format) {
            ExportFormat.TXT -> saveTxtLauncher.launch(fileName)
            ExportFormat.SRT -> saveSrtLauncher.launch(fileName)
            ExportFormat.MD -> saveMdLauncher.launch(fileName)
          }
        }
      },
    )
  } else {
    val importAudioLauncher =
      rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
          studioVm.importAudioFromUri(uri, onFeedback = onShowMessage)
        }
      }
    StudioHomeListView(
      recorderState = recorderState,
      sessions = sessions,
      settings = settings,
      micGranted = micGranted,
      contentPadding = contentPadding,
      onRequestMic = onRequestMic,
      onStartRecording = { studioVm.startRecording() },
      onImportAudio = { importAudioLauncher.launch(arrayOf("audio/*")) },
      onPauseRecording = studioVm::pauseRecording,
      onResumeRecording = studioVm::resumeRecording,
      onBookmarkMoment = studioVm::bookmarkMoment,
      onStopAndSave = studioVm::stopAndSaveRecording,
      onCancelRecording = studioVm::cancelRecording,
      onTranscribe = { session ->
        studioVm.transcribeAndDiarize(
          sessionId = session.id,
          settings = settings,
          onMissingApiKey = onOpenApiKeyDialog,
          onFeedback = onShowMessage,
        )
      },
      onOpenPlayer = { session -> studioVm.openPlayer(session.id, autoPlay = false) },
      onRequestDelete = { session -> pendingDeleteSession = session },
      onRequestRename = { session -> pendingRenameSession = session },
    )
  }

  pendingRenameSession?.let { target ->
    EditTextGlassDialog(
      title = "Rename Recording",
      label = "Title",
      initialValue = target.title,
      confirmLabel = "Save",
      onDismiss = { pendingRenameSession = null },
      onConfirm = { newValue ->
        studioVm.renameRecording(target.id, newValue)
        pendingRenameSession = null
      },
    )
  }

  pendingSpeakerEdit?.let { (targetSession, speakerKey) ->
    val currentLabel = targetSession.resolvedSpeakerLabel(speakerKey)
    EditTextGlassDialog(
      title = "Rename $speakerKey",
      label = "Speaker name",
      initialValue = currentLabel,
      confirmLabel = "Apply to All Turns",
      onDismiss = { pendingSpeakerEdit = null },
      onConfirm = { newName ->
        studioVm.renameSpeaker(targetSession.id, speakerKey, newName)
        pendingSpeakerEdit = null
      },
    )
  }

  pendingDeleteSession?.let { target ->
    DeleteRecordingDialog(
      session = target,
      onDismiss = { pendingDeleteSession = null },
      onConfirmDelete = {
        studioVm.deleteRecording(target.id)
        pendingDeleteSession = null
        onShowMessage("Recording deleted")
      },
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StudioHomeListView(
  recorderState: RoomRecorderState,
  sessions: List<RecordingSession>,
  settings: DictationSettings,
  micGranted: Boolean,
  contentPadding: PaddingValues,
  onRequestMic: () -> Unit,
  onStartRecording: () -> Unit,
  onImportAudio: () -> Unit = {},
  onPauseRecording: () -> Unit,
  onResumeRecording: () -> Unit,
  onBookmarkMoment: () -> Unit,
  onStopAndSave: () -> Unit,
  onCancelRecording: () -> Unit,
  onTranscribe: (RecordingSession) -> Unit,
  onOpenPlayer: (RecordingSession) -> Unit,
  onRequestDelete: (RecordingSession) -> Unit,
  onRequestRename: (RecordingSession) -> Unit,
) {
  val dim = MaterialTheme.dimColors

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = contentPadding,
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item(key = "recorder_hero", contentType = "recorder_hero") {
      RoomRecorderHeroCard(
        recorderState = recorderState,
        micGranted = micGranted,
        providerShortLabel = settings.provider.shortLabel,
        onRequestMic = onRequestMic,
        onStartRecording = onStartRecording,
        onImportAudio = onImportAudio,
        onPauseRecording = onPauseRecording,
        onResumeRecording = onResumeRecording,
        onBookmarkMoment = onBookmarkMoment,
        onStopAndSave = onStopAndSave,
        onCancelRecording = onCancelRecording,
      )
    }

    item(key = "recordings_header", contentType = "recordings_header") {
      Row(
        modifier = Modifier.fillMaxWidth().padding(top = 2.dp, start = 2.dp, end = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = "Saved Recordings",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
          )
          StatusPill(
            text = "${sessions.size}",
            accentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.65f),
            borderColor = dim.cardBorderSubtle,
          )
        }
        Text(
          text = "On-device .m4a",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    if (sessions.isEmpty()) {
      item(key = "empty_recordings", contentType = "empty_recordings") {
        GlassCard(cornerRadius = 20.dp) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Subtitles,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(28.dp),
            )
            Text(
              text = "No room recordings yet",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text =
                "Record a conversation or lecture above, then run BYOK speaker diarization for time-synced lyrics playback and .txt/.srt/.md export.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              textAlign = TextAlign.Center,
            )
          }
        }
      }
    } else {
      items(
        items = sessions,
        key = { it.id },
        contentType = { "recording_session_card" },
      ) { session ->
        RecordingSessionCard(
          session = session,
          providerShortLabel = settings.provider.shortLabel,
          onTranscribe = { onTranscribe(session) },
          onOpenPlayer = { onOpenPlayer(session) },
          onRename = { onRequestRename(session) },
          onDelete = { onRequestDelete(session) },
        )
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RoomRecorderHeroCard(
  recorderState: RoomRecorderState,
  micGranted: Boolean,
  providerShortLabel: String,
  onRequestMic: () -> Unit,
  onStartRecording: () -> Unit,
  onImportAudio: () -> Unit = {},
  onPauseRecording: () -> Unit,
  onResumeRecording: () -> Unit,
  onBookmarkMoment: () -> Unit,
  onStopAndSave: () -> Unit,
  onCancelRecording: () -> Unit,
) {
  val dim = MaterialTheme.dimColors
  val isRecording = recorderState.isRecording
  val isPaused = recorderState.isPaused
  val highlightColor =
    when {
      isRecording && isPaused -> dim.warningAmber
      isRecording -> MaterialTheme.dimColors.accentGoldBright
      else -> dim.accentGold
    }

  GlassCard(
    highlighted = isRecording,
    highlightColor = highlightColor,
    cornerRadius = 22.dp,
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Box(
          modifier =
            Modifier
              .size(40.dp)
              .clip(RoundedCornerShape(13.dp))
              .background(if (isRecording && !isPaused) dim.readyContainer else dim.warningContainer)
              .border(
                width = 1.dp,
                color = if (isRecording && !isPaused) dim.readyBorder else dim.warningBorder,
                shape = RoundedCornerShape(13.dp),
              ),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Rounded.GraphicEq,
            contentDescription = null,
            tint = if (isRecording && !isPaused) MaterialTheme.dimColors.readyGreen else MaterialTheme.dimColors.accentGoldBright,
            modifier = Modifier.size(22.dp),
          )
        }

        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Room Recorder",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text =
              when {
                isRecording && isPaused -> "Paused · Tap Resume or Stop & Save"
                isRecording -> "Capturing room audio in background"
                else -> "44.1 kHz AAC · Local encrypted studio"
              },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        val pillText =
          when {
            isRecording && isPaused -> "PAUSED"
            isRecording -> "LIVE"
            else -> "READY"
          }
        val pillAccent =
          when {
            isRecording && isPaused -> dim.warningAmber
            isRecording -> MaterialTheme.colorScheme.error
            else -> MaterialTheme.dimColors.readyGreen
          }
        val pillContainer =
          when {
            isRecording && isPaused -> dim.warningContainer
            isRecording -> MaterialTheme.colorScheme.error.copy(alpha = 0.18f)
            else -> dim.readyContainer
          }
        val pillBorder =
          when {
            isRecording && isPaused -> dim.warningBorder
            isRecording -> MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
            else -> dim.readyBorder
          }

        StatusPill(
          text = pillText,
          accentColor = pillAccent,
          containerColor = pillContainer,
          borderColor = pillBorder,
          showDot = isRecording,
        )
      }

      // Timer + Live Waveform
      Column(
        modifier =
          Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .border(1.dp, dim.cardBorderSubtle, RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = TranscriptExporter.formatClock(recorderState.elapsedMs),
            style =
              MaterialTheme.typography.headlineMedium.copy(
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum",
              ),
            color = if (isRecording) MaterialTheme.dimColors.accentGoldBright else MaterialTheme.colorScheme.onSurface,
          )
          if (recorderState.bookmarks.isNotEmpty()) {
            StatusPill(
              text = "${recorderState.bookmarks.size} pin${if (recorderState.bookmarks.size == 1) "" else "s"}",
              accentColor = MaterialTheme.dimColors.accentGoldBright,
              containerColor = dim.warningContainer,
              borderColor = dim.warningBorder,
              icon = Icons.Rounded.Bookmark,
            )
          }
        }

        LiveWaveformBars(
          history = recorderState.waveformHistory,
          currentAmplitude = recorderState.amplitude,
          isRecording = isRecording,
          isPaused = isPaused,
        )

        if (recorderState.bookmarks.isNotEmpty()) {
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            recorderState.bookmarks.forEachIndexed { idx, ms ->
              Box(
                modifier =
                  Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
                    .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.40f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
              ) {
                Text(
                  text = "Pin ${idx + 1} · ${TranscriptExporter.formatClock(ms)}",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.dimColors.accentGoldBright,
                )
              }
            }
          }
        }
      }

      if (!isRecording) {
        FlowRow(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Button(
            onClick = { if (micGranted) onStartRecording() else onRequestMic() },
            shape = RoundedCornerShape(18.dp),
            colors =
              ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color(0xFF1D1300),
              ),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Icon(
              imageVector = Icons.Rounded.Mic,
              contentDescription = null,
              modifier = Modifier.size(19.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
              text = if (micGranted) "Start Room Recording" else "Allow Microphone to Record",
              fontWeight = FontWeight.Bold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          OutlinedButton(
            onClick = onImportAudio,
            shape = RoundedCornerShape(18.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 11.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Icon(
              imageVector = Icons.Rounded.AudioFile,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
              text = "Import Pre-Recorded Audio for Diarization",
              fontWeight = FontWeight.SemiBold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
        Text(
          text = "Saves locally first. Transcribe & diarize speakers anytime via $providerShortLabel (BYOK).",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      } else {
        FlowRow(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          FilledTonalButton(
            onClick = { if (isPaused) onResumeRecording() else onPauseRecording() },
            shape = RoundedCornerShape(16.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
          ) {
            Icon(
              imageVector = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(5.dp))
            Text(if (isPaused) "Resume" else "Pause", maxLines = 1)
          }

          OutlinedButton(
            onClick = onBookmarkMoment,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.48f)),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.BookmarkAdd,
              contentDescription = null,
              tint = MaterialTheme.dimColors.accentGoldBright,
              modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(5.dp))
            Text("Pin", color = MaterialTheme.dimColors.accentGoldBright, maxLines = 1)
          }

          Button(
            onClick = onStopAndSave,
            shape = RoundedCornerShape(16.dp),
            colors =
              ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.dimColors.readyGreen,
                contentColor = Color(0xFF042218),
              ),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Stop,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(5.dp))
            Text("Stop & Save", fontWeight = FontWeight.Bold, maxLines = 1)
          }

          IconButton(
            onClick = onCancelRecording,
            modifier = Modifier.size(40.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Close,
              contentDescription = "Discard recording",
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun LiveWaveformBars(
  history: List<Float>,
  currentAmplitude: Float,
  isRecording: Boolean,
  isPaused: Boolean,
) {
  val barCount = 36
  val animatedAmp by
    animateFloatAsState(
      targetValue = if (isRecording && !isPaused) currentAmplitude.coerceIn(0.08f, 1f) else 0.08f,
      animationSpec = tween(durationMillis = 80),
      label = "studio_live_amp",
    )

  val waveInactiveColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f)
  val wavePausedColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.42f)
  val waveHotColor = MaterialTheme.dimColors.accentGoldBright
  val waveActiveColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.78f)
  Canvas(modifier = Modifier.fillMaxWidth().height(42.dp)) {
    val totalGap = (barCount - 1) * 3.dp.toPx()
    val barWidth = ((size.width - totalGap) / barCount).coerceAtLeast(2.dp.toPx())
    val gap = if (barCount > 1) (size.width - barWidth * barCount) / (barCount - 1) else 0f
    val centerY = size.height / 2f
    val minHeight = 5.dp.toPx()
    val maxHeight = size.height * 0.92f

    for (i in 0 until barCount) {
      val sample =
        if (!isRecording) {
          0.10f + 0.06f * ((i % 4) / 3f)
        } else {
          val offset = barCount - history.size
          val raw =
            when {
              i == barCount - 1 -> animatedAmp
              i - offset in history.indices -> history[i - offset]
              else -> 0.08f
            }
          raw.coerceIn(0.08f, 1f)
        }
      val barHeight = minHeight + (maxHeight - minHeight) * sample
      val x = i * (barWidth + gap)
      val y = centerY - barHeight / 2f
      val color =
        when {
          !isRecording -> waveInactiveColor
          isPaused -> wavePausedColor
          i >= barCount - 4 -> waveHotColor
          else -> waveActiveColor
        }
      drawRoundRect(
        color = color,
        topLeft = Offset(x, y),
        size = Size(barWidth, barHeight),
        cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
      )
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecordingSessionCard(
  session: RecordingSession,
  providerShortLabel: String,
  onTranscribe: () -> Unit,
  onOpenPlayer: () -> Unit,
  onRename: () -> Unit,
  onDelete: () -> Unit,
) {
  val dim = MaterialTheme.dimColors
  val dateStr =
    remember(session.createdAtMs) {
      SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date(session.createdAtMs))
    }
  val speakerCount = remember(session.segments) { session.distinctSpeakerKeys().size }
  val isTranscribing = session.status == RecordingStatus.TRANSCRIBING
  val isTranscribed = session.status == RecordingStatus.TRANSCRIBED
  val isError = session.status == RecordingStatus.ERROR

  GlassCard(
    cornerRadius = 18.dp,
    highlighted = isTranscribed,
    highlightColor = if (isTranscribed) dim.readyGreen else dim.accentGold,
    contentPadding = PaddingValues(14.dp),
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Text(
              text = session.title,
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f, fill = false),
            )
            IconButton(
              onClick = onRename,
              modifier = Modifier.size(26.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.Edit,
                contentDescription = "Rename recording",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(14.dp),
              )
            }
          }
          Text(
            text =
              buildString {
                append(dateStr)
                append(" · ")
                append(TranscriptExporter.formatClock(session.durationMs))
                if (speakerCount > 0) {
                  append(" · $speakerCount speaker${if (speakerCount == 1) "" else "s"}")
                }
                if (session.bookmarks.isNotEmpty()) {
                  append(" · ${session.bookmarks.size} pin${if (session.bookmarks.size == 1) "" else "s"}")
                }
              },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        val (statusText, statusAccent, statusContainer, statusBorder) =
          when (session.status) {
            RecordingStatus.READY ->
              Quad("Audio", MaterialTheme.colorScheme.onSurfaceVariant, MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f), dim.cardBorderSubtle)
            RecordingStatus.TRANSCRIBING ->
              Quad("Diarizing", MaterialTheme.dimColors.accentGoldBright, dim.warningContainer, dim.warningBorder)
            RecordingStatus.TRANSCRIBED ->
              Quad("Synced", MaterialTheme.dimColors.readyGreen, dim.readyContainer, dim.readyBorder)
            RecordingStatus.ERROR ->
              Quad("Error", MaterialTheme.colorScheme.error, MaterialTheme.colorScheme.error.copy(alpha = 0.16f), MaterialTheme.colorScheme.error.copy(alpha = 0.45f))
          }
        StatusPill(
          text = statusText,
          accentColor = statusAccent,
          containerColor = statusContainer,
          borderColor = statusBorder,
          showDot = isTranscribed || isTranscribing,
        )
      }

      if (session.summary.isNotBlank()) {
        Text(
          text = session.summary,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      } else if (isError && !session.errorMessage.isNullOrBlank()) {
        Text(
          text = session.errorMessage,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.error,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }

      FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Button(
          onClick = onTranscribe,
          enabled = !isTranscribing,
          shape = RoundedCornerShape(14.dp),
          colors =
            ButtonDefaults.buttonColors(
              containerColor =
                if (isTranscribed) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.primary,
              contentColor =
                if (isTranscribed) MaterialTheme.colorScheme.onSurface else Color(0xFF1D1300),
            ),
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        ) {
          if (isTranscribing) {
            CircularProgressIndicator(
              modifier = Modifier.size(14.dp),
              strokeWidth = 2.dp,
              color = MaterialTheme.dimColors.accentGoldBright,
            )
            Spacer(Modifier.width(6.dp))
            Text("Diarizing ($providerShortLabel)...", maxLines = 1)
          } else {
            Icon(
              imageVector = Icons.Rounded.GraphicEq,
              contentDescription = null,
              modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
              text = if (isTranscribed) "Re-transcribe" else "Transcribe & Diarize (BYOK)",
              fontWeight = FontWeight.SemiBold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        FilledTonalButton(
          onClick = onOpenPlayer,
          shape = RoundedCornerShape(14.dp),
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        ) {
          Icon(
            imageVector = if (isTranscribed) Icons.Rounded.Subtitles else Icons.Rounded.PlayArrow,
            contentDescription = null,
            modifier = Modifier.size(17.dp),
          )
          Spacer(Modifier.width(5.dp))
          Text(
            text = if (isTranscribed) "Synced Player" else "Play Audio",
            maxLines = 1,
          )
        }

        IconButton(
          onClick = onDelete,
          enabled = !isTranscribing,
          modifier = Modifier.size(38.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.DeleteOutline,
            contentDescription = "Delete recording",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SyncedLyricsPlayerView(
  session: RecordingSession,
  playbackState: RoomPlaybackState,
  autoScroll: Boolean,
  seekJumpSignal: Int,
  settings: DictationSettings,
  contentPadding: PaddingValues,
  onBack: () -> Unit,
  onEditTitle: () -> Unit,
  onEditSpeaker: (String) -> Unit,
  onAddBookmark: () -> Unit,
  onTranscribe: () -> Unit,
  onTogglePlayPause: () -> Unit,
  onSeekTo: (Long) -> Unit,
  onSeekBack10: () -> Unit,
  onSeekForward10: () -> Unit,
  onCycleSpeed: () -> Unit,
  onToggleAutoScroll: () -> Unit,
  onTapSegment: (TranscriptSegment) -> Unit,
  isGeneratingMinutes: Boolean = false,
  onGenerateMeetingMinutes: () -> Unit = {},
  onCopyTranscript: () -> Unit,
  onShareFormat: (ExportFormat) -> Unit,
  onSaveFormat: (ExportFormat) -> Unit,
) {
  val dim = MaterialTheme.dimColors
  val speakerKeys = remember(session.segments) { session.distinctSpeakerKeys() }
  val activeIndex =
    remember(session.segments, playbackState.positionMs) {
      TranscriptExporter.findActiveSegmentIndex(session.segments, playbackState.positionMs)
    }
  val listState = rememberLazyListState()
  var summaryExpanded by remember(session.id) { mutableStateOf(false) }

  LaunchedEffect(activeIndex, autoScroll, seekJumpSignal) {
    if (autoScroll && activeIndex >= 0 && activeIndex < session.segments.size) {
      listState.animateScrollToItem(index = activeIndex)
    }
  }

  Column(
    modifier = Modifier.fillMaxSize().padding(contentPadding),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    // Player Header Card
    GlassCard(
      cornerRadius = 18.dp,
      contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
    ) {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          IconButton(
            onClick = onBack,
            modifier = Modifier.size(34.dp),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = "Back to recordings",
              tint = MaterialTheme.colorScheme.onSurface,
            )
          }

          Row(
            modifier = Modifier.weight(1f).clickable(onClick = onEditTitle),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text(
              text = session.title,
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f, fill = false),
            )
            Icon(
              imageVector = Icons.Rounded.Edit,
              contentDescription = "Edit title",
              tint = MaterialTheme.dimColors.accentGoldBright,
              modifier = Modifier.size(15.dp),
            )
          }

          IconButton(
            onClick = onAddBookmark,
            modifier = Modifier.size(30.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.BookmarkAdd,
              contentDescription = "Pin current timestamp",
              tint = MaterialTheme.dimColors.accentGoldBright,
              modifier = Modifier.size(18.dp),
            )
          }

          if (session.summary.isNotBlank()) {
            Row(
              modifier =
                Modifier
                  .clip(RoundedCornerShape(50))
                  .background(dim.warningContainer)
                  .border(1.dp, dim.warningBorder, RoundedCornerShape(50))
                  .clickable { summaryExpanded = !summaryExpanded }
                  .padding(horizontal = 9.dp, vertical = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
              Text(
                text = "Summary",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.dimColors.accentGoldBright,
              )
              Icon(
                imageVector =
                  if (summaryExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = null,
                tint = MaterialTheme.dimColors.accentGoldBright,
                modifier = Modifier.size(14.dp),
              )
            }
          }
        }

        if (speakerKeys.isNotEmpty()) {
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            speakerKeys.forEachIndexed { idx, key ->
              val color = SPEAKER_PALETTE[idx % SPEAKER_PALETTE.size]
              val label = session.resolvedSpeakerLabel(key)
              Row(
                modifier =
                  Modifier
                    .clip(RoundedCornerShape(50))
                    .background(color.copy(alpha = 0.14f))
                    .border(1.dp, color.copy(alpha = 0.45f), RoundedCornerShape(50))
                    .clickable { onEditSpeaker(key) }
                    .padding(horizontal = 9.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
              ) {
                Box(modifier = Modifier.width(3.dp).height(11.dp).clip(RoundedCornerShape(2.dp)).background(color))
                Text(
                  text = label,
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = FontWeight.SemiBold,
                  color = MaterialTheme.colorScheme.onSurface,
                  maxLines = 1,
                )
                Icon(
                  imageVector = Icons.Rounded.Edit,
                  contentDescription = "Rename $label",
                  tint = color,
                  modifier = Modifier.size(11.dp),
                )
              }
            }
          }
        }

        AnimatedVisibility(visible = summaryExpanded && session.summary.isNotBlank()) {
          Column(
            modifier =
              Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .border(1.dp, dim.cardBorderSubtle, RoundedCornerShape(12.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Text(
              text = "AI Summary",
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.dimColors.accentGoldBright,
            )
            Text(
              text = session.summary,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
        }

        if (session.bookmarks.isNotEmpty()) {
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            session.bookmarks.forEachIndexed { idx, pinMs ->
              Row(
                modifier =
                  Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.72f))
                    .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                    .clickable { onSeekTo(pinMs) }
                    .padding(horizontal = 8.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Bookmark,
                  contentDescription = null,
                  tint = MaterialTheme.dimColors.accentGoldBright,
                  modifier = Modifier.size(12.dp),
                )
                Text(
                  text = "Pin ${idx + 1} · ${TranscriptExporter.formatClock(pinMs)}",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.dimColors.accentGoldBright,
                )
              }
            }
          }
        }
      }
    }

    // Lyrics-Style Synced Transcript LazyColumn
    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
      if (session.segments.isEmpty()) {
        GlassCard(
          modifier = Modifier.align(Alignment.Center),
          cornerRadius = 20.dp,
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            if (session.status == RecordingStatus.TRANSCRIBING) {
              CircularProgressIndicator(
                color = MaterialTheme.colorScheme.primary,
                strokeWidth = 2.5.dp,
                modifier = Modifier.size(30.dp),
              )
              Text(
                text = "Transcribing & diarizing with ${settings.provider.shortLabel}...",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
              )
            } else {
              Text(
                text =
                  if (session.status == RecordingStatus.ERROR) {
                    session.errorMessage ?: "Transcription failed."
                  } else {
                    "No diarized transcript yet. Run BYOK transcription to unlock time-synced lyrics & speaker turns."
                  },
                style = MaterialTheme.typography.bodySmall,
                color =
                  if (session.status == RecordingStatus.ERROR) MaterialTheme.colorScheme.error
                  else MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
              )
              Button(
                onClick = onTranscribe,
                shape = RoundedCornerShape(16.dp),
                colors =
                  ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = Color(0xFF1D1300),
                  ),
              ) {
                Icon(
                  imageVector = Icons.Rounded.GraphicEq,
                  contentDescription = null,
                  modifier = Modifier.size(17.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text("Transcribe & Diarize (BYOK)", fontWeight = FontWeight.Bold)
              }
            }
          }
        }
      } else {
        LazyColumn(
          state = listState,
          modifier = Modifier.fillMaxSize(),
          contentPadding = PaddingValues(vertical = 4.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          itemsIndexed(
            items = session.segments,
            key = { _, seg -> seg.id },
            contentType = { _, _ -> "synced_transcript_turn" },
          ) { index, segment ->
            val isActive = index == activeIndex
            val isPast = activeIndex >= 0 && index < activeIndex
            val speakerIndex = speakerKeys.indexOf(segment.speakerKey).coerceAtLeast(0)
            val speakerColor = SPEAKER_PALETTE[speakerIndex % SPEAKER_PALETTE.size]
            val speakerName = TranscriptExporter.resolveSpeakerLabel(segment, session.speakerAliases)
            val hasBookmark =
              session.bookmarks.any { pin -> pin in segment.startMs..maxOf(segment.endMs, segment.startMs) }
            val onRowClick = remember(segment.id, onTapSegment) { { onTapSegment(segment) } }

            SyncedTranscriptRow(
              segment = segment,
              speakerName = speakerName,
              speakerColor = speakerColor,
              isActive = isActive,
              isPast = isPast,
              hasBookmark = hasBookmark,
              onClick = onRowClick,
            )
          }
        }
      }
    }

    // Audio Player Deck + Export Bar
    PlayerDeckAndExportCard(
      session = session,
      playbackState = playbackState,
      autoScroll = autoScroll,
      onTogglePlayPause = onTogglePlayPause,
      onSeekTo = onSeekTo,
      onSeekBack10 = onSeekBack10,
      onSeekForward10 = onSeekForward10,
      onCycleSpeed = onCycleSpeed,
      onToggleAutoScroll = onToggleAutoScroll,
      isGeneratingMinutes = isGeneratingMinutes,
      onGenerateMeetingMinutes = onGenerateMeetingMinutes,
      onCopyTranscript = onCopyTranscript,
      onShareFormat = onShareFormat,
      onSaveFormat = onSaveFormat,
    )
  }
}

@Composable
private fun SyncedTranscriptRow(
  segment: TranscriptSegment,
  speakerName: String,
  speakerColor: Color,
  isActive: Boolean,
  isPast: Boolean,
  hasBookmark: Boolean,
  onClick: () -> Unit,
) {
  val dim = MaterialTheme.dimColors
  GlassRowContainer(
    selected = isActive,
    cornerRadius = 16.dp,
    onClick = onClick,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier.weight(1f),
        ) {
          Box(
            modifier =
              Modifier
                .width(3.dp)
                .height(12.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(if (isActive) speakerColor else speakerColor.copy(alpha = 0.65f)),
          )
          Text(
            text = speakerName,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold,
            color = if (isActive) speakerColor else speakerColor.copy(alpha = 0.78f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          if (hasBookmark) {
            Icon(
              imageVector = Icons.Rounded.Bookmark,
              contentDescription = "Bookmarked moment",
              tint = MaterialTheme.dimColors.accentGoldBright,
              modifier = Modifier.size(13.dp),
            )
          }
        }

        Box(
          modifier =
            Modifier
              .clip(RoundedCornerShape(8.dp))
              .background(
                if (isActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
                else MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.6f),
              )
              .border(
                width = 0.75.dp,
                color = if (isActive) MaterialTheme.dimColors.accentGoldBright.copy(alpha = 0.55f) else dim.cardBorderSubtle,
                shape = RoundedCornerShape(8.dp),
              )
              .padding(horizontal = 7.dp, vertical = 2.dp),
        ) {
          Text(
            text = TranscriptExporter.formatClock(segment.startMs),
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            color = if (isActive) MaterialTheme.dimColors.accentGoldBright else MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      Text(
        text = segment.text,
        style =
          if (isActive) {
            MaterialTheme.typography.bodyLarge.copy(
              fontSize = 16.sp,
              lineHeight = 22.sp,
              fontWeight = FontWeight.SemiBold,
            )
          } else {
            MaterialTheme.typography.bodyMedium.copy(
              fontSize = 14.5.sp,
              lineHeight = 20.sp,
            )
          },
        color =
          when {
            isActive -> MaterialTheme.colorScheme.onSurface
            isPast -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.58f)
            else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.76f)
          },
      )
    }
  }
}

@Composable
private fun PlayerDeckAndExportCard(
  session: RecordingSession,
  playbackState: RoomPlaybackState,
  autoScroll: Boolean,
  onTogglePlayPause: () -> Unit,
  onSeekTo: (Long) -> Unit,
  onSeekBack10: () -> Unit,
  onSeekForward10: () -> Unit,
  onCycleSpeed: () -> Unit,
  onToggleAutoScroll: () -> Unit,
  isGeneratingMinutes: Boolean = false,
  onGenerateMeetingMinutes: () -> Unit = {},
  onCopyTranscript: () -> Unit,
  onShareFormat: (ExportFormat) -> Unit,
  onSaveFormat: (ExportFormat) -> Unit,
) {
  val dim = MaterialTheme.dimColors
  val totalDurationMs =
    maxOf(playbackState.durationMs, session.durationMs, 1L)
  var isDragging by remember { mutableStateOf(false) }
  var dragPositionMs by remember { mutableFloatStateOf(0f) }
  val sliderPos =
    if (isDragging) dragPositionMs
    else playbackState.positionMs.coerceIn(0L, totalDurationMs).toFloat()

  var shareMenuOpen by remember { mutableStateOf(false) }
  var saveMenuOpen by remember { mutableStateOf(false) }

  GlassCard(
    cornerRadius = 20.dp,
    highlighted = playbackState.isPlaying,
    highlightColor = MaterialTheme.colorScheme.primary,
    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
      if (!playbackState.errorMessage.isNullOrBlank()) {
        Text(
          text = playbackState.errorMessage,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.error,
        )
      }

      // Scrubber + MM:SS / MM:SS
      Slider(
        value = sliderPos,
        onValueChange = { next ->
          isDragging = true
          dragPositionMs = next
        },
        onValueChangeFinished = {
          isDragging = false
          onSeekTo(dragPositionMs.roundToLong())
        },
        valueRange = 0f..totalDurationMs.toFloat(),
        colors =
          SliderDefaults.colors(
            thumbColor = MaterialTheme.dimColors.accentGoldBright,
            activeTrackColor = MaterialTheme.colorScheme.primary,
            inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
          ),
        modifier = Modifier.fillMaxWidth().height(26.dp),
      )

      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = TranscriptExporter.formatClock(sliderPos.roundToLong()),
          style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
          color = MaterialTheme.dimColors.accentGoldBright,
        )
        Text(
          text = TranscriptExporter.formatClock(totalDurationMs),
          style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      // Main transport controls fitting 360dp cleanly
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        // Speed pill (1x / 1.25x / 1.5x / 2x)
        val speedText =
          when {
            playbackState.speed == 1.0f -> "1x"
            playbackState.speed == 2.0f -> "2x"
            else -> "${playbackState.speed}x"
          }
        Box(
          modifier =
            Modifier
              .clip(RoundedCornerShape(12.dp))
              .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.78f))
              .border(1.dp, dim.cardBorderSubtle, RoundedCornerShape(12.dp))
              .clickable(onClick = onCycleSpeed)
              .padding(horizontal = 10.dp, vertical = 7.dp),
        ) {
          Text(
            text = speedText,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.dimColors.accentGoldBright,
            maxLines = 1,
          )
        }

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          IconButton(
            onClick = onSeekBack10,
            modifier = Modifier.size(40.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Replay10,
              contentDescription = "Rewind 10 seconds",
              tint = MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.size(26.dp),
            )
          }

          Box(
            modifier =
              Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(
                  Brush.linearGradient(listOf(MaterialTheme.dimColors.accentGoldBright, MaterialTheme.colorScheme.primary)),
                )
                .clickable(onClick = onTogglePlayPause),
            contentAlignment = Alignment.Center,
          ) {
            if (playbackState.isPreparing) {
              CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.2.dp,
                color = Color(0xFF1D1300),
              )
            } else {
              Icon(
                imageVector =
                  if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (playbackState.isPlaying) "Pause" else "Play",
                tint = Color(0xFF1D1300),
                modifier = Modifier.size(28.dp),
              )
            }
          }

          IconButton(
            onClick = onSeekForward10,
            modifier = Modifier.size(40.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Forward10,
              contentDescription = "Forward 10 seconds",
              tint = MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.size(26.dp),
            )
          }
        }

        // Auto-Scroll Sync Pill
        Row(
          modifier =
            Modifier
              .clip(RoundedCornerShape(12.dp))
              .background(
                if (autoScroll) dim.warningContainer
                else MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.65f),
              )
              .border(
                width = 1.dp,
                color = if (autoScroll) dim.warningBorder else dim.cardBorderSubtle,
                shape = RoundedCornerShape(12.dp),
              )
              .clickable(onClick = onToggleAutoScroll)
              .padding(horizontal = 9.dp, vertical = 7.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.Sync,
            contentDescription = "Toggle auto-scroll sync",
            tint = if (autoScroll) MaterialTheme.dimColors.accentGoldBright else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(15.dp),
          )
          Text(
            text = "Sync",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = if (autoScroll) MaterialTheme.dimColors.accentGoldBright else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
          )
        }
      }

      HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

      // Export Bar: Copy | Share | Save As (.txt, .srt, .md)
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        ExportActionPill(
          icon = Icons.Rounded.ContentCopy,
          label = "Copy",
          onClick = onCopyTranscript,
          modifier = Modifier.weight(1f),
        )

        Box(modifier = Modifier.weight(1f)) {
          ExportActionPill(
            icon = Icons.Rounded.Share,
            label = "Share",
            onClick = { shareMenuOpen = true },
            modifier = Modifier.fillMaxWidth(),
          )
          FormatDropdownMenu(
            expanded = shareMenuOpen,
            onDismiss = { shareMenuOpen = false },
            onSelect = { fmt ->
              shareMenuOpen = false
              onShareFormat(fmt)
            },
          )
        }

        Box(modifier = Modifier.weight(1f)) {
          ExportActionPill(
            icon = Icons.Rounded.SaveAlt,
            label = "Save As",
            onClick = { saveMenuOpen = true },
            modifier = Modifier.fillMaxWidth(),
          )
          FormatDropdownMenu(
            expanded = saveMenuOpen,
            onDismiss = { saveMenuOpen = false },
            onSelect = { fmt ->
              saveMenuOpen = false
              onSaveFormat(fmt)
            },
          )
        }
      }
      // One-Tap Meeting Minutes -> Notes
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.dimColors.accentGold.copy(alpha = 0.16f))
            .border(1.dp, MaterialTheme.dimColors.accentGold, RoundedCornerShape(12.dp))
            .clickable(enabled = !isGeneratingMinutes) { onGenerateMeetingMinutes() }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        if (isGeneratingMinutes) {
          CircularProgressIndicator(
            modifier = Modifier.size(16.dp),
            strokeWidth = 2.dp,
            color = MaterialTheme.dimColors.accentGoldBright,
          )
          Spacer(Modifier.width(8.dp))
          Text(
            text = "Generating Meeting Minutes...",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.dimColors.accentGoldBright,
          )
        } else {
          Icon(
            imageVector = Icons.Rounded.EditNote,
            contentDescription = null,
            tint = MaterialTheme.dimColors.accentGoldBright,
            modifier = Modifier.size(18.dp),
          )
          Spacer(Modifier.width(8.dp))
          Text(
            text = "Meeting Minutes → Notes",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.dimColors.accentGoldBright,
          )
        }
      }
    }
  }
}

@Composable
private fun ExportActionPill(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  label: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val dim = MaterialTheme.dimColors
  Row(
    modifier =
      modifier
        .clip(RoundedCornerShape(12.dp))
        .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.65f))
        .border(1.dp, dim.cardBorderSubtle, RoundedCornerShape(12.dp))
        .clickable(onClick = onClick)
        .padding(horizontal = 8.dp, vertical = 7.dp),
    horizontalArrangement = Arrangement.Center,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(
      imageVector = icon,
      contentDescription = label,
      tint = MaterialTheme.dimColors.accentGoldBright,
      modifier = Modifier.size(15.dp),
    )
    Spacer(Modifier.width(5.dp))
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      fontWeight = FontWeight.SemiBold,
      color = MaterialTheme.colorScheme.onSurface,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
private fun FormatDropdownMenu(
  expanded: Boolean,
  onDismiss: () -> Unit,
  onSelect: (ExportFormat) -> Unit,
) {
  val dim = MaterialTheme.dimColors
  DropdownMenu(
    expanded = expanded,
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
    shape = RoundedCornerShape(16.dp),
    border = BorderStroke(1.dp, dim.cardBorderSubtle),
  ) {
    val itemColors =
      MenuDefaults.itemColors(
        textColor = MaterialTheme.colorScheme.onSurface,
      )
    ExportFormat.entries.forEach { fmt ->
      DropdownMenuItem(
        text = { Text(fmt.label) },
        colors = itemColors,
        onClick = { onSelect(fmt) },
      )
    }
  }
}

@Composable
private fun EditTextGlassDialog(
  title: String,
  label: String,
  initialValue: String,
  confirmLabel: String,
  onDismiss: () -> Unit,
  onConfirm: (String) -> Unit,
) {
  var draft by remember(initialValue) { mutableStateOf(initialValue) }
  Dialog(onDismissRequest = onDismiss) {
    GlassDialogSurface(modifier = Modifier.fillMaxWidth(), cornerRadius = 24.dp) {
      Column(
        modifier = Modifier.padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface,
        )
        OutlinedTextField(
          value = draft,
          onValueChange = { draft = it },
          label = { Text(label) },
          singleLine = true,
          shape = RoundedCornerShape(14.dp),
          colors =
            OutlinedTextFieldDefaults.colors(
              focusedBorderColor = MaterialTheme.colorScheme.primary,
              unfocusedBorderColor = Color.White.copy(alpha = 0.2f),
              focusedTextColor = MaterialTheme.colorScheme.onSurface,
              unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
              cursorColor = MaterialTheme.dimColors.accentGoldBright,
            ),
          modifier = Modifier.fillMaxWidth(),
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.End,
        ) {
          TextButton(onClick = onDismiss) {
            Text("Cancel")
          }
          Spacer(Modifier.width(8.dp))
          Button(
            onClick = { onConfirm(draft) },
            enabled = draft.isNotBlank(),
            shape = RoundedCornerShape(14.dp),
            colors =
              ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color(0xFF1D1300),
              ),
          ) {
            Text(confirmLabel, fontWeight = FontWeight.SemiBold)
          }
        }
      }
    }
  }
}

@Composable
private fun DeleteRecordingDialog(
  session: RecordingSession,
  onDismiss: () -> Unit,
  onConfirmDelete: () -> Unit,
) {
  Dialog(onDismissRequest = onDismiss) {
    GlassDialogSurface(modifier = Modifier.fillMaxWidth(), cornerRadius = 24.dp) {
      Column(
        modifier = Modifier.padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text(
          text = "Delete Recording?",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text =
            "\"${session.title}\" and its encrypted transcript will be permanently removed from your device.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.End,
        ) {
          TextButton(onClick = onDismiss) {
            Text("Cancel")
          }
          Spacer(Modifier.width(8.dp))
          Button(
            onClick = onConfirmDelete,
            shape = RoundedCornerShape(14.dp),
            colors =
              ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.error,
                contentColor = Color(0xFF2E040B),
              ),
          ) {
            Text("Delete", fontWeight = FontWeight.Bold)
          }
        }
      }
    }
  }
}

private data class Quad<A, B, C, D>(
  val first: A,
  val second: B,
  val third: C,
  val fourth: D,
)
