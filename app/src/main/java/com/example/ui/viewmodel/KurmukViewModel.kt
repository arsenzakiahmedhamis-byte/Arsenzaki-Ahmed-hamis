package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

private const val TAG = "KurmukViewModel"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
  "unavailable",
  "overloaded",
  "high demand",
  "resource exhausted",
  "resource_exhausted",
  "quota",
  "rate limit",
  "too many requests",
  "deadline exceeded",
)

sealed interface AiChatState {
  data object Idle : AiChatState
  data object Loading : AiChatState
  data class Streaming(val text: String) : AiChatState
  data class Success(val text: String) : AiChatState
  data class Error(val message: String) : AiChatState
}

class KurmukViewModel : ViewModel() {

  private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
    Firebase.ai.generativeModel(
      modelName = modelName,
      generationConfig = generationConfig {
        thinkingConfig = thinkingConfig {
          thinkingLevel = level
        }
      }
    )

  private val primaryModel by lazy {
    createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
  }

  private val fallbackModel by lazy {
    createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
  }

  private val _aiState = MutableStateFlow<AiChatState>(AiChatState.Idle)
  val aiState: StateFlow<AiChatState> = _aiState.asStateFlow()

  private fun isTransientAiFailure(e: Exception): Boolean {
    if (e is RequestTimeoutException || e is QuotaExceededException) {
      return true
    }
    if (e is ServerException) {
      val message = e.message.orEmpty().lowercase()
      if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
        return false
      }
      return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
        TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
    }
    return false
  }

  private suspend fun <T> runWithFallback(
    block: suspend (GenerativeModel) -> T
  ): T {
    try {
      return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
    } catch (e: TimeoutCancellationException) {
      currentCoroutineContext().ensureActive()
      Log.w(TAG, "Primary model timed out; falling back", e)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (!isTransientAiFailure(e)) {
        throw e
      }
      Log.w(TAG, "Primary model hit transient error; falling back", e)
    }
    return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
  }

  fun askKurmukAi(userQuestion: String) {
    if (userQuestion.isBlank()) return
    viewModelScope.launch {
      _aiState.value = AiChatState.Loading
      try {
        val systemPrompt = "እርስዎ የኩሪሙክ ወረዳ (በቤንሻንጉል ጉሙዝ ክልል አሶሳ ዞን የሚገኝ) ባለሙያ እና ረዳት ነዎት። ስለ ወረዳው ስፋት፣ ገጽታ፣ ጉለ ተራራ፣ ማዕድናት (ወርቅ)፣ ወንዞች፣ ቀበሌዎች፣ ህዝብ አኗኗር፣ አመጋገብ፣ ጋብቻ፣ ሀዘን እና እንግዳ አቀባበል ጥያቄዎችን በአማርኛ ቋንቋ በዝርዝር እና በአክብሮት ይመልሱ።"
        val fullPrompt = "$systemPrompt\n\nተጠቃሚው የጠየቀው ጥያቄ፦ $userQuestion"

        val fullText = runWithFallback { model ->
          val sb = StringBuilder()
          model.generateContentStream(fullPrompt).collect { chunk ->
            val delta = chunk.text
            if (!delta.isNullOrEmpty()) {
              sb.append(delta)
              _aiState.value = AiChatState.Streaming(sb.toString())
            }
          }
          sb.toString()
        }

        if (fullText.isNotBlank()) {
          _aiState.value = AiChatState.Success(fullText)
        } else {
          _aiState.value = AiChatState.Error("ምንም ምላሽ አልተገኘም።")
        }
      } catch (e: TimeoutCancellationException) {
        Log.e(TAG, "AI timed out", e)
        _aiState.value = AiChatState.Error("የጊዜ ገደብ አልፏል። እባክዎ እንደገና ይሞክሩ።")
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "AI generation failed", e)
        _aiState.value = AiChatState.Error(e.localizedMessage ?: "ስህተት አጋጥሟል።")
      }
    }
  }
}
