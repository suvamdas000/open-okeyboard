package org.openokeyboard.input

import java.text.Normalizer
import java.util.Locale

enum class TextTransformMode(val id: String, val previewLabel: String) {
    NONE("none", "Normal"),
    UPPER("upper", "CAPS"),
    LOWER("lower", "lower"),
    TITLE("title", "Title"),
    EXOTIC("exotic", "εχ๑тïς"),
    WIDE("wide", "ｗｉｄｅ"),
    CIRCLED("circled", "ⓐⓑⓒ"),
    STRIP_ACCENTS("strip", "ã→a"),
    BIG_FLAGS("big", "🇧🇮🇬"),
    UPSIDE_DOWN("upside", "uʍop"),
    STRIKETHROUGH("strike", "S̶t̶r̶i̶k̶e̶"),
    UNDERLINE("underline", "U͟n͟d͟e͟r͟"),
    SMALL_CAPS("smallcaps", "Sᴍᴀʟʟ"),
    BOLD_MATH("bold", "𝐁𝐨𝐥𝐝"),
    ITALIC_MATH("italic", "𝐼𝑡𝑎𝑙𝑖𝑐"),
    PIPE("pipe", "a|b|c"),
    DOT("dot", "a.b.c"),
    TILDE("tilde", "a~b~c"),
    UNDERSCORE("underscore", "a_b_c"),
    DOUBLE_VISION("double", "Dͦoͮb"),
}

object TextTransforms {

    private const val EXOTIC_MAP = "αв¢∂єƒgнιʝкℓмησρqяѕтυνωχуz"
    private val SMALL_CAPS_MAP = mapOf(
        'a' to 'ᴀ', 'b' to 'ʙ', 'c' to 'ᴄ', 'd' to 'ᴅ', 'e' to 'ᴇ',
        'f' to 'ғ', 'g' to 'ɢ', 'h' to 'ʜ', 'i' to 'ɪ', 'j' to 'ᴊ',
        'k' to 'ᴋ', 'l' to 'ʟ', 'm' to 'ᴍ', 'n' to 'ɴ', 'o' to 'ᴏ',
        'p' to 'ᴘ', 'q' to 'ǫ', 'r' to 'ʀ', 's' to 's', 't' to 'ᴛ',
        'u' to 'ᴜ', 'v' to 'ᴠ', 'w' to 'ᴡ', 'x' to 'x', 'y' to 'ʏ', 'z' to 'ᴢ',
    )
    private val UPSIDE_DOWN_MAP = mapOf(
        'a' to 'ɐ', 'b' to 'q', 'c' to 'ɔ', 'd' to 'p', 'e' to 'ǝ',
        'f' to 'ɟ', 'g' to 'ƃ', 'h' to 'ɥ', 'i' to 'ı', 'j' to 'ɾ',
        'k' to 'ʞ', 'l' to 'l', 'm' to 'ɯ', 'n' to 'u', 'o' to 'o',
        'p' to 'd', 'q' to 'b', 'r' to 'ɹ', 's' to 's', 't' to 'ʇ',
        'u' to 'n', 'v' to 'ʌ', 'w' to 'ʍ', 'x' to 'x', 'y' to 'ʎ', 'z' to 'z',
        '?' to '¿', '!' to '¡', '.' to '˙', ',' to '\'', '(' to ')', ')' to '(',
    )
    private val DOUBLE_MARKS = charArrayOf('\u0363', '\u0364', '\u0365', '\u0366', '\u0367', '\u036A', '\u036E')

