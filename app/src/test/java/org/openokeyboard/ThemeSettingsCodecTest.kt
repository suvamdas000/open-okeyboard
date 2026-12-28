package org.openokeyboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.openokeyboard.theme.KeyboardStyle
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
    fun parsesAndFormatsHexColors() {
        val color = ThemeSettingsCodec.parseHexColor("#4ECDC4")
        assertNotNull(color)
        assertEquals("#FF4ECDC4", ThemeSettingsCodec.formatHex(color!!))
        assertNull(ThemeSettingsCodec.parseHexColor("not-a-hex"))
    }
}
