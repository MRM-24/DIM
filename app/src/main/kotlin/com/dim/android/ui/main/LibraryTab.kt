package com.dim.android.ui.main

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.dim.android.data.DictationSettings
import com.dim.android.data.TriggerActionType
import com.dim.android.data.TriggerMatchMode
import com.dim.android.data.VoiceTrigger
import com.dim.android.ui.theme.GlassCard
import com.dim.android.ui.theme.GlassDialogSurface
import com.dim.android.ui.theme.GlassOnSurface
import com.dim.android.ui.theme.GlassOnSurfaceVariant
import com.dim.android.ui.theme.GlassRowContainer
import com.dim.android.ui.theme.GlassSurfaceHigh
import com.dim.android.ui.theme.GoldenEggAmber
import com.dim.android.ui.theme.GoldenEggBright
import com.dim.android.ui.theme.StatusPill
import com.dim.android.ui.theme.dimColors
import java.util.UUID

private const val LIB_SEGMENT_DICTIONARY = 0
private const val LIB_SEGMENT_TRIGGERS = 1

@Composable
fun LibraryTab(
  settings: DictationSettings,
  isDraftingTrigger: Boolean,
  contentPadding: PaddingValues,
  onAddVocabularyTerm: (String) -> Unit,
  onRemoveVocabularyTerm: (String) -> Unit,
  onUpsertVoiceTrigger: (VoiceTrigger) -> Unit,
  onToggleVoiceTrigger: (String) -> Unit,
  onRemoveVoiceTrigger: (String) -> Unit,
  onDraftInstructionWithAi: (String, (String) -> Unit, (String) -> Unit) -> Unit,
  onShowMessage: (String) -> Unit,
  initialSegment: Int = LIB_SEGMENT_DICTIONARY,
) {
  var selectedSegment by rememberSaveable(initialSegment) { mutableIntStateOf(initialSegment) }
  val layoutDirection = LocalLayoutDirection.current
  val startPad = contentPadding.calculateStartPadding(layoutDirection)
  val endPad = contentPadding.calculateEndPadding(layoutDirection)
  val topPad = contentPadding.calculateTopPadding()
  val bottomPad = contentPadding.calculateBottomPadding()

  val childContentPadding =
    remember(startPad, endPad, bottomPad) {
      PaddingValues(
        start = startPad,
        end = endPad,
        top = 2.dp,
        bottom = bottomPad,
      )
    }

  Column(modifier = Modifier.fillMaxSize()) {
    LibrarySegmentSwitcher(
      selectedSegment = selectedSegment,
      dictionaryCount = settings.customVocabulary.size,
      triggersCount = settings.voiceTriggers.size,
      onSelectSegment = { selectedSegment = it },
      modifier =
        Modifier
          .fillMaxWidth()
          .padding(start = startPad, end = endPad, top = topPad, bottom = 10.dp),
    )

    Crossfade(
      targetState = selectedSegment,
      animationSpec = tween(durationMillis = 150),
      label = "library_segment_crossfade",
      modifier = Modifier.weight(1f),
    ) { segment ->
      if (segment == LIB_SEGMENT_DICTIONARY) {
        DictionaryTab(
          vocabulary = settings.customVocabulary,
          onAddTerm = onAddVocabularyTerm,
          onRemoveTerm = onRemoveVocabularyTerm,
          contentPadding = childContentPadding,
        )
      } else {
        VoiceTriggersTab(
          triggers = settings.voiceTriggers,
          hasApiKey = settings.activeApiKey().isNotBlank() || settings.configuredProviders().isNotEmpty(),
          isDraftingTrigger = isDraftingTrigger,
          contentPadding = childContentPadding,
          onUpsertTrigger = onUpsertVoiceTrigger,
          onToggleTrigger = onToggleVoiceTrigger,
          onRemoveTrigger = onRemoveVoiceTrigger,
          onDraftInstructionWithAi = onDraftInstructionWithAi,
          onShowMessage = onShowMessage,
        )
      }
    }
  }
}

