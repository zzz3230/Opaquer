package com.opaquer_app.opaquer

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyInfo
import android.security.keystore.KeyProperties
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec

data class EncryptedColdKey(
    val ciphertext: ByteArray,
    val iv: ByteArray
)

object ColdKeySecurity {
    val KEY_ALIAS = "opaquer_master_key"
    private val KEYSTORE = "AndroidKeyStore"

    fun generateMasterKey(): SecretKey {
       val generator = KeyGenerator.getInstance(
           KeyProperties.KEY_ALGORITHM_AES,
           KEYSTORE
       );

        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or
                    KeyProperties.PURPOSE_DECRYPT
        )
            .setKeySize(256)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(
                KeyProperties.ENCRYPTION_PADDING_NONE
            )
            .setUserAuthenticationRequired(true)
            .setUserAuthenticationParameters(
                0,
                KeyProperties.AUTH_BIOMETRIC_STRONG
            )
            .setInvalidatedByBiometricEnrollment(true)
            .build()

        generator.init(spec)

        return generator.generateKey()
    }

    fun getMasterKey(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE).apply {
            load(null)
        }

        return keyStore.getKey(KEY_ALIAS, null) as SecretKey
    }

    private const val TRANSFORMATION = "AES/GCM/NoPadding"

    fun getEncryptionCipher(): Cipher {
        return Cipher.getInstance(TRANSFORMATION).apply {
            init(Cipher.ENCRYPT_MODE, getMasterKey())
        }
    }

    fun getDecryptionCipher(iv: ByteArray): Cipher {
        return Cipher.getInstance(TRANSFORMATION).apply {
            init(
                Cipher.DECRYPT_MODE,
                getMasterKey(),
                GCMParameterSpec(128, iv)
            )
        }
    }

    fun authenticate(
        activity: FragmentActivity,
        cipher: Cipher,
        onSuccess: (Cipher) -> Unit,
        onError: (String) -> Unit
    ) {
        val prompt = BiometricPrompt(
            activity,
            ContextCompat.getMainExecutor(activity),
            object : BiometricPrompt.AuthenticationCallback() {

                override fun onAuthenticationSucceeded(
                    result: BiometricPrompt.AuthenticationResult
                ) {
                    val authenticatedCipher =
                        result.cryptoObject?.cipher
                            ?: return onError("Cipher unavailable")

                    onSuccess(authenticatedCipher)
                }

                override fun onAuthenticationError(
                    errorCode: Int,
                    errString: CharSequence
                ) {
                    onError(errString.toString())
                }
            }
        )

        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Unlock Opaquer")
            .setSubtitle("Authenticate to access the archive")
            .setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_STRONG
            )
            .setNegativeButtonText("Cancel")
            .build()

        prompt.authenticate(
            info,
            BiometricPrompt.CryptoObject(cipher)
        )
    }

    fun saveColdKey(
        activity: FragmentActivity,
        coldKey: ByteArray,
        onSuccess: (EncryptedColdKey) -> Unit,
        onError: (String) -> Unit
    ) {
        authenticate(
            activity = activity,
            cipher = getEncryptionCipher(),
            onSuccess = { cipher ->
                val encrypted = cipher.doFinal(coldKey)

                onSuccess(
                    EncryptedColdKey(
                        ciphertext = encrypted,
                        iv = cipher.iv
                    )
                )
            },
            onError = onError
        )
    }

    fun loadColdKey(
        activity: FragmentActivity,
        encrypted: EncryptedColdKey,
        onSuccess: (ByteArray) -> Unit,
        onError: (String) -> Unit
    ) {
        authenticate(
            activity = activity,
            cipher = getDecryptionCipher(encrypted.iv),
            onSuccess = { cipher ->
                val coldKey = cipher.doFinal(
                    encrypted.ciphertext
                )

                onSuccess(coldKey)
            },
            onError = onError
        )
    }

    fun getSecurityLevel(key: SecretKey): Int {
        val factory = SecretKeyFactory.getInstance(
            key.algorithm,
            "AndroidKeyStore"
        )

        val info = factory.getKeySpec(
            key,
            KeyInfo::class.java
        ) as KeyInfo

        return info.securityLevel
    }
    /*
    * when (getSecurityLevel(getMasterKey())) {
    KeyProperties.SECURITY_LEVEL_STRONGBOX -> {
        // StrongBox
    }

    KeyProperties.SECURITY_LEVEL_TRUSTED_ENVIRONMENT -> {
        // TEE
    }

    else -> {
        // Отказываемся сохранять Cold Key
    }
}
    * */
}