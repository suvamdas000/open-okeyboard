package org.openokeyboard.theme

data class ThemePalette(
    val background: Int = 0xE00A191E.toInt(),
    val key1: Int = 0xFF1A2B32.toInt(),
    val text1: Int = 0xFFFFFFFF.toInt(),
    val key2: Int = 0xFF132228.toInt(),
    val text2: Int = 0xFF63757C.toInt(),
    val highlight: Int = 0xFF99D6D1.toInt(),
    val key1Shadow: Int = 0x00000000,
    val text1Shadow: Int = 0x02000000,
    val key2Shadow: Int = 0x00000000,
    val text2Shadow: Int = 0x00000000,
    val popup: Int = 0x77000000,
    val popupText: Int = 0xFFFFFFFF.toInt(),
    val suggestionBar: Int = 0x3D000000,
    val suggestionBarText: Int = 0xFFBFBFBC.toInt(),
    val subText1: Int = 0xAAADC4D3.toInt(),
    val subText2: Int = 0x00000000,
    val spaceBar: Int = 0x3F96B7C4,
    val spaceBarText: Int = 0xFFFFFFFF.toInt(),
    val suggestionHighlight: Int = 0x00000000,
    val cornerRadiusDp: Float = 6f,
) {
    fun toSlots(): IntArray = intArrayOf(
        background, key1, text1, key2, text2, highlight,
        key1Shadow, text1Shadow, key2Shadow, text2Shadow,
        popup, popupText, suggestionBar, suggestionBarText,
        subText1, subText2, spaceBar, spaceBarText, suggestionHighlight,
    )

    companion object {
        val DARK = ThemePalette()

        val LIGHT = ThemePalette(
            background = 0xF4E8EADD.toInt(),
            key1 = 0xFFFFFFFF.toInt(),
            text1 = 0xFF1F2421.toInt(),
            key2 = 0xFFD8DBD0.toInt(),
            text2 = 0xFF595B59.toInt(),
            highlight = 0xFFFF7500.toInt(),
            popup = 0xFFFF7500.toInt(),
            popupText = 0xFFFFFFFF.toInt(),
            suggestionBar = 0xFFE2E4D7.toInt(),
            suggestionBarText = 0xFF222222.toInt(),
            subText1 = 0xFF6B6F6A.toInt(),
            spaceBar = 0xFFFFFFFF.toInt(),
            spaceBarText = 0xFF1F2421.toInt(),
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

    fun encodeTheme(palette: ThemePalette): String = buildString {
        appendLine(BEGIN)
        palette.toSlots().forEachIndexed { idx, argb ->
            val hex = java.lang.Long.toHexString(argb.toLong() and 0xFFFFFFFFL)
            appendLine("__V.co$idx::$hex::X")
        }
        append(END)
    }

    fun decodeSettings(payload: String): Map<String, Any> {
        val lines = payload.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val beginIdx = lines.indexOfFirst { it.startsWith(BEGIN) }
        val endIdx = lines.indexOfLast { it.startsWith(END) }
        require(beginIdx != -1 && endIdx > beginIdx) { "Invalid OK_Settings_Begin/End block" }

        val out = linkedMapOf<String, Any>()
        for (line in lines.subList(beginIdx + 1, endIdx)) {
            if (!line.startsWith("__")) continue
            val parts = line.substring(2).split("::")
            if (parts.size != 3) continue
            val (key, rawVal, typeTag) = parts
            val value: Any = when (typeTag.firstOrNull()) {
                'B' -> rawVal.startsWith("t", ignoreCase = true)
                'F' -> rawVal.toFloat()
                'I' -> rawVal.toInt()
                'L' -> rawVal.toLong()
                'X' -> rawVal.toLong(16).toInt()
                'S' -> rawVal
                    .replace("%0A", "\n")
                    .replace("%20", " ")
                    .replace("%5F%5F", "__")
                    .replace("%3A%3A", "::")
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
}
