package org.openokeyboard.theme

enum class KeyboardStyle(val id: Int, val label: String) {
    FLAT(0, "Flat Borderless"),
    OUTLINED(1, "Classic Outlined"),
    RAISED_3D(2, "Raised 3D Shadow"),
    PILL(3, "Pill / Rounded"),
    MINIMAL(4, "Minimal Keyless"),
    HIGH_CONTRAST(5, "High Contrast");

    companion object {
        fun fromId(id: Int): KeyboardStyle = entries.firstOrNull { it.id == id } ?: OUTLINED
    }
}

data class ThemePalette(
    val background: Int = 0xE60A191E.toInt(),
    val key1: Int = 0xFF172A31.toInt(),
    val text1: Int = 0xFFFFFFFF.toInt(),
    val key2: Int = 0xFF102026.toInt(),
    val text2: Int = 0xFF9EB4BC.toInt(),
    val highlight: Int = 0xFF4ECDC4.toInt(),
    val key1Shadow: Int = 0x55000000,
    val text1Shadow: Int = 0x44000000,
    val key2Shadow: Int = 0x55000000,
    val text2Shadow: Int = 0x44000000,
    val popup: Int = 0xEE1F3A42.toInt(),
    val popupText: Int = 0xFFFFFFFF.toInt(),
    val suggestionBar: Int = 0xFF0E1D22.toInt(),
    val suggestionBarText: Int = 0xFFD9E4E8.toInt(),
    val subText1: Int = 0xAA88AAB5.toInt(),
    val subText2: Int = 0xAA6A8D98.toInt(),
    val spaceBar: Int = 0xFF1F3841.toInt(),
    val spaceBarText: Int = 0xFFD9E4E8.toInt(),
    val suggestionHighlight: Int = 0xFF7BE8DF.toInt(),
) {
    fun toSlots(): IntArray = intArrayOf(
        background, key1, text1, key2, text2, highlight,
        key1Shadow, text1Shadow, key2Shadow, text2Shadow,
        popup, popupText, suggestionBar, suggestionBarText,
        subText1, subText2, spaceBar, spaceBarText, suggestionHighlight,
    )

    // In Multiling O themes, alpha==0 on a secondary text/highlight slot means "inherit primary"
    fun resolvedText2(): Int = if ((text2 ushr 24) > 0) text2 else text1
    fun resolvedPopupText(): Int = if ((popupText ushr 24) > 0) popupText else text1
    fun resolvedSpaceBarText(): Int = if ((spaceBarText ushr 24) > 0) spaceBarText else resolvedText2()
    fun resolvedSuggestionBarText(): Int = if ((suggestionBarText ushr 24) > 0) suggestionBarText else text1
    fun resolvedSuggestionHighlight(): Int = if ((suggestionHighlight ushr 24) > 0) suggestionHighlight else highlight
    fun resolvedSubText1(): Int = if ((subText1 ushr 24) > 0) subText1 else resolvedText2()

    companion object {
        val SLOT_NAMES = listOf(
            "Background",
            "Key1",
            "Text1",
            "Key2 (Func)",
            "Text2 (Func)",
            "Highlight",
            "Key1 Shadow",
            "Text1 Shadow",
            "Key2 Shadow",
            "Text2 Shadow",
            "Popup",
            "Popup Text",
            "Suggestion Bar",
            "Suggestion Text",
            "Sub-text1",
            "Sub-text2",
            "Space Bar",
            "Space Bar Text",
            "Suggestion Highlight",
        )

        val O_SLATE = ThemePalette(
            background = 0xF93F444C.toInt(),
            key1 = 0xFF4B525B.toInt(),
            text1 = 0xFFFFFFFF.toInt(),
            key2 = 0xFF3A3F47.toInt(),
            text2 = 0xFFADC4D3.toInt(),
            highlight = 0xFF99D6D1.toInt(),
            key1Shadow = 0x00000000,
            text1Shadow = 0x02000000,
            key2Shadow = 0x00000000,
            text2Shadow = 0x00000000,
            popup = 0xDD1A1E22.toInt(),
            popupText = 0xFFFFFFFF.toInt(),
            suggestionBar = 0x3D000000,
            suggestionBarText = 0xFFBFBFBC.toInt(),
            subText1 = 0xAAADC4D3.toInt(),
            subText2 = 0xAA8A9EA8.toInt(),
            spaceBar = 0x3F96B7C4.toInt(),
            spaceBarText = 0xFFADC4D3.toInt(),
            suggestionHighlight = 0xFF99D6D1.toInt(),
        )

        val O_DARK_TEAL = ThemePalette()

        val O_LIGHT = ThemePalette(
            background = 0xFFF0F2EF.toInt(),
            key1 = 0xFFFFFFFF.toInt(),
            text1 = 0xFF1D2422.toInt(),
            key2 = 0xFFDCE1DC.toInt(),
            text2 = 0xFF3E4A47.toInt(),
            highlight = 0xFFFF7500.toInt(),
            key1Shadow = 0x33000000,
            text1Shadow = 0x00000000,
            key2Shadow = 0x33000000,
            text2Shadow = 0x00000000,
            popup = 0xFFFF7500.toInt(),
            popupText = 0xFFFFFFFF.toInt(),
            suggestionBar = 0xFFE3E7E2.toInt(),
            suggestionBarText = 0xFF222927.toInt(),
            subText1 = 0xFF66736E.toInt(),
            subText2 = 0xFF7B8782.toInt(),
            spaceBar = 0xFFFFFFFF.toInt(),
            spaceBarText = 0xFF3E4A47.toInt(),
            suggestionHighlight = 0xFFD95B00.toInt(),
        )

        val AMOLED_BLACK = ThemePalette(
            background = 0xFF000000.toInt(),
            key1 = 0xFF111111.toInt(),
            text1 = 0xFFF5F5F5.toInt(),
            key2 = 0xFF0A0A0A.toInt(),
            text2 = 0xFF9E9E9E.toInt(),
            highlight = 0xFF00E5FF.toInt(),
            key1Shadow = 0xFF2A2A2A.toInt(),
            text1Shadow = 0x00000000,
            key2Shadow = 0xFF222222.toInt(),
            text2Shadow = 0x00000000,
            popup = 0xFF263238.toInt(),
            popupText = 0xFFFFFFFF.toInt(),
            suggestionBar = 0xFF050505.toInt(),
            suggestionBarText = 0xFFE0E0E0.toInt(),
            subText1 = 0xFF757575.toInt(),
            subText2 = 0xFF616161.toInt(),
            spaceBar = 0xFF1A1A1A.toInt(),
            spaceBarText = 0xFFBDBDBD.toInt(),
            suggestionHighlight = 0xFF00E5FF.toInt(),
        )

        val MATERIAL_SLATE = ThemePalette(
            background = 0xFF1B1E24.toInt(),
            key1 = 0xFF2A2F38.toInt(),
            text1 = 0xFFF1F5F9.toInt(),
            key2 = 0xFF22262E.toInt(),
            text2 = 0xFFA5B4FC.toInt(),
            highlight = 0xFF6366F1.toInt(),
            key1Shadow = 0x44000000,
            text1Shadow = 0x00000000,
            key2Shadow = 0x44000000,
            text2Shadow = 0x00000000,
            popup = 0xFF4F46E5.toInt(),
            popupText = 0xFFFFFFFF.toInt(),
            suggestionBar = 0xFF16191F.toInt(),
            suggestionBarText = 0xFFCBD5E1.toInt(),
            subText1 = 0xFF94A3B8.toInt(),
            subText2 = 0xFF64748B.toInt(),
            spaceBar = 0xFF333944.toInt(),
            spaceBarText = 0xFFCBD5E1.toInt(),
            suggestionHighlight = 0xFF818CF8.toInt(),
        )

        val OCEAN_BLUE = ThemePalette(
            background = 0xFF0B192C.toInt(),
            key1 = 0xFF16325B.toInt(),
            text1 = 0xFFE8F4FD.toInt(),
            key2 = 0xFF102542.toInt(),
            text2 = 0xFF7CC4FA.toInt(),
            highlight = 0xFF22D3EE.toInt(),
            key1Shadow = 0x55000000,
            text1Shadow = 0x33000000,
            key2Shadow = 0x55000000,
            text2Shadow = 0x00000000,
            popup = 0xFF0284C7.toInt(),
            popupText = 0xFFFFFFFF.toInt(),
            suggestionBar = 0xFF081220.toInt(),
            suggestionBarText = 0xFFBAE6FD.toInt(),
            subText1 = 0xFF7DD3FC.toInt(),
            subText2 = 0xFF38BDF8.toInt(),
            spaceBar = 0xFF1E4072.toInt(),
            spaceBarText = 0xFFBAE6FD.toInt(),
            suggestionHighlight = 0xFF38BDF8.toInt(),
        )

        val RETRO_AMBER = ThemePalette(
            background = 0xFF1A1410.toInt(),
            key1 = 0xFF2B211A.toInt(),
            text1 = 0xFFFFDDA1.toInt(),
            key2 = 0xFF211913.toInt(),
            text2 = 0xFFE09F3E.toInt(),
            highlight = 0xFFFF9F1C.toInt(),
            key1Shadow = 0x66000000,
            text1Shadow = 0x33000000,
            key2Shadow = 0x66000000,
            text2Shadow = 0x00000000,
            popup = 0xFFD97706.toInt(),
            popupText = 0xFF1A1410.toInt(),
            suggestionBar = 0xFF140F0C.toInt(),
            suggestionBarText = 0xFFFDE68A.toInt(),
            subText1 = 0xFFB48652.toInt(),
            subText2 = 0xFF8C643A.toInt(),
            spaceBar = 0xFF362A21.toInt(),
            spaceBarText = 0xFFFCD34D.toInt(),
            suggestionHighlight = 0xFFFFB703.toInt(),
        )

        val PRESETS: List<Pair<String, ThemePalette>> = listOf(
            "O-Slate (Default)" to O_SLATE,
            "O-Dark Teal" to O_DARK_TEAL,
            "O-Light Clean" to O_LIGHT,
            "AMOLED Black" to AMOLED_BLACK,
            "Material Slate" to MATERIAL_SLATE,
            "Ocean Blue" to OCEAN_BLUE,
            "Retro Amber" to RETRO_AMBER,
        )

        fun fromSlots(slots: IntArray): ThemePalette {
            require(slots.size >= 19) { "Expected 19 theme color slots" }
            return ThemePalette(
                background = slots[0],
                key1 = slots[1],
                text1 = slots[2],
                key2 = slots[3],
                text2 = slots[4],
                highlight = slots[5],
                key1Shadow = slots[6],
                text1Shadow = slots[7],
                key2Shadow = slots[8],
                text2Shadow = slots[9],
                popup = slots[10],
                popupText = slots[11],
                suggestionBar = slots[12],
                suggestionBarText = slots[13],
                subText1 = slots[14],
                subText2 = slots[15],
                spaceBar = slots[16],
                spaceBarText = slots[17],
                suggestionHighlight = slots[18],
            )
        }
    }
}

