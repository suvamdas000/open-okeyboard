package org.openokeyboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.openokeyboard.layout.BuiltInLayouts
import org.openokeyboard.layout.JsonLayoutParser
import org.openokeyboard.layout.KeySpec
import org.openokeyboard.layout.LayerId
import org.openokeyboard.layout.RowLayoutMath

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

    @Test
    fun defaultQwertyMatchesMultilingOFiveRowLayout() {
        val qwerty = BuiltInLayouts.getById("en_qwerty")
        val mainRows = qwerty.rowsFor(LayerId.MAIN)
        assertEquals(5, mainRows.size)
        assertEquals(5, mainRows[0].keys.size)
        assertTrue(mainRows[0].keys.all { it is KeySpec.FourWay })

        val bottom = mainRows.last().keys
        assertEquals("TOOL", (bottom.first() as KeySpec.Special).token)
        assertEquals("ENTER", (bottom.last() as KeySpec.Special).token)
        assertTrue(bottom.any { it is KeySpec.Special && it.token == "SPACE" })

        val fourRow = BuiltInLayouts.getById("en_qwerty_4row")
        assertEquals(4, fourRow.rowsFor(LayerId.MAIN).size)
        assertEquals(4, qwerty.rowsFor(LayerId.NUM).size)
        assertEquals(5, qwerty.rowsFor(LayerId.FN).size)
    }

    @Test
    fun staggeredQwertyKeepsStandardRowAlignment() {
        val mainRows = BuiltInLayouts.getById("en_qwerty").rowsFor(LayerId.MAIN)
        val maxAlpha = RowLayoutMath.computeMaxAlphaWeight(mainRows)
        assertEquals(10f, maxAlpha, 0.001f)

        // Home row `asdfghjkl` has 9 literal keys (indent = (10 - 9) / 2 = 0.5 key each side)
        assertEquals(9, mainRows[2].keys.size)
        assertTrue(mainRows[2].keys.all { it is KeySpec.Literal })

        // Bottom letter row [SHIFT]zxcvbnm[DEL] gets 1.5f flanking weights so total = 10f
        val row3 = RowLayoutMath.adjustAlphaRowWeights(mainRows[3].keys, maxAlpha)
        assertEquals(1.5f, row3.first().weight, 0.001f)
        assertEquals(1.5f, row3.last().weight, 0.001f)
        assertEquals(10f, row3.sumOf { it.weight.toDouble() }.toFloat(), 0.001f)
    }
}
