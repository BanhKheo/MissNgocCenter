package com.missngoc.mobile.feature.answerkeys

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.missngoc.mobile.R
import com.missngoc.mobile.core.util.SubmissionStatus
import com.missngoc.mobile.core.util.UiText
import com.missngoc.mobile.data.remote.AiPreviewDto
import com.missngoc.mobile.data.remote.ExamDto
import com.missngoc.mobile.data.remote.PickedFile
import com.missngoc.mobile.data.remote.toUserMessage
import com.missngoc.mobile.data.repository.AiAnswerSource
import com.missngoc.mobile.data.repository.ExportedFile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AiBusy { Template, Parse, Apply }

data class AiAnswerUiState(
    val exam: ExamDto? = null,
    val prompt: String = "",
    val promptError: String? = null,
    /** The tables pasted. */
    val text: String = "",
    val preview: AiPreviewDto? = null,
    val busy: AiBusy? = null,
    /** "Thay đáp án hiện tại và chấm lại N bài đã chấm?" */
    val confirmApply: Boolean = false,
) {
    /** Papers whose score the new key changes. */
    val graded: Int get() = exam?.let { (it.counts[SubmissionStatus.GRADED] ?: 0) + (it.counts[SubmissionStatus.NEEDS_REVIEW] ?: 0) } ?: 0
    val canApply: Boolean get() = preview != null && preview.result.errors.isEmpty() && busy == null
}

sealed interface AiAnswerEvent {
    data class Message(val text: UiText, val long: Boolean = false) : AiAnswerEvent
    data class Exported(val file: ExportedFile) : AiAnswerEvent
    /** Saved: back to Đáp án, which reloads. */
    data object Done : AiAnswerEvent
}

/**
 * Soạn đáp án bằng AI (web: AiAnswerModal.tsx): template, prompt, then the AI's file or pasted tables read as a
 * preview, saved with "Lưu đáp án". The pasted text survives process death; the preview survives rotation.
 */
class AiAnswerViewModel(
    private val examId: String,
    private val handle: SavedStateHandle,
    private val source: AiAnswerSource,
) : ViewModel() {
    private val _state = MutableStateFlow(AiAnswerUiState(text = handle[KEY_TEXT] ?: ""))
    val uiState: StateFlow<AiAnswerUiState> = _state.asStateFlow()

    private val _events = Channel<AiAnswerEvent>(Channel.BUFFERED)
    val events: Flow<AiAnswerEvent> = _events.receiveAsFlow()

    init {
        viewModelScope.launch {
            try {
                val prompt = source.prompt(examId)
                _state.update { it.copy(prompt = prompt, promptError = null) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(promptError = e.toUserMessage()) }
                _events.send(AiAnswerEvent.Message(UiText.Raw(e.toUserMessage())))
            }
        }
        viewModelScope.launch {
            runCatching { source.exam(examId) }.getOrNull()?.let { exam -> _state.update { it.copy(exam = exam) } }
        }
    }

    fun setText(text: String) {
        _state.update { it.copy(text = text) }
        handle[KEY_TEXT] = text
    }

    /** "Tải Excel mẫu". */
    fun downloadTemplate() = run(AiBusy.Template) { _events.send(AiAnswerEvent.Exported(source.template(examId))) }

    /** "Chọn file Excel AI trả về". */
    fun readFile(file: PickedFile) = parse { source.parseFile(examId, file) }

    /** "Đọc bảng đã dán". */
    fun readText() {
        val text = _state.value.text
        if (text.isBlank()) return
        parse { source.parseText(examId, text) }
    }

    private fun parse(read: suspend () -> AiPreviewDto) {
        if (_state.value.busy != null) return
        _state.update { it.copy(busy = AiBusy.Parse) }
        viewModelScope.launch {
            try {
                val preview = read()
                _state.update { it.copy(preview = preview) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(preview = null) }
                _events.send(AiAnswerEvent.Message(UiText.Raw(e.toUserMessage())))
            } finally {
                _state.update { it.copy(busy = null) }
            }
        }
    }

    /** "Bỏ kết quả này". */
    fun discard() = _state.update { it.copy(preview = null, confirmApply = false) }

    /** "Lưu đáp án": with graded papers the web asks first. */
    fun askApply() {
        val state = _state.value
        if (!state.canApply) return
        if (state.graded > 0) _state.update { it.copy(confirmApply = true) } else apply()
    }

    fun dismissApply() = _state.update { it.copy(confirmApply = false) }

    fun apply() {
        val preview = _state.value.preview ?: return
        _state.update { it.copy(confirmApply = false) }
        if (!_state.value.canApply) return
        run(AiBusy.Apply) {
            val res = source.apply(examId, preview.tables)
            when {
                res.needRegrade > 0 -> _events.send(AiAnswerEvent.Message(UiText.Res(R.string.keys_saved_regrade, listOf(res.needRegrade)), long = true))
                res.rescored > 0 -> _events.send(AiAnswerEvent.Message(UiText.Res(R.string.keys_saved_rescored, listOf(res.rescored))))
                else -> _events.send(AiAnswerEvent.Message(UiText.Res(R.string.keys_saved)))
            }
            handle.remove<String>(KEY_TEXT)
            _events.send(AiAnswerEvent.Done)
        }
    }

    private fun run(kind: AiBusy, action: suspend () -> Unit) {
        if (_state.value.busy != null) return
        _state.update { it.copy(busy = kind) }
        viewModelScope.launch {
            try {
                action()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _events.send(AiAnswerEvent.Message(UiText.Raw(e.toUserMessage())))
            } finally {
                _state.update { it.copy(busy = null) }
            }
        }
    }

    private companion object {
        const val KEY_TEXT = "ai.text"
    }
}