    fun apply(text: String, mode: TextTransformMode): String = when (mode) {
        TextTransformMode.NONE -> text
        TextTransformMode.UPPER -> text.uppercase(Locale.ROOT)
        TextTransformMode.LOWER -> text.lowercase(Locale.ROOT)
        TextTransformMode.TITLE -> toTitleCase(text)
        TextTransformMode.EXOTIC -> mapAscii(text) { ch ->
            when {
                ch in 'a'..'z' -> EXOTIC_MAP[ch - 'a'].toString()
                ch in 'A'..'Z' -> EXOTIC_MAP[ch - 'A'].toString()
                else -> ch.toString()
            }
        }
        TextTransformMode.WIDE -> mapAscii(text) { ch ->
            when {
                ch == ' ' -> "\u3000"
                ch in '!'..'~' -> (ch.code + 0xFEE0).toChar().toString()
                else -> ch.toString()
            }
        }
        TextTransformMode.CIRCLED -> mapAscii(text) { ch ->
            when {
                ch in 'a'..'z' -> (0x24D0 + (ch - 'a')).toChar().toString()
                ch in 'A'..'Z' -> (0x24B6 + (ch - 'A')).toChar().toString()
                ch in '1'..'9' -> (0x2460 + (ch - '1')).toChar().toString()
                ch == '0' -> "\u24EA"
                else -> ch.toString()
            }
        }
        TextTransformMode.STRIP_ACCENTS -> stripAccents(text)
        TextTransformMode.BIG_FLAGS -> buildString {
            for (ch in text) {
                val lower = ch.lowercaseChar()
                if (lower in 'a'..'z') {
                    appendCodePoint(0x1F1E6 + (lower - 'a'))
                    append('\u200C')
                } else {
                    append(ch)
                }
            }
        }
        TextTransformMode.UPSIDE_DOWN -> text.reversed().map { ch ->
            UPSIDE_DOWN_MAP[ch.lowercaseChar()] ?: ch
        }.joinToString("")
        TextTransformMode.STRIKETHROUGH -> combineMark(text, '\u0336')
        TextTransformMode.UNDERLINE -> combineMark(text, '\u035F')
        TextTransformMode.SMALL_CAPS -> mapAscii(text) { ch ->
            (SMALL_CAPS_MAP[ch.lowercaseChar()] ?: ch).toString()
        }
        TextTransformMode.BOLD_MATH -> mapCodePoint(text, upperBase = 0x1D400, lowerBase = 0x1D41A, digitBase = 0x1D7CE)
        TextTransformMode.ITALIC_MATH -> mapAscii(text) { ch ->
            when {
                ch == 'h' -> "ℎ"
                ch in 'A'..'Z' -> String(Character.toChars(0x1D434 + (ch - 'A')))
                ch in 'a'..'z' -> String(Character.toChars(0x1D44E + (ch - 'a')))
                else -> ch.toString()
            }
        }
        TextTransformMode.PIPE -> joinLetters(text, "|")
        TextTransformMode.DOT -> joinLetters(text, ".")
        TextTransformMode.TILDE -> joinLetters(text, "~")
        TextTransformMode.UNDERSCORE -> joinLetters(text, "_")
        TextTransformMode.DOUBLE_VISION -> buildString {
            text.forEachIndexed { idx, ch ->
                append(ch)
                if (!ch.isWhitespace()) {
                    append(DOUBLE_MARKS[idx % DOUBLE_MARKS.size])
                }
            }
        }
    }

    fun stripAccents(input: String): String =
        Normalizer.normalize(input, Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")

    private fun toTitleCase(text: String): String = buildString {
        var capNext = true
        for (ch in text) {
            append(if (capNext) ch.titlecaseChar() else ch.lowercaseChar())
            capNext = ch.isWhitespace() || ch in "-_/"
        }
    }

    private fun mapAscii(text: String, fn: (Char) -> String): String = buildString {
        for (ch in text) append(fn(ch))
    }

    private fun combineMark(text: String, mark: Char): String = buildString {
        for (ch in text) {
            append(ch)
            if (!ch.isWhitespace()) append(mark)
        }
    }

    private fun joinLetters(text: String, sep: String): String =
        text.toCharArray().joinToString(sep)

    private fun mapCodePoint(text: String, upperBase: Int, lowerBase: Int, digitBase: Int): String =
        buildString {
            for (ch in text) {
                when (ch) {
                    in 'A'..'Z' -> appendCodePoint(upperBase + (ch - 'A'))
                    in 'a'..'z' -> appendCodePoint(lowerBase + (ch - 'a'))
                    in '0'..'9' -> appendCodePoint(digitBase + (ch - '0'))
                    else -> append(ch)
                }
            }
        }
}
