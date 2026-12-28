package org.openokeyboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.openokeyboard.layout.BuiltInLayouts
import org.openokeyboard.layout.JsonLayoutParser
import org.openokeyboard.layout.KeySpec
import org.openokeyboard.layout.LayerId

class JsonLayoutParserTest {

    @Test
    fun parsesAllBuiltInLayoutsCleanly() {
        assertTrue(BuiltInLayouts.ALL.size >= 20)
        for (layout in BuiltInLayouts.ALL) {
            assertTrue("Empty main rows in ${layout.id}", layout.rowsFor(LayerId.MAIN).isNotEmpty())
            assertTrue("Empty shifted rows in ${layout.id}", layout.rowsFor(LayerId.SHIFTED).isNotEmpty())
            assertTrue("Empty sym rows in ${layout.id}", layout.rowsFor(LayerId.SYM).isNotEmpty())
        }
    }

    @Test
    fun parsesNineDirection4DAndEmbeddedTokens() {
        val json = """
            {
              "title": "8D Test",
              "onScreen": {
                "main": [
                  "[4D:2abcædefg][4D: [COPY][UP][PASTE][DOWN]][LANG:hi][EMJ:01][]"
                ]
              }
            }
        """.trimIndent()
        val layout = JsonLayoutParser.parse(json)
        val keys = layout.rowsFor(LayerId.MAIN).first().keys
        assertEquals(4, keys.size)

        val fourD = keys[0] as KeySpec.FourWay
        assertEquals("2", fourD.center)
        assertEquals("a", fourD.left)
        assertEquals("b", fourD.up)
        assertEquals("c", fourD.right)
        assertEquals("æ", fourD.down)
        assertEquals("d", fourD.upLeft)
        assertEquals("e", fourD.upRight)
        assertEquals("f", fourD.downLeft)
        assertEquals("g", fourD.downRight)

        val token4d = keys[1] as KeySpec.FourWay
        assertEquals(" ", token4d.center)
        assertEquals("[COPY]", token4d.left)
        assertEquals("[UP]", token4d.up)
        assertEquals("[PASTE]", token4d.right)
        assertEquals("[DOWN]", token4d.down)

        val emj = keys[3] as KeySpec.Dynamic
        assertEquals("EMJ", emj.prefix)
        assertEquals(2.0f, emj.weight, 0.001f)
    }

    @Test
    fun parsesLegacyTextDiyFormat() {
        val legacy = """
            OK_Layout_Begin
            NAME:My Old Layout
            Type:BigKey
            qwertyuiop
            asdfghjkl
            zxcvbnm
            [SYM][SPACE][][ENTER]
            OK_Layout_End
        """.trimIndent()
        val layout = JsonLayoutParser.parseAuto(legacy)
        assertEquals("My Old Layout", layout.title)
        assertEquals(4, layout.rowsFor(LayerId.MAIN).size)
        assertEquals(4, layout.rowsFor(LayerId.SHIFTED).size)
    }
}
