package com.missngoc.mobile.feature.common

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import com.missngoc.mobile.R
import com.missngoc.mobile.core.designsystem.components.LocalMessenger
import com.missngoc.mobile.data.remote.PickedFile

/**
 * Choosing a file the Android way (WEB-PARITY.md section 4, "Drag and drop a file"): the system picker
 * (OpenDocument) limited to [mimes]. [onPicked] gets the file's `content://` address, the name it shows and its size;
 * the read permission lasts while the app runs. Returns the function a button calls.
 */
@Composable
fun rememberFilePicker(mimes: Array<String>, onPicked: (PickedFile) -> Unit): () -> Unit {
    val context = LocalContext.current
    val messenger = LocalMessenger.current
    val picked by rememberUpdatedState(onPicked)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) picked(describe(context.contentResolver, uri))
    }
    return {
        try {
            launcher.launch(mimes)
        } catch (e: ActivityNotFoundException) {
            messenger?.show(context.getString(R.string.no_file_app))
        }
    }
}

/** The name and size the provider gives; the last part of the address when it gives no name. */
fun describe(resolver: ContentResolver, uri: Uri): PickedFile {
    var name: String? = null
    var size = -1L
    runCatching {
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val n = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val s = c.getColumnIndex(OpenableColumns.SIZE)
                if (n >= 0 && !c.isNull(n)) name = c.getString(n)
                if (s >= 0 && !c.isNull(s)) size = c.getLong(s)
            }
        }
    }
    return PickedFile(uri.toString(), name ?: uri.lastPathSegment?.substringAfterLast('/') ?: "file", size)
}

/**
 * Copies [text]. From Android 13 the system shows its own confirmation, so this returns true only when the app
 * should say "Đã sao chép…" itself (UI-COMPONENTS.md, ClipboardHelper).
 */
fun copyText(context: Context, label: String, text: String): Boolean {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return false
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    return Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
}

/** "Chia sẻ" a prompt to a chatbot app. */
fun shareText(context: Context, text: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    val chooser = Intent.createChooser(send, context.getString(R.string.share)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        context.startActivity(chooser)
    } catch (e: ActivityNotFoundException) {
        // Nothing can receive it
    }
}
