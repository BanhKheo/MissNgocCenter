package com.missngoc.mobile.feature.common

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import com.missngoc.mobile.R
import com.missngoc.mobile.core.designsystem.components.LocalMessenger
import com.missngoc.mobile.data.remote.XLSX_MIME
import com.missngoc.mobile.data.repository.ExportedFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Saving a downloaded file the Android way (WEB-PARITY.md section 4): the system "save to" picker with the server's
 * file name, then "Đã lưu {file}" with "Chia sẻ". The file is copied in a stream from the app's cache, never read
 * whole into memory. Returns the function a screen calls with each exported file.
 */
@Composable
fun rememberFileSaver(mime: String = XLSX_MIME): (ExportedFile) -> Unit {
    val context = LocalContext.current
    val messenger = LocalMessenger.current
    val scope = rememberCoroutineScope()
    var pending by rememberSaveable { mutableStateOf<ExportedFile?>(null) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(mime)) { uri ->
        val file = pending
        pending = null
        if (uri == null || file == null) return@rememberLauncherForActivityResult
        val resolver = context.applicationContext.contentResolver
        scope.launch {
            val saved = withContext(Dispatchers.IO) {
                runCatching {
                    val out = resolver.openOutputStream(uri) ?: error("no stream")
                    out.use { o -> File(file.path).inputStream().use { it.copyTo(o) } }
                }.isSuccess
            }
            if (saved) {
                messenger?.show(context.getString(R.string.saved_file, file.name), context.getString(R.string.share)) { shareFile(context, file) }
            } else {
                messenger?.show(context.getString(R.string.save_file_failed))
            }
        }
    }
    return { file ->
        pending = file
        try {
            launcher.launch(file.name)
        } catch (e: ActivityNotFoundException) {
            // No document picker on this device: sharing is the only way out
            pending = null
            shareFile(context, file)
        }
    }
}

/** "Chia sẻ": the copy kept in the cache, through the app's FileProvider. */
fun shareFile(context: Context, file: ExportedFile) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", File(file.path))
    val send = Intent(Intent.ACTION_SEND)
        .setType(file.mime)
        .putExtra(Intent.EXTRA_STREAM, uri)
        .putExtra(Intent.EXTRA_SUBJECT, file.name)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    val chooser = Intent.createChooser(send, context.getString(R.string.share)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        context.startActivity(chooser)
    } catch (e: ActivityNotFoundException) {
        // Nothing can receive it: nothing to do
    }
}
