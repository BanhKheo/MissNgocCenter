package com.missngoc.mobile.data.repository

import com.missngoc.mobile.data.remote.AssistantStatusDto
import com.missngoc.mobile.data.remote.ChatMessage
import com.missngoc.mobile.data.remote.ChatRequest
import com.missngoc.mobile.data.remote.MissNgocApi
import com.missngoc.mobile.data.remote.requireData
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Trợ lý AI (web: AssistantFab.tsx). [status] decides whether the button shows; null until first known. */
interface AssistantSource {
    val status: StateFlow<AssistantStatusDto?>

    suspend fun refreshStatus()
    /** The messages to send (already the last 20); returns the reply. */
    suspend fun chat(messages: List<ChatMessage>): String
}

class AssistantRepository(private val api: MissNgocApi) : AssistantSource {
    private val _status = MutableStateFlow<AssistantStatusDto?>(null)
    override val status: StateFlow<AssistantStatusDto?> = _status.asStateFlow()

    override suspend fun refreshStatus() {
        _status.value = api.assistantStatus().requireData()
    }

    override suspend fun chat(messages: List<ChatMessage>): String = api.assistantChat(ChatRequest(messages)).requireData().reply

    fun clear() {
        _status.value = null
    }
}
