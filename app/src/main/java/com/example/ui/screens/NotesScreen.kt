package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.NoteAlt
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.NoteCategory
import com.example.data.UserNote
import com.example.ui.viewmodel.NoteActionState
import com.example.ui.viewmodel.NotesUiState
import com.example.ui.viewmodel.NotesViewModel
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotesScreen(
  viewModel: NotesViewModel,
  onBack: () -> Unit
) {
  val notesState by viewModel.notesState.collectAsStateWithLifecycle()
  val actionState by viewModel.actionState.collectAsStateWithLifecycle()
  val snackbarHostState = remember { SnackbarHostState() }

  var selectedCategoryFilter by remember { mutableStateOf<NoteCategory?>(null) }
  var showEditorDialog by remember { mutableStateOf(false) }
  var editingNote by remember { mutableStateOf<UserNote?>(null) }

  LaunchedEffect(actionState) {
    when (val state = actionState) {
      is NoteActionState.Saved -> {
        snackbarHostState.showSnackbar(state.message)
        viewModel.clearActionState()
      }
      is NoteActionState.Error -> {
        snackbarHostState.showSnackbar(state.message)
        viewModel.clearActionState()
      }
      else -> Unit
    }
  }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("የእኔ ማስታወሻዎች (Cloud Notes)") },
        navigationIcon = {
          IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "ተመለስ")
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(
          containerColor = MaterialTheme.colorScheme.primaryContainer,
          titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
        )
      )
    },
    snackbarHost = { SnackbarHost(snackbarHostState) },
    floatingActionButton = {
      FloatingActionButton(
        onClick = {
          editingNote = null
          showEditorDialog = true
        },
        modifier = Modifier.testTag("add_note_fab")
      ) {
        Icon(Icons.Default.Add, contentDescription = "አዲስ ማስታወሻ ጨምር")
      }
    }
  ) { innerPadding ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding)
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState())
          .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        FilterChip(
          selected = selectedCategoryFilter == null,
          onClick = { selectedCategoryFilter = null },
          label = { Text("ሁሉም") }
        )
        NoteCategory.entries.forEach { category ->
          FilterChip(
            selected = selectedCategoryFilter == category,
            onClick = {
              selectedCategoryFilter = if (selectedCategoryFilter == category) null else category
            },
            label = { Text(category.labelAm) }
          )
        }
      }

      when (val state = notesState) {
        is NotesUiState.Loading -> {
          Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
          ) {
            CircularProgressIndicator()
          }
        }
        is NotesUiState.Error -> {
          Box(
            modifier = Modifier
              .fillMaxSize()
              .padding(16.dp),
            contentAlignment = Alignment.Center
          ) {
            Card(
              colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.errorContainer
              )
            ) {
              Text(
                text = state.message,
                modifier = Modifier.padding(16.dp),
                color = MaterialTheme.colorScheme.onErrorContainer
              )
            }
          }
        }
        is NotesUiState.Success -> {
          val filteredNotes = remember(state.notes, selectedCategoryFilter) {
            val filter = selectedCategoryFilter
            if (filter == null) state.notes
            else state.notes.filter { it.resolvedCategory() == filter }
          }

          if (filteredNotes.isEmpty()) {
            Box(
              modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
              contentAlignment = Alignment.Center
            ) {
              Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                Icon(
                  imageVector = Icons.Default.NoteAlt,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(48.dp)
                )
                Text(
                  text = "ምንም ማስታወሻ የለም",
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold
                )
                Text(
                  text = "ስለ ኩሪሙክ ወረዳ የግል ማስታወሻዎችን ወይም የ AI ረዳት ምላሾችን እዚህ ማስቀመጥ ይችላሉ።",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
            }
          } else {
            LazyColumn(
              modifier = Modifier.fillMaxSize(),
              contentPadding = PaddingValues(16.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
              items(filteredNotes, key = { it.id }) { note ->
                NoteItemCard(
                  note = note,
                  onEdit = {
                    editingNote = note
                    showEditorDialog = true
                  },
                  onDelete = {
                    if (note.id.isNotBlank()) {
                      viewModel.deleteNote(note.id)
                    }
                  }
                )
              }
            }
          }
        }
      }
    }
  }

  if (showEditorDialog) {
    NoteEditorDialog(
      initialNote = editingNote,
      isSaving = actionState is NoteActionState.Saving,
      onDismiss = { showEditorDialog = false },
      onSave = { title, content, category ->
        val current = editingNote
        if (current == null) {
          viewModel.addNote(title, content, category)
        } else {
          viewModel.updateNote(current.id, title, content, category)
        }
        showEditorDialog = false
      }
    )
  }
}

@Composable
private fun NoteItemCard(
  note: UserNote,
  onEdit: () -> Unit,
  onDelete: () -> Unit
) {
  val displayTimestamp = note.updatedAt ?: note.createdAt ?: Timestamp.now()
  val formattedDate = remember(displayTimestamp) {
    SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(displayTimestamp.toDate())
  }

  Card(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(16.dp),
    colors = CardDefaults.cardColors(
      containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    )
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        AssistChip(
          onClick = {},
          label = { Text(note.resolvedCategory().labelAm) }
        )
        Row {
          IconButton(onClick = onEdit) {
            Icon(Icons.Default.Edit, contentDescription = "ማስታወሻ አርትዕ")
          }
          IconButton(onClick = onDelete) {
            Icon(
              Icons.Default.Delete,
              contentDescription = "ማስታወሻ ሰርዝ",
              tint = MaterialTheme.colorScheme.error
            )
          }
        }
      }

      Text(
        text = note.title,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis
      )

      Text(
        text = note.content,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurface
      )

      Text(
        text = formattedDate,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )
    }
  }
}

@Composable
private fun NoteEditorDialog(
  initialNote: UserNote?,
  isSaving: Boolean,
  onDismiss: () -> Unit,
  onSave: (title: String, content: String, category: NoteCategory) -> Unit
) {
  var title by remember(initialNote) { mutableStateOf(initialNote?.title.orEmpty()) }
  var content by remember(initialNote) { mutableStateOf(initialNote?.content.orEmpty()) }
  var category by remember(initialNote) {
    mutableStateOf(initialNote?.resolvedCategory() ?: NoteCategory.GENERAL)
  }

  val trimmedTitle = title.trim()
  val trimmedContent = content.trim()
  val isValid = trimmedTitle.length in 1..120 && trimmedContent.length in 1..4000

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(if (initialNote == null) "አዲስ ማስታወሻ" else "ማስታወሻ አርትዕ")
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
          value = title,
          onValueChange = { if (it.length <= 120) title = it },
          label = { Text("ርዕስ (Title)") },
          singleLine = true,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("note_title_input")
        )

        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          NoteCategory.entries.forEach { option ->
            FilterChip(
              selected = category == option,
              onClick = { category = option },
              label = { Text(option.labelAm) }
            )
          }
        }

        OutlinedTextField(
          value = content,
          onValueChange = { if (it.length <= 4000) content = it },
          label = { Text("ዝርዝር ማስታወሻ (Content)") },
          minLines = 3,
          maxLines = 6,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("note_content_input")
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { onSave(trimmedTitle, trimmedContent, category) },
        enabled = isValid && !isSaving,
        modifier = Modifier.testTag("save_note_button")
      ) {
        Text("አስቀምጥ")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("ተው")
      }
    }
  )
}
