package com.missngoc.mobile.feature.feedback

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.missngoc.mobile.R
import com.missngoc.mobile.core.util.UiText
import com.missngoc.mobile.data.remote.FeedbackDetailDto
import com.missngoc.mobile.data.remote.FeedbackRowDto
import com.missngoc.mobile.data.remote.Paged
import com.missngoc.mobile.data.remote.PickedFile
import com.missngoc.mobile.data.remote.toUserMessage
import com.missngoc.mobile.data.repository.FeedbackFilter
import com.missngoc.mobile.data.repository.FeedbackSource
import com.missngoc.mobile.feature.common.PageState
import com.missngoc.mobile.feature.common.Pager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// ───── Danh sách góp ý (web: FeedbackPage.tsx) ─────

data class FeedbackListUiState(
    val scope: FeedbackScope = FeedbackScope.Mine,
    /** What is typed; searched on the keyboard's search key, like the web's Enter. */
    val text: String = "",
    val filter: FeedbackFilter = FeedbackFilter(),
    val page: PageState<FeedbackRowDto> = PageState(),
    /** Feedback of mine with a reply not seen yet: dot on "Góp ý của tôi". */
    val unread: Int = 0,
    /** Shown beside the list on a wide window. */
    val selectedId: String? = null,
) {
    val filtered: Boolean get() = filter.keyword.isNotBlank() || filter.status != null || filter.type != null
}

class FeedbackListViewModel(private val handle: SavedStateHandle, private val source: FeedbackSource) : ViewModel() {
    private val form = MutableStateFlow(
        FeedbackListUiState(
            scope = if (handle.get<String>(KEY_SCOPE) == FeedbackScope.All.code) FeedbackScope.All else FeedbackScope.Mine,
            text = handle[KEY_TEXT] ?: "",
            selectedId = handle[KEY_SELECTED],
        ).let { it.copy(filter = FeedbackFilter(it.scope.code, handle[KEY_KEYWORD] ?: "", handle[KEY_STATUS], handle[KEY_TYPE])) }
    )
    private val pager = Pager<FeedbackFilter, FeedbackRowDto>(viewModelScope) { filter, page ->
        source.list(filter, page).let { Paged(it.items, it.total, it.page, it.pageSize) }
    }

    val uiState: StateFlow<FeedbackListUiState> = combine(form, pager.state, source.unread) { form, page, unread ->
        form.copy(page = page, unread = unread)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), form.value)

    init {
        pager.reload(form.value.filter)
        // A reply, a new feedback or a detail just read: reload, keeping what is on screen
        viewModelScope.launch { source.changes.drop(1).collect { pager.refresh() } }
    }

    fun setScope(scope: FeedbackScope) {
        handle[KEY_SCOPE] = scope.code
        setFilter { it.copy(scope = scope.code) }
        form.update { it.copy(scope = scope) }
    }

    fun setText(text: String) {
        handle[KEY_TEXT] = text
        form.update { it.copy(text = text) }
        // Clearing the field searches at once, as antd's allowClear
        if (text.isEmpty() && form.value.filter.keyword.isNotEmpty()) search()
    }

    /** The keyboard's search key. */
    fun search() = setFilter { it.copy(keyword = form.value.text.trim()) }

    fun setStatus(status: String?) = setFilter { it.copy(status = status) }

    fun setType(type: String?) = setFilter { it.copy(type = type) }

    fun clearFilters() {
        handle[KEY_TEXT] = ""
        form.update { it.copy(text = "") }
        setFilter { FeedbackFilter(scope = it.scope) }
    }

    private fun setFilter(change: (FeedbackFilter) -> FeedbackFilter) {
        val next = change(form.value.filter)
        handle[KEY_KEYWORD] = next.keyword
        handle[KEY_STATUS] = next.status
        handle[KEY_TYPE] = next.type
        form.update { it.copy(filter = next) }
        pager.reload(next)
    }

    fun select(id: String?) {
        handle[KEY_SELECTED] = id
        form.update { it.copy(selectedId = id) }
    }

    /** Just sent: show it on "Góp ý của tôi" (FeedbackPage's onCreated). */
    fun openCreated(id: String) {
        if (form.value.scope != FeedbackScope.Mine) setScope(FeedbackScope.Mine) else pager.refresh()
        select(id)
    }

    fun loadMore() = pager.loadMore()

    fun refresh() = pager.refresh()

    private companion object {
        const val KEY_SCOPE = "scope"
        const val KEY_TEXT = "text"
        const val KEY_KEYWORD = "keyword"
        const val KEY_STATUS = "status"
        const val KEY_TYPE = "type"
        const val KEY_SELECTED = "selected"
    }
}

// ───── Chi tiết góp ý (web: FeedbackDrawer.tsx) ─────

data class FeedbackDetailUiState(
    val loading: Boolean = true,
    val error: String? = null,
    val detail: FeedbackDetailDto? = null,
    /** SYS.AD: status selector, "Viết phản hồi..." */
    val canAdmin: Boolean = false,
    val reply: String = "",
    val sending: Boolean = false,
    val statusSaving: Boolean = false,
    /** The signed-in account: its own replies sit on the right. */
    val meId: String? = null,
)

