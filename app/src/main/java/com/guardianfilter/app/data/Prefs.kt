package com.guardianfilter.app.data

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.security.MessageDigest
import java.security.SecureRandom

class Prefs(context: Context) {
    private val appContext = context.applicationContext

    private val secure: SharedPreferences by lazy {
        try {
            val masterKey = MasterKey.Builder(appContext)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                appContext,
                "guardian_secure",
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        } catch (_: Exception) {
            // Fallback for emulators / first-boot crypto issues — still local-only.
            appContext.getSharedPreferences("guardian_secure_fallback", Context.MODE_PRIVATE)
        }
    }

    private val plain: SharedPreferences =
        appContext.getSharedPreferences("guardian_plain", Context.MODE_PRIVATE)

    var setupComplete: Boolean
        get() = plain.getBoolean(KEY_SETUP_COMPLETE, false)
        set(value) = plain.edit().putBoolean(KEY_SETUP_COMPLETE, value).apply()

    var launcherHidden: Boolean
        get() = plain.getBoolean(KEY_LAUNCHER_HIDDEN, false)
        set(value) = plain.edit().putBoolean(KEY_LAUNCHER_HIDDEN, value).apply()

    var launcherMigrationDone: Boolean
        get() = plain.getBoolean(KEY_LAUNCHER_MIGRATION, false)
        set(value) = plain.edit().putBoolean(KEY_LAUNCHER_MIGRATION, value).apply()

    var webFilterEnabled: Boolean
        get() = plain.getBoolean(KEY_WEB_FILTER, true)
        set(value) {
            plain.edit().putBoolean(KEY_WEB_FILTER, value).commit()
        }

    var appBlockEnabled: Boolean
        get() = plain.getBoolean(KEY_APP_BLOCK, true)
        set(value) {
            plain.edit().putBoolean(KEY_APP_BLOCK, value).commit()
        }

    var vpnLockdownPreferred: Boolean
        get() = plain.getBoolean(KEY_VPN_LOCKDOWN, false)
        set(value) = plain.edit().putBoolean(KEY_VPN_LOCKDOWN, value).apply()

    /**
     * When false (default): blacklist-only mode. Blocks selected apps / adult sites
     * via Accessibility and does NOT take over the system VPN, so the child's
     * existing VPN (v2rayNG, etc.) keeps working for allowed apps like Telegram.
     * When true: optional local DNS VPN (cannot run at the same time as another VPN).
     */
    var useDnsVpn: Boolean
        get() = plain.getBoolean(KEY_USE_DNS_VPN, false)
        set(value) {
            plain.edit().putBoolean(KEY_USE_DNS_VPN, value).commit()
        }

    /**
     * Optional: scan inside the YouTube *app* UI. Default off — adult website
     * blocking covers tube sites (Pornhub, XVideos, etc.), not YouTube.com.
     */
    var youtubeAdultFilter: Boolean
        get() = plain.getBoolean(KEY_YOUTUBE_ADULT, false)
        set(value) {
            plain.edit().putBoolean(KEY_YOUTUBE_ADULT, value).commit()
        }

    var pauseUntil: Long
        get() = plain.getLong(KEY_PAUSE_UNTIL, 0L)
        set(value) {
            plain.edit().putLong(KEY_PAUSE_UNTIL, value).commit()
        }

    fun setProtectionFlags(web: Boolean, apps: Boolean) {
        plain.edit()
            .putBoolean(KEY_WEB_FILTER, web)
            .putBoolean(KEY_APP_BLOCK, apps)
            .commit()
    }

    fun isTemporarilyPaused(): Boolean {
        val until = pauseUntil
        return until > System.currentTimeMillis()
    }

    fun clearPause() {
        plain.edit().putLong(KEY_PAUSE_UNTIL, 0L).commit()
    }

    var protectionOnSince: Long
        get() = plain.getLong(KEY_PROTECTION_ON_SINCE, 0L)
        set(value) {
            plain.edit().putLong(KEY_PROTECTION_ON_SINCE, value).commit()
        }

    fun isPinSet(): Boolean = secure.contains(KEY_PIN_HASH)

    fun setPin(pin: String): String {
        require(pin.length in 4..8 && pin.all { it.isDigit() }) {
            "PIN must be 4–8 digits"
        }
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val hash = hashPin(pin, salt)
        val recovery = generateRecoveryCode()
        secure.edit()
            .putString(KEY_PIN_HASH, hash)
            .putString(KEY_PIN_SALT, salt.toHex())
            .putString(KEY_RECOVERY_HASH, hashValue(recovery))
            .apply()
        return recovery
    }

    fun verifyPin(pin: String): Boolean {
        val saltHex = secure.getString(KEY_PIN_SALT, null) ?: return false
        val expected = secure.getString(KEY_PIN_HASH, null) ?: return false
        return hashPin(pin, saltHex.fromHex()) == expected
    }

    fun verifyRecovery(code: String): Boolean {
        val expected = secure.getString(KEY_RECOVERY_HASH, null) ?: return false
        return hashValue(code.trim().uppercase()) == expected
    }

    fun resetPinWithRecovery(recoveryCode: String, newPin: String): Boolean {
        if (!verifyRecovery(recoveryCode)) return false
        changePin(newPin)
        return true
    }

