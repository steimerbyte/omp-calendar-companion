package com.steimerbyte.ompcalendar.ompweb

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OmpColorsTest {
    @Test
    fun presetsHaveDocumentedValuesAndOrder() {
        assertEquals(
            listOf(
                0xFF1A73E8.toInt(),
                0xFF188038.toInt(),
                0xFFE37400.toInt(),
                0xFFD93025.toInt(),
                0xFF9334E6.toInt()
            ),
            OmpColors.PRESETS
        )
        assertEquals(0xFF1A73E8.toInt(), OmpColors.ACCENT)
    }

    @Test
    fun fromServerResolvesPresets() {
        assertEquals(0xFF1A73E8.toInt(), OmpColors.fromServer("accent"))
        assertEquals(0xFF188038.toInt(), OmpColors.fromServer("success"))
        assertEquals(0xFFE37400.toInt(), OmpColors.fromServer("warning"))
        assertEquals(0xFFD93025.toInt(), OmpColors.fromServer("danger"))
        assertEquals(0xFF9334E6.toInt(), OmpColors.fromServer("violet"))
        assertEquals(0xFF9334E6.toInt(), OmpColors.fromServer("Violet"))
    }

    @Test
    fun fromServerFallsBackToAccentForMissingOrUnknown() {
        assertEquals(OmpColors.ACCENT, OmpColors.fromServer(null))
        assertEquals(OmpColors.ACCENT, OmpColors.fromServer(""))
        assertEquals(OmpColors.ACCENT, OmpColors.fromServer("unknown"))
        assertEquals(OmpColors.ACCENT, OmpColors.fromServer("#12"))
    }

    @Test
    fun fromServerParsesHex() {
        assertEquals(0xFFAABBCC.toInt(), OmpColors.fromServer("#aabbcc"))
        assertEquals(0xFFAABBCC.toInt(), OmpColors.fromServer("#AABBCC"))
        assertEquals(0xFFAABBCC.toInt(), OmpColors.fromServer("#abc"))
        assertEquals(0xFF00FFAA.toInt(), OmpColors.fromServer("#0Fa"))
    }

    @Test
    fun toServerReturnsPresetNamesOrLowercaseHex() {
        assertEquals("accent", OmpColors.toServer(OmpColors.ACCENT))
        assertEquals("success", OmpColors.toServer(OmpColors.SUCCESS))
        assertEquals("warning", OmpColors.toServer(OmpColors.WARNING))
        assertEquals("danger", OmpColors.toServer(OmpColors.DANGER))
        assertEquals("violet", OmpColors.toServer(OmpColors.VIOLET))
        assertEquals("#123456", OmpColors.toServer(0xFF123456.toInt()))
        assertEquals("#abcdef", OmpColors.toServer(0xFFABCDEF.toInt()))
        assertEquals("accent", OmpColors.toServer(0))
    }

    @Test
    fun parseHexAcceptsShortAndLongCaseInsensitive() {
        assertEquals(0xFFFFFFFF.toInt(), OmpColors.parseHex("#fff"))
        assertEquals(0xFFFFFFFF.toInt(), OmpColors.parseHex("#FFFFFF"))
        assertEquals(0xFF1A73E8.toInt(), OmpColors.parseHex("#1a73E8"))
        assertNull(OmpColors.parseHex("fff"))
        assertNull(OmpColors.parseHex("#ff"))
        assertNull(OmpColors.parseHex("#ffff"))
        assertNull(OmpColors.parseHex("#ggg"))
        assertNull(OmpColors.parseHex("#12345z"))
    }

    @Test
    fun toHexIsLowercaseSixDigits() {
        assertEquals("#1a73e8", OmpColors.toHex(0xFF1A73E8.toInt()))
        assertEquals("#ffffff", OmpColors.toHex(0xFFFFFFFF.toInt()))
        assertEquals("#000000", OmpColors.toHex(0xFF000000.toInt()))
    }
}
