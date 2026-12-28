package org.openokeyboard.layout

import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

object JsonLayoutParser {

    /** All 93 built-in special key tokens from Multiling O's token spec (case-insensitive). */
    val SPECIAL_LABELS: Map<String, String> = mapOf(
        "F10" to "F10", "F11" to "F11", "F12" to "F12",
        "F1" to "F1", "F2" to "F2", "F3" to "F3",
        "F4" to "F4", "F5" to "F5", "F6" to "F6",
        "F7" to "F7", "F8" to "F8", "F9" to "F9",
        "CTRL" to "Ctrl", "ALT" to "Alt", "ESC" to "Esc", "TAB" to "Tab",
        "HOME" to "Home", "END" to "End", "PGUP" to "PgUp", "PGDN" to "PgDn",
        "INSERT" to "Ins", "BREAK" to "Brk", "FN" to "Fn", "SCRLCK" to "ScrL",
        "NUMLCK" to "NumL", "FDEL" to "FDel", "COPY" to "Copy", "PASTE" to "Paste",
        "CUT" to "Cut", "ALL" to "All", "SHIFT" to "Shift", "ENTER" to "Enter",
        "WDEL" to "WDel", "SYSRQ" to "SysRq", "SPACE" to "Space", "CAPS" to "Caps",
        "VOICE" to "Voice", "DEL" to "Del", "ΕΧ๑ТÏΣ" to "εχ๑тïς", "ＷＩＤＥ" to "wide",
        "ⒶⒷⒸ" to "ⓐ", "Ã→A" to "ã→a", "TRANSLATE" to "Tr", "LOCK" to "Lock",
        "UNDO" to "Undo", "REDO" to "Redo", "CLIPBOARD" to "Clip", "TOOL" to "Tool",
        "SEARCH" to "Search", "LEFT" to "Left", "RIGHT" to "Right", "UP" to "Up",
        "DOWN" to "Down", "HIDE" to "Hide", "123" to "123", "SYM" to "?123",
        "ALTGR" to "AltGr", "EDIT" to "Edit", "EMOJI" to "Emoji", "LB" to "[",
        "RB" to "]", "INFO" to "Info", "SHIFT-X" to "ShfX", "SYM-X" to "SymX",
        "IME" to "IME", "LANGS" to "Langs", "LAYOUTS" to "Lay", "LANG" to "Lang",
        "CORRECT" to "AC", "PREDICT" to "Pred", "ACAP" to "a→A", "PUNCT" to "Punc",
        "INSP" to "Spc", "W.RIGHT" to "W→", "W.LEFT" to "←W", "S.COLOR" to "Col",
        "Q.IMPORT" to "Imp", "S.WORD" to "Word",
        "CO:0" to "C0", "CO:1" to "C1", "CO:2" to "C2", "CO:3" to "C3",
        "CO:4" to "C4", "CO:5" to "C5", "CO:6" to "C6",
        "Q.EXPORT" to "Exp", "PAUSE" to "Pause", "SAVE" to "Save",
        "CURSOR" to "Cur", "COLON" to ":", "MT" to "MT", "T9" to "T9", "SIZE" to "Size",
        "TRICK" to "Fx", "TRANSFORM" to "Fx", "THEME" to "Theme", "FLOAT" to "Float", "SPLIT" to "Split",
    )

    private val DYNAMIC_PREFIXES = listOf(
        "4D:", "LANG:", "LAYOUT:", "EMJ:", "APP:", "MC:",
        "ALTGR:", "SYM:", "123:", "TR:", "FN:", "MT:", "XK:", "EDIT:", "3+2:", "1+4:",
    )

    val DEFAULT_TOP_BAR = listOf(
        KeySpec.Special("TOOL", "Tool"),
        KeySpec.Special("EMOJI", "Emoji"),
        KeySpec.Special("CLIPBOARD", "Clip"),
        KeySpec.Special("TRANSFORM", "Fx"),
        KeySpec.Special("EDIT", "Edit"),
        KeySpec.Special("UNDO", "Undo"),
        KeySpec.Special("REDO", "Redo"),
        KeySpec.Special("SIZE", "Size"),
        KeySpec.Special("HIDE", "Hide"),
    )

