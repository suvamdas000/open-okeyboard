package org.openokeyboard.theme

import kotlin.math.roundToInt

/**
 * Normalizes raw Multiling O Keyboard `OK_Settings_Begin/End` entries into
 * Open O-Keyboard's typed preference schema so importing real legacy exports
 * never causes type mismatches (`ClassCastException`) or broken scaling.
 */
object MultilingSettingsMapper {

    const val KEY_ROW_HEIGHT_DP = "OK.rowH"
    const val KEY_KEY_GAP_V_DP = "K.ghv"
    const val KEY_KEY_GAP_H_DP = "K.gw"
    const val KEY_CORNER_RADIUS_DP = "K.rx"
    const val KEY_MAIN_FONT_SP = "K.fs"
    const val KEY_SUB_FONT_SP = "K.fs2"

    sealed interface TypedValue {
        data class Bool(val value: Boolean) : TypedValue
        data class IntVal(val value: Int) : TypedValue
        data class FloatVal(val value: Float) : TypedValue
        data class LongVal(val value: Long) : TypedValue
        data class StrVal(val value: String) : TypedValue
    }

    /**
     * Converts a decoded `OK_Settings_Begin/End` map into normalized entries.
     * Detects legacy Multiling O scale (e.g., `K.fs = 85` percent, `K.gh = 11` vertical gap).
     */
    fun normalize(raw: Map<String, Any>, themeOnly: Boolean = false): Map<String, TypedValue> {
        val out = linkedMapOf<String, TypedValue>()
        val isLegacyExport = raw.containsKey("K.gh") ||
            raw.containsKey("K.fs.L") ||
            raw.containsKey("K.rx.L") ||
            ((raw["K.fs"] as? Number)?.toFloat() ?: 0f) > 40f ||
            ((raw["K.fs2"] as? Number)?.toFloat() ?: 0f) > 25f

        for ((key, value) in raw) {
            // Skip landscape duplicates that Open O-Keyboard doesn't use directly
            if (key.endsWith(".L")) continue

            if (themeOnly && !isThemeKey(key)) continue

            when {
                key.matches(Regex("""V\.co([0-9]|1[0-8])""")) -> {
                    val color = (value as? Number)?.toInt() ?: continue
                    out[key] = TypedValue.IntVal(color)
                }
                key == "V.stl" -> {
                    val id = (value as? Number)?.toInt() ?: continue
                    out[key] = TypedValue.IntVal(id)
                }
                key == "K.rx" -> {
                    val r = (value as? Number)?.toFloat() ?: continue
                    out[KEY_CORNER_RADIUS_DP] = TypedValue.FloatVal(r.coerceIn(0f, 24f))
                }
                key == "K.fs" -> {
                    val n = (value as? Number)?.toFloat() ?: continue
                    // Legacy Multiling O stores K.fs as a percent (50..150, default ~100)
                    val sp = if (isLegacyExport || n > 40f) {
                        (19f * (n / 100f)).coerceIn(11f, 32f)
                    } else {
                        n.coerceIn(11f, 32f)
                    }
                    out[KEY_MAIN_FONT_SP] = TypedValue.FloatVal(sp)
                }
                key == "K.fs2" -> {
                    val n = (value as? Number)?.toFloat() ?: continue
                    // Legacy Multiling O stores K.fs2 as a percent (50..150, default ~100)
                    val sp = if (isLegacyExport || n > 25f) {
                        (10f * (n / 100f)).coerceIn(7f, 16f)
                    } else {
                        n.coerceIn(7f, 16f)
                    }
                    out[KEY_SUB_FONT_SP] = TypedValue.FloatVal(sp)
                }
                key == "K.gh" -> {
                    val n = (value as? Number)?.toInt() ?: continue
                    // In Multiling O, K.gh is key vertical gap (e.g., 11), NOT row height
                    if (isLegacyExport || n < 34) {
                        out[KEY_KEY_GAP_V_DP] = TypedValue.IntVal((n * 0.6f).roundToInt().coerceIn(0, 16))
                    } else {
                        out[KEY_ROW_HEIGHT_DP] = TypedValue.IntVal(n.coerceIn(34, 84))
                    }
                }
                key == "OK.rowH" -> {
                    val n = (value as? Number)?.toInt() ?: continue
                    out[KEY_ROW_HEIGHT_DP] = TypedValue.IntVal(n.coerceIn(34, 84))
                }
                key == "K.ghv" -> {
                    val n = (value as? Number)?.toInt() ?: continue
                    out[KEY_KEY_GAP_V_DP] = TypedValue.IntVal(n.coerceIn(0, 16))
                }
                key == "K.gw" -> {
                    val n = (value as? Number)?.toInt() ?: continue
                    val dp = if (isLegacyExport && n > 14) (n * 0.5f).roundToInt() else n
                    out[KEY_KEY_GAP_H_DP] = TypedValue.IntVal(dp.coerceIn(0, 14))
                }
                key == "K.pd" -> {
                    val n = (value as? Number)?.toInt() ?: continue
                    out[key] = TypedValue.IntVal(n.coerceIn(0, 20))
                }
                key in BOOLEAN_KEYS -> {
                    val b = when (value) {
                        is Boolean -> value
                        is String -> value.startsWith("t", ignoreCase = true)
                        is Number -> value.toInt() != 0
                        else -> continue
                    }
                    out[key] = TypedValue.Bool(b)
                }
                key in INT_KEYS -> {
                    val i = (value as? Number)?.toInt() ?: continue
                    out[key] = TypedValue.IntVal(i)
                }
                key in STRING_KEYS -> {
                    out[key] = TypedValue.StrVal(value.toString())
                }
            }
        }
        return out
    }

    private fun isThemeKey(key: String): Boolean =
        key.startsWith("V.co") || key == "V.stl" || key == "K.rx" || key == "K.fs" || key == "K.fs2" ||
            key == "V.FB" || key == "K.gh" || key == "K.ghv" || key == "K.gw" || key == "K.pd"

    private val BOOLEAN_KEYS = setOf(
        "V.FB", "K.sal1", "K.auc", "K.sbl", "K.ls", "K.skb", "V.fd", "V.spl", "C.tb",
        "I.P", "I.ac", "I.acx", "I.acx2", "I.obc", "I.aA", "I.asw", "I.nwp", "I.vo",
        "I.gml", "I.AP", "I.ps", "I.sw", "I.isbs", "I.es", "I.pw", "I.calc", "I.gs",
        "K.sa", "K.lp", "K.lpl", "K.pp", "CM.en", "PK.vk", "PK.stk", "PK.tk", "PK.tl",
    )

    private val INT_KEYS = setOf(
        "V.op", "V.wpdim", "V.Wp", "V.X", "V.bm", "V.brh", "V.splg", "K.gs2",
        "TE.to", "TE.rt", "K.scm", "K.del", "K.vb", "K.snd", "CM.sz", "PK.rk",
    )

    private val STRING_KEYS = setOf(
        "S.WPU", "L.active", "L.enabled", "I.sp2",
    )
}
