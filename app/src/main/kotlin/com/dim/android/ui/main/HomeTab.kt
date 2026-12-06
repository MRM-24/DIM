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
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.CircularProgressIndicator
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
  contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
) {
  var searchQuery by remember { mutableStateOf("") }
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
  val a11yReady = accessibilityConnected || permissions.accessibilityEnabled
  val allReady = hasKey && permissions.micGranted && a11yReady
  val coreReadyCount = listOf(hasKey, permissions.micGranted, a11yReady).count { it }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = contentPadding,
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item(key = "setup_card") {
      GlassCard(
        highlighted = allReady,
        highlightColor = if (allReady) dim.readyGreen else dim.accentGold,
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              modifier = Modifier.weight(1f),
            ) {
              val iconContainerColor =
                if (allReady) dim.readyContainer else dim.warningContainer
              val iconTint = if (allReady) dim.readyGreen else dim.warningAmber
              Box(
                modifier =
                  Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(iconContainerColor)
                    .border(
                      width = 1.dp,
                      color = if (allReady) dim.readyBorder else dim.warningBorder,
                      shape = RoundedCornerShape(12.dp),
                    ),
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
              Column {
                Text(
                  text = if (allReady) "DIM Live Ready" else "Quick Setup",
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold,
                )
                Text(
                  text =
                    if (allReady) {
                      "Tap any text box & use the floating mic"
                    } else {
                      "Complete core setup for reliable dictation"
                    },
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
            StatusPill(
              text = if (allReady) "Ready" else "$coreReadyCount/3 Core",
              accentColor = if (allReady) dim.readyGreen else dim.warningAmber,
              containerColor = if (allReady) dim.readyContainer else dim.warningContainer,
              borderColor = if (allReady) dim.readyBorder else dim.warningBorder,
              showDot = true,
            )
          }

          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            SetupStatusChip(
              label = "${settings.provider.shortLabel} Key",
              ready = hasKey,
              onClick = onOpenApiKeyDialog,
            )
            SetupStatusChip(
              label = "Microphone",
              ready = permissions.micGranted,
              onClick = onRequestMic,
            )
            SetupStatusChip(
              label = "Text-Box Detector",
              ready = a11yReady,
              onClick = onOpenAccessibilitySettings,
            )
            SetupStatusChip(
              label = "Unrestricted Battery",
              ready = permissions.batteryUnrestricted,
              onClick = onOpenBatterySettings,
            )
            SetupStatusChip(
              label = "Overlay Fallback (Optional)",
              ready = permissions.overlayGranted,
              onClick = onOpenOverlaySettings,
            )
            SetupStatusChip(
              label = "Voice Keyboard",
              ready = permissions.imeEnabled,
              onClick = onOpenImeSettings,
            )
          }

          if (!hasKey) {
            Column(
              modifier =
                Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(14.dp))
                  .background(dim.warningContainer)
                  .border(1.dp, dim.warningBorder, RoundedCornerShape(14.dp))
                  .padding(12.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text(
                text =
                  "New user? Get a free ${settings.provider.shortLabel} API key in ~1 minute with our step-by-step tutorial.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
              )
              OutlinedButton(
                onClick = { onOpenApiKeyGuide(settings.provider) },
                shape = RoundedCornerShape(12.dp),
              ) {
                Icon(
                  imageVector = Icons.AutoMirrored.Rounded.HelpOutline,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text("How to Get Free API Key")
              }
            }
          }

          if (!a11yReady) {
            Column(
              modifier =
                Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(14.dp))
                  .background(
                    if (dim.isGlass) Color(0x661C2438)
                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                  )
                  .border(1.dp, dim.cardBorderSubtle, RoundedCornerShape(14.dp))
                  .padding(12.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text(
                text =
                  "Tip: Overlay Fallback is optional. If Android 13+ restricts Accessibility, open App Info → ⋮ → Allow restricted settings.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              OutlinedButton(
                onClick = onOpenRestrictedHelp,
                shape = RoundedCornerShape(12.dp),
              ) {
                Icon(
                  imageVector = Icons.AutoMirrored.Rounded.HelpOutline,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text("Restricted Settings Guide")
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
                  Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(dotColor))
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
                  Icons.Rounded.AutoFixHigh,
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
