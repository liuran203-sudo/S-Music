package com.smusic.app.source

import java.security.KeyFactory
import java.security.MessageDigest
import java.security.spec.X509EncodedKeySpec
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

object CryptoUtils {
    fun b64Encode(bytes: ByteArray): String = Base64.getEncoder().encodeToString(bytes)

    fun b64Decode(text: String): ByteArray = Base64.getDecoder().decode(text.trim())

    fun md5Hex(text: String): String =
        MessageDigest.getInstance("MD5").digest(text.toByteArray(Charsets.UTF_8))
            .joinToString("") { (it.toInt() and 0xFF).toString(16).padStart(2, '0') }

    fun aesEncrypt(dataB64: String, keyB64: String, ivB64: String, transformation: String): String {
        val data = b64Decode(dataB64)
        val key = b64Decode(keyB64)
        val cipher = Cipher.getInstance(transformation)
        val keySpec = SecretKeySpec(key, "AES")
        if (ivB64.isNotEmpty()) {
            val iv = b64Decode(ivB64)
            val finalIv = ByteArray(16)
            System.arraycopy(iv, 0, finalIv, 0, minOf(16, iv.size))
            cipher.init(Cipher.ENCRYPT_MODE, keySpec, IvParameterSpec(finalIv))
        } else {
            cipher.init(Cipher.ENCRYPT_MODE, keySpec)
        }
        return b64Encode(cipher.doFinal(data))
    }

    fun rsaEncrypt(dataB64: String, publicKeyBase64: String, transformation: String): String {
        val cleaned = publicKeyBase64
            .replace("-----BEGIN PUBLIC KEY-----", "")
            .replace("-----END PUBLIC KEY-----", "")
            .replace(Regex("\\s+"), "")
        val publicKey = KeyFactory.getInstance("RSA")
            .generatePublic(X509EncodedKeySpec(b64Decode(cleaned)))
        val cipher = Cipher.getInstance(transformation)
        cipher.init(Cipher.ENCRYPT_MODE, publicKey)
        return b64Encode(cipher.doFinal(b64Decode(dataB64)))
    }
}
