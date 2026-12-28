package app.plazo.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.encodeToString
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Guarda la sesión cifrada con una clave que nunca sale del almacén seguro de Android. */
class SessionStore(context: Context) {
    private val prefs = context.getSharedPreferences("session", Context.MODE_PRIVATE)
    private val state = MutableStateFlow(read())
    val session: StateFlow<Session?> = state

    fun save(session: Session) {
        val cipher = Cipher.getInstance(MODE).apply { init(Cipher.ENCRYPT_MODE, key()) }
        val data = cipher.iv + cipher.doFinal(json.encodeToString(session).toByteArray())
        prefs.edit().putString("data", Base64.encodeToString(data, Base64.NO_WRAP)).apply()
        state.value = session
    }

    fun clear() {
        prefs.edit().clear().apply()
        state.value = null
    }

    private fun read(): Session? = try {
        prefs.getString("data", null)?.let { stored ->
            val data = Base64.decode(stored, Base64.NO_WRAP)
            val cipher = Cipher.getInstance(MODE)
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, data, 0, IV_SIZE))
            json.decodeFromString<Session>(String(cipher.doFinal(data, IV_SIZE, data.size - IV_SIZE)))
        }
    } catch (e: Exception) {
        null // clave invalidada o datos dañados: se pide iniciar sesión de nuevo
    }

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val spec = KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .build()
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
            init(spec)
            generateKey()
        }
    }

    private companion object {
        const val ALIAS = "plazo-session"
        const val MODE = "AES/GCM/NoPadding"
        const val IV_SIZE = 12
    }
}
