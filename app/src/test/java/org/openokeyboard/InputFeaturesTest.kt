package org.openokeyboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.openokeyboard.input.InlineCalculator
import org.openokeyboard.input.TextTransformMode
import org.openokeyboard.input.TextTransforms
import org.openokeyboard.input.VietnameseComposer

class InputFeaturesTest {

    @Test
    fun evaluatesArithmeticWithPrecedenceAndParentheses() {
        val s1 = InlineCalculator.evaluateSuffix("Total: (1+2)*3=")
        assertNotNull(s1)
        assertEquals("9", s1!!.value)
        assertEquals("= 9", s1.display)

        val s2 = InlineCalculator.evaluateSuffix("10+20/4=")
        assertNotNull(s2)
        assertEquals("15", s2!!.value)

        val live = InlineCalculator.evaluateLive("10-3+7")
        assertNotNull(live)
        assertEquals("14", live!!.value)
        assertEquals("= 14", live.display)
        assertEquals(6, live.replaceLength)

        assertEquals(null, InlineCalculator.evaluateLive("-5"))
        assertEquals(null, InlineCalculator.evaluateLive("123"))
    }

    @Test
    fun convertsCommonUnits() {
        assertEquals("100kg", InlineCalculator.evaluateSuffix("220.462lb")?.value)
        assertEquals("212℉", InlineCalculator.evaluateSuffix("100℃")?.value)
        assertEquals("0℃", InlineCalculator.evaluateSuffix("32℉")?.value)
        assertTrue(InlineCalculator.evaluateSuffix("180cm")?.value?.startsWith("5'10.866") == true)
    }

    @Test
    fun transformsTextAcrossStyles() {
        assertEquals("ｗｉｄｅ", TextTransforms.apply("wide", TextTransformMode.WIDE))
        assertEquals("ⓐⓑⓒ", TextTransforms.apply("abc", TextTransformMode.CIRCLED))
        assertEquals("cafe", TextTransforms.apply("café", TextTransformMode.STRIP_ACCENTS))
        assertEquals("a|b|c", TextTransforms.apply("abc", TextTransformMode.PIPE))
        assertEquals("HELLO", TextTransforms.apply("hello", TextTransformMode.UPPER))
        assertEquals("Hello World", TextTransforms.apply("hello world", TextTransformMode.TITLE))
    }

    @Test
    fun composesVietnameseTelexAndVni() {
        assertEquals("â", VietnameseComposer.composeTelex("a", 'a'))
        assertEquals("á", VietnameseComposer.composeTelex("a", 's'))
        assertEquals("đ", VietnameseComposer.composeTelex("d", 'd'))
        assertEquals("việt", VietnameseComposer.composeTelex("viêt", 'j'))
        assertEquals("ă", VietnameseComposer.composeVni("a", '8'))
        assertEquals("é", VietnameseComposer.composeVni("e", '1'))
    }
}
