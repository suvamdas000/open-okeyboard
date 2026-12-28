package org.openokeyboard

import org.junit.Assert.assertEquals
import org.junit.Test
import org.openokeyboard.theme.ThemePalette
import org.openokeyboard.theme.ThemeSettingsCodec

class ThemeSettingsCodecTest {

    @Test
    fun roundTrips19SlotThemePalette() {
        val encoded = ThemeSettingsCodec.encodeTheme(ThemePalette.LIGHT)
        val decoded = ThemeSettingsCodec.decodeSettings(encoded)
        val restored = ThemeSettingsCodec.applyColors(ThemePalette.DARK, decoded)
        assertEquals(ThemePalette.LIGHT.background, restored.background)
        assertEquals(ThemePalette.LIGHT.highlight, restored.highlight)
        assertEquals(ThemePalette.LIGHT.spaceBar, restored.spaceBar)
    }

    @Test
    fun decodesEscapedStringsAndPrimitives() {
        val payload = """
            OK_Settings_Begin
            __I.ac::true::B
            __K.rx::12.5::F
            __S.dm::com%20org%5F%5Fedu%3A%3Anet%0A::S
            OK_Settings_End
        """.trimIndent()
        val decoded = ThemeSettingsCodec.decodeSettings(payload)
        assertEquals(true, decoded["I.ac"])
        assertEquals(12.5f, decoded["K.rx"])
        assertEquals("com org__edu::net\n", decoded["S.dm"])
    }
}
