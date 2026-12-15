// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.client

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Android で、登録を Android Keystore の AES の鍵で暗号化して SharedPreferences に置く（docs/decisions.md）。
 * 鍵は端末の外に出ない。読めない値（鍵が消えたなど）は、登録が無いものとして読む。
 */
class KeystoreRegistrationStore(context: Context) : RegistrationStore {
    private val preferences = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)

    override suspend fun read(): Registration? = withContext(Dispatchers.IO) {
        val stored = preferences.getString(KEY, null) ?: return@withContext null
        runCatching { decrypt(stored) }.getOrNull()?.let(Registration::decode)
    }

    override suspend fun write(registration: Registration): Unit = withContext(Dispatchers.IO) {
        preferences.edit().putString(KEY, encrypt(registration.encode())).commit()
    }

    override suspend fun clear(): Unit = withContext(Dispatchers.IO) {
        preferences.edit().remove(KEY).commit()
    }

    private fun key(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (keyStore.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return generator.generateKey()
    }

    /** 12 バイトの IV のあとに暗号文を並べ、base64 にする。 */
    private fun encrypt(text: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION).apply { init(Cipher.ENCRYPT_MODE, key()) }
        val sealed = cipher.iv + cipher.doFinal(text.encodeToByteArray())
        return Base64.encodeToString(sealed, Base64.NO_WRAP)
    }

    private fun decrypt(stored: String): String {
        val sealed = Base64.decode(stored, Base64.NO_WRAP)
        val cipher = Cipher.getInstance(TRANSFORMATION).apply { init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, sealed, 0, IV_SIZE)) }
        return cipher.doFinal(sealed, IV_SIZE, sealed.size - IV_SIZE).decodeToString()
    }

    private companion object {
        const val KEYSTORE = "AndroidKeyStore"
        const val ALIAS = "gasho.registration"
        const val PREFERENCES = "gasho.registration"
        const val KEY = "registration"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_SIZE = 12
    }
}
