package com.missngoc.mobile.feature.capture

import android.content.ActivityNotFoundException
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.missngoc.mobile.BuildConfig
import com.missngoc.mobile.R
import com.missngoc.mobile.core.designsystem.components.Banner
import com.missngoc.mobile.core.designsystem.components.BannerTone
import com.missngoc.mobile.core.designsystem.components.ButtonSize
import com.missngoc.mobile.core.designsystem.components.Choice
import com.missngoc.mobile.core.designsystem.components.ConfirmDialog
import com.missngoc.mobile.core.designsystem.components.CropBox
import com.missngoc.mobile.core.designsystem.components.LocalMessenger
import com.missngoc.mobile.core.designsystem.components.MissNgocTextButton
import com.missngoc.mobile.core.designsystem.components.MissNgocTopBar
import com.missngoc.mobile.core.designsystem.components.OptionSheet
import com.missngoc.mobile.core.designsystem.components.PhotoPreparing
import com.missngoc.mobile.core.designsystem.components.PhotoThumb
import com.missngoc.mobile.core.designsystem.components.PhotoViewer
import com.missngoc.mobile.core.designsystem.components.PrimaryButton
import com.missngoc.mobile.core.designsystem.components.SecondaryButton
import com.missngoc.mobile.core.designsystem.components.SubmissionStatusTag
import com.missngoc.mobile.core.designsystem.isCompactWidth
import com.missngoc.mobile.core.designsystem.isShortHeight
import com.missngoc.mobile.core.designsystem.theme.Dimens
import com.missngoc.mobile.core.designsystem.theme.MissNgocTheme
import com.missngoc.mobile.core.util.CropRect
import com.missngoc.mobile.core.util.PhotoWarning
import com.missngoc.mobile.data.remote.SubmissionImage
import java.io.File

/** The address of an uploaded page; Coil loads it with the signed-in client. */
fun imageUrl(imageId: String): String = "${BuildConfig.API_BASE_URL}submission-images/$imageId/file"

/** Chụp một học sinh (UI-SCREENS.md section 8). */
@Composable
fun StudentCaptureScreen(
    viewModel: StudentCaptureViewModel,
    onBack: () -> Unit,
    onOpen: (studentId: String, lastSavedId: String?, lastSavedName: String?) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val messenger = LocalMessenger.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is StudentCaptureEvent.Message -> messenger?.show(event.text.resolve(context))
                is StudentCaptureEvent.Open -> onOpen(event.studentId, event.lastSavedId, event.lastSavedName)
                StudentCaptureEvent.Back -> onBack()
            }
        }
    }
    LaunchedEffect(viewModel) { lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { viewModel.keepFresh() } }

    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { taken ->
        if (taken) viewModel.cameraUri?.let(viewModel::usePhoto)
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.usePhoto(uri)
    }
    val shoot: () -> Unit = {
        // One file, written again by each shot; the prepared copy is made from it at once
        val file = File(context.cacheDir, "camera/shot.jpg").apply { parentFile?.mkdirs() }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        viewModel.cameraUri = uri
        try {
            camera.launch(uri)
        } catch (_: ActivityNotFoundException) {
            messenger?.show(context.getString(R.string.no_camera_app))
        }
    }
    val pick: () -> Unit = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }

    StudentCaptureContent(
        state = state,
        onBack = onBack,
        actions = StudentCaptureActions(
            shoot = shoot,
            pick = pick,
            setCrop = viewModel::setCrop,
            retake = viewModel::retake,
            send = viewModel::send,
            skip = viewModel::skip,
            addPage = viewModel::addPage,
            toggleAbsent = viewModel::toggleAbsent,
            move = viewModel::askMove,
            delete = viewModel::askDelete,
        ),
    )

    if (state.moveImageId != null) {
        OptionSheet(
            title = stringResource(R.string.move_photo_title),
            choices = state.others.map { Choice(it.studentId, it.fullName) },
            selected = state.moveTo,
            onSelect = viewModel::chooseMoveTarget,
            onDismiss = viewModel::dismissMove,
            footer = {
                PrimaryButton(stringResource(R.string.move), viewModel::confirmMove, Modifier.fillMaxWidth(), enabled = state.moveTo != null)
            },
        )
    }
    if (state.deleteImageId != null) {
        ConfirmDialog(
            title = stringResource(R.string.delete_photo_title),
            text = stringResource(R.string.delete_photo_text),
            confirmLabel = stringResource(R.string.delete),
            onConfirm = viewModel::confirmDelete,
            onDismiss = viewModel::dismissDelete,
            destructive = true,
        )
    }
}

