package com.steimerbyte.ompcalendar.ompweb

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OmpUrlTest {
    @Test
    fun acceptsHttpAndHttpsOrigins() {
        assertNull(OmpUrl.validateBaseUrl("http://192.0.2.10:3000"))
        assertNull(OmpUrl.validateBaseUrl("https://calendar.example.com"))
        assertNull(OmpUrl.validateBaseUrl(" https://example.com/ "))
        assertNull(OmpUrl.validateBaseUrl("HTTP://Example.COM:8080"))
        assertNull(OmpUrl.validateBaseUrl("http://localhost:3000"))
        assertNull(OmpUrl.validateBaseUrl("http://[::1]:8080"))
    }

    @Test
    fun normalizesSchemeHostAndPort() {
        assertEquals("http://example.com", OmpUrl.normalizeBaseUrl("HTTP://Example.COM/"))
        assertEquals("https://example.com:8443", OmpUrl.normalizeBaseUrl("  HTTPS://Example.com:8443/ "))
        assertEquals("http://192.0.2.10:3000", OmpUrl.normalizeBaseUrl("http://192.0.2.10:3000"))
    }

    @Test
    fun rejectsInvalidAddresses() {
        assertNotNull(OmpUrl.validateBaseUrl(""))
        assertNotNull(OmpUrl.validateBaseUrl("   "))
        // Schema ist Pflicht
        assertNotNull(OmpUrl.validateBaseUrl("192.0.2.2:8080"))
        assertNotNull(OmpUrl.validateBaseUrl("example.com"))
        assertNotNull(OmpUrl.validateBaseUrl("ftp://example.com"))
        assertNotNull(OmpUrl.validateBaseUrl("http://"))
        assertNotNull(OmpUrl.validateBaseUrl("http:///path"))
        assertNotNull(OmpUrl.validateBaseUrl("http://example.com/api"))
        assertNotNull(OmpUrl.validateBaseUrl("http://example.com/api/"))
        assertNotNull(OmpUrl.validateBaseUrl("http://example.com/?x=1"))
        assertNotNull(OmpUrl.validateBaseUrl("http://example.com/#top"))
        assertNotNull(OmpUrl.validateBaseUrl("http://user:pass@example.com"))
        assertNotNull(OmpUrl.validateBaseUrl("http://exa mple.com"))
    }

    @Test
    fun detectsInsecureHttp() {
        assertTrue(OmpUrl.isInsecure("http://example.com"))
        assertTrue(OmpUrl.isInsecure("HTTP://example.com"))
        assertFalse(OmpUrl.isInsecure("https://example.com"))
        assertFalse(OmpUrl.isInsecure(""))
    }
}
