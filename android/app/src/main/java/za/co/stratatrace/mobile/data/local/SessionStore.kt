package za.co.stratatrace.mobile.data.local

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Persists tokens encrypted with a non-exportable Android Keystore AES-GCM key. */
class SessionStore(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("stratatrace_session", Context.MODE_PRIVATE)
    private val _token = MutableStateFlow(readSavedToken())
    val token: StateFlow<String?> = _token

    fun currentToken(): String? = _token.value

    fun saveToken(token: String) {
        val encrypted = encrypt(token)
        prefs.edit().putString(KEY_ENCRYPTED, encrypted).remove(KEY_PLAINTEXT).commit()
        _token.value = token
    }

    fun clear() {
        prefs.edit().clear().commit()
        _token.value = null
    }

    private fun readSavedToken(): String? {
        prefs.getString(KEY_ENCRYPTED, null)?.let { ciphertext ->
            return runCatching { decrypt(ciphertext) }.getOrElse {
                // A reset/invalidated Keystore key must never silently fall back to a bad session.
                prefs.edit().remove(KEY_ENCRYPTED).apply()
                null
            }
        }
        val legacy = prefs.getString(KEY_PLAINTEXT, null) ?: return null
        return runCatching {
            prefs.edit().putString(KEY_ENCRYPTED, encrypt(legacy)).remove(KEY_PLAINTEXT).commit()
            legacy
        }.getOrElse { null }
    }

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(KeyGenParameterSpec.Builder(ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true).build())
        return generator.generateKey()
    }

    private fun encrypt(value: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val encrypted = cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(cipher.iv + encrypted, Base64.NO_WRAP)
    }

    private fun decrypt(value: String): String {
        val payload = Base64.decode(value, Base64.DEFAULT)
        require(payload.size > 28) { "Encrypted token is invalid" }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, payload.copyOfRange(0, 12)))
        return String(cipher.doFinal(payload.copyOfRange(12, payload.size)), Charsets.UTF_8)
    }

    private companion object {
        const val ALIAS = "stratatrace_session_aes_v1"
        const val KEY_ENCRYPTED = "access_token_encrypted"
        const val KEY_PLAINTEXT = "access_token"
    }
}
