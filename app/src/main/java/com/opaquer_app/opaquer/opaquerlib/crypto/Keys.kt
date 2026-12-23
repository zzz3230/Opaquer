package com.opaquer_app.opaquerlib.crypto

import com.opaquer_app.opaquerlib.core.BlockIndex
import com.opaquer_app.opaquerlib.core.toBytes
import java.security.SecureRandom

const val KEY_BYTES = 32

/**
 * The root key protects user_data and contributes to generation of new pack IDs and keys.
 * Existing pack keys are read from user_data even after a root key change.
 * Each secret comes from HKDF with its own label, and no value keys two different primitives.
 */
class KeySchedule(rootKey: ByteArray) {
    init {
        require(rootKey.size == KEY_BYTES) { "Root key must be $KEY_BYTES bytes" }
    }

    private val commitKey = Hkdf.expand(rootKey, label("opaque/v1/commit"), KEY_BYTES)
    private val userdataKey = Hkdf.expand(rootKey, label("opaque/v1/userdata-key"), KEY_BYTES)
    private val entropyKey = Hkdf.expand(rootKey, label("opaque/v1/entropy-key"), KEY_BYTES)
    private val blobIdEntropy = Hkdf.expand(rootKey, label("opaque/v1/entropy-blob-id"), KEY_BYTES)

    internal fun newBlobId(random: SecureRandom): BlockIndex =
        BlockIndex.fromBytes(mixRandom(random, blobIdEntropy, label("opaque/v1/blob-id")))

    /** Generate once per pack. Only the resulting key is stored in user_data. */
    internal fun newPackKey(id: BlockIndex, random: SecureRandom): ByteArray =
        mixRandom(random, entropyKey, label("opaque/v1/pack-key") + id.toBytes())

    private fun mixRandom(random: SecureRandom, entropy: ByteArray, info: ByteArray): ByteArray {
        val seed = ByteArray(KEY_BYTES)
        return try {
            random.nextBytes(seed)
            Hkdf.derive(seed, entropy, info, KEY_BYTES)
        } finally {
            seed.fill(0)
        }
    }

    /** Address of user_data version [seq]. */
    fun userdataId(seq: Long): BlockIndex {
        require(seq >= 0) { "Negative sequence number" }
        return BlockIndex.fromBytes(hmacSha256(commitKey, label("opaque/v1/userdata"), seq.toBytes()))
    }

    /** Key of the user_data blob stored at [id]. */
    fun userdataBlobKey(id: BlockIndex): ByteArray = Hkdf.expand(userdataKey, id.toBytes(), KEY_BYTES)

    companion object {
        /**
         * root key = HKDF(ikm = Argon2id(password, salt), salt = cold key, info = "root"),
         * with the Argon2id salt itself derived from the cold key, so nothing is fetched before login.
         * Neither secret alone gives the root key.
         */
        fun deriveRootKey(coldKey: ByteArray, password: CharArray, kdf: PasswordKdf): ByteArray {
            require(coldKey.size == KEY_BYTES) { "Cold key must be $KEY_BYTES bytes" }
            val salt = Hkdf.expand(coldKey, label("opaque/v1/password-salt"), 16)
            try {
                val stretched = kdf.derive(password, salt, KEY_BYTES)
                return try {
                    Hkdf.derive(stretched, coldKey, label("opaque/v1/root"), KEY_BYTES)
                } finally {
                    stretched.fill(0)
                }
            } finally {
                salt.fill(0)
            }
        }
    }
}
