package com.opaquer_app.opaquer

import android.security.keystore.KeyProperties
import com.opaquer_app.opaquer.ui.entry.coldKeyPreview
import com.opaquer_app.opaquer.ui.workspace.masterKeyProtectionLabel
import org.junit.Assert.assertEquals

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.security.MessageDigest

class ColdKeySecurityTest {
    @Test fun showsProtectionReportedByKeystore() {
        assertEquals("StrongBox", masterKeyProtectionLabel(KeyProperties.SECURITY_LEVEL_STRONGBOX))
        assertEquals("Hardware (TEE)", masterKeyProtectionLabel(KeyProperties.SECURITY_LEVEL_TRUSTED_ENVIRONMENT))
        assertEquals("Hardware", masterKeyProtectionLabel(KeyProperties.SECURITY_LEVEL_UNKNOWN_SECURE))
        assertEquals("Software", masterKeyProtectionLabel(KeyProperties.SECURITY_LEVEL_SOFTWARE))
        assertEquals("Unknown", masterKeyProtectionLabel(KeyProperties.SECURITY_LEVEL_UNKNOWN))
        assertEquals("Unknown", masterKeyProtectionLabel(999))
    }

    @Test fun previewShowsFirstEightBytesInUppercase() {
        val digest = ColdKeySecurity.normalizeColdKey("abc".encodeToByteArray())
        assertEquals("BA7816BF8F01CFEA", coldKeyPreview(digest))
        assertEquals("00010AFF2A030405", coldKeyPreview(byteArrayOf(0, 1, 10, -1, 42, 3, 4, 5, 6)))
    }

    @Test fun hashesEveryInputLengthIncluding32Bytes() {
        for (size in listOf(1, 31, 32, 33, 65536)) {
            val input = ByteArray(size) { it.toByte() }
            val expected = MessageDigest.getInstance("SHA-256").digest(input)
            assertArrayEquals(expected, ColdKeySecurity.normalizeColdKey(input))
        }
    }

    @Test fun rejectsEmptyInput() {
        assertThrows(IllegalArgumentException::class.java) {
            ColdKeySecurity.normalizeColdKey(byteArrayOf())
        }
    }
}
