package com.missngoc.mobile.feature.login

import com.missngoc.mobile.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The rules and messages of the web's LoginPage and ChangePasswordPage forms. */
class LoginRulesTest {
    @Test
    fun loginNeedsBothFields() {
        val errors = validateLogin("  ", "")
        assertEquals(R.string.username_required, errors.username)
        assertEquals(R.string.password_required, errors.password)
        assertTrue(validateLogin("lan", "x").isValid)
    }

    @Test
    fun passwordIsNotTrimmed() {
        assertNull(validateLogin("lan", " ").password) // a space is a character of the password
    }

    @Test
    fun changePasswordEmptyFields() {
        val errors = validateChangePassword("", "", "")
        assertEquals(R.string.current_password_required, errors.current)
        assertEquals(R.string.new_password_required, errors.new)
        assertEquals(R.string.confirm_password_required, errors.confirm)
    }

    @Test
    fun newPasswordNeedsEightCharacters() {
        assertEquals(R.string.password_too_short, validateChangePassword("old", "1234567", "1234567").new)
        assertNull(validateChangePassword("old", "12345678", "12345678").new)
        assertNull(validateChangePassword("old", "mậtkhẩu8", "mậtkhẩu8").new) // Vietnamese letters count once
    }

    @Test
    fun confirmMustMatch() {
        assertEquals(R.string.password_mismatch, validateChangePassword("old", "12345678", "12345679").confirm)
        assertTrue(validateChangePassword("old", "12345678", "12345678").isValid)
    }
}
