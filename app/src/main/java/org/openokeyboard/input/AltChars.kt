package org.openokeyboard.input

object AltChars {

    private val MAP: Map<String, List<String>> = mapOf(
        "a" to listOf("à", "á", "â", "ä", "æ", "ã", "å", "ā", "ă", "ą"),
        "c" to listOf("ç", "ć", "č", "¢"),
        "d" to listOf("ð", "đ", "ď"),
        "e" to listOf("è", "é", "ê", "ë", "ē", "ė", "ę", "ě", "€"),
        "g" to listOf("ğ", "ġ"),
        "i" to listOf("ì", "í", "î", "ï", "ī", "į", "ı"),
        "l" to listOf("ł", "ľ", "£"),
        "n" to listOf("ñ", "ń", "ň", "ŋ"),
        "o" to listOf("ò", "ó", "ô", "ö", "œ", "ø", "ō", "õ", "ő"),
        "r" to listOf("ř", "ŕ", "₹", "®"),
        "s" to listOf("ß", "ś", "š", "ş", "ș", "$"),
        "t" to listOf("þ", "ť", "ţ", "ț", "™"),
        "u" to listOf("ù", "ú", "û", "ü", "ū", "ů", "ű", "ų"),
        "y" to listOf("ý", "ÿ", "¥"),
        "z" to listOf("ź", "ż", "ž"),
        "." to listOf("…", ",", "!", "?", ";", ":", "·", "।"),
        "," to listOf(";", ":", "„", "“", "”", "'", "\""),
        "-" to listOf("–", "—", "_", "·", "~"),
        "+" to listOf("±", "×", "÷", "≠", "≈"),
        "=" to listOf("≠", "≈", "≤", "≥", "≡"),
        "$" to listOf("₹", "€", "£", "¥", "¢", "₩", "₽", "₺", "₿"),
        "?" to listOf("¿", "‽", "⁉", "!"),
        "!" to listOf("¡", "‼", "⁉", "?"),
        "\"" to listOf("“", "”", "„", "«", "»"),
        "'" to listOf("‘", "’", "‚", "`", "´"),
        "(" to listOf("[", "{", "<", "«"),
        ")" to listOf("]", "}", ">", "»"),
        "0" to listOf("°", "∅", "⁰", "₀"),
        "1" to listOf("¹", "½", "⅓", "¼", "₁"),
        "2" to listOf("²", "⅔", "₂"),
        "3" to listOf("³", "¾", "₃"),
        "4" to listOf("⁴", "₄"),
        "5" to listOf("⁵", "₅", "‰"),
        "6" to listOf("⁶", "₆"),
        "7" to listOf("⁷", "₇"),
        "8" to listOf("⁸", "₈", "∞"),
        "9" to listOf("⁹", "₉"),
        "%" to listOf("‰", "‱"),
        "*" to listOf("†", "‡", "★", "☆", "•"),
        "q" to listOf("1"), "w" to listOf("2"),
        "p" to listOf("0"),
        "h" to listOf("-"), "j" to listOf("+"), "k" to listOf("("),
        "x" to listOf("\""), "v" to listOf(":"), "b" to listOf(";"), "m" to listOf("?"),
        "е" to listOf("ё", "є"), "и" to listOf("і", "ї", "й"), "г" to listOf("ґ"), "ь" to listOf("ъ"),
        "ا" to listOf("أ", "إ", "آ", "ٱ", "ء"), "ي" to listOf("ى", "ئ"), "و" to listOf("ؤ"), "ه" to listOf("ة"),
        "क" to listOf("क़", "ख", "ग"), "ज" to listOf("ज़", "झ"), "ड" to listOf("ड़", "ढ", "ढ़"), "फ" to listOf("फ़"),
    )

    fun forKey(charText: String, subHint: String? = null, shifted: Boolean = false): List<String> {
        val lower = charText.lowercase()
        val base = MAP[lower].orEmpty()
        val list = buildList {
            if (!subHint.isNullOrEmpty() && subHint !in base) add(subHint)
            addAll(base)
        }
        return if (shifted) list.map { it.uppercase() }.distinct() else list
    }
}
