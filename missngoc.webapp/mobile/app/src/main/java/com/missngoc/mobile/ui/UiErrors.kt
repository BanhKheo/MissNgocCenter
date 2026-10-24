package com.missngoc.mobile.ui

import android.content.Context
import android.util.Log
import com.missngoc.mobile.R
import com.missngoc.mobile.data.remote.httpCode
import com.missngoc.mobile.data.remote.toUserMessage
import java.io.IOException

/** Message after a failed refresh; null for 401, which MainActivity already handles by going to Login. */
fun Context.refreshErrorMessage(e: Throwable): String? {
    Log.w("MissNgoc", "Refresh failed", e)
    return when {
        e is IOException -> getString(R.string.offline_cached)
        e.httpCode() == 401 -> null
        else -> e.toUserMessage()
    }
}