/** What the buttons of the screen do; one object so the content can be shown in tests without a ViewModel. */
data class StudentCaptureActions(
    val shoot: () -> Unit = {},
    val pick: () -> Unit = {},
    val setCrop: (CropRect) -> Unit = {},
    val retake: () -> Unit = {},
    val send: () -> Unit = {},
    val skip: () -> Unit = {},
    val addPage: () -> Unit = {},
    val toggleAbsent: () -> Unit = {},
    val move: (String) -> Unit = {},
    val delete: (String) -> Unit = {},
)

@Composable
fun StudentCaptureContent(state: StudentCaptureUiState, onBack: () -> Unit, actions: StudentCaptureActions) {
    val twoPanes = isShortHeight || !isCompactWidth
    var viewing by rememberSaveable { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize()) {
        MissNgocTopBar(
            title = state.exam?.title ?: stringResource(R.string.title_capture),
            subtitle = stringResource(R.string.back_to_list),
            onBack = onBack,
        )
        val sides = Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
        val row = state.row
        if (row == null) {
            Column(sides.fillMaxSize().padding(Dimens.screenPadding)) {
                when {
                    state.loadError != null -> Banner(state.loadError, BannerTone.Error)
                    state.rows != null -> Banner(stringResource(R.string.student_not_found), BannerTone.Warning)
                    else -> PhotoPreparing()
                }
            }
            return@Column
        }
        val photo = state.photo
        if (!twoPanes) {
            Column(
                sides.fillMaxSize().verticalScroll(rememberScrollState()).padding(Dimens.screenPadding),
                verticalArrangement = Arrangement.spacedBy(Dimens.space12),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(Modifier.widthIn(max = 640.dp), verticalArrangement = Arrangement.spacedBy(Dimens.space12)) {
                    LastSaved(state, actions)
                    if (photo == null) {
                        Identity(state)
                        ChooseStep(state, actions)
                        Pages(state, actions) { viewing = it }
                    } else {
                        CropBox(photo.path, aspectOf(photo.path), state.crop, actions.setCrop)
                        CheckStep(state, actions)
                    }
                }
            }
        } else {
            Row(sides.fillMaxSize().padding(Dimens.screenPadding), horizontalArrangement = Arrangement.spacedBy(Dimens.space16)) {
                if (photo == null) {
                    Column(
                        Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(Dimens.space12, Alignment.CenterVertically),
                    ) {
                        LastSaved(state, actions)
                        Identity(state)
                    }
                    Column(
                        Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(Dimens.space12),
                    ) {
                        ChooseStep(state, actions)
                        Pages(state, actions) { viewing = it }
                    }
                } else {
                    Column(Modifier.weight(1.2f).fillMaxHeight(), verticalArrangement = Arrangement.Center) {
                        CropBox(photo.path, aspectOf(photo.path), state.crop, actions.setCrop, Modifier.fillMaxHeight())
                    }
                    Column(
                        Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(Dimens.space12),
                    ) {
                        CheckStep(state, actions)
                    }
                }
            }
        }
    }
    viewing?.let { id -> PhotoViewer(imageUrl(id)) { viewing = null } }
}

@Composable
private fun aspectOf(path: String): Float = remember(path) {
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, options)
    if (options.outWidth > 0 && options.outHeight > 0) options.outWidth.toFloat() / options.outHeight else 0.75f
}

@Composable
private fun LastSaved(state: StudentCaptureUiState, actions: StudentCaptureActions) {
    if (state.showLastSaved && state.photo == null) {
        Banner(
            text = stringResource(R.string.just_saved, state.lastSavedName.orEmpty()),
            tone = BannerTone.Success,
            actionLabel = stringResource(R.string.add_page),
            onAction = actions.addPage,
        )
    }
}

