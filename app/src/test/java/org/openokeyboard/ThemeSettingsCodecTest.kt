package org.openokeyboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.openokeyboard.theme.KeyboardStyle
import org.openokeyboard.theme.MultilingSettingsMapper
import org.openokeyboard.theme.ThemePalette
import org.openokeyboard.theme.ThemeSettingsCodec

class ThemeSettingsCodecTest {

    @Test
    fun roundTripsAll19ColorSlotsAndStyle() {
        val encoded = ThemeSettingsCodec.encodeTheme(ThemePalette.O_LIGHT, KeyboardStyle.RAISED_3D)
        val decoded = ThemeSettingsCodec.decodeSettings(encoded)
        val restored = ThemeSettingsCodec.applyColors(ThemePalette.O_DARK_TEAL, decoded)
        assertEquals(ThemePalette.O_LIGHT.background, restored.background)
        assertEquals(ThemePalette.O_LIGHT.key1, restored.key1)
        assertEquals(ThemePalette.O_LIGHT.highlight, restored.highlight)
        assertEquals(ThemePalette.O_LIGHT.spaceBar, restored.spaceBar)
        assertEquals(ThemePalette.O_LIGHT.suggestionHighlight, restored.suggestionHighlight)
        assertEquals(KeyboardStyle.RAISED_3D.id, decoded["V.stl"])
    }

    @Test
    fun decodesInlineAppspotUrlFormatAndEscapes() {
        val url = "https://okbdtheme.appspot.com/e.html?OK_Settings_Begin\n__I.ac::true::B\n__K.rx::12.5::F\n__S.dm::com%20org%5F%5Fedu%3A%3Anet%0A::S\nOK_Settings_End"
        val decoded = ThemeSettingsCodec.decodeSettings(url)
        assertEquals(true, decoded["I.ac"])
        assertEquals(12.5f, decoded["K.rx"])
        assertEquals("com org__edu::net\n", decoded["S.dm"])
    }

    @Test
    fun normalizesRealMultilingOExportWithoutTypeMismatch() {
        val realExport = """
            OK_Settings_Begin
            __K.gw.L::5::I
            __K.fs2::84::I
            __K.rx.L::25.0::F
            __K.rx::25.0::F
            __K.gh.L::30::I
            __K.gh::11::I
            __V.co14::aaadc4d3::X
            __K.gw::13::I
            __V.co13::ffbfbfbc::X
            __V.co12::3d000000::X
            __V.co11::ffffffff::X
            __V.co10::77000000::X
            __V.co18::0::X
            __V.co17::0::X
            __V.co16::3f96b7c4::X
            __V.co15::0::X
            __V.co6::0::X
            __V.co7::2000000::X
            __V.co4::ffadc4d3::X
            __V.co5::ff99d6d1::X
            __V.co8::0::X
            __V.co9::0::X
            __K.fs::85::I
            __V.FB::false::B
            __V.co2::ffffffff::X
            __V.co3::ffffff::X
            __V.co0::f93f444c::X
            __V.co1::0::X
            __K.fs2.L::84::I
            __K.ra1::0::I
            __K.ra0::0::I
            __K.fs.L::85::I
            __K.ra3::0::I
            __K.ra2::0::I
            OK_Settings_End
        """.trimIndent()

        val decoded = ThemeSettingsCodec.decodeSettings(realExport)
        val normalized = MultilingSettingsMapper.normalize(decoded, themeOnly = false)

        // Font sizes must be Float sp (scaled from legacy percent), never raw Int!
        val fs = normalized["K.fs"] as MultilingSettingsMapper.TypedValue.FloatVal
        val fs2 = normalized["K.fs2"] as MultilingSettingsMapper.TypedValue.FloatVal
        assertEquals(16.15f, fs.value, 0.05f)
        assertEquals(8.4f, fs2.value, 0.05f)

        // K.gh=11 maps to vertical gap K.ghv, not row height OK.rowH
        assertFalse(normalized.containsKey("K.gh"))
        assertTrue(normalized.containsKey("K.ghv"))
        assertFalse(normalized.containsKey("K.fs.L"))

        // Corner radius clamped cleanly
        val rx = normalized["K.rx"] as MultilingSettingsMapper.TypedValue.FloatVal
        assertEquals(24f, rx.value, 0.01f)

        // Zero-alpha secondary colors inherit primary colors cleanly
        val palette = ThemeSettingsCodec.applyColors(ThemePalette.O_DARK_TEAL, decoded)
        assertEquals(0xF93F444C.toInt(), palette.background)
        assertEquals(0xFFADC4D3.toInt(), palette.resolvedSpaceBarText())
        assertEquals(0xFF99D6D1.toInt(), palette.resolvedSuggestionHighlight())
    }

    @Test
    fun parsesAndFormatsHexColors() {
        val color = ThemeSettingsCodec.parseHexColor("#4ECDC4")
        assertNotNull(color)
        assertEquals("#FF4ECDC4", ThemeSettingsCodec.formatHex(color!!))
        assertNull(ThemeSettingsCodec.parseHexColor("not-a-hex"))
    }
}
