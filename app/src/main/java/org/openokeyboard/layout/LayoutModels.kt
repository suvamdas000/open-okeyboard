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
        override val weight: Float = 1f,
    ) : KeySpec {
        override val primaryLabel: String get() = text
        override val secondaryLabel: String? get() = null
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
        override val primaryLabel: String get() = payload.ifEmpty { prefix }
        override val secondaryLabel: String? get() = null
    }

    data class FourWay(
        val center: String,
        val left: String = "",
        val up: String = "",
        val right: String = "",
        val down: String = "",
        override val weight: Float = 1f,
    ) : KeySpec {
        override val primaryLabel: String get() = center
        override val secondaryLabel: String?
            get() = listOf(left, up, right, down).firstOrNull { it.isNotEmpty() }
    }
}

data class KeyboardRow(val keys: List<KeySpec>)

data class KeyboardLayout(
    val title: String,
    val topBar: List<KeySpec> = emptyList(),
    val prediction: PredictionConfig = PredictionConfig(),
    val layers: Map<LayerId, List<KeyboardRow>>,
) {
    fun rowsFor(layer: LayerId): List<KeyboardRow> =
        layers[layer] ?: layers[LayerId.MAIN].orEmpty()
}
