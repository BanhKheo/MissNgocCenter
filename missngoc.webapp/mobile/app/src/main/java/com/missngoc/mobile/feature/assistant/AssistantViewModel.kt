package com.missngoc.mobile.feature.assistant

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.missngoc.mobile.data.remote.ChatMessage
import com.missngoc.mobile.data.remote.toUserMessage
import com.missngoc.mobile.data.repository.AssistantSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AssistantUiState(
    /** assistant/status.enabled: the button shows. */
    val enabled: Boolean = false,
    /** The month's budget is spent: banner, input disabled. */
    val paused: Boolean = false,
    val messages: List<ChatMessage> = emptyList(),
    val text: String = "",
    val busy: Boolean = false,
    val error: String? = null,
    /** Goes up each time the chat opens, so the welcome types its greeting again. */
    val openings: Int = 0,
) {
    val canSend: Boolean get() = !paused && !busy && text.isNotBlank()
}

private data class Chat(
    val messages: List<ChatMessage> = emptyList(),
    val text: String = "",
    val busy: Boolean = false,
    val error: String? = null,
    val openings: Int = 0,
)

/**
 * Trợ lý AI (web: AssistantFab.tsx). Scoped to the activity: the chat survives rotation and closing the sheet, and
 * goes with the app, as on the web. A change of account ([userId]) clears it.
 */
class AssistantViewModel(private val source: AssistantSource, userId: Flow<String?>) : ViewModel() {
    private val chat = MutableStateFlow(Chat())

    val uiState: StateFlow<AssistantUiState> = combine(chat, source.status) { chat, status ->
        AssistantUiState(
            enabled = status?.enabled == true,
            paused = status?.paused == true,
            messages = chat.messages,
            text = chat.text,
            busy = chat.busy,
            error = chat.error,
            openings = chat.openings,
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, AssistantUiState())

    init {
        viewModelScope.launch { userId.distinctUntilChanged().drop(1).collect { chat.value = Chat() } }
    }

    fun opened() = chat.update { it.copy(openings = it.openings + 1) }

    fun setText(text: String) = chat.update { it.copy(text = text.take(MAX_QUESTION)) }

    /** A question typed, or a suggestion's full question. */
    fun send(question: String = chat.value.text) {
        val q = question.trim()
        if (q.isEmpty() || chat.value.busy || uiState.value.paused) return
        val next = chat.value.messages + ChatMessage("user", q)
        chat.update { it.copy(messages = next, text = "", error = null, busy = true) }
        viewModelScope.launch {
            try {
                val reply = source.chat(messagesToSend(next))
                chat.update { it.copy(messages = next + ChatMessage("assistant", reply)) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                chat.update { it.copy(error = e.toUserMessage()) }
                // The budget may have just run out: ask the status again
                runCatching { source.refreshStatus() }
            } finally {
                chat.update { it.copy(busy = false) }
            }
        }
    }

    /** "Trò chuyện mới". */
    fun reset() {
        if (chat.value.busy) return
        chat.update { it.copy(messages = emptyList(), error = null) }
    }
}
