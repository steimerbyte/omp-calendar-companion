package com.steimerbyte.ompcalendar.ompweb

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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

    @Test
    fun parseHexInputAcceptsFlexibleFormats() {
        assertEquals(0xFFAABBCC.toInt(), OmpColors.parseHexInput("#abc"))
        assertEquals(0xFFAABBCC.toInt(), OmpColors.parseHexInput("abc"))
        assertEquals(0xFFAABBCC.toInt(), OmpColors.parseHexInput("  AbC  "))
        assertEquals(0xFFABCDEF.toInt(), OmpColors.parseHexInput("ABCDEF"))
        assertEquals(0xFFABCDEF.toInt(), OmpColors.parseHexInput("#ABCDEF"))
        assertEquals(0xFF00FF00.toInt(), OmpColors.parseHexInput("0f0"))
        assertEquals(0xFF00FFAA.toInt(), OmpColors.parseHexInput("0Fa"))
    }

    @Test
    fun parseHexInputRejectsInvalidValues() {
        assertNull(OmpColors.parseHexInput("#12345z"))
        assertNull(OmpColors.parseHexInput("#12"))
        assertNull(OmpColors.parseHexInput(""))
        assertNull(OmpColors.parseHexInput("   "))
        assertNull(OmpColors.parseHexInput("#"))
        assertNull(OmpColors.parseHexInput("##abc"))
        assertNull(OmpColors.parseHexInput("1234"))
        assertNull(OmpColors.parseHexInput("gggggg"))
        assertNull(OmpColors.parseHexInput(null))
    }

    @Test
    fun rgbConversionIsOpaqueAndClamped() {
        assertArrayEquals(intArrayOf(0x12, 0x34, 0x56), OmpColors.argbToRgb(0xFF123456.toInt()))
        assertArrayEquals(intArrayOf(0x12, 0x34, 0x56), OmpColors.argbToRgb(0x00123456))
        assertEquals(0xFF123456.toInt(), OmpColors.rgbToArgb(0x12, 0x34, 0x56))
        assertEquals(0xFFFF0000.toInt(), OmpColors.rgbToArgb(300, -5, 0))
        assertEquals(0xFF00FF80.toInt(), OmpColors.rgbToArgb(0, 255, 128))
    }

    @Test
    fun hsvRoundTripForPrimaryNeutralAndArbitraryColors() {
        val colors = listOf(
            0xFFFF0000.toInt(),
            0xFF00FF00.toInt(),
            0xFF0000FF.toInt(),
            0xFFFFFF00.toInt(),
            0xFF00FFFF.toInt(),
            0xFFFF00FF.toInt(),
            0xFF000000.toInt(),
            0xFFFFFFFF.toInt(),
            0xFF808080.toInt(),
            0xFF3D42D9.toInt(),
            0xFF1A73E8.toInt(),
            0xFF010203.toInt()
        )
        colors.forEach { color ->
            val hsv = OmpColors.argbToHsv(color)
            assertTrue(hsv[0] in 0f..360f)
            assertTrue(hsv[1] in 0f..1f)
            assertTrue(hsv[2] in 0f..1f)
            assertEquals(color, OmpColors.hsvToArgb(hsv[0], hsv[1], hsv[2]))
        }
    }

    @Test
    fun hsvKnownValuesAndHueNormalization() {
        val red = OmpColors.argbToHsv(0xFFFF0000.toInt())
        assertEquals(0f, red[0], 0.0001f)
        assertEquals(1f, red[1], 0.0001f)
        assertEquals(1f, red[2], 0.0001f)
        assertEquals(60f, OmpColors.argbToHsv(0xFFFFFF00.toInt())[0], 0.0001f)
        assertEquals(120f, OmpColors.argbToHsv(0xFF00FF00.toInt())[0], 0.0001f)
        assertEquals(180f, OmpColors.argbToHsv(0xFF00FFFF.toInt())[0], 0.0001f)
        assertEquals(240f, OmpColors.argbToHsv(0xFF0000FF.toInt())[0], 0.0001f)
        assertEquals(300f, OmpColors.argbToHsv(0xFFFF00FF.toInt())[0], 0.0001f)

        val black = OmpColors.argbToHsv(0xFF000000.toInt())
        assertEquals(0f, black[1], 0.0001f)
        assertEquals(0f, black[2], 0.0001f)
        val white = OmpColors.argbToHsv(0xFFFFFFFF.toInt())
        assertEquals(0f, white[1], 0.0001f)
        assertEquals(1f, white[2], 0.0001f)
        val gray = OmpColors.argbToHsv(0xFF808080.toInt())
        assertEquals(0f, gray[1], 0.0001f)
        assertEquals(128f / 255f, gray[2], 0.0001f)

        assertEquals(0xFF0000FF.toInt(), OmpColors.hsvToArgb(-120f, 1f, 1f))
        assertEquals(0xFF00FF00.toInt(), OmpColors.hsvToArgb(480f, 1f, 1f))
        assertEquals(0xFFFF0000.toInt(), OmpColors.hsvToArgb(720f, 1f, 1f))
        assertEquals(0xFFFF0000.toInt(), OmpColors.hsvToArgb(0f, 1.5f, 1.5f))
        assertEquals(0xFF000000.toInt(), OmpColors.hsvToArgb(200f, 1f, -0.5f))
        assertEquals(0xFFFFFFFF.toInt(), OmpColors.hsvToArgb(0f, 0f, 1f))
        assertEquals(0xFF808080.toInt(), OmpColors.hsvToArgb(0f, -1f, 128f / 255f))
    }

    @Test
    fun contrastTextColorChoosesBlackOrWhite() {
        assertEquals(0xFFFFFFFF.toInt(), OmpColors.contrastTextColor(0xFF000000.toInt()))
        assertEquals(0xFF000000.toInt(), OmpColors.contrastTextColor(0xFFFFFFFF.toInt()))
        assertEquals(0xFFFFFFFF.toInt(), OmpColors.contrastTextColor(0xFF000080.toInt()))
        assertEquals(0xFFFFFFFF.toInt(), OmpColors.contrastTextColor(0xFF3D42D9.toInt()))
        assertEquals(0xFF000000.toInt(), OmpColors.contrastTextColor(0xFFFFFF00.toInt()))
        assertEquals(0xFF000000.toInt(), OmpColors.contrastTextColor(0xFF00FF00.toInt()))
        assertEquals(0xFF000000.toInt(), OmpColors.contrastTextColor(0xFF808080.toInt()))
    }
}