    fun parseAuto(text: String, id: String = "diy", languageCode: String = "en"): KeyboardLayout {
        val trimmed = text.trim()
        return if (trimmed.startsWith("{")) {
            parse(trimmed, id, languageCode)
        } else {
            parseLegacyText(trimmed, id, languageCode)
        }
    }

    fun parse(jsonText: String, id: String = "diy", languageCode: String = "en"): KeyboardLayout {
        val root = JSONObject(jsonText.trim())
        val title = root.optString("title", "Custom Layout").trim().ifEmpty { "Custom Layout" }
        val lang = root.optString("lang", languageCode).ifEmpty { languageCode }
        val isRtl = root.optBoolean("rtl", lang in setOf("ar", "fa", "ur", "he", "iw"))
        val topBar = parseTopBar(root.optJSONArray("topBar"))
        val onScreen = root.optJSONObject("onScreen")
            ?: throw IllegalArgumentException("Missing required 'onScreen' object")

        val predObj = onScreen.optJSONObject("prediction")
        val prediction = if (predObj != null) {
            PredictionConfig(
                swipe = predObj.optBoolean("swipe", true),
                type = predObj.optBoolean("type", true),
                t9 = predObj.optBoolean("T9", false),
                multiTap = predObj.optBoolean("MT", false),
                symbolMode = predObj.optString("symbol", "a").firstOrNull() ?: 'a',
            )
        } else {
            PredictionConfig()
        }

        val layers = linkedMapOf<LayerId, List<KeyboardRow>>()
        for (layer in LayerId.entries) {
            if (!onScreen.has(layer.jsonKey)) continue
            val raw = onScreen.get(layer.jsonKey)
            when (raw) {
                is JSONArray -> layers[layer] = parseRowArray(raw)
                is String -> {
                    val target = LayerId.entries.find { it.jsonKey == raw }
                    val resolved = target?.let { layers[it] } ?: layers[LayerId.MAIN]
                    if (resolved != null) layers[layer] = resolved
                }
            }
        }

        if (!layers.containsKey(LayerId.MAIN)) {
            throw IllegalArgumentException("Missing required 'onScreen.main' layer")
        }
        if (!layers.containsKey(LayerId.SHIFTED)) {
            layers[LayerId.SHIFTED] = autoShiftRows(layers.getValue(LayerId.MAIN))
        }
        if (!layers.containsKey(LayerId.SYM)) {
            layers[LayerId.SYM] = defaultSymRows()
        }
        if (!layers.containsKey(LayerId.SYM_SHIFTED)) {
            layers[LayerId.SYM_SHIFTED] = defaultSymShiftedRows()
        }
        if (!layers.containsKey(LayerId.ALT_GR)) {
            layers[LayerId.ALT_GR] = defaultAltGrRows()
        }
        if (!layers.containsKey(LayerId.NUM)) {
            layers[LayerId.NUM] = defaultNumRows()
        }
        if (!layers.containsKey(LayerId.EDIT)) {
            layers[LayerId.EDIT] = defaultEditRows()
        }
        if (!layers.containsKey(LayerId.FN)) {
            layers[LayerId.FN] = defaultFnRows()
        }

        return KeyboardLayout(
            id = id,
            title = title,
            languageCode = lang,
            isRtl = isRtl,
            topBar = topBar.ifEmpty { DEFAULT_TOP_BAR },
            prediction = prediction,
            layers = layers,
        )
    }

