package com.missngoc.mobile.feature.common

import com.missngoc.mobile.data.remote.Paged
import com.missngoc.mobile.data.remote.toUserMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** A server-paged list: what is loaded, and whether more, a reload or an error is going on. */
data class PageState<T>(
    val items: List<T> = emptyList(),
    val total: Int = 0,
    val page: Int = 0,
    /** First load, or a new filter: true until the first page arrives. */
    val loading: Boolean = true,
    val loadingMore: Boolean = false,
    val refreshing: Boolean = false,
    /** The last load failed; items already shown stay (UI-SCREENS.md section 3). */
    val error: String? = null,
    /** Loading the next page failed: the list says so at its end. */
    val moreError: String? = null,
) {
    val loaded: Boolean get() = page > 0
    val hasMore: Boolean get() = loaded && items.size < total
}

/**
 * Loads [load] 20 at a time, as the web's paged tables: [reload] for a new filter (after [debounceMs] when typing),
 * [loadMore] when the list nears its end, [refresh] for pull to refresh.
 */
class Pager<F, T>(
    private val scope: CoroutineScope,
    private val load: suspend (filter: F, page: Int) -> Paged<T>,
) {
    private val _state = MutableStateFlow(PageState<T>())
    val state: StateFlow<PageState<T>> = _state.asStateFlow()

    private var filter: F? = null
    private var job: Job? = null

    fun reload(filter: F, debounceMs: Long = 0) {
        this.filter = filter
        job?.cancel()
        job = scope.launch {
            if (debounceMs > 0) delay(debounceMs)
            _state.update { it.copy(loading = true, error = null, moreError = null) }
            first(filter)
        }
    }

    fun refresh() {
        val filter = filter ?: return
        job?.cancel()
        job = scope.launch {
            _state.update { it.copy(refreshing = true, error = null, moreError = null) }
            first(filter)
        }
    }

    private suspend fun first(filter: F) {
        try {
            val page = load(filter, 1)
            _state.value = PageState(items = page.items, total = page.total, page = 1, loading = false)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _state.update { it.copy(loading = false, refreshing = false, error = e.toUserMessage()) }
        }
    }

    fun loadMore() {
        val filter = filter ?: return
        val current = _state.value
        if (!current.hasMore || current.loadingMore || current.loading || job?.isActive == true) return
        _state.update { it.copy(loadingMore = true, moreError = null) }
        job = scope.launch {
            try {
                val next = load(filter, current.page + 1)
                _state.update {
                    val known = it.items.toMutableList()
                    it.copy(items = known + next.items, total = next.total, page = current.page + 1, loadingMore = false)
                }
            } catch (e: CancellationException) {
                _state.update { it.copy(loadingMore = false) }
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(loadingMore = false, moreError = e.toUserMessage()) }
            }
        }
    }
}
