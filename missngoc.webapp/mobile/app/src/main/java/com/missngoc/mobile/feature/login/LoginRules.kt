package com.missngoc.mobile.feature.login

import androidx.annotation.StringRes
import com.missngoc.mobile.R

// Form rules of the web's LoginPage and ChangePasswordPage, with the same messages. Pure, so they are unit tested.

/** The API's PASSWORD_MIN_LENGTH; the web's rule `{ min: 8 }`. */
const val PASSWORD_MIN_LENGTH = 8

data class LoginErrors(
    @StringRes val username: Int? = null,
    @StringRes val password: Int? = null,
) {
    val isValid: Boolean get() = username == null && password == null
}

fun validateLogin(username: String, password: String) = LoginErrors(
    username = if (username.isBlank()) R.string.username_required else null,
    password = if (password.isEmpty()) R.string.password_required else null,
)

data class ChangePasswordErrors(
    @StringRes val current: Int? = null,
    @StringRes val new: Int? = null,
    @StringRes val confirm: Int? = null,
) {
    val isValid: Boolean get() = current == null && new == null && confirm == null
}

fun validateChangePassword(current: String, new: String, confirm: String) = ChangePasswordErrors(
    current = if (current.isEmpty()) R.string.current_password_required else null,
    new = when {
        new.isEmpty() -> R.string.new_password_required
        new.length < PASSWORD_MIN_LENGTH -> R.string.password_too_short
        else -> null
    },
    confirm = when {
        confirm.isEmpty() -> R.string.confirm_password_required
        confirm != new -> R.string.password_mismatch
        else -> null
    },
)
