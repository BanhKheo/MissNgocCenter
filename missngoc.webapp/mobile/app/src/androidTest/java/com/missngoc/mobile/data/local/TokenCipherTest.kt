package com.missngoc.mobile.data.local

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

/** The login token is sealed with a Keystore key before it is written (SessionStore). */
@RunWith(AndroidJUnit4::class)
class TokenCipherTest {
    private val cipher = TokenCipher(alias = "missngoc_test_key")

    @Test
    fun roundTrip() {
        val token = "eyJhbGciOiJIUzI1NiJ9.payload.signature"
        val sealed = cipher.encrypt(token)
        assertFalse(sealed.contains(token))
        assertEquals(token, cipher.decrypt(sealed))
    }

    @Test
    fun eachSealIsDifferent() {
        // A fresh IV each time: the same token never gives the same bytes on disk
        assertFalse(cipher.encrypt("t") == cipher.encrypt("t"))
    }

    @Test
    fun damagedOrPlainValuesReadAsSignedOut() {
        assertNull(cipher.decrypt("not-sealed"))
        val sealed = cipher.encrypt("token")
        assertNull(cipher.decrypt(sealed.dropLast(4) + "AAAA"))
    }
}
