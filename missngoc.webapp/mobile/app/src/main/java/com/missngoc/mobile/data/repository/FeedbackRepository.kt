package com.missngoc.mobile.data.repository

import android.content.ContentResolver
import androidx.core.net.toUri
import com.missngoc.mobile.data.remote.ContentRequest
import com.missngoc.mobile.data.remote.ContentUriRequestBody
import com.missngoc.mobile.data.remote.FeedbackCreateRequest
import com.missngoc.mobile.data.remote.FeedbackDetailDto
import com.missngoc.mobile.data.remote.FeedbackListDto
import com.missngoc.mobile.data.remote.MissNgocApi
import com.missngoc.mobile.data.remote.PickedFile
import com.missngoc.mobile.data.remote.StatusRequest
import com.missngoc.mobile.data.remote.requireData
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody

/** Filters of Góp ý & báo lỗi. [scope]: "mine" or "all". */
data class FeedbackFilter(
    val scope: String = "mine",
    val keyword: String = "",
    val status: String? = null,
    val type: String? = null,
)

/**
 * Góp ý & báo lỗi (web: FeedbackPage.tsx and its drawer and form). [unread] feeds the dot on Tài khoản and on the
 * "Góp ý của tôi" tab; [changes] goes up after every write or read of a detail, so the list reloads.
 */
interface FeedbackSource {
    val unread: StateFlow<Int>
    val changes: StateFlow<Int>

    suspend fun list(filter: FeedbackFilter, page: Int): FeedbackListDto
    /** Opening a feedback marks it read for its author. */
    suspend fun item(id: String): FeedbackDetailDto
    suspend fun reply(id: String, content: String): FeedbackDetailDto
    suspend fun setStatus(id: String, status: String): FeedbackDetailDto
    /** Returns the new feedback's id. */
    suspend fun create(type: String, title: String, content: String): String
    suspend fun addImage(id: String, photo: PickedFile)
    suspend fun refreshUnread()
}

class FeedbackRepository(private val api: MissNgocApi, private val resolver: ContentResolver) : FeedbackSource {
    private val _unread = MutableStateFlow(0)
    override val unread: StateFlow<Int> = _unread.asStateFlow()
    private val _changes = MutableStateFlow(0)
    override val changes: StateFlow<Int> = _changes.asStateFlow()

    override suspend fun list(filter: FeedbackFilter, page: Int): FeedbackListDto {
        val result = api.feedback(
            scope = filter.scope,
            page = page,
            keyword = filter.keyword.trim().ifEmpty { null },
            status = filter.status,
            type = filter.type,
        ).requireData()
        _unread.value = result.unreadCount
        return result
    }

    override suspend fun item(id: String): FeedbackDetailDto {
        val detail = api.feedbackItem(id).requireData()
        refreshUnreadQuietly()
        changed()
        return detail
    }

    override suspend fun reply(id: String, content: String): FeedbackDetailDto =
        api.replyFeedback(id, ContentRequest(content)).requireData().also { changed() }

    override suspend fun setStatus(id: String, status: String): FeedbackDetailDto =
        api.setFeedbackStatus(id, StatusRequest(status)).requireData().also { changed() }

    override suspend fun create(type: String, title: String, content: String): String =
        api.createFeedback(FeedbackCreateRequest(type, title, content)).requireData().id.also { changed() }

    /** Streamed from the picker's `content://` address, never copied (ContentUriRequestBody). */
    override suspend fun addImage(id: String, photo: PickedFile) {
        val uri = photo.uri.toUri()
        val type = (resolver.getType(uri) ?: "image/jpeg").toMediaTypeOrNull()
        val part = MultipartBody.Part.createFormData("file", photo.name, ContentUriRequestBody(resolver, uri, type))
        api.addFeedbackImage(id, part).requireData()
        changed()
    }

    override suspend fun refreshUnread() {
        _unread.value = api.feedbackUnread().requireData().count
    }

    private suspend fun refreshUnreadQuietly() {
        runCatching { refreshUnread() }
    }

    private fun changed() = _changes.update { it + 1 }

    /** Signed out: the next account starts without a dot. */
    fun clear() {
        _unread.value = 0
    }
}
