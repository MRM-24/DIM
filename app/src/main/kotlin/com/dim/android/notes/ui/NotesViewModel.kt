package com.dim.android.notes.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.dim.android.notes.data.NotesRepository
import com.dim.android.widget.DimQuickWidgetProvider
import com.dim.android.notes.model.NoteChecklistItem
import com.dim.android.notes.model.NoteColorTag
import com.dim.android.notes.model.NoteFormatMode
import com.dim.android.notes.model.NoteItem
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class NotesUiState(
  val allNotes: List<NoteItem> = emptyList(),
  val filteredNotes: List<NoteItem> = emptyList(),
  val searchQuery: String = "",
  val selectedFilter: String = "All",
)

class NotesViewModel(application: Application) : AndroidViewModel(application) {
  private val repository = NotesRepository(application.applicationContext)
  private val searchQuery = MutableStateFlow("")
  private val selectedFilter = MutableStateFlow("All")

  private val notesState =
    repository.notesFlow.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = emptyList(),
    )

  val uiState: StateFlow<NotesUiState> =
    combine(notesState, searchQuery, selectedFilter) { notes, query, filter ->
      val sorted =
        notes.sortedWith(
          compareByDescending<NoteItem> { it.pinned }.thenByDescending { it.updatedAtMs },
        )
      val q = query.trim().lowercase()
      val filtered =
        sorted.filter { note ->
          val matchesFilter =
            when (filter) {
              "All" -> true
              "Pinned" -> note.pinned
              "Checklists" -> note.formatMode == NoteFormatMode.CHECKLIST
              "Bullets" -> note.formatMode == NoteFormatMode.BULLETS
              else -> note.category.equals(filter, ignoreCase = true)
            }
          val matchesQuery =
            q.isBlank() ||
              note.title.lowercase().contains(q) ||
              note.content.lowercase().contains(q) ||
              note.category.lowercase().contains(q) ||
              note.checklist.any { it.text.lowercase().contains(q) }
          matchesFilter && matchesQuery
        }
      NotesUiState(
        allNotes = sorted,
        filteredNotes = filtered,
        searchQuery = query,
        selectedFilter = filter,
      )
    }.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = NotesUiState(),
    )

  fun setSearchQuery(query: String) {
    searchQuery.value = query
  }

  fun setFilter(filter: String) {
    selectedFilter.value = filter
  }

  fun upsertNote(note: NoteItem) {
    viewModelScope.launch {
      val now = System.currentTimeMillis()
      val normalized =
        note.copy(
          title = note.title.trim(),
          updatedAtMs = now,
        )
      val current = notesState.value.toMutableList()
      val idx = current.indexOfFirst { it.id == normalized.id }
      if (idx >= 0) {
        current[idx] = normalized
      } else {
        current.add(0, normalized.copy(createdAtMs = now))
      }
      repository.saveNotes(current)
      syncWidgetWithNotes(current)
    }
  }

  fun deleteNote(noteId: String) {
    viewModelScope.launch {
      val remaining = notesState.value.filterNot { it.id == noteId }
      repository.saveNotes(remaining)
      syncWidgetWithNotes(remaining)
    }
  }

  fun togglePin(noteId: String) {
    viewModelScope.launch {
      val updated =
        notesState.value.map { note ->
          if (note.id == noteId) note.copy(pinned = !note.pinned, updatedAtMs = System.currentTimeMillis())
          else note
        }
      repository.saveNotes(updated)
      syncWidgetWithNotes(updated)
    }
  }

  private fun syncWidgetWithNotes(notes: List<NoteItem>) {
    val top =
      notes.sortedWith(
        compareByDescending<NoteItem> { it.pinned }.thenByDescending { it.updatedAtMs },
      ).firstOrNull()
    val preview =
      top?.content?.takeIf { it.isNotBlank() }
        ?: top?.checklist?.joinToString(" · ") { it.text }
    DimQuickWidgetProvider.syncLatestNoteSnapshot(getApplication(), top?.title, preview)
  }

  fun toggleChecklistItem(noteId: String, itemId: String) {
    viewModelScope.launch {
      val updated =
        notesState.value.map { note ->
          if (note.id != noteId) return@map note
          val nextList =
            note.checklist.map { item ->
              if (item.id == itemId) item.copy(checked = !item.checked) else item
            }
          note.copy(checklist = nextList, updatedAtMs = System.currentTimeMillis())
        }
      repository.saveNotes(updated)
    }
  }

  fun saveExternalNote(
    text: String,
    titleHint: String? = null,
    category: String = "Dictated",
    sourceLabel: String? = "Dictation",
    colorTag: NoteColorTag = NoteColorTag.GOLD,
  ) {
    val clean = text.trim()
    if (clean.isBlank()) return
    val lines = clean.lines().map { it.trim() }.filter { it.isNotBlank() }
    val looksLikeBullets =
      lines.size >= 2 &&
        lines.count { it.startsWith("•") || it.startsWith("-") || it.startsWith("*") } >= 2
    val autoTitle =
      titleHint?.takeIf { it.isNotBlank() }
        ?: lines.firstOrNull()?.removePrefix("•")?.removePrefix("-")?.trim()?.take(48)
        ?: "Voice Note"

    val format = if (looksLikeBullets) NoteFormatMode.BULLETS else NoteFormatMode.TEXT
    val now = System.currentTimeMillis()
    val newNote =
      NoteItem(
        id = UUID.randomUUID().toString(),
        title = autoTitle,
        content = clean,
        formatMode = format,
        checklist =
          if (looksLikeBullets) {
            lines.map { line ->
              NoteChecklistItem(
                id = UUID.randomUUID().toString(),
                text = line.removePrefix("•").removePrefix("-").removePrefix("*").trim(),
              )
            }
          } else {
            emptyList()
          },
        colorTag = colorTag,
        pinned = false,
        category = category,
        createdAtMs = now,
        updatedAtMs = now,
        sourceLabel = sourceLabel,
      )
    upsertNote(newNote)
  }

  companion object {
    fun linesToChecklist(text: String): List<NoteChecklistItem> {
      return text
        .lines()
        .map { it.trim().removePrefix("•").removePrefix("-").removePrefix("*").removePrefix("[ ]").removePrefix("[x]").trim() }
        .filter { it.isNotBlank() }
        .map { NoteChecklistItem(id = UUID.randomUUID().toString(), text = it, checked = false) }
    }

    fun checklistToText(items: List<NoteChecklistItem>): String {
      return items.joinToString("\n") { it.text }
    }
  }
}
