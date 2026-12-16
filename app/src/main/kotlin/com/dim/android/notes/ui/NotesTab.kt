package com.dim.android.notes.ui

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.dim.android.notes.model.NoteCategories
import com.dim.android.notes.model.NoteChecklistItem
import com.dim.android.notes.model.NoteColorTag
import com.dim.android.notes.model.NoteFormatMode
import com.dim.android.notes.model.NoteItem
import com.dim.android.ui.theme.GlassCard
import com.dim.android.ui.theme.GlassDialogSurface
import com.dim.android.ui.theme.dimColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import com.dim.android.handsfree.HandsFreeCommandEngine
import kotlinx.coroutines.launch
import java.util.UUID

@Composable
fun NotesTab(
  notesVm: NotesViewModel,
  latestDictationText: String? = null,
  contentPadding: PaddingValues = PaddingValues(16.dp),
  onCopyText: (String) -> Unit = {},
  onShowMessage: (String) -> Unit = {},
) {
  val uiState by notesVm.uiState.collectAsState()
  var editingNote by remember { mutableStateOf<NoteItem?>(null) }

  val filters = remember {
    listOf("All", "Pinned", "Checklists", "Bullets") + NoteCategories.DEFAULT_LIST
  }

  val pinnedNotes = remember(uiState.filteredNotes) { uiState.filteredNotes.filter { it.pinned } }
  val regularNotes = remember(uiState.filteredNotes) { uiState.filteredNotes.filterNot { it.pinned } }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = contentPadding,
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    // Header + quick create actions
    item(key = "notes_header") {
      GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Notes",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text =
                  if (uiState.allNotes.isEmpty()) "Capture ideas, checklists, and voice memos"
                  else "${uiState.allNotes.size} saved · ${uiState.allNotes.count { it.pinned }} pinned",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Button(
              onClick = {
                editingNote =
                  NoteItem(
                    id = UUID.randomUUID().toString(),
                    title = "",
                    content = "",
                    formatMode = NoteFormatMode.TEXT,
                  )
              },
              shape = RoundedCornerShape(14.dp),
              contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            ) {
              Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(4.dp))
              Text("New Note", fontWeight = FontWeight.SemiBold)
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            OutlinedButton(
              onClick = {
                editingNote =
                  NoteItem(
                    id = UUID.randomUUID().toString(),
                    title = "",
                    formatMode = NoteFormatMode.CHECKLIST,
                    checklist = listOf(NoteChecklistItem(UUID.randomUUID().toString(), "")),
                    colorTag = NoteColorTag.EMERALD,
                  )
              },
              modifier = Modifier.weight(1f),
              shape = RoundedCornerShape(12.dp),
              contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
            ) {
              Icon(Icons.Rounded.Checklist, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              Text("Checklist", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            OutlinedButton(
              onClick = {
                editingNote =
                  NoteItem(
                    id = UUID.randomUUID().toString(),
                    title = "",
                    content = "",
                    formatMode = NoteFormatMode.BULLETS,
                    colorTag = NoteColorTag.SKY,
                  )
              },
              modifier = Modifier.weight(1f),
              shape = RoundedCornerShape(12.dp),
              contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
            ) {
              Icon(
                Icons.AutoMirrored.Rounded.FormatListBulleted,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
              )
              Spacer(Modifier.width(6.dp))
              Text("Bullets", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
          }
        }
      }
    }

    // Search + Filter Chips
    item(key = "notes_search") {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
          value = uiState.searchQuery,
          onValueChange = notesVm::setSearchQuery,
          modifier = Modifier.fillMaxWidth(),
          placeholder = { Text("Search notes, checklists, or categories...") },
          leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
          trailingIcon = {
            if (uiState.searchQuery.isNotEmpty()) {
              IconButton(onClick = { notesVm.setSearchQuery("") }) {
                Icon(Icons.Rounded.Close, contentDescription = "Clear search")
              }
            }
          },
          singleLine = true,
          shape = RoundedCornerShape(16.dp),
        )

        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          filters.forEach { filter ->
            FilterChip(
              selected = uiState.selectedFilter == filter,
              onClick = { notesVm.setFilter(filter) },
              label = { Text(filter) },
            )
          }
        }
      }
    }

    if (uiState.filteredNotes.isEmpty()) {
      item(key = "notes_empty") {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.EditNote,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(40.dp),
            )
            Text(
              text =
                if (uiState.allNotes.isEmpty()) "No notes yet"
                else "No matching notes",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text =
                if (uiState.allNotes.isEmpty())
                  "Tap New Note to start writing, dictate directly inside the editor, or save any transcript from Dictate."
                else "Try a different search term or category filter.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    } else {
      if (pinnedNotes.isNotEmpty()) {
        item(key = "section_pinned") {
          Text(
            text = "PINNED",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 4.dp),
          )
        }
        items(pinnedNotes, key = { "pin_${it.id}" }) { note ->
          NoteCard(
            note = note,
            onClick = { editingNote = note },
            onTogglePin = { notesVm.togglePin(note.id) },
            onToggleCheckItem = { itemId -> notesVm.toggleChecklistItem(note.id, itemId) },
            onCopy = {
              onCopyText(note.exportPlainText())
            },
            onDelete = {
              notesVm.deleteNote(note.id)
              onShowMessage("Note deleted")
            },
          )
        }
      }

      if (regularNotes.isNotEmpty()) {
        if (pinnedNotes.isNotEmpty()) {
          item(key = "section_others") {
            Text(
              text = "NOTES",
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
            )
          }
        }
        items(regularNotes, key = { it.id }) { note ->
          NoteCard(
            note = note,
            onClick = { editingNote = note },
            onTogglePin = { notesVm.togglePin(note.id) },
            onToggleCheckItem = { itemId -> notesVm.toggleChecklistItem(note.id, itemId) },
            onCopy = { onCopyText(note.exportPlainText()) },
            onDelete = {
              notesVm.deleteNote(note.id)
              onShowMessage("Note deleted")
            },
          )
        }
      }
    }
  }

  editingNote?.let { target ->
    NoteEditorDialog(
      initialNote = target,
      latestDictationText = latestDictationText,
      onDismiss = { editingNote = null },
      onSave = { updated ->
        notesVm.upsertNote(updated)
        editingNote = null
        onShowMessage("Note saved")
      },
      onDelete = {
        notesVm.deleteNote(target.id)
        editingNote = null
        onShowMessage("Note deleted")
      },
    )
  }
}

