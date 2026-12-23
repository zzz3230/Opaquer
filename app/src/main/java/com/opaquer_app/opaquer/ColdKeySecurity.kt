package com.opaquer_app.opaquer

import android.content.Context
import android.content.pm.PackageManager
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyInfo
import android.security.keystore.KeyProperties
import android.security.keystore.StrongBoxUnavailableException
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.security.KeyStore
import java.security.MessageDigest
import com.opaquer_app.opaquerlib.crypto.KEY_BYTES
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec

object ColdKeySecurity {
    val KEY_ALIAS = "opaquer_master_key"
    private val KEYSTORE = "AndroidKeyStore"

    @Synchronized
    fun getOrCreateMasterKey(context: Context): SecretKey {
        getMasterKey()?.let { return it }
        val hasStrongBox = context.packageManager.hasSystemFeature(PackageManager.FEATURE_STRONGBOX_KEYSTORE)
        return generateMasterKey(hasStrongBox) { spec ->
            val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
            generator.init(spec)
            generator.generateKey()
        }
    }

    internal fun generateMasterKey(
        hasStrongBox: Boolean,
        generate: (KeyGenParameterSpec) -> SecretKey
    ): SecretKey {
        val builder = KeyGenParameterSpec.Builder(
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

        if (hasStrongBox) {
            try {
                return generate(builder.setIsStrongBoxBacked(true).build())
            } catch (_: StrongBoxUnavailableException) {
                // StrongBox may not support this key configuration. Retry with the TEE.
            }
        }
        return generate(builder.setIsStrongBoxBacked(false).build())
    }

    fun getMasterKey(): SecretKey? {
        val keyStore = KeyStore.getInstance(KEYSTORE).apply {
            load(null)
        }

        return keyStore.getKey(KEY_ALIAS, null) as SecretKey?
    }

    private const val TRANSFORMATION = "AES/GCM/NoPadding"

    private fun getEncryptionCipher(context: Context): Cipher {
        return Cipher.getInstance(TRANSFORMATION).apply {
            init(Cipher.ENCRYPT_MODE, getOrCreateMasterKey(context))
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

    suspend fun saveColdKeyAsync(
        activity: FragmentActivity,
        coldKey: ByteArray,
        keyName: String
    ) : EncryptedColdKey {
        return suspendCancellableCoroutine { cont ->
            saveColdKey(
                activity,
                coldKey,
                keyName,
                { cont.resumeWith(Result.success(it)) },
                { cont.resumeWith(Result.failure(Exception(it))) }
            )
        }
    }

    internal fun normalizeColdKey(coldKey: ByteArray): ByteArray {
        require(coldKey.isNotEmpty()) { "Cold key must not be empty" }
        return MessageDigest.getInstance("SHA-256").digest(coldKey)
    }

    fun saveColdKey(
        activity: FragmentActivity,
        coldKey: ByteArray,
        keyName: String,
        onSuccess: (EncryptedColdKey) -> Unit,
        onError: (String) -> Unit
    ) {
        require(coldKey.size == KEY_BYTES) { "Expected a SHA-256 digest" }
        authenticate(
            activity = activity,
            cipher = getEncryptionCipher(activity),
            onSuccess = { cipher ->
                val encrypted = cipher.doFinal(coldKey)

                onSuccess(
                    EncryptedColdKey(
                        ciphertext = encrypted,
                        iv = cipher.iv,
                        name = keyName
                    )
                )
            },
            onError = onError
        )
    }

    suspend fun loadColdKeyAsync(
        activity: FragmentActivity,
        encrypted: EncryptedColdKey
    ) : ByteArray {
        return suspendCancellableCoroutine { cont ->
            loadColdKey(
                activity = activity,
                encrypted = encrypted,
                onSuccess = { cont.resumeWith(Result.success(it)) },
                onError = { cont.resumeWith(Result.failure(Exception(it))) }
            )
        }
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
                val coldKey = try {
                    cipher.doFinal(encrypted.ciphertext)
                } catch (e: java.security.GeneralSecurityException) {
                    return@authenticate onError("Cannot decrypt saved cold key")
                }
                onSuccess(coldKey)
            },
            onError = onError
        )
    }

    suspend fun getMasterKeySecurityLevel(): Int = withContext(Dispatchers.IO) {
        try {
            getMasterKey()?.let(::getSecurityLevel) ?: KeyProperties.SECURITY_LEVEL_UNKNOWN
        } catch (_: Exception) {
            KeyProperties.SECURITY_LEVEL_UNKNOWN
        }
    }

    fun getSecurityLevel(key: SecretKey): Int {
        val factory = SecretKeyFactory.getInstance(
            key.algorithm,
            KEYSTORE
        )

        val info = factory.getKeySpec(
            key,
            KeyInfo::class.java
        ) as KeyInfo

        return info.securityLevel
    }
}
