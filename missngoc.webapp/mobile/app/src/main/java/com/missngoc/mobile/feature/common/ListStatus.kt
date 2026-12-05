package com.missngoc.mobile.feature.common

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.missngoc.mobile.R
import com.missngoc.mobile.core.designsystem.components.Banner
import com.missngoc.mobile.core.designsystem.components.BannerTone
import com.missngoc.mobile.core.designsystem.components.EmptyState
import com.missngoc.mobile.core.designsystem.components.LoadingCards
import com.missngoc.mobile.core.designsystem.theme.Dimens
import com.missngoc.mobile.core.designsystem.theme.MissNgocTheme

/** The words of one list's states: "{what}" filled in for classes, exams… */
data class ListTexts(
    /** "Không tải được danh sách lớp. %1$s" */
    @StringRes val loadFailed: Int,
    /** "Chưa cập nhật được danh sách lớp, đang hiện dữ liệu cũ" */
    @StringRes val refreshFailed: Int,
    @StringRes val loading: Int,
    @StringRes val noMatch: Int,
    @StringRes val empty: Int,
)

/** First load, empty, and load errors above a paged list (UI-SCREENS.md section 3). Data on screen always stays. */
@Composable
fun <T> ListStatus(page: PageState<T>, filtered: Boolean, texts: ListTexts, onRetry: () -> Unit, onClear: () -> Unit) {
    val error = page.error
    when {
        error != null && page.items.isEmpty() ->
            Banner(stringResource(texts.loadFailed, error), BannerTone.Error, actionLabel = stringResource(R.string.retry), onAction = onRetry)
        error != null ->
            Banner(stringResource(texts.refreshFailed), BannerTone.Warning, actionLabel = stringResource(R.string.retry), onAction = onRetry)
        page.loading && page.items.isEmpty() -> LoadingCards(stringResource(texts.loading))
        page.loaded && page.items.isEmpty() && filtered ->
            EmptyState(stringResource(texts.noMatch), actionLabel = stringResource(R.string.clear_filters), onAction = onClear)
        page.loaded && page.items.isEmpty() -> EmptyState(stringResource(texts.empty))
    }
    if (page.loading && page.items.isNotEmpty()) {
        LinearProgressIndicator(Modifier.fillMaxWidth().padding(vertical = Dimens.space4), color = MissNgocTheme.colors.primary)
    }
}
