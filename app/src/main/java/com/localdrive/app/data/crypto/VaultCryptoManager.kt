package com.localdrive.app.data.crypto

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.CipherInputStream
import javax.crypto.CipherOutputStream
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

object VaultCryptoManager {
    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val KEY_ALIAS = "localdrive_vault_aes256"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128
    private const val IV_SIZE = 12

    private fun getOrCreateKey(): SecretKey {
        val ks = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        val existing = ks.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGen.init(spec)
        return keyGen.generateKey()
    }

    fun encryptToVault(source: File, encryptedDir: File): Result<File> = runCatching {
        require(source.exists() && source.isFile) { "Only regular files can be encrypted" }
        encryptedDir.mkdirs()
        val outFile = File(encryptedDir, "${System.currentTimeMillis()}__${source.name}.ldvault")
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv

        FileOutputStream(outFile).use { fos ->
            fos.write(iv)
            CipherOutputStream(fos, cipher).use { cos ->
                FileInputStream(source).use { fis -> fis.copyTo(cos, 16 * 1024) }
            }
        }
        source.delete()
        outFile
    }

    fun decryptFromVault(encryptedFile: File, targetDir: File): Result<File> = runCatching {
        require(encryptedFile.exists() && encryptedFile.isFile) { "Encrypted file not found" }
        targetDir.mkdirs()
        val cleanName = encryptedFile.name
            .substringAfter("__", encryptedFile.name)
            .removeSuffix(".ldvault")
        var dest = File(targetDir, cleanName)
        var i = 1
        while (dest.exists()) {
            val dot = cleanName.lastIndexOf('.')
            val base = if (dot > 0) cleanName.substring(0, dot) else cleanName
            val ext = if (dot > 0) cleanName.substring(dot) else ""
            dest = File(targetDir, "${base}_($i)$ext")
            i++
        }

        FileInputStream(encryptedFile).use { fis ->
            val iv = ByteArray(IV_SIZE)
            val readIv = fis.read(iv)
            require(readIv == IV_SIZE) { "Corrupted vault file header" }
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
            CipherInputStream(fis, cipher).use { cis ->
                FileOutputStream(dest).use { fos -> cis.copyTo(fos, 16 * 1024) }
            }
        }
        dest
    }

    fun displayNameOf(encryptedFile: File): String {
        return encryptedFile.name
            .substringAfter("__", encryptedFile.name)
            .removeSuffix(".ldvault")
    }
}
