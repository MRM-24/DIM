package com.dim.android.ui.main

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Spellcheck
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.dim.android.ui.theme.GlassDialogSurface
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.dim.android.data.ContextToneMode
import com.dim.android.data.DictationEntry
import com.dim.android.data.DictationProvider
import com.dim.android.data.DictationSettings
import com.dim.android.service.DictationPhase
import com.dim.android.service.DictationUiState
import com.dim.android.ui.theme.GlassCard
import com.dim.android.ui.theme.PulsingMicTestButton
import com.dim.android.ui.theme.SetupStatusChip
import com.dim.android.ui.theme.StatusPill
import com.dim.android.ui.theme.dimColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeTab(
  settings: DictationSettings,
  permissions: PermissionSnapshot,
  accessibilityConnected: Boolean,
  history: List<DictationEntry>,
  testState: DictationUiState,
  testOutput: String,
  reformattingId: Long?,
  onSetToneMode: (ContextToneMode) -> Unit,
  onSetDiarizeSpeakers: (Boolean) -> Unit,
  onOpenApiKeyDialog: () -> Unit,
  onOpenApiKeyGuide: (DictationProvider) -> Unit,
  onRequestMic: () -> Unit,
  onOpenOverlaySettings: () -> Unit,
  onOpenAccessibilitySettings: () -> Unit,
  onOpenBatterySettings: () -> Unit,
  onOpenImeSettings: () -> Unit,
  onOpenRestrictedHelp: () -> Unit,
  onToggleTestMic: () -> Unit,
  onToggleTestMute: () -> Unit,
  onCancelTestMic: () -> Unit,
  onClearTestOutput: () -> Unit,
  onCopyText: (String) -> Unit,
  onDeleteEntry: (Long) -> Unit,
  onReformatEntry: (DictationEntry, ContextToneMode) -> Unit,
  onUndoReformatEntry: (Long) -> Unit,
  onSaveToNotes: (String) -> Unit = {},
  onUpsertBanglishOverride: (String, String) -> Unit = { _, _ -> },
  onRemoveBanglishOverride: (String) -> Unit = {},
  contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
) {
  var searchQuery by remember { mutableStateOf("") }
  var teachBanglishText by remember { mutableStateOf<String?>(null) }
  val filtered =
    remember(history, searchQuery) {
      if (searchQuery.isBlank()) {
        history
      } else {
        history.filter { it.text.contains(searchQuery.trim(), ignoreCase = true) }
      }
    }

  val dim = MaterialTheme.dimColors
  val hasKey = settings.activeApiKey().isNotBlank()
  val a11yDisconnected = permissions.accessibilityEnabled && !accessibilityConnected
  val a11yReady = accessibilityConnected
  val allReady = hasKey && permissions.micGranted && a11yReady
  val coreReadyCount = listOf(hasKey, permissions.micGranted, a11yReady).count { it }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = contentPadding,
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item(key = "setup_card") {
      var expandWhenReady by remember { mutableStateOf(false) }
      var showOptionalSetup by remember { mutableStateOf(false) }
      val optionalReadyCount =
        listOf(permissions.batteryUnrestricted, permissions.imeEnabled, permissions.overlayGranted)
          .count { it }

      GlassCard(
        highlighted = allReady,
        highlightColor = if (allReady) dim.readyGreen else dim.accentGold,
        contentPadding = PaddingValues(16.dp),
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          // Header row
          Row(
            modifier =
              Modifier
                .fillMaxWidth()
                .then(
                  if (allReady) {
                    Modifier.clickable { expandWhenReady = !expandWhenReady }
                  } else {
                    Modifier
                  },
                ),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
              modifier = Modifier.weight(1f),
            ) {
              val iconContainerColor =
                if (allReady) dim.readyContainer else dim.warningContainer
              val iconTint = if (allReady) dim.readyGreen else dim.warningAmber
              Box(
                modifier =
                  Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(iconContainerColor),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector =
                    if (allReady) Icons.Rounded.VerifiedUser else Icons.Rounded.Tune,
                  contentDescription = null,
                  tint = iconTint,
                  modifier = Modifier.size(20.dp),
                )
              }
              Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                  text = if (allReady) "Ready to Dictate" else "Quick Setup",
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text =
                    if (allReady) {
                      "All 3 core steps active · Tap any text box"
                    } else {
                      "$coreReadyCount of 3 core steps completed"
                    },
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }

            if (allReady) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Text(
                  text = if (expandWhenReady) "Hide" else "Manage",
                  style = MaterialTheme.typography.labelMedium,
                  fontWeight = FontWeight.SemiBold,
                  color = dim.readyGreen,
                )
                Icon(
                  imageVector =
                    if (expandWhenReady) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                  contentDescription = null,
                  tint = dim.readyGreen,
                  modifier = Modifier.size(18.dp),
                )
              }
            } else {
              StatusPill(
                text = "$coreReadyCount / 3",
                accentColor = dim.warningAmber,
                containerColor = dim.warningContainer,
                borderColor = dim.warningBorder,
              )
            }
          }

          if (!allReady) {
            LinearProgressIndicator(
              progress = { (coreReadyCount / 3f).coerceIn(0f, 1f) },
              modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape),
              color = MaterialTheme.colorScheme.primary,
              trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            )
          }

          AnimatedVisibility(visible = !allReady || expandWhenReady) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              // Unified grouped checklist for the 3 core steps
              Column(
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                      if (dim.isGlass) Color(0x66161C2B)
                      else MaterialTheme.colorScheme.surfaceContainerLow,
                    )
                    .border(0.75.dp, dim.cardBorderSubtle, RoundedCornerShape(16.dp)),
              ) {
                SetupChecklistRow(
                  title = "${settings.provider.shortLabel} API Key",
                  subtitle =
                    if (hasKey) "Connected & encrypted on-device"
                    else "Required for live voice transcription",
                  ready = hasKey,
                  actionLabel = if (hasKey) "Edit" else "Set up",
                  helperLabel = if (!hasKey) "Get a free key →" else null,
                  onHelperClick = { onOpenApiKeyGuide(settings.provider) },
                  onClick = onOpenApiKeyDialog,
                )
                HorizontalDivider(
                  modifier = Modifier.padding(horizontal = 14.dp),
                  color = dim.cardBorderSubtle,
                )
                SetupChecklistRow(
                  title = "Microphone",
                  subtitle =
                    if (permissions.micGranted) "Permission granted"
                    else "Used only while actively dictating",
                  ready = permissions.micGranted,
                  actionLabel = if (permissions.micGranted) "Done" else "Allow",
                  onClick = onRequestMic,
                )
                HorizontalDivider(
                  modifier = Modifier.padding(horizontal = 14.dp),
                  color = dim.cardBorderSubtle,
                )
                SetupChecklistRow(
                  title = "Text-Box Detector",
                  subtitle =
                    when {
                      a11yReady -> "Accessibility service connected"
                      a11yDisconnected -> "Enabled in Android, but disconnected: toggle Off and On"
                      else -> "Shows floating mic on focused text fields"
                    },
                  ready = a11yReady,
                  actionLabel =
                    when {
                      a11yReady -> "Active"
                      a11yDisconnected -> "Reconnect"
                      else -> "Enable"
                    },
                  helperLabel = if (!a11yReady) "Android 13+ restricted help →" else null,
                  onHelperClick = onOpenRestrictedHelp,
                  onClick = onOpenAccessibilitySettings,
                )
              }

              // Collapsible Optional Enhancements row
              Column(
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                      if (dim.isGlass) Color(0x44161C2B)
                      else MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.7f),
                    )
                    .border(0.75.dp, dim.cardBorderSubtle, RoundedCornerShape(14.dp)),
              ) {
                Row(
                  modifier =
                    Modifier
                      .fillMaxWidth()
                      .clickable { showOptionalSetup = !showOptionalSetup }
                      .padding(horizontal = 14.dp, vertical = 10.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(
                    text = "Optional enhancements ($optionalReadyCount/3)",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  Icon(
                    imageVector =
                      if (showOptionalSetup) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                  )
                }

                AnimatedVisibility(visible = showOptionalSetup) {
                  Column {
                    HorizontalDivider(color = dim.cardBorderSubtle)
                    SetupChecklistRow(
                      title = "Unrestricted Battery",
                      subtitle = "Prevents OEM background sleep",
                      ready = permissions.batteryUnrestricted,
                      actionLabel = if (permissions.batteryUnrestricted) "Done" else "Set",
                      onClick = onOpenBatterySettings,
                    )
                    HorizontalDivider(
                      modifier = Modifier.padding(horizontal = 14.dp),
                      color = dim.cardBorderSubtle,
                    )
                    SetupChecklistRow(
                      title = "DIM Voice Keyboard",
                      subtitle = "Dedicated speech keyboard switcher",
                      ready = permissions.imeEnabled,
                      actionLabel = if (permissions.imeEnabled) "Active" else "Enable",
                      onClick = onOpenImeSettings,
                    )
                    HorizontalDivider(
                      modifier = Modifier.padding(horizontal = 14.dp),
                      color = dim.cardBorderSubtle,
                    )
                    SetupChecklistRow(
                      title = "Overlay Fallback",
                      subtitle = "Optional when Accessibility is enabled",
                      ready = permissions.overlayGranted,
                      actionLabel = if (permissions.overlayGranted) "Done" else "Allow",
                      onClick = onOpenOverlaySettings,
                    )
                  }
                }
              }
            }
          }
        }
      }
    }

    item(key = "quick_test") {
      val isActive =
        testState.phase == DictationPhase.LISTENING ||
          testState.phase == DictationPhase.MUTED
      val isMuted = testState.phase == DictationPhase.MUTED
      val isFinalizing = testState.phase == DictationPhase.FINALIZING

      GlassCard(
        highlighted = isActive,
        highlightColor = if (isMuted) dim.warningAmber else dim.readyGreen,
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier.weight(1f).padding(end = 8.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.GraphicEq,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
              )
              Text(
                text = "Quick Mic Test",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            StatusPill(
              text = "${settings.provider.shortLabel} • ${settings.transcriptionMode.name}",
              accentColor = MaterialTheme.colorScheme.primary,
              containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
              borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
            )
          }

          if (isActive || isFinalizing) {
            val meterWidth by
              animateFloatAsState(
                targetValue =
                  if (testState.phase == DictationPhase.LISTENING) {
                    testState.audioLevel.coerceIn(0.06f, 1f)
                  } else {
                    0.06f
                  },
                animationSpec = tween(durationMillis = 120),
                label = "caption_audio_meter",
              )
            Column(
              modifier =
                Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(16.dp))
                  .background(
                    if (dim.isGlass) Color(0x80090C14)
                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                  )
                  .border(1.dp, dim.cardBorderSubtle, RoundedCornerShape(16.dp))
                  .padding(12.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  val dotColor =
                    when (testState.phase) {
                      DictationPhase.MUTED -> dim.warningAmber
                      DictationPhase.FINALIZING -> MaterialTheme.colorScheme.secondary
                      else -> dim.readyGreen
                    }
                  Box(modifier = Modifier.width(3.dp).height(11.dp).clip(RoundedCornerShape(2.dp)).background(dotColor))
                  Text(
                    text =
                      when (testState.phase) {
                        DictationPhase.MUTED -> "MUTED"
                        DictationPhase.FINALIZING -> "FINALIZING"
                        else -> "LIVE"
                      },
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = dotColor,
                  )
                }
                if (testState.phase == DictationPhase.LISTENING) {
                  Box(
                    modifier =
                      Modifier
                        .width(86.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                  ) {
                    Box(
                      modifier =
                        Modifier
                          .fillMaxWidth(meterWidth)
                          .fillMaxHeight()
                          .clip(CircleShape)
                          .background(dim.readyGreen),
                    )
                  }
                }
              }

              Text(
                text =
                  when (testState.phase) {
                    DictationPhase.MUTED -> testState.liveCaption.ifBlank { "Muted..." }
                    DictationPhase.FINALIZING -> testState.statusMessage.ifBlank { "Finalizing..." }
                    else ->
                      testState.liveCaption.ifBlank {
                        if (settings.diarizeSpeakers) "Listening for multi-speaker dialogue..."
                        else "Listening... speak now"
                      }
                  },
                style = MaterialTheme.typography.bodyMedium,
              )
            }
          }

          if (testState.statusMessage.isNotBlank() && !isActive && !isFinalizing) {
            Text(
              text = testState.statusMessage,
              style = MaterialTheme.typography.bodySmall,
              color =
                if (testState.phase == DictationPhase.ERROR) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }

          ContextTonePillBar(
            selectedTone = settings.toneMode,
            diarizeSpeakers = settings.diarizeSpeakers,
            enabled = !isActive && !isFinalizing,
            onSelectTone = onSetToneMode,
            onToggleDiarize = { onSetDiarizeSpeakers(!settings.diarizeSpeakers) },
          )
          Text(
            text =
              if (settings.diarizeSpeakers) {
                "Diarize ON: Labels speaker turns (Speaker 1, Speaker 2...) • ${settings.toneMode.label}"
              } else {
                "${settings.toneMode.label}: ${settings.toneMode.description}"
              },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )

          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            PulsingMicTestButton(
              isActive = isActive,
              isMuted = isMuted,
              isFinalizing = isFinalizing,
              audioLevel = testState.audioLevel,
              onClick = onToggleTestMic,
            )

            if (isActive) {
              FilledTonalButton(
                onClick = onToggleTestMute,
                shape = RoundedCornerShape(20.dp),
              ) {
                Icon(
                  imageVector =
                    if (isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(5.dp))
                Text(if (isMuted) "Unmute" else "Mute")
              }
              OutlinedButton(
                onClick = onCancelTestMic,
                shape = RoundedCornerShape(20.dp),
              ) {
                Icon(
                  Icons.Rounded.Close,
                  contentDescription = "Cancel",
                  modifier = Modifier.size(18.dp),
                )
              }
            }
          }

          if (testOutput.isNotBlank()) {
            OutlinedTextField(
              value = testOutput,
              onValueChange = {},
              readOnly = true,
              label = { Text("Transcribed Output") },
              shape = RoundedCornerShape(16.dp),
              modifier = Modifier.fillMaxWidth(),
              trailingIcon = {
                Row {
                  IconButton(onClick = { onSaveToNotes(testOutput) }) {
                    Icon(Icons.Rounded.EditNote, contentDescription = "Save to Notes")
                  }
                  IconButton(onClick = { onCopyText(testOutput) }) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy")
                  }
                  IconButton(onClick = onClearTestOutput) {
                    Icon(Icons.Rounded.Close, contentDescription = "Clear")
                  }
                }
              },
            )
          }
        }
      }
    }

    item(key = "history_header") {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text(
              text = "Dictation History",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
            )
            if (history.isNotEmpty()) {
              StatusPill(
                text = "${filtered.size}",
                accentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                borderColor = dim.cardBorderSubtle,
              )
            }
          }
          Text(
            text = settings.retentionPolicy.label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        OutlinedTextField(
          value = searchQuery,
          onValueChange = { searchQuery = it },
          placeholder = { Text("Search dictations...") },
          leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
          trailingIcon =
            if (searchQuery.isNotEmpty()) {
              {
                IconButton(onClick = { searchQuery = "" }) {
                  Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                }
              }
            } else {
              null
            },
          singleLine = true,
          shape = RoundedCornerShape(18.dp),
          modifier = Modifier.fillMaxWidth(),
        )
      }
    }

    if (filtered.isEmpty()) {
      item(key = "empty_history") {
        GlassCard(cornerRadius = 18.dp) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.History,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(22.dp),
            )
            Text(
              text =
                if (history.isEmpty()) "No saved dictations yet."
                else "No matching dictations.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    } else {
      items(filtered, key = { it.id }) { entry ->
        HistoryEntryCard(
          entry = entry,
          isReformatting = reformattingId == entry.id,
          reformatBusyElsewhere = reformattingId != null && reformattingId != entry.id,
          onCopy = { onCopyText(entry.text) },
          onSaveToNotes = { onSaveToNotes(entry.text) },
          onTeachBanglish = { teachBanglishText = entry.text },
          onDelete = { onDeleteEntry(entry.id) },
          onReformat = { tone -> onReformatEntry(entry, tone) },
          onUndoReformat = { onUndoReformatEntry(entry.id) },
        )
      }
    }
  }
}

