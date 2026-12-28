package org.s3m4su.accesspath.data.auth

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.russhwolf.settings.Settings
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

actual fun createPlatformSecureStorage(): SecureStorage = KeystoreSecureStorage()

/**
 * Cifra cada valor con AES-256-GCM. La clave vive en el Android Keystore (no
 * sale del dispositivo ni del almacen seguro) y el texto cifrado (IV + datos,
 * en Base64) se guarda en SharedPreferences. Si el descifrado falla (clave
 * invalidada, datos corruptos) el valor se descarta y se devuelve null: el
 * usuario tendria que iniciar sesion de nuevo, nunca se queda con basura.
 */
class KeystoreSecureStorage(
    private val prefs: Settings = Settings()
) : SecureStorage {

    private fun secretKey(): SecretKey {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (ks.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return generator.generateKey()
    }

    override fun put(key: String, value: String) {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val encrypted = cipher.doFinal(value.encodeToByteArray())
        prefs.putString(PREFIX + key, Base64.encodeToString(cipher.iv + encrypted, Base64.NO_WRAP))
    }

    override fun get(key: String): String? {
        val stored = prefs.getStringOrNull(PREFIX + key) ?: return null
        return try {
            val raw = Base64.decode(stored, Base64.NO_WRAP)
            val iv = raw.copyOfRange(0, IV_BYTES)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(TAG_BITS, iv))
            cipher.doFinal(raw, IV_BYTES, raw.size - IV_BYTES).decodeToString()
        } catch (_: Exception) {
            prefs.remove(PREFIX + key)
            null
        }
    }

    override fun remove(key: String) {
        prefs.remove(PREFIX + key)
    }

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "accesspath_auth_key"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val PREFIX = "secure_"
        const val IV_BYTES = 12
        const val TAG_BITS = 128
    }
}
