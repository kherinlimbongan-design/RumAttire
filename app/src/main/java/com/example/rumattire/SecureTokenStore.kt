
package com.example.rumattire

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

internal object ActiveSessionToken {
    @Volatile
    var value: String? = null
}

internal class SecureTokenStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(
            "rum_attire_secure_session",
            Context.MODE_PRIVATE
        )

    private companion object {
        const val KEY_ALIAS = "rum_attire_sanctum_key"
        const val PREF_TOKEN = "encrypted_sanctum_token"
    }

    /*
    |--------------------------------------------------------------------------
    | MENGAMBIL ATAU MEMBUAT KUNCI ANDROID KEYSTORE
    |--------------------------------------------------------------------------
    */

    private fun getSecretKey(): SecretKey {

        val keyStore = KeyStore.getInstance("AndroidKeyStore")
        keyStore.load(null)

        val existingKey = keyStore.getKey(
            KEY_ALIAS,
            null
        ) as? SecretKey

        if (existingKey != null) {
            return existingKey
        }

        val keyGenerator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            "AndroidKeyStore"
        )

        val specification = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or
                    KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(
                KeyProperties.ENCRYPTION_PADDING_NONE
            )
            .setRandomizedEncryptionRequired(true)
            .build()

        keyGenerator.init(specification)

        return keyGenerator.generateKey()
    }


    /*
    |--------------------------------------------------------------------------
    | MENYIMPAN TOKEN SECARA TERENKRIPSI
    |--------------------------------------------------------------------------
    */

    @Synchronized
    fun save(token: String) {

        val cipher = Cipher.getInstance(
            "AES/GCM/NoPadding"
        )

        cipher.init(
            Cipher.ENCRYPT_MODE,
            getSecretKey()
        )

        val encrypted = cipher.doFinal(
            token.toByteArray(Charsets.UTF_8)
        )

        val iv = cipher.iv

        val combined = ByteArray(
            1 + iv.size + encrypted.size
        )

        combined[0] = iv.size.toByte()

        System.arraycopy(
            iv,
            0,
            combined,
            1,
            iv.size
        )

        System.arraycopy(
            encrypted,
            0,
            combined,
            1 + iv.size,
            encrypted.size
        )

        val encoded = Base64.encodeToString(
            combined,
            Base64.NO_WRAP
        )

        prefs.edit()
            .putString(PREF_TOKEN, encoded)
            .commit()
    }


    /*
    |--------------------------------------------------------------------------
    | MEMBACA DAN MENDEKRIPSI TOKEN
    |--------------------------------------------------------------------------
    */

    @Synchronized
    fun read(): String? {

        val encoded = prefs.getString(
            PREF_TOKEN,
            null
        ) ?: return null

        return try {

            val combined = Base64.decode(
                encoded,
                Base64.NO_WRAP
            )

            if (combined.isEmpty()) {
                clear()
                return null
            }

            val ivLength = combined[0].toInt() and 0xFF

            if (
                ivLength < 12 ||
                combined.size <= 1 + ivLength
            ) {
                clear()
                return null
            }

            val iv = combined.copyOfRange(
                1,
                1 + ivLength
            )

            val encrypted = combined.copyOfRange(
                1 + ivLength,
                combined.size
            )

            val cipher = Cipher.getInstance(
                "AES/GCM/NoPadding"
            )

            cipher.init(
                Cipher.DECRYPT_MODE,
                getSecretKey(),
                GCMParameterSpec(128, iv)
            )

            val decrypted = cipher.doFinal(encrypted)

            String(
                decrypted,
                Charsets.UTF_8
            )

        } catch (_: Exception) {

            clear()
            null
        }
    }


    /*
    |--------------------------------------------------------------------------
    | MENGHAPUS TOKEN
    |--------------------------------------------------------------------------
    */

    @Synchronized
    fun clear() {

        prefs.edit()
            .remove(PREF_TOKEN)
            .apply()
    }
}