object ThemeSettingsCodec {
    private const val BEGIN = "OK_Settings_Begin"
    private const val END = "OK_Settings_End"

    fun escapeString(value: String): String = value
        .replace("__", "%5F%5F")
        .replace("::", "%3A%3A")
        .replace(" ", "%20")
        .replace("\n", "%0A")

    fun unescapeString(value: String): String = value
        .replace("%0A", "\n")
        .replace("%20", " ")
        .replace("%5F%5F", "__")
        .replace("%3A%3A", "::")

    fun encodeMap(entries: Map<String, Any>, themeOnly: Boolean = false): String = buildString {
        appendLine(BEGIN)
        for ((key, value) in entries) {
            if (key.contains("Sy1") || key.contains("kmj")) continue
            if (themeOnly && !(
                    key.contains("V.co") ||
                        key.contains("K.ra") ||
                        key.contains("V.FB") ||
                        key.contains("K.fs") ||
                        key.contains("K.rx") ||
                        key.contains("K.gh") ||
                        key.contains("K.gw") ||
                        key.contains("V.stl")
                    )
            ) {
                continue
            }
            val typeChar: Char
            val encodedValue: String
            when {
                key.contains("V.co") && value is Int -> {
                    typeChar = 'X'
                    encodedValue = java.lang.Long.toHexString(value.toLong() and 0xFFFFFFFFL)
                }
                value is Boolean -> {
                    typeChar = 'B'
                    encodedValue = if (value) "true" else "false"
                }
                value is Float -> {
                    typeChar = 'F'
                    encodedValue = value.toString()
                }
                value is Int -> {
                    typeChar = 'I'
                    encodedValue = value.toString()
                }
                value is Long -> {
                    typeChar = 'L'
                    encodedValue = value.toString()
                }
                else -> {
                    typeChar = 'S'
                    encodedValue = escapeString(value.toString())
                }
            }
            appendLine("__$key::$encodedValue::$typeChar")
        }
        append(END)
    }