class FeedbackDetailViewModel(
    private val id: String,
    private val source: FeedbackSource,
    canAdmin: Boolean,
    meId: String?,
    private val handle: SavedStateHandle = SavedStateHandle(),
) : ViewModel() {
    private val _state = MutableStateFlow(FeedbackDetailUiState(canAdmin = canAdmin, meId = meId, reply = handle[KEY_REPLY] ?: ""))
    val uiState: StateFlow<FeedbackDetailUiState> = _state.asStateFlow()
    private val _events = Channel<UiText>(Channel.BUFFERED)
    val events: Flow<UiText> = _events.receiveAsFlow()

    init {
        load()
    }

    fun load() {
        _state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            try {
                val detail = source.item(id)
                _state.update { it.copy(loading = false, detail = detail) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(loading = false, error = e.toUserMessage()) }
            }
        }
    }

    fun setReply(text: String) {
        val v = text.take(FeedbackLimits.REPLY_MAX)
        handle[KEY_REPLY] = v
        _state.update { it.copy(reply = v) }
    }

    fun send() {
        val s = _state.value
        val text = s.reply.trim()
        if (text.isEmpty() || s.sending || s.detail == null) return
        _state.update { it.copy(sending = true) }
        viewModelScope.launch {
            try {
                val next = source.reply(id, text)
                handle[KEY_REPLY] = ""
                _state.update { it.copy(detail = next, reply = "") }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _events.send(UiText.Raw(e.toUserMessage()))
            } finally {
                _state.update { it.copy(sending = false) }
            }
        }
    }

    /** SYS.AD only; the server refuses the others. */
    fun setStatus(status: String) {
        val s = _state.value
        if (!s.canAdmin || s.detail == null || s.detail.status == status || s.statusSaving) return
        _state.update { it.copy(statusSaving = true) }
        viewModelScope.launch {
            try {
                val next = source.setStatus(id, status)
                _state.update { it.copy(detail = next) }
                _events.send(UiText.Res(R.string.fb_status_changed))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _events.send(UiText.Raw(e.toUserMessage()))
            } finally {
                _state.update { it.copy(statusSaving = false) }
            }
        }
    }

    private companion object {
        const val KEY_REPLY = "reply"
    }
}

// ───── Gửi góp ý / báo lỗi (web: FeedbackFormModal.tsx) ─────

data class FeedbackFormUiState(
    val type: String = "BUG",
    val title: String = "",
    val content: String = "",
    val photos: List<PickedFile> = emptyList(),
    val submitted: Boolean = false,
    val saving: Boolean = false,
    /** The server refused: shown in the form, the input stays. */
    val error: String? = null,
) {
    val titleError: Int? get() = if (submitted) feedbackTitleError(title) else null
    val contentError: Int? get() = if (submitted) feedbackContentError(content) else null
    val canAddPhoto: Boolean get() = photos.size < FeedbackLimits.MAX_IMAGES
}

/** Sent: [id] opens on "Góp ý của tôi"; [message] says whether every photo went up. */
data class FeedbackSent(val id: String, val message: UiText)

/** Fields live in [handle] (photos as their `content://` addresses), so they survive rotation and process death. */
class FeedbackFormViewModel(private val handle: SavedStateHandle, private val source: FeedbackSource) : ViewModel() {
    private val _state = MutableStateFlow(
        FeedbackFormUiState(
            type = handle[KEY_TYPE] ?: "BUG",
            title = handle[KEY_TITLE] ?: "",
            content = handle[KEY_CONTENT] ?: "",
            photos = handle.get<ArrayList<PickedFile>>(KEY_PHOTOS).orEmpty(),
        )
    )
    val uiState: StateFlow<FeedbackFormUiState> = _state.asStateFlow()
    private val _events = Channel<FeedbackSent>(Channel.BUFFERED)
    val events: Flow<FeedbackSent> = _events.receiveAsFlow()

    fun setType(type: String) {
        handle[KEY_TYPE] = type
        _state.update { it.copy(type = type) }
    }

    fun setTitle(text: String) = text.take(FeedbackLimits.TITLE_MAX).let { v -> handle[KEY_TITLE] = v; _state.update { it.copy(title = v) } }

    fun setContent(text: String) = text.take(FeedbackLimits.CONTENT_MAX).let { v -> handle[KEY_CONTENT] = v; _state.update { it.copy(content = v) } }

    /** The picker's result; at most 5 photos in all, as the web's slice. */
    fun addPhotos(picked: List<PickedFile>) = setPhotos((_state.value.photos + picked).distinctBy { it.uri }.take(FeedbackLimits.MAX_IMAGES))

    fun removePhoto(photo: PickedFile) = setPhotos(_state.value.photos - photo)

    private fun setPhotos(photos: List<PickedFile>) {
        handle[KEY_PHOTOS] = ArrayList(photos)
        _state.update { it.copy(photos = photos) }
    }

    fun send() {
        val s = _state.value
        _state.update { it.copy(submitted = true) }
        if (s.saving || feedbackTitleError(s.title) != null || feedbackContentError(s.content) != null) return
        _state.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            try {
                val id = source.create(s.type, s.title.trim(), s.content.trim())
                // Photos go after the feedback; one failing does not lose the feedback
                var failed = 0
                var reason: String? = null
                for (photo in s.photos) {
                    try {
                        source.addImage(id, photo)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        failed++
                        if (reason == null) reason = e.toUserMessage()
                    }
                }
                _events.send(FeedbackSent(id, feedbackSentMessage(failed, reason)))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(error = e.toUserMessage()) }
            } finally {
                _state.update { it.copy(saving = false) }
            }
        }
    }

    private companion object {
        const val KEY_TYPE = "type"
        const val KEY_TITLE = "title"
        const val KEY_CONTENT = "content"
        const val KEY_PHOTOS = "photos"
    }
}
