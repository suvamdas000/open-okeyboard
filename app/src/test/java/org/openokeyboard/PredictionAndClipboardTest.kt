package org.openokeyboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.openokeyboard.clipboard.ClipboardHistoryStore
import org.openokeyboard.dict.KeyPoint
import org.openokeyboard.dict.PredictionEngine

class PredictionAndClipboardTest {

    @Test
    fun predictsPrefixTypoVowelOptionalAndGuessMissingLetters() {
        val engine = PredictionEngine()
        engine.loadWordList(
            sequenceOf("the", "hello", "thanks", "fabulous", "necessary", "birthday", "keyboard", "world"),
        )

        // Prefix
        val prefix = engine.suggest("hel")
        assertTrue(prefix.any { it.word == "hello" })

        // Transposition typo
        val typo = engine.suggest("teh")
        assertEquals("the", typo.first().word)
        assertTrue(typo.first().isCorrection)

        // Vowel-optional
        val vo = engine.suggest("fbls", vowelOptional = true)
        assertTrue(vo.any { it.word == "fabulous" })

        // Guess missing letters
        val gml = engine.suggest("nsary", guessMissingLetters = true)
        assertTrue(gml.any { it.word == "necessary" })

        // Next-word bigram
        engine.learnWord("world", prevWord = "hello")
        assertEquals("world", engine.predictNext("hello").first().word)
    }

    @Test
    fun matchesSwipePathToWord() {
        val engine = PredictionEngine()
        engine.loadWordList(sequenceOf("hello", "world", "hi", "help", "house"))
        val row0 = "qwertyuiop".mapIndexed { i, c -> c to KeyPoint(i * 40f + 20f, 20f) }
        val row1 = "asdfghjkl".mapIndexed { i, c -> c to KeyPoint(i * 40f + 40f, 70f) }
        val centers = (row0 + row1).toMap()

        val path = listOf(
            centers.getValue('h'),
            centers.getValue('e'),
            centers.getValue('l'),
            centers.getValue('l'),
            centers.getValue('o'),
        )
        val matches = engine.predictSwipe(path, centers)
        assertTrue(matches.isNotEmpty())
        assertEquals("hello", matches.first().word)
    }

    @Test
    fun clipboardHistoryDebouncesPinsAndBoundsSize() {
        val store = ClipboardHistoryStore(maxSize = 3, debounceMs = 800L)
        assertTrue(store.add("first", nowMs = 1000L))
        assertFalse(store.add("first", nowMs = 1200L)) // debounced
        assertTrue(store.add("second", nowMs = 2000L))
        store.togglePin("first")
        assertTrue(store.add("third", nowMs = 3000L))
        assertTrue(store.add("fourth", nowMs = 4000L))

        val items = store.list()
        assertEquals(3, items.size)
        assertEquals("first", items.first().text) // pinned stays at top!
        store.clearUnpinned()
        assertEquals(1, store.list().size)
        assertEquals("first", store.list().first().text)
    }
}