    fun encodeTheme(palette: ThemePalette, style: KeyboardStyle = KeyboardStyle.OUTLINED): String {
        val map = linkedMapOf<String, Any>()
        palette.toSlots().forEachIndexed { idx, argb ->
            map["V.co$idx"] = argb
        }
        map["V.stl"] = style.id
        return encodeMap(map, themeOnly = true)
    }

    fun decodeSettings(payload: String): Map<String, Any> {
        val trimmed = payload.trim()
        val working = if (trimmed.contains("okbdtheme.appspot.com/e.html?")) {
            trimmed.substringAfter("okbdtheme.appspot.com/e.html?")
        } else {
            trimmed
        }
        val lines = working.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val beginIdx = lines.indexOfFirst { it.startsWith(BEGIN) }
        val endIdx = lines.indexOfLast { it.startsWith(END) }

        val entries = if (beginIdx != -1 && endIdx > beginIdx) {
            lines.subList(beginIdx + 1, endIdx)
        } else {
            // Support inline URL-delimited OK_Settings_...__k::v::T...OK_Settings_...
            val segs = working.split("OK_Settings_")
            require(segs.size >= 3) { "Invalid OK_Settings_Begin/End block" }
            segs[1].split("__").drop(1).map { "__$it" }
        }

        val out = linkedMapOf<String, Any>()
        for (line in entries) {
            if (!line.startsWith("__")) continue
            val parts = line.substring(2).split("::")
            if (parts.size != 3) continue
            val (key, rawVal, typeTag) = parts
            val value: Any = when (typeTag.firstOrNull()) {
                'B' -> rawVal.startsWith("t", ignoreCase = true)
                'F' -> rawVal.toFloatOrNull() ?: continue
                'I' -> rawVal.toIntOrNull() ?: continue
                'L' -> rawVal.toLongOrNull() ?: continue
                'X' -> rawVal.toLongOrNull(16)?.toInt() ?: continue
                'S' -> unescapeString(rawVal)
                else -> continue
            }
            out[key] = value
        }
        return out
    }

    fun applyColors(base: ThemePalette, settings: Map<String, Any>): ThemePalette {
        val slots = base.toSlots()
        for (i in 0 until 19) {
            val v = settings["V.co$i"] as? Int ?: continue
            slots[i] = v
        }
        return ThemePalette.fromSlots(slots)
    }

    fun formatHex(argb: Int): String = String.format("#%08X", argb)

    fun parseHexColor(text: String): Int? {
        val clean = text.trim().removePrefix("#")
        return when (clean.length) {
            6 -> clean.toLongOrNull(16)?.let { (0xFF000000L or it).toInt() }
            8 -> clean.toLongOrNull(16)?.toInt()
            else -> null
        }
    }
}
