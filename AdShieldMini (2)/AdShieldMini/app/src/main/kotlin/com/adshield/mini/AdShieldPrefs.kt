package com.adshield.mini

import android.content.Context

/** Stores the chosen filtering hostname and the user's ORIGINAL DNS config while AdShield is on. */
class AdShieldPrefs(context: Context) {
    private val sp = context.applicationContext
        .getSharedPreferences("adshield", Context.MODE_PRIVATE)

    var hostname: String
        get() = sp.getString(K_HOST, null) ?: HostnameValidator.DEFAULT_HOSTNAME
        set(value) = sp.edit().putString(K_HOST, value).apply()

    /** Synchronous (commit) so the snapshot is on disk before we touch system settings. */
    fun saveSnapshot(config: DnsConfig) {
        sp.edit()
            .putBoolean(K_HAS_SNAPSHOT, true)
            .putString(K_SNAP_MODE, config.mode)
            .putString(K_SNAP_SPEC, config.specifier)
            .commit()
    }

    fun loadSnapshot(): DnsConfig? =
        if (!sp.getBoolean(K_HAS_SNAPSHOT, false)) null
        else DnsConfig(sp.getString(K_SNAP_MODE, null), sp.getString(K_SNAP_SPEC, null))

    fun clearSnapshot() {
        sp.edit().remove(K_HAS_SNAPSHOT).remove(K_SNAP_MODE).remove(K_SNAP_SPEC).commit()
    }

    private companion object {
        const val K_HOST = "hostname"
        const val K_HAS_SNAPSHOT = "snapshot_present"
        const val K_SNAP_MODE = "snapshot_mode"
        const val K_SNAP_SPEC = "snapshot_specifier"
    }
}
