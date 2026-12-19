package com.adshield.mini

/** Raw string values used by Android's "private_dns_mode" global setting. */
object PrivateDnsMode {
    const val OFF = "off"
    const val AUTOMATIC = "opportunistic"
    const val HOSTNAME = "hostname"
}

/** Keys of the Settings.Global entries that back Android's Private DNS screen. */
object DnsSettingKeys {
    const val MODE = "private_dns_mode"
    const val SPECIFIER = "private_dns_specifier"
}

enum class DnsKind { OFF, AUTOMATIC, HOSTNAME, UNKNOWN }

/**
 * A snapshot of the system Private DNS configuration. Values are kept RAW (nullable)
 * so the user's original configuration can be restored exactly.
 */
data class DnsConfig(val mode: String?, val specifier: String?) {
    val kind: DnsKind
        get() = when (mode?.trim()?.lowercase()) {
            null, "", PrivateDnsMode.AUTOMATIC -> DnsKind.AUTOMATIC
            PrivateDnsMode.OFF -> DnsKind.OFF
            PrivateDnsMode.HOSTNAME -> DnsKind.HOSTNAME
            else -> DnsKind.UNKNOWN
        }
}

enum class Readiness { UNSUPPORTED, NO_PERMISSION, INVALID_HOSTNAME, READY }

data class AdShieldStatus(
    val readiness: Readiness,
    /** True only if the live system config is "hostname" mode with our configured hostname. */
    val enabled: Boolean,
    val current: DnsConfig,
    val configuredHostname: String,
    val vpnActive: Boolean,
)

enum class ToggleError { UNSUPPORTED, NO_PERMISSION, INVALID_HOSTNAME, WRITE_REJECTED }

sealed interface ToggleResult {
    data class Done(val enabled: Boolean) : ToggleResult
    data class Failed(val error: ToggleError) : ToggleResult
}

/** Pure Kotlin (no Android dependencies) so it can be unit-tested on the JVM. */
object HostnameValidator {
    const val DEFAULT_HOSTNAME = "dns.adguard-dns.com"

    private val LABEL = Regex("^[a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?$")

    fun normalize(raw: String): String = raw.trim().trimEnd('.').lowercase()

    /**
     * Private DNS (DNS-over-TLS) needs a hostname, not an IP address. Requires at least
     * two labels, LDH characters only, label length 1..63, total length <= 253,
     * and a non-numeric last label (rejects IPv4 literals).
     */
    fun isValid(input: String): Boolean {
        val host = normalize(input)
        if (host.isEmpty() || host.length > 253) return false
        val labels = host.split('.')
        if (labels.size < 2) return false
        if (!labels.all { LABEL.matches(it) }) return false
        if (labels.last().all { it.isDigit() }) return false
        return true
    }
}
