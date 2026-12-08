package com.missngoc.mobile.core.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.missngoc.mobile.core.designsystem.theme.Dimens
import com.missngoc.mobile.core.designsystem.theme.MissNgocTheme

/**
 * One column on a phone, a grid of 320dp minimum on wider windows. Owns the 16dp padding, gaps, side insets and
 * stable keys. [header] spans the full width; [onNearEnd] runs when the last items show, to load the next page.
 */
@Composable
fun <T> AdaptiveList(
    items: List<T>,
    key: (T) -> Any,
    modifier: Modifier = Modifier,
    loadingMore: Boolean = false,
    onNearEnd: (() -> Unit)? = null,
    header: (@Composable LazyGridItemScope.() -> Unit)? = null,
    footer: (@Composable LazyGridItemScope.() -> Unit)? = null,
    item: @Composable LazyGridItemScope.(T) -> Unit,
) {
    val state = rememberLazyGridState()
    if (onNearEnd != null) {
        val nearEnd by remember(items) {
            derivedStateOf {
                val last = state.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                items.isNotEmpty() && last >= state.layoutInfo.totalItemsCount - 4
            }
        }
        LaunchedEffect(nearEnd) { if (nearEnd) onNearEnd() }
    }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(320.dp),
        state = state,
        modifier = modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
        // The Trợ lý AI button floats over the end of the list: room for it below the last card
        contentPadding = PaddingValues(
            start = Dimens.screenPadding, top = Dimens.screenPadding, end = Dimens.screenPadding,
            bottom = Dimens.screenPadding + LocalFabSpace.current,
        ),
        horizontalArrangement = Arrangement.spacedBy(Dimens.space12),
        verticalArrangement = Arrangement.spacedBy(Dimens.space8),
    ) {
        if (header != null) item(key = "header", span = { GridItemSpan(maxLineSpan) }) { header() }
        items(items, key = key) { item(it) }
        if (loadingMore) {
            item(key = "more", span = { GridItemSpan(maxLineSpan) }) {
                Box(Modifier.fillMaxWidth().padding(Dimens.space12), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(Modifier.size(24.dp), color = MissNgocTheme.colors.primary, strokeWidth = 2.dp)
                }
            }
        }
        if (footer != null) item(key = "footer", span = { GridItemSpan(maxLineSpan) }) { footer() }
    }
}