@Composable
private fun LibrarySegmentSwitcher(
  selectedSegment: Int,
  dictionaryCount: Int,
  triggersCount: Int,
  onSelectSegment: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  val dim = MaterialTheme.dimColors
  val containerShape = RoundedCornerShape(18.dp)

  Row(
    modifier =
      modifier
        .clip(containerShape)
        .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f))
        .border(1.dp, dim.cardBorderSubtle, containerShape)
        .padding(4.dp),
    horizontalArrangement = Arrangement.spacedBy(4.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    LibrarySegmentButton(
      label = "Dictionary ($dictionaryCount)",
      icon = Icons.Rounded.Book,
      selected = selectedSegment == LIB_SEGMENT_DICTIONARY,
      onClick = { onSelectSegment(LIB_SEGMENT_DICTIONARY) },
      modifier = Modifier.weight(1f),
    )
    LibrarySegmentButton(
      label = "Triggers ($triggersCount)",
      icon = Icons.Rounded.Bolt,
      selected = selectedSegment == LIB_SEGMENT_TRIGGERS,
      onClick = { onSelectSegment(LIB_SEGMENT_TRIGGERS) },
      modifier = Modifier.weight(1f),
    )
  }
}

@Composable
private fun LibrarySegmentButton(
  label: String,
  icon: ImageVector,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val bgColor by
    animateColorAsState(
      targetValue = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f) else Color.Transparent,
      animationSpec = tween(durationMillis = 160),
      label = "lib_seg_bg",
    )
  val contentColor by
    animateColorAsState(
      targetValue = if (selected) MaterialTheme.dimColors.accentGoldBright else MaterialTheme.colorScheme.onSurfaceVariant,
      animationSpec = tween(durationMillis = 160),
      label = "lib_seg_fg",
    )
  val borderColor = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.50f) else Color.Transparent

  Row(
    modifier =
      modifier
        .clip(RoundedCornerShape(14.dp))
        .background(bgColor)
        .border(1.dp, borderColor, RoundedCornerShape(14.dp))
        .clickable(
          role = Role.Tab,
          interactionSource = remember { MutableInteractionSource() },
          indication = null,
          onClick = onClick,
        )
        .padding(horizontal = 10.dp, vertical = 9.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.Center,
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = contentColor,
      modifier = Modifier.size(16.dp),
    )
    Spacer(Modifier.width(6.dp))
    Text(
      text = label,
      style = MaterialTheme.typography.labelMedium,
      fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
      color = contentColor,
      maxLines = 1,
      softWrap = false,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
private fun VoiceTriggersTab(
  triggers: List<VoiceTrigger>,
  hasApiKey: Boolean,
  isDraftingTrigger: Boolean,
  contentPadding: PaddingValues,
  onUpsertTrigger: (VoiceTrigger) -> Unit,
  onToggleTrigger: (String) -> Unit,
  onRemoveTrigger: (String) -> Unit,
  onDraftInstructionWithAi: (String, (String) -> Unit, (String) -> Unit) -> Unit,
  onShowMessage: (String) -> Unit,
) {
  val dim = MaterialTheme.dimColors
  var editingTrigger by remember { mutableStateOf<VoiceTrigger?>(null) }
  var creatingNew by remember { mutableStateOf(false) }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = contentPadding,
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item(key = "triggers_hero") {
      GlassCard(
        highlighted = triggers.any { it.enabled },
        highlightColor = dim.accentGold,
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              modifier = Modifier.weight(1f).padding(end = 8.dp),
            ) {
              Box(
                modifier =
                  Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(dim.warningContainer)
                    .border(1.dp, dim.warningBorder, RoundedCornerShape(11.dp)),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = Icons.Rounded.Bolt,
                  contentDescription = null,
                  tint = dim.accentGold,
                  modifier = Modifier.size(19.dp),
                )
              }
              Text(
                text = "Voice Triggers & Directives",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
              )
            }
            StatusPill(
              text = "${triggers.size}/200",
              accentColor = dim.accentGoldBright,
              containerColor = dim.warningContainer,
              borderColor = dim.warningBorder,
            )
          }

          Text(
            text =
              "Auto-expand spoken trigger phrases into local Text Snippets or run Custom AI Prompt Directives on your dictated text.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )

          Button(
            onClick = { creatingNew = true },
            enabled = triggers.size < 200,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Create Voice Trigger", fontWeight = FontWeight.SemiBold)
          }
        }
      }
    }

    if (triggers.isEmpty()) {
      item(key = "triggers_starters") {
        GlassCard(cornerRadius = 18.dp) {
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
              text = "Quick Starter Templates",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.primary,
            )
            Text(
              text = "Tap any starter below to add and customize it:",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            val starters =
              listOf(
                VoiceTrigger(
                  id = "starter_sig_${System.currentTimeMillis()}",
                  phrase = "insert signature",
                  actionType = TriggerActionType.SNIPPET,
                  content = "Best regards,\nSent via DIM",
                  matchMode = TriggerMatchMode.PHRASE,
                ),
                VoiceTrigger(
                  id = "starter_polite_${System.currentTimeMillis() + 1}",
                  phrase = "make this polite",
                  actionType = TriggerActionType.AI_INSTRUCTION,
                  content = "Rewrite the spoken message in a warm, polite, professional tone while keeping every concrete detail intact.",
                  matchMode = TriggerMatchMode.PREFIX,
                ),
                VoiceTrigger(
                  id = "starter_actions_${System.currentTimeMillis() + 2}",
                  phrase = "action items",
                  actionType = TriggerActionType.AI_INSTRUCTION,
                  content = "Extract concrete action items from the spoken notes as concise bullet points.",
                  matchMode = TriggerMatchMode.PREFIX,
                ),
              )

            starters.forEach { sample ->
              GlassRowContainer(
                onClick = {
                  onUpsertTrigger(sample.copy(id = UUID.randomUUID().toString()))
                  onShowMessage("Added '${sample.phrase}' trigger")
                },
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                      text = "+ \"${sample.phrase}\"",
                      style = MaterialTheme.typography.labelLarge,
                      color = MaterialTheme.colorScheme.primary,
                      fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                      text = "${sample.actionType.label} · ${sample.matchMode.label}",
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Add starter",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                  )
                }
              }
            }
          }
        }
      }
    } else {
      items(triggers, key = { it.id }) { trig ->
        val isAi = trig.actionType == TriggerActionType.AI_INSTRUCTION
        GlassRowContainer(
          selected = trig.enabled,
          onClick = { editingTrigger = trig },
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                StatusPill(
                  text = if (isAi) "AI Prompt" else "Snippet",
                  accentColor = if (isAi) dim.accentGoldBright else MaterialTheme.colorScheme.secondary,
                  containerColor =
                    if (isAi) dim.warningContainer
                    else MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                  borderColor = if (isAi) dim.warningBorder else dim.cardBorderSubtle,
                )
                Text(
                  text = trig.matchMode.label,
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Spacer(Modifier.height(6.dp))
              Text(
                text = "“${trig.phrase}”",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Spacer(Modifier.height(2.dp))
              Text(
                text = trig.content,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
              )
            }
            Switch(
              checked = trig.enabled,
              onCheckedChange = { onToggleTrigger(trig.id) },
            )
            IconButton(
              onClick = {
                onRemoveTrigger(trig.id)
                onShowMessage("Trigger deleted")
              },
            ) {
              Icon(
                imageVector = Icons.Rounded.Delete,
                contentDescription = "Delete trigger",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(19.dp),
              )
            }
          }
        }
      }
    }
  }

  if (creatingNew || editingTrigger != null) {
    VoiceTriggerEditorDialog(
      initial = editingTrigger,
      hasApiKey = hasApiKey,
      isDraftingTrigger = isDraftingTrigger,
      onDraftInstructionWithAi = onDraftInstructionWithAi,
      onSave = { saved ->
        onUpsertTrigger(saved)
        creatingNew = false
        editingTrigger = null
        onShowMessage("Saved '${saved.phrase}' trigger")
      },
      onDismiss = {
        creatingNew = false
        editingTrigger = null
      },
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VoiceTriggerEditorDialog(
  initial: VoiceTrigger?,
  hasApiKey: Boolean,
  isDraftingTrigger: Boolean,
  onDraftInstructionWithAi: (String, (String) -> Unit, (String) -> Unit) -> Unit,
  onSave: (VoiceTrigger) -> Unit,
  onDismiss: () -> Unit,
) {
  val dim = MaterialTheme.dimColors
  var actionType by remember(initial) {
    mutableStateOf(initial?.actionType ?: TriggerActionType.SNIPPET)
  }
  var matchMode by remember(initial) {
    mutableStateOf(initial?.matchMode ?: TriggerMatchMode.PHRASE)
  }
  var phrase by remember(initial) { mutableStateOf(initial?.phrase.orEmpty()) }
  var content by remember(initial) { mutableStateOf(initial?.content.orEmpty()) }
  var aiGoalDraft by remember(initial) { mutableStateOf("") }
  var draftError by remember { mutableStateOf<String?>(null) }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    GlassDialogSurface(
      modifier = Modifier.fillMaxWidth(0.92f),
      cornerRadius = 24.dp,
    ) {
      LazyColumn(
        modifier =
          Modifier
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        item {
          Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
          text = if (initial == null) "New Voice Trigger" else "Edit Voice Trigger",
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface,
        )

        Text(
          text = "Action Type",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.primary,
          fontWeight = FontWeight.SemiBold,
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          TriggerActionType.entries.forEach { type ->
            FilterChip(
              selected = actionType == type,
              onClick = { actionType = type },
              label = { Text(type.label) },
              shape = RoundedCornerShape(12.dp),
            )
          }
        }

        Text(
          text = "Match Mode",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.primary,
          fontWeight = FontWeight.SemiBold,
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          TriggerMatchMode.entries.forEach { mode ->
            FilterChip(
              selected = matchMode == mode,
              onClick = { matchMode = mode },
              label = { Text(mode.label) },
              shape = RoundedCornerShape(12.dp),
            )
          }
        }

        OutlinedTextField(
          value = phrase,
          onValueChange = { phrase = it },
          label = {
            Text(
              if (actionType == TriggerActionType.SNIPPET) "Trigger phrase (e.g. my email)"
              else "Trigger phrase (e.g. make this polite)",
            )
          },
          singleLine = true,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth(),
        )

        if (actionType == TriggerActionType.AI_INSTRUCTION) {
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
              text = "Optional: AI Draft Instruction (BYOK)",
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.SemiBold,
              color = dim.accentGoldBright,
            )
            OutlinedTextField(
              value = aiGoalDraft,
              onValueChange = {
                aiGoalDraft = it
                draftError = null
              },
              placeholder = { Text("e.g. Turn rough notes into concise Slack update") },
              singleLine = true,
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.fillMaxWidth(),
            )
            OutlinedButton(
              onClick = {
                draftError = null
                val goal = aiGoalDraft.ifBlank { phrase }
                onDraftInstructionWithAi(
                  goal,
                  { generated -> content = generated },
                  { err -> draftError = err },
                )
              },
              enabled = hasApiKey && !isDraftingTrigger && (aiGoalDraft.isNotBlank() || phrase.isNotBlank()),
              shape = RoundedCornerShape(12.dp),
            ) {
              if (isDraftingTrigger) {
                CircularProgressIndicator(
                  modifier = Modifier.size(15.dp),
                  strokeWidth = 2.dp,
                  color = dim.accentGold,
                )
                Spacer(Modifier.width(6.dp))
                Text("Drafting...")
              } else {
                Icon(
                  imageVector = Icons.Rounded.Bolt,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text("AI Draft Instruction")
              }
            }
            if (!hasApiKey) {
              Text(
                text = "Set an API key in Settings to use AI Draft.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            if (!draftError.isNullOrBlank()) {
              Text(
                text = draftError.orEmpty(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error,
              )
            }
          }
        }

        OutlinedTextField(
          value = content,
          onValueChange = { content = it },
          label = {
            Text(
              if (actionType == TriggerActionType.SNIPPET) "Replacement text snippet"
              else "AI directive / instruction",
            )
          },
          minLines = 3,
          maxLines = 6,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth(),
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.End,
        ) {
          TextButton(onClick = onDismiss) { Text("Cancel") }
          Spacer(Modifier.width(8.dp))
          Button(
            onClick = {
              onSave(
                VoiceTrigger(
                  id = initial?.id ?: UUID.randomUUID().toString(),
                  phrase = phrase.trim(),
                  actionType = actionType,
                  content = content.trim(),
                  matchMode = matchMode,
                  enabled = initial?.enabled ?: true,
                ),
              )
            },
            enabled = phrase.isNotBlank() && content.isNotBlank(),
            shape = RoundedCornerShape(14.dp),
          ) {
            Text("Save")
          }
        }
                }
        }
      }
    }
  }
}
