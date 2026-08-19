package com.peermesh.app.crypto

import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * AES-256-GCM wrapper. Each encryption produces a fresh 12-byte IV.
 * Output format: [12 bytes IV][ciphertext+16-byte tag]
 */
object Crypto {

    private const val ALG = "AES"
    private const val TRANSFORM = "AES/GCM/NoPadding"
    private const val IV_LEN = 12
    private const val TAG_BITS = 128

    fun encrypt(plain: ByteArray, key: ByteArray): ByteArray {
        val iv = ByteArray(IV_LEN).also { java.security.SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance(TRANSFORM)
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, ALG), GCMParameterSpec(TAG_BITS, iv))
        val ct = cipher.doFinal(plain)
        val out = ByteArray(IV_LEN + ct.size)
        System.arraycopy(iv, 0, out, 0, IV_LEN)
        System.arraycopy(ct, 0, out, IV_LEN, ct.size)
        return out
    }

    fun decrypt(blob: ByteArray, key: ByteArray): ByteArray {
        require(blob.size > IV_LEN) { "ciphertext too short" }
        val iv = blob.copyOfRange(0, IV_LEN)
        val ct = blob.copyOfRange(IV_LEN, blob.size)
        val cipher = Cipher.getInstance(TRANSFORM)
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, ALG), GCMParameterSpec(TAG_BITS, iv))
        return cipher.doFinal(ct)
    }
}
