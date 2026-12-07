package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.NoteCategory
import com.example.data.NotesRepository
import com.example.data.UserNote
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface NotesUiState {
  data object Loading : NotesUiState
  data class Success(val notes: List<UserNote>) : NotesUiState
  data class Error(val message: String) : NotesUiState
}

sealed interface NoteActionState {
  data object Idle : NoteActionState
  data object Saving : NoteActionState
  data class Saved(val message: String) : NoteActionState
  data class Error(val message: String) : NoteActionState
}

class NotesViewModel(
  private val repository: NotesRepository,
  private val currentUserId: String
) : ViewModel() {

  val notesState: StateFlow<NotesUiState> = repository.observeNotes(currentUserId)
    .map<List<UserNote>, NotesUiState> { NotesUiState.Success(it) }
    .catch { error ->
      val firestoreError = generateSequence(error) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull()
      if (firestoreError == null && error is CancellationException) throw error
      val rootError = firestoreError ?: error
      Log.w(TAG, "Error observing notes", rootError)
      emit(NotesUiState.Error(rootError.localizedMessage ?: "ማስታወሻዎችን ማንበብ አልተቻለም።"))
    }
    .stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
      initialValue = NotesUiState.Loading
    )

  private val _actionState = MutableStateFlow<NoteActionState>(NoteActionState.Idle)
  val actionState: StateFlow<NoteActionState> = _actionState.asStateFlow()

  fun addNote(title: String, content: String, category: NoteCategory) {
    viewModelScope.launch {
      _actionState.value = NoteActionState.Saving
      val result = repository.addNote(title, content, category)
      _actionState.value = result.fold(
        onSuccess = { NoteActionState.Saved("ማስታወሻው በተሳካ ሁኔታ ተቀምጧል።") },
        onFailure = { NoteActionState.Error(it.localizedMessage ?: "ማስታወሻውን ማስቀመጥ አልተቻለም።") }
      )
    }
  }

  fun updateNote(noteId: String, title: String, content: String, category: NoteCategory) {
    viewModelScope.launch {
      _actionState.value = NoteActionState.Saving
      val result = repository.updateNote(noteId, title, content, category)
      _actionState.value = result.fold(
        onSuccess = { NoteActionState.Saved("ማስታወሻው ተሻሽሏል።") },
        onFailure = { NoteActionState.Error(it.localizedMessage ?: "ማስታወሻውን ማሻሻል አልተቻለም።") }
      )
    }
  }

  fun deleteNote(noteId: String) {
    viewModelScope.launch {
      _actionState.value = NoteActionState.Saving
      val result = repository.deleteNote(noteId)
      _actionState.value = result.fold(
        onSuccess = { NoteActionState.Saved("ማስታወሻው ተሰርዟል።") },
        onFailure = { NoteActionState.Error(it.localizedMessage ?: "ማስታወሻውን መሰረዝ አልተቻለም።") }
      )
    }
  }

  fun clearActionState() {
    _actionState.value = NoteActionState.Idle
  }

  private companion object {
    const val TAG = "NotesViewModel"
    const val STOP_TIMEOUT_MILLIS = 5000L
  }
}
