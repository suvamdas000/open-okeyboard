package org.openokeyboard.layout

enum class LayerId(val jsonKey: String) {
    MAIN("main"),
    SHIFTED("shifted"),
    SYM("sym"),
    SYM_SHIFTED("symShifted"),
    ALT_GR("altGr"),
    ALT_GR_SHIFTED("altGrShifted"),
    NUM("num"),
    NUM_SHIFTED("numShifted"),
    EDIT("edit"),
    EDIT_SHIFTED("editShifted"),
    FN("fn"),
    FN_SHIFTED("fnShifted"),
    SHIFTED_AUTO("shiftedAuto"),
}

data class PredictionConfig(
    val swipe: Boolean = true,
    val type: Boolean = true,
    val t9: Boolean = false,
    val multiTap: Boolean = false,
    val symbolMode: Char = 'a',
)

sealed interface KeySpec {
    val weight: Float
    val primaryLabel: String
    val secondaryLabel: String?

    data class Literal(
        val text: String,
        val altHint: String? = null,
        val altDown: String? = null,
        override val weight: Float = 1f,
    ) : KeySpec {
        override val primaryLabel: String get() = text
        override val secondaryLabel: String? get() = altHint
    }

    data class Special(
        val token: String,
        val displayLabel: String,
        override val weight: Float = 1f,
    ) : KeySpec {
        override val primaryLabel: String get() = displayLabel
        override val secondaryLabel: String? get() = null
    }

    data class Dynamic(
        val prefix: String,
        val payload: String,
        override val weight: Float = 1f,
    ) : KeySpec {
        override val primaryLabel: String get() = when (prefix) {
            "ALTGR", "SYM", "123", "FN", "EDIT" -> payload.ifEmpty { prefix }
            "LANG" -> payload.uppercase().ifEmpty { "🌐" }
            "LAYOUT" -> payload.take(4).ifEmpty { "⌨" }
            "EMJ" -> payload.ifEmpty { "☺" }
            "MC" -> payload.substringAfterLast(':').ifEmpty { payload.take(4) }
            "TR" -> "Tr"
            else -> payload.ifEmpty { prefix }
        }
        override val secondaryLabel: String? get() = when (prefix) {
            "ALTGR" -> if (payload.isNotEmpty()) "AltGr" else null
            "SYM" -> if (payload.isNotEmpty()) "Sym" else null
            "123" -> if (payload.isNotEmpty()) "123" else null
            else -> null
        }
    }

    /**
     * Supports up to 9 positions matching Multiling O's [4D:abcdefghi]:
     * 0=tap(center), 1=left, 2=up, 3=right, 4=down, 5=up-left, 6=up-right, 7=down-left, 8=down-right
     */
    data class FourWay(
        val center: String,
        val left: String = "",
        val up: String = "",
        val right: String = "",
        val down: String = "",
        val upLeft: String = "",
        val upRight: String = "",
        val downLeft: String = "",
        val downRight: String = "",
        override val weight: Float = 1f,
    ) : KeySpec {
        override val primaryLabel: String get() = center
        override val secondaryLabel: String?
            get() = listOf(up, left, right, down).firstOrNull { it.isNotEmpty() }
    }
}

data class KeyboardRow(val keys: List<KeySpec>)

data class KeyboardLayout(
    val id: String = "custom",
    val title: String,
    val languageCode: String = "en",
    val isRtl: Boolean = false,
    val topBar: List<KeySpec> = emptyList(),
    val prediction: PredictionConfig = PredictionConfig(),
    val layers: Map<LayerId, List<KeyboardRow>>,
) {
    fun rowsFor(layer: LayerId): List<KeyboardRow> =
        layers[layer] ?: layers[LayerId.MAIN].orEmpty()
}
