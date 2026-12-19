package com.adshield.mini

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.provider.Settings

/**
 * Reads and changes Android's system Private DNS setting.
 *
 * Safety rules:
 *  - The user's original config is saved (raw mode + hostname) BEFORE anything is written.
 *  - "Enabled" is derived from the live system setting, never from a cached flag.
 *  - Every write is read back and verified; on failure the original is written back.
 *
 * Note: private_dns_mode / private_dns_specifier are not constants in the public SDK;
 * they are the Settings.Global keys that the system Private DNS screen uses.
 * Writing them needs WRITE_SECURE_SETTINGS (granted once via ADB).
 */
class PrivateDnsController(context: Context) {

    private val appContext: Context = context.applicationContext
    private val prefs = AdShieldPrefs(appContext)

    val configuredHostname: String get() = prefs.hostname

    fun isSupported(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P

    fun hasWritePermission(): Boolean =
        appContext.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) ==
            PackageManager.PERMISSION_GRANTED

    /** Reading Settings.Global needs no special permission. */
    fun readConfig(): DnsConfig {
        val cr = appContext.contentResolver
        return DnsConfig(
            Settings.Global.getString(cr, DnsSettingKeys.MODE),
            Settings.Global.getString(cr, DnsSettingKeys.SPECIFIER),
        )
    }

    /** Informational only: with a VPN active, Private DNS may not apply to its traffic. */
    fun isVpnActive(): Boolean = runCatching {
        val cm = appContext.getSystemService(ConnectivityManager::class.java) ?: return false
        val network = cm.activeNetwork ?: return false
        cm.getNetworkCapabilities(network)?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
    }.getOrDefault(false)

    fun status(): AdShieldStatus = synchronized(LOCK) {
        val current = readConfig()
        val host = prefs.hostname
        val enabled = isOurs(current, host)
        // A saved original is only meaningful while we are active. If the user changed the
        // setting elsewhere, drop the stale snapshot so it can never be restored by mistake.
        if (!enabled) prefs.clearSnapshot()
        val readiness = when {
            !isSupported() -> Readiness.UNSUPPORTED
            !hasWritePermission() -> Readiness.NO_PERMISSION
            !HostnameValidator.isValid(host) -> Readiness.INVALID_HOSTNAME
            else -> Readiness.READY
        }
        AdShieldStatus(readiness, enabled, current, host, isVpnActive())
    }

    fun toggle(): ToggleResult =
        if (isOurs(readConfig(), prefs.hostname)) disable() else enable()

    fun enable(): ToggleResult = synchronized(LOCK) {
        if (!isSupported()) return ToggleResult.Failed(ToggleError.UNSUPPORTED)
        if (!hasWritePermission()) return ToggleResult.Failed(ToggleError.NO_PERMISSION)
        val host = prefs.hostname
        if (!HostnameValidator.isValid(host)) return ToggleResult.Failed(ToggleError.INVALID_HOSTNAME)

        val current = readConfig()
        if (isOurs(current, host)) return ToggleResult.Done(true)

        // 1) Save the user's original config first. 2) Only then write.
        prefs.saveSnapshot(current)
        val target = DnsConfig(PrivateDnsMode.HOSTNAME, host)
        try {
            if (writeConfig(target) && matches(readConfig(), target)) return ToggleResult.Done(true)
        } catch (e: SecurityException) {
            rollback(current)
            return ToggleResult.Failed(ToggleError.NO_PERMISSION)
        }
        rollback(current)
        ToggleResult.Failed(ToggleError.WRITE_REJECTED)
    }

    fun disable(): ToggleResult = synchronized(LOCK) {
        if (!isSupported()) return ToggleResult.Failed(ToggleError.UNSUPPORTED)
        val current = readConfig()
        if (!isOurs(current, prefs.hostname)) {
            // Not ours (e.g. changed externally): nothing of ours to undo.
            prefs.clearSnapshot()
            return ToggleResult.Done(false)
        }
        if (!hasWritePermission()) return ToggleResult.Failed(ToggleError.NO_PERMISSION)

        // If we have no saved original (user had set our hostname themselves), fall back to
        // Android's default, "Automatic". We do NOT guess "Off".
        val target = prefs.loadSnapshot() ?: DnsConfig(PrivateDnsMode.AUTOMATIC, null)
        try {
            if (writeConfig(target) && matches(readConfig(), target)) {
                prefs.clearSnapshot()
                return ToggleResult.Done(false)
            }
        } catch (e: SecurityException) {
            return ToggleResult.Failed(ToggleError.NO_PERMISSION)
        }
        // Keep the snapshot so the user can retry restoring.
        ToggleResult.Failed(ToggleError.WRITE_REJECTED)
    }

    /**
     * Saves a new filtering hostname. If AdShield is currently on, the live setting is
     * switched to the new hostname too (the saved original config is kept).
     */
    fun changeHostname(raw: String): ToggleResult = synchronized(LOCK) {
        val newHost = HostnameValidator.normalize(raw)
        if (!HostnameValidator.isValid(newHost)) return ToggleResult.Failed(ToggleError.INVALID_HOSTNAME)

        val wasEnabled = isOurs(readConfig(), prefs.hostname)
        if (wasEnabled) {
            if (!hasWritePermission()) return ToggleResult.Failed(ToggleError.NO_PERMISSION)
            val target = DnsConfig(PrivateDnsMode.HOSTNAME, newHost)
            try {
                if (!(putGlobal(DnsSettingKeys.SPECIFIER, newHost) && matches(readConfig(), target))) {
                    return ToggleResult.Failed(ToggleError.WRITE_REJECTED)
                }
            } catch (e: SecurityException) {
                return ToggleResult.Failed(ToggleError.NO_PERMISSION)
            }
        }
        prefs.hostname = newHost
        ToggleResult.Done(wasEnabled)
    }

    // ---- internals -------------------------------------------------------------------

    private fun isOurs(config: DnsConfig, host: String): Boolean =
        config.kind == DnsKind.HOSTNAME &&
            config.specifier?.trim().equals(host, ignoreCase = true)

    private fun matches(actual: DnsConfig, target: DnsConfig): Boolean =
        actual.kind == target.kind &&
            (target.kind != DnsKind.HOSTNAME ||
                actual.specifier?.trim().equals(target.specifier, ignoreCase = true))

    /**
     * Write order matters so the system never sits in "hostname" mode with a stale or empty
     * hostname: set the hostname first when entering hostname mode, and set the mode first
     * when leaving it. A null original value is written as its effective default.
     * May throw SecurityException when the permission is missing.
     */
    private fun writeConfig(target: DnsConfig): Boolean {
        val mode = target.mode ?: PrivateDnsMode.AUTOMATIC
        val spec = target.specifier ?: ""
        return if (mode.equals(PrivateDnsMode.HOSTNAME, ignoreCase = true)) {
            putGlobal(DnsSettingKeys.SPECIFIER, spec) && putGlobal(DnsSettingKeys.MODE, mode)
        } else {
            putGlobal(DnsSettingKeys.MODE, mode) && putGlobal(DnsSettingKeys.SPECIFIER, spec)
        }
    }

    private fun putGlobal(key: String, value: String): Boolean =
        Settings.Global.putString(appContext.contentResolver, key, value)

    private fun rollback(original: DnsConfig) {
        runCatching { writeConfig(original) }
        prefs.clearSnapshot()
    }

    private companion object {
        val LOCK = Any()
    }
}
