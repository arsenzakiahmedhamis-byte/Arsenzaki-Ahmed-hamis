package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.NoteCategory
import com.example.ui.viewmodel.AiChatState
import com.example.ui.viewmodel.KurmukViewModel
import com.example.ui.viewmodel.NoteActionState
import com.example.ui.viewmodel.NotesViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiAssistantScreen(
  viewModel: KurmukViewModel,
  notesViewModel: NotesViewModel,
  onBack: () -> Unit
) {
  var questionText by remember { mutableStateOf("") }
  val aiState by viewModel.aiState.collectAsStateWithLifecycle()
  val noteActionState by notesViewModel.actionState.collectAsStateWithLifecycle()
  val snackbarHostState = remember { SnackbarHostState() }

  LaunchedEffect(noteActionState) {
    when (val state = noteActionState) {
      is NoteActionState.Saved -> {
        snackbarHostState.showSnackbar(state.message)
        notesViewModel.clearActionState()
      }
      is NoteActionState.Error -> {
        snackbarHostState.showSnackbar(state.message)
        notesViewModel.clearActionState()
      }
      else -> Unit
    }
  }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("የኩሪሙክ ወረዳ AI ረዳት") },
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
    bottomBar = {
      Surface(
        tonalElevation = 8.dp,
        modifier = Modifier.fillMaxWidth()
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          OutlinedTextField(
            value = questionText,
            onValueChange = { questionText = it },
            placeholder = { Text("ስለ ኩሪሙክ ወረዳ የሚፈልጉትን ይጠይቁ...") },
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(24.dp),
            maxLines = 3
          )
          IconButton(
            onClick = {
              if (questionText.isNotBlank()) {
                viewModel.askKurmukAi(questionText)
              }
            },
            colors = IconButtonDefaults.iconButtonColors(
              containerColor = MaterialTheme.colorScheme.primary,
              contentColor = MaterialTheme.colorScheme.onPrimary
            ),
            modifier = Modifier.size(48.dp)
          ) {
            Icon(imageVector = Icons.AutoMirrored.Filled.Send, contentDescription = "ላክ")
          }
        }
      }
    }
  ) { innerPadding ->
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding)
        .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
      item {
        Card(
          modifier = Modifier.fillMaxWidth(),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f))
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
              text = "የኩሪሙክ ወረዳ AI እውቀት",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.primary
            )
            Text(
              text = "ስለ ወረዳው ታሪክ፣ ወርቅ ማዕድናት፣ ባህል፣ ጂኦግራፊ ወይም እንግዳ አቀባበል ማንኛውንም ጥያቄ እዚህ መጠየቅ ይችላሉ።",
              style = MaterialTheme.typography.bodyMedium
            )
          }
        }
      }

      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          SuggestionChip(
            onClick = { questionText = "ስለ ጉለ ተራራ ተጨማሪ ንገረኝ" },
            label = { Text("ጉለ ተራራ") }
          )
          SuggestionChip(
            onClick = { questionText = "በወረዳው የሚገኙ የወርቅ ማዕድናት የት ይገኛሉ?" },
            label = { Text("የወርቅ ማዕድናት") }
          )
        }
      }

      when (val state = aiState) {
        is AiChatState.Idle -> {
          item {
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .padding(32.dp),
              contentAlignment = Alignment.Center
            ) {
              Text(
                text = "ጥያቄዎን ከታች አስገብተው ይላኩ።",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          }
        }
        is AiChatState.Loading -> {
          item {
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .padding(32.dp),
              contentAlignment = Alignment.Center
            ) {
              CircularProgressIndicator()
            }
          }
        }
        is AiChatState.Streaming -> {
          item {
            AiResponseCard(text = state.text + "...")
          }
        }
        is AiChatState.Success -> {
          item {
            AiResponseCard(
              text = state.text,
              isSaving = noteActionState is NoteActionState.Saving,
              onSaveAsNote = {
                val title = questionText.trim().take(120).ifBlank { "የኩሪሙክ AI ምላሽ" }
                val content = state.text.trim().take(4000)
                notesViewModel.addNote(
                  title = title,
                  content = content,
                  category = NoteCategory.AI_INSIGHT
                )
              }
            )
          }
        }
        is AiChatState.Error -> {
          item {
            Card(
              modifier = Modifier.fillMaxWidth(),
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
            ) {
              Text(
                text = state.message,
                modifier = Modifier.padding(16.dp),
                color = MaterialTheme.colorScheme.onErrorContainer
              )
            }
          }
        }
      }
    }
  }
}

@Composable
fun AiResponseCard(
  text: String,
  isSaving: Boolean = false,
  onSaveAsNote: (() -> Unit)? = null
) {
  Card(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(16.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      Text(
        text = "የ AI ምላሽ፦",
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.Bold
      )
      Spacer(modifier = Modifier.height(8.dp))
      Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium
      )
      if (onSaveAsNote != null) {
        Spacer(modifier = Modifier.height(12.dp))
        FilledTonalButton(
          onClick = onSaveAsNote,
          enabled = !isSaving,
          modifier = Modifier.testTag("save_ai_note_button")
        ) {
          Icon(
            imageVector = Icons.Default.BookmarkAdd,
            contentDescription = null,
            modifier = Modifier.size(18.dp)
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text("ማስታወሻ አድርገህ አስቀምጥ (Save to Notes)")
        }
      }
    }
  }
}