@Composable
private fun NoteCard(
  note: NoteItem,
  onClick: () -> Unit,
  onTogglePin: () -> Unit,
  onToggleCheckItem: (String) -> Unit,
  onCopy: () -> Unit,
  onDelete: () -> Unit,
) {
  val accent = note.colorTag.accentColor()
  val dim = MaterialTheme.dimColors

  GlassCard(
    modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
  ) {
    Row(modifier = Modifier.fillMaxWidth()) {
      Box(
        modifier =
          Modifier
            .width(4.dp)
            .heightIn(min = 84.dp)
            .background(accent),
      )
      Column(
        modifier = Modifier.weight(1f).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = note.title.ifBlank { "Untitled Note" },
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )
          Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onTogglePin, modifier = Modifier.size(30.dp)) {
              Icon(
                imageVector = Icons.Rounded.PushPin,
                contentDescription = if (note.pinned) "Unpin" else "Pin",
                tint = if (note.pinned) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
              )
            }
            IconButton(onClick = onCopy, modifier = Modifier.size(30.dp)) {
              Icon(
                imageVector = Icons.Rounded.ContentCopy,
                contentDescription = "Copy note",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
              )
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(30.dp)) {
              Icon(
                imageVector = Icons.Rounded.DeleteOutline,
                contentDescription = "Delete note",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
              )
            }
          }
        }

        if (note.formatMode == NoteFormatMode.CHECKLIST && note.checklist.isNotEmpty()) {
          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            note.checklist.take(5).forEach { item ->
              Row(
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onToggleCheckItem(item.id) }
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(
                  imageVector =
                    if (item.checked) Icons.Rounded.CheckBox
                    else Icons.Rounded.CheckBoxOutlineBlank,
                  contentDescription = null,
                  tint = if (item.checked) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(18.dp),
                )
                Text(
                  text = item.text,
                  style = MaterialTheme.typography.bodyMedium,
                  color =
                    if (item.checked) MaterialTheme.colorScheme.onSurfaceVariant
                    else MaterialTheme.colorScheme.onSurface,
                  textDecoration = if (item.checked) TextDecoration.LineThrough else TextDecoration.None,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
            if (note.checklist.size > 5) {
              Text(
                text = "+${note.checklist.size - 5} more items",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        } else {
          val preview = note.previewText()
          if (preview.isNotBlank()) {
            Text(
              text = preview,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 4,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(
              modifier =
                Modifier
                  .clip(RoundedCornerShape(8.dp))
                  .background(accent.copy(alpha = 0.14f))
                  .border(0.75.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                  .padding(horizontal = 8.dp, vertical = 2.dp),
            ) {
              Text(
                text = note.category,
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                fontWeight = FontWeight.Medium,
              )
            }
            if (!note.sourceLabel.isNullOrBlank()) {
              Box(
                modifier =
                  Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .border(0.75.dp, dim.cardBorderSubtle, RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 2.dp),
              ) {
                Text(
                  text = note.sourceLabel,
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
          Text(
            text = formatNoteTime(note.updatedAtMs),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
  }
}

@Composable
private fun NoteEditorDialog(
  initialNote: NoteItem,
  latestDictationText: String?,
  onDismiss: () -> Unit,
  onSave: (NoteItem) -> Unit,
  onDelete: () -> Unit,
) {
  var title by remember(initialNote.id) { mutableStateOf(initialNote.title) }
  var content by remember(initialNote.id) { mutableStateOf(initialNote.content) }
  var formatMode by remember(initialNote.id) { mutableStateOf(initialNote.formatMode) }
  var colorTag by remember(initialNote.id) { mutableStateOf(initialNote.colorTag) }
  var category by remember(initialNote.id) { mutableStateOf(initialNote.category) }
  var pinned by remember(initialNote.id) { mutableStateOf(initialNote.pinned) }
  val checklistItems = remember(initialNote.id) {
    mutableStateListOf<NoteChecklistItem>().apply {
      if (initialNote.checklist.isNotEmpty()) addAll(initialNote.checklist)
      else if (initialNote.formatMode == NoteFormatMode.CHECKLIST) {
        add(NoteChecklistItem(UUID.randomUUID().toString(), ""))
      }
    }
  }

  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val voiceEngine = remember(context) { HandsFreeCommandEngine(context.applicationContext) }
  DisposableEffect(voiceEngine) {
    onDispose { voiceEngine.shutdown() }
  }
  var isVoiceListening by remember { mutableStateOf(false) }
  var isVoiceFinalizing by remember { mutableStateOf(false) }
  var voiceLiveCaption by remember { mutableStateOf("") }
  var voiceStatus by remember { mutableStateOf<String?>(null) }

  fun appendSpokenText(spoken: String) {
    val clean = spoken.trim()
    if (clean.isEmpty()) return
    if (formatMode == NoteFormatMode.CHECKLIST) {
      checklistItems.addAll(NotesViewModel.linesToChecklist(clean))
    } else {
      val prefix = if (formatMode == NoteFormatMode.BULLETS) "• " else ""
      content = if (content.isBlank()) "$prefix$clean" else "$content\n$prefix$clean"
    }
  }

  val speechLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
      if (result.resultCode == Activity.RESULT_OK) {
        val spoken =
          result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            ?.trim()
        if (!spoken.isNullOrBlank()) {
          appendSpokenText(spoken)
          voiceStatus = null
        }
      }
    }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    GlassDialogSurface(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 20.dp),
      cornerRadius = 24.dp,
    ) {
      LazyColumn(
        modifier =
          Modifier
            .fillMaxWidth()
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        item {
          Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Top actions
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = if (initialNote.title.isBlank() && initialNote.content.isBlank()) "New Note" else "Edit Note",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { pinned = !pinned }) {
              Icon(
                imageVector = Icons.Rounded.PushPin,
                contentDescription = "Pin note",
                tint = if (pinned) colorTag.accentColor() else MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            IconButton(onClick = onDismiss) {
              Icon(Icons.Rounded.Close, contentDescription = "Close")
            }
          }
        }

        OutlinedTextField(
          value = title,
          onValueChange = { title = it },
          modifier = Modifier.fillMaxWidth(),
          label = { Text("Title") },
          singleLine = true,
          shape = RoundedCornerShape(14.dp),
        )

        // Format switcher
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          NoteFormatMode.entries.forEach { mode ->
            FilterChip(
              selected = formatMode == mode,
              onClick = {
                if (mode == NoteFormatMode.CHECKLIST && formatMode != NoteFormatMode.CHECKLIST) {
                  val converted = NotesViewModel.linesToChecklist(content)
                  checklistItems.clear()
                  if (converted.isNotEmpty()) checklistItems.addAll(converted)
                  else checklistItems.add(NoteChecklistItem(UUID.randomUUID().toString(), ""))
                } else if (mode != NoteFormatMode.CHECKLIST && formatMode == NoteFormatMode.CHECKLIST) {
                  val joined = NotesViewModel.checklistToText(checklistItems)
                  if (joined.isNotBlank()) content = joined
                }
                formatMode = mode
              },
              label = { Text(mode.label) },
              leadingIcon = {
                Icon(
                  imageVector =
                    when (mode) {
                      NoteFormatMode.TEXT -> Icons.AutoMirrored.Rounded.Notes
                      NoteFormatMode.BULLETS -> Icons.AutoMirrored.Rounded.FormatListBulleted
                      NoteFormatMode.CHECKLIST -> Icons.Rounded.Checklist
                    },
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
              },
            )
          }
        }

        // Voice dictation & last transcript quick bar
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedButton(
            onClick = {
              if (isVoiceFinalizing) return@OutlinedButton
              if (!isVoiceListening) {
                isVoiceListening = true
                voiceLiveCaption = ""
                voiceStatus = "Listening... tap again to stop & append"
                voiceEngine.startManualLiveCapture(
                  onInterim = { interim -> voiceLiveCaption = interim },
                  onError = { err ->
                    isVoiceListening = false
                    voiceStatus = err
                    // Fallback to Android speech recognizer if API key is missing
                    if (err.contains("API key", ignoreCase = true)) {
                      val intent =
                        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                          putExtra(
                            RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                            RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
                          )
                          putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to append to your note")
                        }
                      runCatching { speechLauncher.launch(intent) }
                        .onFailure { voiceStatus = "Add an API key in Settings for Voice Append" }
                    }
                  },
                )
              } else {
                isVoiceListening = false
                isVoiceFinalizing = true
                voiceStatus = "Transcribing..."
                scope.launch {
                  try {
                    val transcript = voiceEngine.stopManualLiveCapture()
                    voiceLiveCaption = ""
                    if (transcript.isBlank()) {
                      voiceStatus = "No speech detected. Try again."
                    } else {
                      appendSpokenText(transcript)
                      voiceStatus = "Appended voice transcript"
                    }
                  } catch (e: Throwable) {
                    voiceStatus = e.message?.take(80) ?: "Voice transcription failed"
                  } finally {
                    isVoiceFinalizing = false
                  }
                }
              }
            },
            enabled = !isVoiceFinalizing,
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
          ) {
            Icon(Icons.Rounded.Mic, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(
              when {
                isVoiceFinalizing -> "Transcribing..."
                isVoiceListening -> "Stop & Append"
                else -> "Voice Append"
              },
            )
          }
          if (!latestDictationText.isNullOrBlank()) {
            OutlinedButton(
              onClick = {
                if (formatMode == NoteFormatMode.CHECKLIST) {
                  checklistItems.addAll(NotesViewModel.linesToChecklist(latestDictationText))
                } else {
                  content =
                    if (content.isBlank()) latestDictationText
                    else "$content\n$latestDictationText"
                }
              },
              shape = RoundedCornerShape(12.dp),
              contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            ) {
              Text("Paste Last Dictation", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
          }
        }

        if (voiceLiveCaption.isNotBlank() || !voiceStatus.isNullOrBlank()) {
          Text(
            text = voiceLiveCaption.ifBlank { voiceStatus.orEmpty() },
            style = MaterialTheme.typography.labelSmall,
            color = if (isVoiceListening) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        // Body editor
        if (formatMode == NoteFormatMode.CHECKLIST) {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            checklistItems.forEachIndexed { idx, item ->
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                IconButton(
                  onClick = { checklistItems[idx] = item.copy(checked = !item.checked) },
                  modifier = Modifier.size(32.dp),
                ) {
                  Icon(
                    imageVector =
                      if (item.checked) Icons.Rounded.CheckBox
                      else Icons.Rounded.CheckBoxOutlineBlank,
                    contentDescription = null,
                    tint = if (item.checked) colorTag.accentColor() else MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                OutlinedTextField(
                  value = item.text,
                  onValueChange = { checklistItems[idx] = item.copy(text = it) },
                  modifier = Modifier.weight(1f),
                  placeholder = { Text("List item...") },
                  singleLine = true,
                  shape = RoundedCornerShape(12.dp),
                )
                IconButton(
                  onClick = { if (checklistItems.size > 1) checklistItems.removeAt(idx) },
                  modifier = Modifier.size(32.dp),
                ) {
                  Icon(Icons.Rounded.Close, contentDescription = "Remove item", modifier = Modifier.size(16.dp))
                }
              }
            }
            TextButton(
              onClick = {
                checklistItems.add(NoteChecklistItem(UUID.randomUUID().toString(), ""))
              },
            ) {
              Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              Text("Add Item")
            }
          }
        } else {
          OutlinedTextField(
            value = content,
            onValueChange = { content = it },
            modifier = Modifier.fillMaxWidth().heightIn(min = 160.dp),
            label = {
              Text(
                if (formatMode == NoteFormatMode.BULLETS) "One bullet per line"
                else "Write your note...",
              )
            },
            shape = RoundedCornerShape(14.dp),
          )
        }

        // Category picker
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          NoteCategories.DEFAULT_LIST.forEach { cat ->
            FilterChip(
              selected = category == cat,
              onClick = { category = cat },
              label = { Text(cat) },
            )
          }
        }

        // Color tag dots
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Accent",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          NoteColorTag.entries.forEach { tag ->
            val selected = colorTag == tag
            Box(
              modifier =
                Modifier
                  .size(if (selected) 28.dp else 24.dp)
                  .clip(CircleShape)
                  .background(tag.accentColor())
                  .border(
                    width = if (selected) 2.5.dp else 0.dp,
                    color = if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                    shape = CircleShape,
                  )
                  .clickable { colorTag = tag },
            )
          }
        }

        Spacer(Modifier.height(4.dp))

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          TextButton(
            onClick = onDelete,
            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
          ) {
            Text("Delete")
          }
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = onDismiss) { Text("Cancel") }
            Button(
              onClick = {
                val cleanedChecklist = checklistItems.filter { it.text.isNotBlank() }
                val finalContent =
                  if (formatMode == NoteFormatMode.CHECKLIST) {
                    NotesViewModel.checklistToText(cleanedChecklist)
                  } else {
                    content.trim()
                  }
                onSave(
                  initialNote.copy(
                    title = title.trim().ifBlank { finalContent.lines().firstOrNull()?.take(42) ?: "Untitled Note" },
                    content = finalContent,
                    formatMode = formatMode,
                    checklist = if (formatMode == NoteFormatMode.CHECKLIST) cleanedChecklist else emptyList(),
                    colorTag = colorTag,
                    category = category,
                    pinned = pinned,
                  ),
                )
              },
              shape = RoundedCornerShape(12.dp),
            ) {
              Text("Save Note", fontWeight = FontWeight.SemiBold)
            }
          }
        }
                }
        }
      }
    }
  }
}

private fun formatNoteTime(timestampMs: Long): String {
  val fmt = SimpleDateFormat("MMM d · h:mm a", Locale.US)
  return fmt.format(Date(timestampMs))
}
