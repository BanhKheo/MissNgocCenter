package com.missngoc.mobile.util

/** A LiveData value that should be handled once, e.g. navigation or a Snackbar, not again after rotation. */
class Event<out T>(private val content: T) {
    private var handled = false

    fun getContentIfNotHandled(): T? = if (handled) null else {
        handled = true
        content
    }
}
