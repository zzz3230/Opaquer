package com.opaquer_app.opaquer

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.security.keystore.StrongBoxUnavailableException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.ProviderException
import javax.crypto.spec.SecretKeySpec

class MasterKeyGenerationTest {
    private val key = SecretKeySpec(ByteArray(32), "AES")
    private val attempts = mutableListOf<KeyGenParameterSpec>()

    @Test fun prefersStrongBox() {
        val result = ColdKeySecurity.generateMasterKey(hasStrongBox = true) { spec ->
            attempts += spec
            key
        }
        assertSame(key, result)
        assertTrue(attempts.single().isStrongBoxBacked)
    }

    @Test fun skipsStrongBoxOnUnsupportedDevices() {
        ColdKeySecurity.generateMasterKey(hasStrongBox = false) { spec ->
            attempts += spec
            key
        }
        assertEquals(false, attempts.single().isStrongBoxBacked)
    }

    @Test fun unavailableStrongBoxRetriesWithSameBiometricRequirements() {
        val result = ColdKeySecurity.generateMasterKey(hasStrongBox = true) { spec ->
            attempts += spec
            if (spec.isStrongBoxBacked) throw StrongBoxUnavailableException()
            key
        }
        assertSame(key, result)
        assertEquals(listOf(true, false), attempts.map { it.isStrongBoxBacked })
        for (spec in attempts) {
            assertEquals(ColdKeySecurity.KEY_ALIAS, spec.keystoreAlias)
            assertEquals(256, spec.keySize)
            assertTrue(spec.isUserAuthenticationRequired)
            assertEquals(KeyProperties.AUTH_BIOMETRIC_STRONG, spec.userAuthenticationType)
            assertEquals(0, spec.userAuthenticationValidityDurationSeconds)
            assertTrue(spec.isInvalidatedByBiometricEnrollment)
        }
    }

    @Test fun unrelatedKeystoreFailureDoesNotTriggerFallback() {
        assertThrows(ProviderException::class.java) {
            ColdKeySecurity.generateMasterKey(hasStrongBox = true) { spec ->
                attempts += spec
                throw ProviderException()
            }
        }
        assertTrue(attempts.single().isStrongBoxBacked)
    }
}
