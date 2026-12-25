package com.missngoc.mobile.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImagePainter
import coil.compose.SubcomposeAsyncImage
import coil.compose.SubcomposeAsyncImageContent
import coil.imageLoader
import com.missngoc.mobile.R
import com.missngoc.mobile.core.designsystem.theme.Dimens
import com.missngoc.mobile.core.designsystem.theme.MissNgocTheme

/**
 * A photo shown in place (Duyệt bài): pinch, double tap and drag up to 5×, with Phóng to and Thu nhỏ
 * buttons for people who cannot pinch ("Thử lại" starts a new request: Coil does not cache failures). Uncropped on `imageBg`; skeleton while loading, "Thử lại" when it fails.
 * Zoom is kept per [key] across rotation. Drag only pans while zoomed, so the page around it still scrolls.
 */
@Composable
fun ZoomablePhoto(model: Any?, key: String, modifier: Modifier = Modifier) {
    val colors = MissNgocTheme.colors
    var scale by rememberSaveable(key) { mutableFloatStateOf(1f) }
    var offsetX by rememberSaveable(key) { mutableFloatStateOf(0f) }
    var offsetY by rememberSaveable(key) { mutableFloatStateOf(0f) }
    var attempt by rememberSaveable(key) { mutableIntStateOf(0) }
    var failed by rememberSaveable(key) { mutableStateOf(false) }
    fun zoomTo(value: Float) {
        scale = value.coerceIn(1f, MAX_PHOTO_ZOOM)
        if (scale == 1f) {
            offsetX = 0f
            offsetY = 0f
        }
    }
    val state = rememberTransformableState { zoom, pan, _ ->
        zoomTo(scale * zoom)
        if (scale > 1f) {
            offsetX += pan.x
            offsetY += pan.y
        }
    }
    val description = stringResource(R.string.thumbnail)
    Box(modifier.clip(MissNgocTheme.shapes.small).background(colors.imageBg)) {
        key(attempt) {
        SubcomposeAsyncImage(
            model = model,
            contentDescription = description,
            imageLoader = LocalPhotoLoader.current ?: LocalContext.current.imageLoader,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(key) { detectTapGestures(onDoubleTap = { zoomTo(if (scale > 1f) 1f else 2.5f) }) }
                .transformable(state, canPan = { scale > 1f })
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offsetX
                    translationY = offsetY
                },
            onState = { failed = it is AsyncImagePainter.State.Error },
        ) {
            when (painter.state) {
                is AsyncImagePainter.State.Loading, AsyncImagePainter.State.Empty ->
                    Box(Modifier.fillMaxSize().semantics { contentDescription = description }, contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(Modifier.size(28.dp), color = colors.primary, strokeWidth = 3.dp)
                    }
                is AsyncImagePainter.State.Error -> Unit
                is AsyncImagePainter.State.Success -> SubcomposeAsyncImageContent()
            }
        }
        }
        if (failed) {
            Column(Modifier.align(Alignment.Center).padding(Dimens.space16), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Dimens.space8)) {
                Text(stringResource(R.string.photo_failed), style = MaterialTheme.typography.bodyMedium, color = colors.muted)
                SecondaryButton(stringResource(R.string.retry), { failed = false; attempt++ })
            }
        } else {
            Column(Modifier.align(Alignment.BottomEnd).padding(Dimens.space8), verticalArrangement = Arrangement.spacedBy(Dimens.space6)) {
                ZoomButton(R.drawable.ic_zoom_in, stringResource(R.string.zoom_in), scale < MAX_PHOTO_ZOOM) { zoomTo(scale * 1.5f) }
                ZoomButton(R.drawable.ic_zoom_out, stringResource(R.string.zoom_out), scale > 1f) { zoomTo(scale / 1.5f) }
            }
        }
    }
}

@Composable
private fun ZoomButton(icon: Int, label: String, enabled: Boolean, onClick: () -> Unit) {
    val colors = MissNgocTheme.colors
    FilledTonalIconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(Dimens.minTouch),
        colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = colors.surface, contentColor = colors.text, disabledContainerColor = colors.surface.copy(alpha = 0.6f)),
    ) {
        Icon(painterResource(icon), label, Modifier.size(Dimens.barIcon))
    }
}

const val MAX_PHOTO_ZOOM = 5f
