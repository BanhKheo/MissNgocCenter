package com.missngoc.mobile.core.util

import android.content.Context
import androidx.annotation.StringRes

/** A message a ViewModel sends to the screen: a string resource with arguments, or the server's own words. */
sealed interface UiText {
    data class Res(@StringRes val id: Int, val args: List<Any> = emptyList()) : UiText
    data class Raw(val text: String) : UiText

    fun resolve(context: Context): String = when (this) {
        is Res -> context.getString(id, *args.toTypedArray())
        is Raw -> text
    }
}
