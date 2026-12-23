package com.opaquer_app.opaquer

import com.opaquer_app.opaquerlib.core.toHex
import com.opaquer_app.opaquerlib.crypto.Argon2idKdf
import com.opaquer_app.opaquerlib.crypto.KeySchedule
import org.junit.Assert.assertEquals
import org.junit.Test

class Argon2idKdfTest {
    @Test fun archiveProfileMatchesIndependentUnicodeVector() {
        // Node.js crypto.argon2Sync + hkdfSync, UTF-8, m=65536 KiB, t=3, p=4.
        val coldKey = ByteArray(32) { it.toByte() }
        val root = KeySchedule.deriveRootKey(coldKey, "Пароль🔑".toCharArray(), Argon2idKdf)
        assertEquals("d8ab6e736bee8f596107a4f3a423cdc6bec0447ba0db2df56d897634d00e71ce", root.toHex())
    }
}