    /** Parses Multiling O legacy plain-text DIY format (`OK_Layout_Begin` ... `OK_Layout_End`). */
    fun parseLegacyText(raw: String, id: String = "diy_legacy", languageCode: String = "en"): KeyboardLayout {
        val body = if (raw.contains("OK_Layout") && raw.contains("_Begin")) {
            raw.substringAfter("_Begin").substringBefore("OK_Layout").trim()
        } else {
            raw.trim()
        }
        var title = "Legacy DIY"
        val rows = body.lines().map { it.trimEnd() }.filter { line ->
            when {
                line.startsWith("NAME:", ignoreCase = true) -> {
                    title = line.substring(5).trim().ifEmpty { title }
                    false
                }
                line.startsWith("Type:", ignoreCase = true) ||
                    line.startsWith("Sub:", ignoreCase = true) ||
                    line.startsWith("BottomRow:", ignoreCase = true) ||
                    line == "BigKey" || line == "DIY123" -> false
                else -> line.isNotEmpty()
            }
        }
        require(rows.isNotEmpty()) { "No keyboard rows found in legacy layout" }

        val mainSlice = rows.take(4).map { KeyboardRow(parseRow(it)) }.toMutableList()
        // If only 3 rows were provided (alpha only), append standard bottom row
        if (mainSlice.size == 3) {
            mainSlice += KeyboardRow(parseRow("[SYM][ALTGR:,][SPACE][][][.][ENTER]"))
        }
        val shiftedSlice = if (rows.size >= 8) {
            rows.subList(4, 8).map { KeyboardRow(parseRow(it)) }
        } else {
            autoShiftRows(mainSlice)
        }
        val symSlice = if (rows.size >= 12) {
            rows.subList(8, 12).map { KeyboardRow(parseRow(it)) }
        } else {
            defaultSymRows()
        }
        val layers = linkedMapOf(
            LayerId.MAIN to mainSlice,
            LayerId.SHIFTED to shiftedSlice,
            LayerId.SYM to symSlice,
            LayerId.SYM_SHIFTED to defaultSymShiftedRows(),
            LayerId.ALT_GR to defaultAltGrRows(),
            LayerId.NUM to defaultNumRows(),
            LayerId.EDIT to defaultEditRows(),
            LayerId.FN to defaultFnRows(),
        )
        return KeyboardLayout(
            id = id,
            title = title,
            languageCode = languageCode,
            topBar = DEFAULT_TOP_BAR,
            layers = layers,
        )
    }

    private fun parseTopBar(arr: JSONArray?): List<KeySpec> {
        if (arr == null) return emptyList()
        val keys = mutableListOf<KeySpec>()
        for (i in 0 until arr.length()) {
            keys += parseRow(arr.getString(i))
        }
        return keys
    }

    private fun parseRowArray(arr: JSONArray): List<KeyboardRow> {
        val rows = mutableListOf<KeyboardRow>()
        for (i in 0 until arr.length()) {
            rows += KeyboardRow(parseRow(arr.getString(i)))
        }
        return rows
    }

    fun parseRow(rowSpec: String): List<KeySpec> {
        val result = mutableListOf<KeySpec>()
        var i = 0
        while (i < rowSpec.length) {
            if (rowSpec[i] == '[') {
                val close = findClosingBracket(rowSpec, i)
                if (close != -1) {
                    val token = rowSpec.substring(i + 1, close)
                    if (token.isEmpty()) {
                        if (result.isNotEmpty()) {
                            val last = result.removeAt(result.lastIndex)
                            result += withWeight(last, last.weight + 1f)
                        }
                    } else if (!token.equals("Sep:", ignoreCase = true)) {
                        result += parseBracketToken(token)
                    }
                    i = close + 1
                    continue
                }
            }
            val cp = rowSpec.codePointAt(i)
            val ch = String(Character.toChars(cp))
            result += KeySpec.Literal(ch)
            i += Character.charCount(cp)
        }
        return result
    }

    private fun findClosingBracket(s: String, openIdx: Int): Int {
        var depth = 0
        for (idx in openIdx until s.length) {
            when (s[idx]) {
                '[' -> depth++
                ']' -> {
                    depth--
                    if (depth == 0) return idx
                }
            }
        }
        return -1
    }

    private fun parseBracketToken(token: String): KeySpec {
        val upper = token.uppercase(Locale.ENGLISH)
        if (upper.startsWith("4D:")) {
            // Supports both raw chars AND embedded [COPY]/[DEL]/[LEFT] tokens inside 4D
            val body = token.substring(3)
            val items = tokenize4DBody(body)
            return KeySpec.FourWay(
                center = items.getOrElse(0) { "" },
                left = items.getOrElse(1) { "" },
                up = items.getOrElse(2) { "" },
                right = items.getOrElse(3) { "" },
                down = items.getOrElse(4) { "" },
                upLeft = items.getOrElse(5) { "" },
                upRight = items.getOrElse(6) { "" },
                downLeft = items.getOrElse(7) { "" },
                downRight = items.getOrElse(8) { "" },
            )
        }
        for (prefix in DYNAMIC_PREFIXES) {
            if (upper.startsWith(prefix)) {
                return KeySpec.Dynamic(
                    prefix = prefix.removeSuffix(":"),
                    payload = token.substring(prefix.length),
                )
            }
        }
        val label = SPECIAL_LABELS[upper] ?: token
        return KeySpec.Special(token = upper, displayLabel = label)
    }