@Composable
private fun ContextTonePillBar(
  selectedTone: ContextToneMode,
  diarizeSpeakers: Boolean,
  enabled: Boolean,
  onSelectTone: (ContextToneMode) -> Unit,
  onToggleDiarize: () -> Unit,
) {
  val dim = MaterialTheme.dimColors
  Row(
    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    // Speaker diarization toggle pill
    val diarizeBg =
      if (diarizeSpeakers) dim.readyContainer
      else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f)
    val diarizeBorder = if (diarizeSpeakers) dim.readyGreen else dim.cardBorderSubtle
    val diarizeText =
      if (diarizeSpeakers) dim.readyGreen
      else MaterialTheme.colorScheme.onSurfaceVariant
    Row(
      modifier =
        Modifier
          .clip(RoundedCornerShape(14.dp))
          .background(diarizeBg)
          .border(1.dp, diarizeBorder, RoundedCornerShape(14.dp))
          .clickable(enabled = enabled) { onToggleDiarize() }
          .padding(horizontal = 11.dp, vertical = 7.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
      Icon(
        imageVector = Icons.Rounded.RecordVoiceOver,
        contentDescription = null,
        tint = if (enabled) diarizeText else diarizeText.copy(alpha = 0.55f),
        modifier = Modifier.size(14.dp),
      )
      Text(
        text = if (diarizeSpeakers) "Diarize ON" else "Diarize",
        style = MaterialTheme.typography.labelMedium,
        fontWeight = if (diarizeSpeakers) FontWeight.Bold else FontWeight.Medium,
        color = if (enabled) diarizeText else diarizeText.copy(alpha = 0.55f),
        maxLines = 1,
        softWrap = false,
      )
    }

    ContextToneMode.entries.forEach { tone ->
      val selected = tone == selectedTone
      val bgColor =
        if (selected) dim.warningContainer
        else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f)
      val borderColor = if (selected) dim.accentGold else dim.cardBorderSubtle
      val textColor =
        if (selected) dim.accentGoldBright
        else MaterialTheme.colorScheme.onSurfaceVariant

      Box(
        modifier =
          Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(14.dp))
            .clickable(enabled = enabled) { onSelectTone(tone) }
            .padding(horizontal = 12.dp, vertical = 7.dp),
      ) {
        Text(
          text = tone.label,
          style = MaterialTheme.typography.labelMedium,
          fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
          color = if (enabled) textColor else textColor.copy(alpha = 0.55f),
          maxLines = 1,
          softWrap = false,
        )
      }
    }
  }
}

