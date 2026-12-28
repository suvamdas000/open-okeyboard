package org.openokeyboard.input

/**
 * Clean-room Vietnamese Telex & VNI diacritic composer.
 * Applied on `vi_telex` and `vi_vni` layouts when typing letters/tone keys.
 */
object VietnameseComposer {

    private data class VowelFamily(val plain: Char, val tones: String)

    // Order: plain, acute(s/1), grave(f/2), hook(r/3), tilde(x/4), dot(j/5)
    private val FAMILIES = listOf(
        VowelFamily('a', "aáàảãạ"),
        VowelFamily('ă', "ăắằẳẵặ"),
        VowelFamily('â', "âấầẩẫậ"),
        VowelFamily('e', "eéèẻẽẹ"),
        VowelFamily('ê', "êếềểễệ"),
        VowelFamily('i', "iíìỉĩị"),
        VowelFamily('o', "oóòỏõọ"),
        VowelFamily('ô', "ôốồổỗộ"),
        VowelFamily('ơ', "ơớờởỡợ"),
        VowelFamily('u', "uúùủũụ"),
        VowelFamily('ư', "ưứừửữự"),
        VowelFamily('y', "yýỳỷỹỵ"),
    )

    fun composeTelex(word: String, nextChar: Char): String? {
        if (word.isEmpty()) return null
        val lower = nextChar.lowercaseChar()
        val last = word.last()
        val lastLower = last.lowercaseChar()

        // Shape modifiers
        val replaced = when {
            lower == 'a' && lastLower == 'a' -> matchCase(last, 'â')
            lower == 'w' && lastLower == 'a' -> matchCase(last, 'ă')
            lower == 'e' && lastLower == 'e' -> matchCase(last, 'ê')
            lower == 'o' && lastLower == 'o' -> matchCase(last, 'ô')
            lower == 'w' && lastLower == 'o' -> matchCase(last, 'ơ')
            lower == 'w' && lastLower == 'u' -> matchCase(last, 'ư')
            lower == 'd' && lastLower == 'd' -> matchCase(last, 'đ')
            else -> null
        }
        if (replaced != null) return word.dropLast(1) + replaced

        val toneIdx = when (lower) {
            's' -> 1
            'f' -> 2
            'r' -> 3
            'x' -> 4
            'j' -> 5
            'z' -> 0
            else -> return null
        }
        return applyTone(word, toneIdx)
    }

    fun composeVni(word: String, nextChar: Char): String? {
        if (word.isEmpty()) return null
        val last = word.last()
        val lastLower = last.lowercaseChar()
        val replaced = when (nextChar) {
            '6' -> when (lastLower) {
                'a' -> matchCase(last, 'â')
                'e' -> matchCase(last, 'ê')
                'o' -> matchCase(last, 'ô')
                else -> null
            }
            '7' -> when (lastLower) {
                'o' -> matchCase(last, 'ơ')
                'u' -> matchCase(last, 'ư')
                else -> null
            }
            '8' -> if (lastLower == 'a') matchCase(last, 'ă') else null
            '9' -> if (lastLower == 'd') matchCase(last, 'đ') else null
            else -> null
        }
        if (replaced != null) return word.dropLast(1) + replaced

        val toneIdx = when (nextChar) {
            '1' -> 1
            '2' -> 2
            '3' -> 3
            '4' -> 4
            '5' -> 5
            '0' -> 0
            else -> return null
        }
        return applyTone(word, toneIdx)
    }

    private fun applyTone(word: String, toneIdx: Int): String? {
        for (i in word.length - 1 downTo 0) {
            val ch = word[i]
            val lower = ch.lowercaseChar()
            val family = FAMILIES.firstOrNull { lower in it.tones } ?: continue
            val toned = matchCase(ch, family.tones[toneIdx])
            if (toned == ch && toneIdx != 0) return null
            return word.substring(0, i) + toned + word.substring(i + 1)
        }
        return null
    }

    private fun matchCase(original: Char, replacement: Char): Char =
        if (original.isUpperCase()) replacement.uppercaseChar() else replacement
}