/** The name: 30sp bold, centered, the largest text on the screen. */
@Composable
private fun Identity(state: StudentCaptureUiState) {
    val row = state.row ?: return
    val colors = MissNgocTheme.colors
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Dimens.space6)) {
        Text(
            row.fullName,
            style = MaterialTheme.typography.headlineLarge,
            color = colors.heading,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.space8)) {
            Text(row.studentCode, style = MaterialTheme.typography.bodyMedium, color = colors.muted)
            SubmissionStatusTag(row.status)
        }
        if (state.hasWaitingPhoto) {
            Text(stringResource(R.string.has_waiting_photo), style = MaterialTheme.typography.bodySmall, color = colors.muted)
        }
        if (!row.lastError.isNullOrBlank()) {
            Text(row.lastError, style = MaterialTheme.typography.bodySmall, color = colors.muted, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun ColumnScope.ChooseStep(state: StudentCaptureUiState, actions: StudentCaptureActions) {
    val row = state.row ?: return
    if (state.preparing) {
        PhotoPreparing()
        return
    }
    PrimaryButton(
        text = stringResource(if (row.imageCount > 0) R.string.capture_more else R.string.capture_shoot),
        onClick = actions.shoot,
        modifier = Modifier.fillMaxWidth(),
        enabled = state.canShoot,
        icon = R.drawable.ic_camera,
        size = ButtonSize.Shoot,
    )
    SecondaryButton(
        stringResource(R.string.pick_existing), actions.pick, Modifier.fillMaxWidth(),
        enabled = state.canShoot, icon = R.drawable.ic_picture,
    )
    if (state.busy) Banner(stringResource(R.string.paper_busy), BannerTone.Info)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Dimens.space8)) {
        SecondaryButton(
            stringResource(if (state.absent) R.string.unmark_absent else R.string.mark_absent),
            actions.toggleAbsent,
            Modifier.weight(1f),
            enabled = row.imageCount == 0 && !state.working,
            loading = state.working,
        )
        SecondaryButton(stringResource(R.string.next_student), actions.skip, Modifier.weight(1f))
    }
}

@Composable
private fun ColumnScope.CheckStep(state: StudentCaptureUiState, actions: StudentCaptureActions) {
    val colors = MissNgocTheme.colors
    val name = state.row?.fullName.orEmpty()
    Text(
        stringResource(R.string.crop_hint),
        style = MaterialTheme.typography.bodySmall,
        color = colors.muted,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
    if (!state.crop.isFull) {
        MissNgocTextButton(stringResource(R.string.use_full_photo), { actions.setCrop(CropRect.FULL) }, Modifier.align(Alignment.CenterHorizontally))
    }
    state.photo?.warnings?.forEach { warning ->
        Banner(
            stringResource(if (warning == PhotoWarning.Dark) R.string.warning_dark else R.string.warning_blurred),
            BannerTone.Warning,
        )
    }
    state.refused?.let { Banner(it, BannerTone.Error) }
    if (state.sending) {
        val label = stringResource(R.string.uploading_photo)
        LinearProgressIndicator(
            progress = { state.progress / 100f },
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = label },
            color = colors.primary,
            trackColor = colors.primarySoft,
        )
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Dimens.space8)) {
        SecondaryButton(stringResource(R.string.retake), actions.retake, Modifier.weight(1f), enabled = !state.sending)
        PrimaryButton(stringResource(R.string.use_photo), actions.send, Modifier.weight(1f), loading = state.sending)
    }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(stringResource(R.string.photo_of), style = MaterialTheme.typography.bodySmall, color = colors.muted)
        Text(name, style = MaterialTheme.typography.headlineLarge, color = colors.heading, textAlign = TextAlign.Center)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Pages(state: StudentCaptureUiState, actions: StudentCaptureActions, onView: (String) -> Unit) {
    if (state.images.isEmpty()) return
    val colors = MissNgocTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.space8)) {
        Text(
            stringResource(R.string.uploaded_photos, state.images.size),
            style = MaterialTheme.typography.titleSmall,
            color = colors.heading,
            modifier = Modifier.padding(top = Dimens.space8),
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Dimens.space12), verticalArrangement = Arrangement.spacedBy(Dimens.space12)) {
            state.images.forEach { image -> Page(image, enabled = !state.busy && !state.working, actions, onView) }
        }
    }
}

@Composable
private fun Page(image: SubmissionImage, enabled: Boolean, actions: StudentCaptureActions, onView: (String) -> Unit) {
    val colors = MissNgocTheme.colors
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        PhotoThumb(imageUrl(image.id), Modifier.size(width = 120.dp, height = 160.dp)) { onView(image.id) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.page_number, image.pageNo), style = MaterialTheme.typography.bodySmall, color = colors.muted)
            IconButton(onClick = { actions.move(image.id) }, enabled = enabled) {
                Icon(painterResource(R.drawable.ic_swap), stringResource(R.string.move_photo), Modifier.size(Dimens.buttonIcon), tint = if (enabled) colors.text else colors.iconMuted)
            }
            IconButton(onClick = { actions.delete(image.id) }, enabled = enabled) {
                Icon(painterResource(R.drawable.ic_delete), stringResource(R.string.delete_photo), Modifier.size(Dimens.buttonIcon), tint = if (enabled) colors.danger else colors.iconMuted)
            }
        }
    }
}