@Composable
private fun HistoryEntryCard(
  entry: DictationEntry,
  isReformatting: Boolean,
  reformatBusyElsewhere: Boolean,
  onCopy: () -> Unit,
  onSaveToNotes: () -> Unit,
  onTeachBanglish: () -> Unit = {},
  onDelete: () -> Unit,
  onReformat: (ContextToneMode) -> Unit,
  onUndoReformat: () -> Unit,
) {
  val dateStr =
    remember(entry.createdAtMillis) {
      SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date(entry.createdAtMillis))
    }
  val dim = MaterialTheme.dimColors
  var reformatMenuOpen by remember { mutableStateOf(false) }
  val canUndo = !entry.originalText.isNullOrBlank() && entry.originalText != entry.text
  val toneEnum =
    remember(entry.toneMode) {
      runCatching { ContextToneMode.valueOf(entry.toneMode) }.getOrDefault(ContextToneMode.CLEAN)
    }

  GlassCard(
    cornerRadius = 18.dp,
    contentPadding = PaddingValues(start = 15.dp, end = 8.dp, top = 14.dp, bottom = 10.dp),
  ) {
    Text(
      text = entry.text,
      style = MaterialTheme.typography.bodyLarge,
      modifier = Modifier.padding(end = 6.dp),
    )
    Spacer(Modifier.height(10.dp))
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.weight(1f),
      ) {
        Text(
          text =
            "$dateStr • ${entry.wordCount} words • ${"%.1f".format(entry.durationMs / 1000.0)}s",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f, fill = false),
        )
        Box(
          modifier =
            Modifier
              .clip(RoundedCornerShape(6.dp))
              .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
              .border(0.75.dp, dim.cardBorderSubtle, RoundedCornerShape(6.dp))
              .padding(horizontal = 6.dp, vertical = 2.dp),
        ) {
          Text(
            text = entry.mode,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
          )
        }
        if (toneEnum != ContextToneMode.CLEAN) {
          Box(
            modifier =
              Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(dim.warningContainer)
                .border(0.75.dp, dim.warningBorder, RoundedCornerShape(6.dp))
                .padding(horizontal = 6.dp, vertical = 2.dp),
          ) {
            Text(
              text = toneEnum.shortLabel,
              style = MaterialTheme.typography.labelSmall,
              color = dim.accentGoldBright,
              maxLines = 1,
              softWrap = false,
            )
          }
        }
      }
      Row(verticalAlignment = Alignment.CenterVertically) {
        if (canUndo) {
          IconButton(onClick = onUndoReformat, enabled = !isReformatting) {
            Icon(
              Icons.AutoMirrored.Rounded.Undo,
              contentDescription = "Undo reformat",
              tint = dim.accentGoldBright,
              modifier = Modifier.size(19.dp),
            )
          }
        }

        Box {
          Box(
            modifier =
              Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f))
                .border(0.75.dp, dim.cardBorderSubtle, RoundedCornerShape(10.dp))
                .clickable(enabled = !isReformatting && !reformatBusyElsewhere) {
                  reformatMenuOpen = true
                }
                .padding(horizontal = 8.dp, vertical = 5.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              if (isReformatting) {
                CircularProgressIndicator(
                  modifier = Modifier.size(13.dp),
                  strokeWidth = 1.8.dp,
                  color = dim.accentGold,
                )
              } else {
                Icon(
                  Icons.Rounded.EditNote,
                  contentDescription = "Reformat note",
                  tint = dim.accentGold,
                  modifier = Modifier.size(14.dp),
                )
              }
              Text(
                text = if (isReformatting) "..." else "Reformat",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false,
              )
            }
          }

          DropdownMenu(
            expanded = reformatMenuOpen,
            onDismissRequest = { reformatMenuOpen = false },
          ) {
            ContextToneMode.entries.forEach { preset ->
              DropdownMenuItem(
                text = {
                  Column {
                    Text(
                      text = preset.label,
                      style = MaterialTheme.typography.bodyMedium,
                      fontWeight = if (preset == toneEnum) FontWeight.Bold else FontWeight.Medium,
                    )
                    Text(
                      text = preset.description,
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                },
                onClick = {
                  reformatMenuOpen = false
                  onReformat(preset)
                },
              )
            }
          }
        }

        IconButton(onClick = onTeachBanglish) {
          Icon(
            Icons.Rounded.Spellcheck,
            contentDescription = "Teach Banglish",
            modifier = Modifier.size(19.dp),
          )
        }
        IconButton(onClick = onSaveToNotes) {
          Icon(
            Icons.Rounded.EditNote,
            contentDescription = "Save to Notes",
            modifier = Modifier.size(19.dp),
          )
        }
        IconButton(onClick = onCopy) {
          Icon(
            Icons.Rounded.ContentCopy,
            contentDescription = "Copy",
            modifier = Modifier.size(19.dp),
          )
        }
        IconButton(onClick = onDelete) {
          Icon(
            Icons.Rounded.Delete,
            contentDescription = "Delete",
            modifier = Modifier.size(19.dp),
          )
        }
      }
    }
  }
}

