package com.makay.browser.data

import android.content.Context
import android.util.Base64
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Gizli mod PIN — EncryptedSharedPreferences + PBKDF2 (düz metin saklanmaz).
 */
class SecretPinStore private constructor(context: Context) {

    private val app = context.applicationContext
    private val secure by lazy { SecurePrefsFactory.create(app, PREFS_NAME) }
    private val legacy by lazy {
        app.getSharedPreferences("browser_prefs", Context.MODE_PRIVATE)
    }

    init {
        migrateLegacyPlaintextIfNeeded()
    }

    fun hasPassword(): Boolean =
        !secure.getString(KEY_HASH, null).isNullOrBlank() &&
            !secure.getString(KEY_SALT, null).isNullOrBlank()

    fun setPassword(pin: String) {
        val normalized = pin.trim()
        require(normalized.length in 4..32) { "PIN 4–32 karakter olmalı" }
        val salt = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
        val hash = hash(normalized, salt)
        secure.edit()
            .putString(KEY_SALT, Base64.encodeToString(salt, Base64.NO_WRAP))
            .putString(KEY_HASH, Base64.encodeToString(hash, Base64.NO_WRAP))
            .apply()
        legacy.edit().remove(LEGACY_KEY).apply()
    }

    // D19: Brute-force kilidi — düz (şifresiz) prefs: kilit durumu PIN'den
    // bağımsız okunmalı ve uygulama yeniden başlasa da sürmeli.
    private val lockPrefs = app.getSharedPreferences("secret_pin_lock", Context.MODE_PRIVATE)

    /** D19: Kalan kilit süresi (ms). 0 = kilit yok. */
    fun lockRemainingMs(): Long {
        val until = lockPrefs.getLong(KEY_LOCK_UNTIL, 0L)
        return (until - System.currentTimeMillis()).coerceAtLeast(0L)
    }

    fun checkPassword(pin: String): Boolean {
        // Kilitliyken deneme yapılmaz (PBKDF2 maliyeti de atlanır)
        if (lockRemainingMs() > 0) return false
        val saltB64 = secure.getString(KEY_SALT, null)
        val hashB64 = secure.getString(KEY_HASH, null)
        val salt = saltB64?.let { runCatching { Base64.decode(it, Base64.NO_WRAP) }.getOrNull() }
        val expected = hashB64?.let { runCatching { Base64.decode(it, Base64.NO_WRAP) }.getOrNull() }
        val ok = salt != null && expected != null &&
            slowEquals(expected, hash(pin.trim(), salt))
        if (ok) {
            // Doğru PIN — sayaç ve kilit sıfırlanır
            lockPrefs.edit().remove(KEY_ATTEMPTS).remove(KEY_LOCK_UNTIL).apply()
        } else {
            registerFailure()
        }
        return ok
    }

    /**
     * D19: 5 hata → 30 sn, 10 hata → 5 dk, 15 hata → 30 dk.
     * 4 haneli PIN dakikalar içinde denenebiliyordu.
     */
    private fun registerFailure() {
        val attempts = lockPrefs.getInt(KEY_ATTEMPTS, 0) + 1
        val lockMs = when {
            attempts >= 15 -> 30L * 60_000L
            attempts >= 10 -> 5L * 60_000L
            attempts >= 5 -> 30_000L
            else -> 0L
        }
        lockPrefs.edit()
            .putInt(KEY_ATTEMPTS, attempts)
            .putLong(
                KEY_LOCK_UNTIL,
                if (lockMs > 0) System.currentTimeMillis() + lockMs else 0L
            )
            .apply()
    }

    fun clearPassword() {
        secure.edit().remove(KEY_SALT).remove(KEY_HASH).apply()
        legacy.edit().remove(LEGACY_KEY).apply()
        lockPrefs.edit().remove(KEY_ATTEMPTS).remove(KEY_LOCK_UNTIL).apply()
    }

    private fun migrateLegacyPlaintextIfNeeded() {
        if (hasPassword()) {
            legacy.edit().remove(LEGACY_KEY).apply()
            return
        }
        val plain = legacy.getString(LEGACY_KEY, null)?.trim().orEmpty()
        if (plain.isBlank()) return
        runCatching { setPassword(plain) }
            .onFailure { legacy.edit().remove(LEGACY_KEY).apply() }
    }

    private fun hash(pin: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, ITERATIONS, KEY_BITS)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                .generateSecret(spec)
                .encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun slowEquals(a: ByteArray, b: ByteArray): Boolean {
        if (a.size != b.size) return false
        var diff = 0
        for (i in a.indices) diff = diff or (a[i].toInt() xor b[i].toInt())
        return diff == 0
    }

    companion object {
        const val PREFS_NAME = "makay_secret_secure"
        private const val KEY_SALT = "secret_pin_salt"
        private const val KEY_HASH = "secret_pin_hash"
        private const val LEGACY_KEY = "secret_pin"
        private const val KEY_ATTEMPTS = "pin_attempts"
        private const val KEY_LOCK_UNTIL = "pin_lock_until"
        private const val SALT_BYTES = 16
        private const val ITERATIONS = 120_000
        private const val KEY_BITS = 256

        @Volatile private var instance: SecretPinStore? = null
        fun get(context: Context): SecretPinStore =
            instance ?: synchronized(this) {
                instance ?: SecretPinStore(context.applicationContext).also { instance = it }
            }
    }
}
