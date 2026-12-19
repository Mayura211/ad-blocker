package com.adshield.mini

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HostnameValidatorTest {
    @Test fun acceptsNormalHostnames() {
        assertTrue(HostnameValidator.isValid("dns.adguard-dns.com"))
        assertTrue(HostnameValidator.isValid("  DNS.Example.ORG. "))
        assertTrue(HostnameValidator.isValid("a1.b2.c3.example.co.uk"))
    }

    @Test fun rejectsBadHostnames() {
        assertFalse(HostnameValidator.isValid(""))
        assertFalse(HostnameValidator.isValid("localhost"))
        assertFalse(HostnameValidator.isValid("1.1.1.1"))
        assertFalse(HostnameValidator.isValid("2606:4700::1111"))
        assertFalse(HostnameValidator.isValid("-bad.example.com"))
        assertFalse(HostnameValidator.isValid("bad-.example.com"))
        assertFalse(HostnameValidator.isValid("under_score.example.com"))
        assertFalse(HostnameValidator.isValid("has space.example.com"))
        assertFalse(HostnameValidator.isValid("a..b.com"))
        assertFalse(HostnameValidator.isValid("https://dns.example.com"))
        assertFalse(HostnameValidator.isValid("${"a".repeat(64)}.example.com"))
    }

    @Test fun normalizes() {
        assertEquals("dns.example.com", HostnameValidator.normalize("  DNS.Example.com. "))
    }

    @Test fun dnsConfigKinds() {
        assertEquals(DnsKind.AUTOMATIC, DnsConfig(null, null).kind)
        assertEquals(DnsKind.AUTOMATIC, DnsConfig("opportunistic", null).kind)
        assertEquals(DnsKind.OFF, DnsConfig("off", null).kind)
        assertEquals(DnsKind.HOSTNAME, DnsConfig("hostname", "x.example.com").kind)
        assertEquals(DnsKind.UNKNOWN, DnsConfig("weird", null).kind)
    }
}
