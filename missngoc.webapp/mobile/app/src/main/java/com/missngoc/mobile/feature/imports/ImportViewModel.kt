package com.missngoc.mobile.feature.imports

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.missngoc.mobile.R
import com.missngoc.mobile.core.util.UiText
import com.missngoc.mobile.data.remote.ImportPreviewDto
import com.missngoc.mobile.data.remote.ImportSpecDto
import com.missngoc.mobile.data.remote.PickedFile
import com.missngoc.mobile.data.remote.toUserMessage
import com.missngoc.mobile.data.repository.ExportedFile
import com.missngoc.mobile.data.repository.ImportSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ImportBusy { Checking, Saving, Template }

data class ImportUiState(
    val type: String,
    val spec: ImportSpecDto? = null,
    val specError: String? = null,
    val file: PickedFile? = null,
    val preview: ImportPreviewDto? = null,
    val busy: ImportBusy? = null,
    /** "Tạo prompt cho chatbot" sheet. */
    val promptOpen: Boolean = false,
    /** Preview rows shown; 50 more at a time. */
    val shownRows: Int = ROWS_STEP,
) {
    val canSave: Boolean get() = preview?.canSave == true && busy == null
}

sealed interface ImportEvent {
    data class Message(val text: UiText) : ImportEvent
    /** Saved: the screen closes; the list behind it reloads. */
    data object Saved : ImportEvent
    data class Exported(val file: ExportedFile) : ImportEvent
}

/**
 * Nhập từ Excel (web: ImportModal.tsx): the format, the template, the chatbot prompt, then a file checked with
 * dryRun and saved only when every row is valid. The chosen file survives process death and is checked again.
 */
class ImportViewModel(
    type: String,
    private val targetId: String,
    private val handle: SavedStateHandle,
    private val source: ImportSource,
) : ViewModel() {
    private val _state = MutableStateFlow(ImportUiState(type = type, promptOpen = handle[KEY_PROMPT] ?: false))
    val uiState: StateFlow<ImportUiState> = _state.asStateFlow()

    private val _events = Channel<ImportEvent>(Channel.BUFFERED)
    val events: Flow<ImportEvent> = _events.receiveAsFlow()

    private val type: String get() = _state.value.type

    init {
        loadSpec()
        handle.get<PickedFile>(KEY_FILE)?.let { check(it, quiet = true) }
    }

    fun loadSpec() {
        viewModelScope.launch {
            try {
                val spec = source.spec(type, targetId)
                _state.update { it.copy(spec = spec, specError = null) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(specError = e.toUserMessage()) }
            }
        }
    }

    /** A file from the picker: checked at once (dryRun), nothing saved. */
    fun choose(file: PickedFile) {
        if (_state.value.busy != null) return
        check(file, quiet = false)
    }

    private fun check(file: PickedFile, quiet: Boolean) {
        handle[KEY_FILE] = file
        _state.update { it.copy(file = file, busy = ImportBusy.Checking, shownRows = ROWS_STEP) }
        viewModelScope.launch {
            try {
                val preview = source.upload(type, targetId, file, dryRun = true)
                _state.update { it.copy(preview = preview) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(preview = null) }
                if (quiet) {
                    // After process death the file may no longer be readable: start again from "Chọn file"
                    handle.remove<PickedFile>(KEY_FILE)
                    _state.update { it.copy(file = null) }
                } else {
                    send(ImportEvent.Message(UiText.Raw(e.toUserMessage())))
                }
            } finally {
                _state.update { it.copy(busy = null) }
            }
        }
    }

    /** "Lưu N dòng": saved closes; still refused shows the new preview. */
    fun save() {
        val state = _state.value
        val file = state.file ?: return
        if (!state.canSave) return
        _state.update { it.copy(busy = ImportBusy.Saving) }
        viewModelScope.launch {
            try {
                val res = source.upload(type, targetId, file, dryRun = false)
                if (res.saved) {
                    handle.remove<PickedFile>(KEY_FILE)
                    send(ImportEvent.Message(UiText.Res(R.string.import_saved, listOf(res.summary.total))))
                    send(ImportEvent.Saved)
                } else {
                    _state.update { it.copy(preview = res, shownRows = ROWS_STEP) }
                    send(ImportEvent.Message(UiText.Res(R.string.import_still_invalid)))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                send(ImportEvent.Message(UiText.Raw(e.toUserMessage())))
            } finally {
                _state.update { it.copy(busy = null) }
            }
        }
    }

    /** "Tải file mẫu". */
    fun downloadTemplate() {
        if (_state.value.busy != null) return
        _state.update { it.copy(busy = ImportBusy.Template) }
        viewModelScope.launch {
            try {
                send(ImportEvent.Exported(source.template(type, targetId)))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                send(ImportEvent.Message(UiText.Raw(e.toUserMessage())))
            } finally {
                _state.update { it.copy(busy = null) }
            }
        }
    }

    fun openPrompt() = setPrompt(true)

    fun closePrompt() = setPrompt(false)

    private fun setPrompt(open: Boolean) {
        _state.update { it.copy(promptOpen = open) }
        handle[KEY_PROMPT] = open
    }

    fun showMoreRows() = _state.update { it.copy(shownRows = it.shownRows + ROWS_STEP) }

    private suspend fun send(event: ImportEvent) = _events.send(event)

    private companion object {
        const val KEY_FILE = "import.file"
        const val KEY_PROMPT = "import.prompt"
    }
}
