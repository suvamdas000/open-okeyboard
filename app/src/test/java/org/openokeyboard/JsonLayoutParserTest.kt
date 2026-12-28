package org.openokeyboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.openokeyboard.layout.JsonLayoutParser
import org.openokeyboard.layout.KeySpec
import org.openokeyboard.layout.LayerId

class JsonLayoutParserTest {

    @Test
    fun parsesDefaultQwertyAndWidthModifiers() {
        val layout = JsonLayoutParser.defaultQwerty()
        assertEquals("QWERTY (Clean-Room)", layout.title)
        val mainRows = layout.rowsFor(LayerId.MAIN)
        assertEquals(4, mainRows.size)

        val bottomRow = mainRows[3].keys
        val spaceKey = bottomRow.filterIsInstance<KeySpec.Special>().first { it.token == "SPACE" }
        assertEquals(3.0f, spaceKey.weight, 0.001f)
    }

    @Test
    fun parsesFourWayAndDynamicTokens() {
        val json = """
            {
              "title": "4D Test",
              "onScreen": {
                "main": [
                  "[4D:2abcæ][LANG:en][EMJ:01][]"
                ]
              }
            }
        """.trimIndent()
        val layout = JsonLayoutParser.parse(json)
        val keys = layout.rowsFor(LayerId.MAIN).first().keys
        assertEquals(3, keys.size)

        val fourD = keys[0] as KeySpec.FourWay
        assertEquals("2", fourD.center)
        assertEquals("a", fourD.left)
        assertEquals("b", fourD.up)
        assertEquals("c", fourD.right)
        assertEquals("æ", fourD.down)

        val lang = keys[1] as KeySpec.Dynamic
        assertEquals("LANG", lang.prefix)
        assertEquals("en", lang.payload)

        val emj = keys[2] as KeySpec.Dynamic
        assertEquals("EMJ", emj.prefix)
        assertEquals("01", emj.payload)
        assertEquals(2.0f, emj.weight, 0.001f)
    }

    @Test
    fun autoGeneratesShiftedLayerWhenOmitted() {
        val layout = JsonLayoutParser.parse("""{"title":"AutoShift","onScreen":{"main":["abc"]}}""")
        val shifted = layout.rowsFor(LayerId.SHIFTED).first().keys
        assertTrue(shifted.all { it is KeySpec.Literal })
        assertEquals("ABC", shifted.joinToString("") { (it as KeySpec.Literal).text })
    }
}
