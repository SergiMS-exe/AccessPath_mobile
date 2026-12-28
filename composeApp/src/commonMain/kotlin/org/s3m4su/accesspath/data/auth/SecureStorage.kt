package org.s3m4su.accesspath.data.auth

/**
 * Almacen de secretos (tokens, usuario). En Android cifra con AES-GCM usando
 * una clave del Android Keystore; en iOS usa el Keychain. Es una interfaz para
 * poder inyectar un doble en los tests.
 */
interface SecureStorage {
    fun get(key: String): String?
    fun put(key: String, value: String)
    fun remove(key: String)
}

/** Implementacion de plataforma (Keystore / Keychain). */
expect fun createPlatformSecureStorage(): SecureStorage

/** Doble en memoria para tests y para el estado inicial de `reset`. */
class InMemorySecureStorage : SecureStorage {
    private val map = mutableMapOf<String, String>()
    override fun get(key: String): String? = map[key]
    override fun put(key: String, value: String) { map[key] = value }
    override fun remove(key: String) { map.remove(key) }
}
