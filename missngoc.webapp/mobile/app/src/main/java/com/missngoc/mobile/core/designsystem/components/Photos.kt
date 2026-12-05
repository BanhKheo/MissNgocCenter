package com.missngoc.mobile.core.designsystem.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.imageLoader
import com.missngoc.mobile.R
import com.missngoc.mobile.core.designsystem.theme.Dimens
import com.missngoc.mobile.core.designsystem.theme.MissNgocTheme
import com.missngoc.mobile.core.util.CropHandle
import com.missngoc.mobile.core.util.CropRect
import com.missngoc.mobile.core.util.applyDrag

/** The signed-in image loader (photos on the server need the token). Previews and tests fall back to Coil's own. */
val LocalPhotoLoader = staticCompositionLocalOf<ImageLoader?> { null }

@Composable
private fun photoLoader(): ImageLoader = LocalPhotoLoader.current ?: LocalContext.current.imageLoader

/** A photo of a paper: `imageBg`, 1dp border, cropped to fill. [model] is a file or a URL. */
@Composable
fun PhotoThumb(model: Any?, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val colors = MissNgocTheme.colors
    AsyncImage(
        model = model,
        contentDescription = stringResource(R.string.thumbnail),
        imageLoader = photoLoader(),
        contentScale = ContentScale.Crop,
        modifier = modifier
            .clip(MissNgocTheme.shapes.small)
            .background(colors.imageBg)
            .border(1.dp, colors.border, MissNgocTheme.shapes.small)
            .then(if (onClick != null) Modifier.clickable(role = Role.Image, onClick = onClick) else Modifier),
    )
}

/**
 * Full screen photo: pinch, double tap and drag up to 5×, with buttons for people who cannot pinch. Shown uncropped
 * on `imageBg`.
 */
@Composable
fun PhotoViewer(model: Any?, onClose: () -> Unit) {
    val colors = MissNgocTheme.colors
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    val state = rememberTransformableState { zoom, pan, _ ->
        scale = (scale * zoom).coerceIn(1f, MAX_ZOOM)
        offset = if (scale == 1f) Offset.Zero else offset + pan
    }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(colors.imageBg)) {
            AsyncImage(
                model = model,
                contentDescription = stringResource(R.string.thumbnail),
                imageLoader = photoLoader(),
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures(onDoubleTap = {
                            scale = if (scale > 1f) 1f else 2.5f
                            offset = Offset.Zero
                        })
                    }
                    .transformable(state)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                    },
            )
            Row(
                Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.safeDrawing).padding(Dimens.space16),
                horizontalArrangement = Arrangement.spacedBy(Dimens.space8),
            ) {
                SecondaryButton(stringResource(R.string.zoom_out), { scale = (scale / 1.5f).coerceAtLeast(1f); if (scale == 1f) offset = Offset.Zero })
                SecondaryButton(stringResource(R.string.zoom_in), { scale = (scale * 1.5f).coerceAtMost(MAX_ZOOM) })
                PrimaryButton(stringResource(R.string.close), onClose)
            }
        }
    }
}

private const val MAX_ZOOM = 5f

/**
 * The photo with a crop frame: drag a corner (48dp touch area) or the frame. Never outside the photo, never below
 * 10 %. The frame is kept as fractions of the photo, so it survives rotation. [aspect] is width / height.
 */
@Composable
fun CropBox(model: Any?, aspect: Float, value: CropRect, onChange: (CropRect) -> Unit, modifier: Modifier = Modifier) {
    val current by rememberUpdatedState(value)
    val change by rememberUpdatedState(onChange)
    val touch = with(LocalDensity.current) { Dimens.minTouch.toPx() }
    val description = stringResource(R.string.crop_frame)
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(Modifier.aspectRatio(aspect.coerceIn(0.2f, 5f), matchHeightConstraintsFirst = aspect < 1f)) {
            AsyncImage(
                model = model,
                contentDescription = stringResource(R.string.thumbnail),
                imageLoader = photoLoader(),
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize().background(MissNgocTheme.colors.imageBg),
            )
            Canvas(
                Modifier
                    .fillMaxSize()
                    .semantics { contentDescription = description }
                    .pointerInput(Unit) {
                        var handle: CropHandle? = null
                        var start = current
                        var total = Offset.Zero
                        detectDragGestures(
                            onDragStart = { at ->
                                start = current
                                total = Offset.Zero
                                handle = handleAt(at, frameRect(start, Size(size.width.toFloat(), size.height.toFloat())), touch)
                            },
                            onDragEnd = { handle = null },
                            onDragCancel = { handle = null },
                        ) { input, drag ->
                            val h = handle ?: return@detectDragGestures
                            input.consume()
                            total += drag
                            change(applyDrag(h, start, total.x / size.width, total.y / size.height))
                        }
                    },
            ) {
                val frame = frameRect(value, size)
                // 45 % black outside the frame
                val outside = Path().apply {
                    fillType = PathFillType.EvenOdd
                    addRect(Rect(Offset.Zero, size))
                    addRect(frame)
                }
                drawPath(outside, Color.Black.copy(alpha = 0.45f))
                drawRect(Color.White, frame.topLeft, frame.size, style = Stroke(2.dp.toPx()))
                val mark = 28.dp.toPx()
                val width = 4.dp.toPx()
                fun corner(at: Offset, dx: Float, dy: Float) {
                    drawLine(Color.White, at, at + Offset(dx * mark, 0f), width, StrokeCap.Square)
                    drawLine(Color.White, at, at + Offset(0f, dy * mark), width, StrokeCap.Square)
                }
                corner(frame.topLeft, 1f, 1f)
                corner(frame.topRight, -1f, 1f)
                corner(frame.bottomLeft, 1f, -1f)
                corner(frame.bottomRight, -1f, -1f)
            }
        }
    }
}

private fun frameRect(r: CropRect, size: Size) =
    Rect(r.x * size.width, r.y * size.height, (r.x + r.w) * size.width, (r.y + r.h) * size.height)

/** A corner within half the touch size wins; inside the frame moves it; outside does nothing. */
private fun handleAt(at: Offset, frame: Rect, touch: Float): CropHandle? {
    val reach = touch / 2 + 8f
    val corners = listOf(
        CropHandle.TopStart to frame.topLeft,
        CropHandle.TopEnd to frame.topRight,
        CropHandle.BottomStart to frame.bottomLeft,
        CropHandle.BottomEnd to frame.bottomRight,
    )
    corners.minByOrNull { (it.second - at).getDistance() }?.let { (handle, point) ->
        if ((point - at).getDistance() <= reach) return handle
    }
    return if (frame.contains(at)) CropHandle.Move else null
}

/** Shown while a photo is being made smaller: "Đang xử lý ảnh...". */
@Composable
fun PhotoPreparing(modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().padding(vertical = Dimens.space24),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        androidx.compose.material3.CircularProgressIndicator(Modifier.size(Dimens.buttonSpinner), color = MissNgocTheme.colors.primary, strokeWidth = 2.dp)
        Text(
            stringResource(R.string.preparing_photo),
            style = MaterialTheme.typography.bodyMedium,
            color = MissNgocTheme.colors.muted,
            modifier = Modifier.padding(start = Dimens.space8),
        )
    }
}