    /** Change PIN while keeping the existing recovery code hash. */
    fun changePin(newPin: String) {
        require(newPin.length in 4..8 && newPin.all { it.isDigit() }) {
            "PIN must be 4–8 digits"
        }
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val hash = hashPin(newPin, salt)
        secure.edit()
            .putString(KEY_PIN_HASH, hash)
            .putString(KEY_PIN_SALT, salt.toHex())
            .commit()
    }

    fun getBlockedPackages(): Set<String> =
        plain.getStringSet(KEY_BLOCKED_PACKAGES, emptySet())?.toSet() ?: emptySet()

    fun setBlockedPackages(packages: Set<String>) {
        plain.edit().putStringSet(KEY_BLOCKED_PACKAGES, packages).apply()
    }

    fun isPackageBlocked(packageName: String): Boolean =
        !isTemporarilyPaused() &&
            appBlockEnabled &&
            getBlockedPackages().contains(packageName)

    fun getCustomBlockedDomains(): Set<String> =
        plain.getStringSet(KEY_CUSTOM_DOMAINS, emptySet())?.toSet() ?: emptySet()

    fun setCustomBlockedDomains(domains: Set<String>) {
        plain.edit().putStringSet(KEY_CUSTOM_DOMAINS, domains).apply()
    }

    fun getAllowlistDomains(): Set<String> =
        plain.getStringSet(KEY_ALLOW_DOMAINS, emptySet())?.toSet() ?: emptySet()

    fun setAllowlistDomains(domains: Set<String>) {
        plain.edit().putStringSet(KEY_ALLOW_DOMAINS, domains).apply()
    }

    fun bumpBlockEvent(kind: String, detail: String = "") {
        val key = "stat_$kind"
        plain.edit().putInt(key, plain.getInt(key, 0) + 1).apply()
        plain.edit().putLong(KEY_LAST_BLOCK_AT, System.currentTimeMillis()).apply()
        if (detail.isNotBlank()) {
            val line = "${System.currentTimeMillis()}|$kind|$detail"
            val log = getBlockLog().toMutableList()
            log.add(0, line)
            while (log.size > 50) log.removeAt(log.lastIndex)
            plain.edit().putString(KEY_BLOCK_LOG, log.joinToString("\n")).apply()
        }
    }

    fun blockCount(kind: String): Int = plain.getInt("stat_$kind", 0)

    fun lastBlockAt(): Long = plain.getLong(KEY_LAST_BLOCK_AT, 0L)

    fun getBlockLog(): List<String> =
        plain.getString(KEY_BLOCK_LOG, "")
            ?.lineSequence()
            ?.map { it.trim() }
            ?.filter { it.isNotBlank() }
            ?.toList()
            ?: emptyList()

    fun clearBlockLog() {
        plain.edit().remove(KEY_BLOCK_LOG).apply()
    }

    private fun hashPin(pin: String, salt: ByteArray): String {
        val md = MessageDigest.getInstance("SHA-256")
        md.update(salt)
        md.update(pin.toByteArray(Charsets.UTF_8))
        // Stretch a little without adding heavy deps
        var digest = md.digest()
        repeat(10_000) {
            val round = MessageDigest.getInstance("SHA-256")
            round.update(digest)
            round.update(salt)
            digest = round.digest()
        }
        return digest.toHex()
    }

    private fun hashValue(value: String): String {
        val md = MessageDigest.getInstance("SHA-256")
        return md.digest(value.toByteArray(Charsets.UTF_8)).toHex()
    }

    private fun generateRecoveryCode(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val rnd = SecureRandom()
        return (1..12).map { alphabet[rnd.nextInt(alphabet.length)] }
            .joinToString("")
            .chunked(4)
            .joinToString("-")
    }

    private fun ByteArray.toHex(): String =
        joinToString("") { "%02x".format(it) }

    private fun String.fromHex(): ByteArray =
        chunked(2).map { it.toInt(16).toByte() }.toByteArray()

    companion object {
        private const val KEY_SETUP_COMPLETE = "setup_complete"
        private const val KEY_LAUNCHER_HIDDEN = "launcher_hidden"
        private const val KEY_LAUNCHER_MIGRATION = "launcher_migration_v2"
        private const val KEY_WEB_FILTER = "web_filter"
        private const val KEY_APP_BLOCK = "app_block"
        private const val KEY_VPN_LOCKDOWN = "vpn_lockdown"
        private const val KEY_USE_DNS_VPN = "use_dns_vpn"
        private const val KEY_YOUTUBE_ADULT = "youtube_adult_filter"
        private const val KEY_PROTECTION_ON_SINCE = "protection_on_since"
        private const val KEY_PIN_HASH = "pin_hash"
        private const val KEY_PIN_SALT = "pin_salt"
        private const val KEY_RECOVERY_HASH = "recovery_hash"
        private const val KEY_BLOCKED_PACKAGES = "blocked_packages"
        private const val KEY_CUSTOM_DOMAINS = "custom_domains"
        private const val KEY_ALLOW_DOMAINS = "allow_domains"
        private const val KEY_LAST_BLOCK_AT = "last_block_at"
        private const val KEY_PAUSE_UNTIL = "pause_until"
        private const val KEY_BLOCK_LOG = "block_log"
    }
}