@Composable
private fun SetupChecklistRow(
  title: String,
  subtitle: String,
  ready: Boolean,
  actionLabel: String,
  onClick: () -> Unit,
  helperLabel: String? = null,
  onHelperClick: (() -> Unit)? = null,
) {
  val dim = MaterialTheme.dimColors
  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .clickable(onClick = onClick)
        .padding(horizontal = 14.dp, vertical = 11.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Icon(
      imageVector =
        if (ready) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
      contentDescription = null,
      tint = if (ready) dim.readyGreen else dim.warningAmber,
      modifier = Modifier.size(20.dp),
    )
    Column(
      modifier = Modifier.weight(1f),
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      Text(
        text = title,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      if (helperLabel != null && onHelperClick != null) {
        Text(
          text = helperLabel,
          style = MaterialTheme.typography.labelSmall,
          fontWeight = FontWeight.SemiBold,
          color = MaterialTheme.colorScheme.primary,
          modifier =
            Modifier
              .padding(top = 2.dp)
              .clip(RoundedCornerShape(6.dp))
              .clickable(onClick = onHelperClick),
        )
      }
    }
    if (ready) {
      Icon(
        imageVector = Icons.Rounded.ChevronRight,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
        modifier = Modifier.size(18.dp),
      )
    } else {
      Box(
        modifier =
          Modifier
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.primaryContainer)
            .padding(horizontal = 11.dp, vertical = 5.dp),
      ) {
        Text(
          text = actionLabel,
          style = MaterialTheme.typography.labelSmall,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
      }
    }
  }
}