    private fun tokenize4DBody(body: String): List<String> {
        val out = mutableListOf<String>()
        var i = 0
        while (i < body.length && out.size < 9) {
            if (body[i] == '[') {
                val close = body.indexOf(']', i + 1)
                if (close != -1) {
                    out += body.substring(i, close + 1)
                    i = close + 1
                    continue
                }
            }
            val cp = body.codePointAt(i)
            out += String(Character.toChars(cp))
            i += Character.charCount(cp)
        }
        return out
    }

    private fun withWeight(key: KeySpec, weight: Float): KeySpec = when (key) {
        is KeySpec.Literal -> key.copy(weight = weight)
        is KeySpec.Special -> key.copy(weight = weight)
        is KeySpec.Dynamic -> key.copy(weight = weight)
        is KeySpec.FourWay -> key.copy(weight = weight)
    }

    private fun autoShiftRows(mainRows: List<KeyboardRow>): List<KeyboardRow> =
        mainRows.map { row ->
            KeyboardRow(
                row.keys.map { key ->
                    when (key) {
                        is KeySpec.Literal -> key.copy(text = key.text.uppercase(Locale.ROOT))
                        is KeySpec.FourWay -> key.copy(center = key.center.uppercase(Locale.ROOT))
                        else -> key
                    }
                },
            )
        }

    fun applySubHints(rows: List<KeyboardRow>, hints: Map<String, String>): List<KeyboardRow> =
        rows.map { row ->
            KeyboardRow(
                row.keys.map { key ->
                    if (key is KeySpec.Literal && key.altHint == null) {
                        val h = hints[key.text.lowercase(Locale.ROOT)]
                        if (h != null) key.copy(altHint = h) else key
                    } else {
                        key
                    }
                },
            )
        }

    fun defaultSymRows(): List<KeyboardRow> = listOf(
        "1234567890",
        "@#\$%&-+()/",
        "[SYM-X]*\"':;!?[DEL]",
        "[123][ALTGR:,][SPACE][][][SYM:.][ENTER]",
    ).map { KeyboardRow(parseRow(it)) }

    fun defaultSymShiftedRows(): List<KeyboardRow> = listOf(
        "~`|•√π÷×¶∆",
        "£€¥¢^°={}\\",
        "[SYM]%©®™✓[LB][RB][DEL]",
        "[123][ALTGR:,][SPACE][][][SYM:.][ENTER]",
    ).map { KeyboardRow(parseRow(it)) }

    fun defaultAltGrRows(): List<KeyboardRow> = listOf(
        "¹²³⁴⁵⁶⁷⁸⁹⁰",
        "áéíóúýñçßø",
        "[SHIFT]àèìòùäëïöü[DEL]",
        "[123][,][SPACE][][][.][ENTER]",
    ).map { KeyboardRow(parseRow(it)) }

    fun defaultNumRows(): List<KeyboardRow> = listOf(
        "=123/[4D:\$£¥₹€][DEL]",
        "*456#[4D:%‰°℃℉](",
        "+789-[4D::@;'~])",
        "[LOCK][ALTGR:,]0[SPACE][][SYM:.][ENTER]",
    ).map { KeyboardRow(parseRow(it)) }

    fun defaultEditRows(): List<KeyboardRow> = listOf(
        "[ALL][CUT][COPY][PASTE][UNDO]",
        "[HOME][W.LEFT][UP][W.RIGHT][REDO]",
        "[END][LEFT][DOWN][RIGHT][DEL]",
        "[PGUP][PGDN][LOCK][SPACE][FDEL]",
    ).map { KeyboardRow(parseRow(it)) }

    fun defaultFnRows(): List<KeyboardRow> = listOf(
        "[ESC][F1][F2][F3][INFO][TOOL]",
        "[TAB][F4][F5][F6][MC:°C:°C][MC:date:date]",
        "[CAPS][F7][F8][F9][SYSRQ][MC:time:time]",
        "[INSERT][F10][F11][F12][SCRLCK][SEARCH]",
        "[LOCK][CTRL][ALT][NUMLCK][DEL][ENTER]",
    ).map { KeyboardRow(parseRow(it)) }

    fun defaultQwerty(): KeyboardLayout = BuiltInLayouts.getById("en_qwerty")
}
