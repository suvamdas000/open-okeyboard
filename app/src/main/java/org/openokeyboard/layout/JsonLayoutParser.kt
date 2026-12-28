package org.openokeyboard.layout

import org.json.JSONArray
import org.json.JSONObject

object JsonLayoutParser {

    private val specialLabels: Map<String, String> = mapOf(
        "SHIFT" to "⇧",
        "DEL" to "⌫",
        "ENTER" to "↵",
        "SPACE" to "Space",
        "SYM" to "?123",
        "123" to "123",
        "ALTGR" to "Alt",
        "EDIT" to "Edit",
        "FN" to "Fn",
        "EMOJI" to "☺",
        "TOOL" to "⚙",
        "LOCK" to "🔒",
        "CAPS" to "⇪",
        "TAB" to "⇥",
        "ESC" to "Esc",
        "LEFT" to "◀",
        "RIGHT" to "▶",
        "UP" to "▲",
        "DOWN" to "▼",
        "COPY" to "Copy",
        "PASTE" to "Paste",
        "CUT" to "Cut",
        "ALL" to "All",
        "UNDO" to "↶",
        "REDO" to "↷",
        "CLIPBOARD" to "📋",
        "HIDE" to "⌄",
        "VOICE" to "🎤",
        "SEARCH" to "🔍",
        "LANG" to "🌐",
        "LANGS" to "🌐",
        "LAYOUTS" to "⌨",
        "IME" to "IME",
        "FDEL" to "⌦",
        "WDEL" to "⌫W",
        "HOME" to "Home",
        "END" to "End",
        "PGUP" to "PgUp",
        "PGDN" to "PgDn",
    )

    private val dynamicPrefixes = listOf(
        "4D:", "LANG:", "LAYOUT:", "EMJ:", "APP:", "MC:",
        "ALTGR:", "SYM:", "123:", "TR:", "FN:", "MT:", "XK:", "EDIT:", "3+2:", "1+4:",
    )

    fun parse(jsonText: String): KeyboardLayout {
        val root = JSONObject(jsonText.trim())
        val title = root.optString("title", "Custom Layout").trim().ifEmpty { "Custom Layout" }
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

        return KeyboardLayout(
            title = title,
            topBar = topBar,
            prediction = prediction,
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
                val close = rowSpec.indexOf(']', i + 1)
                if (close != -1) {
                    val token = rowSpec.substring(i + 1, close)
                    if (token.isEmpty()) {
                        // `[]` expands the preceding key's width by 1 unit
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

    private fun parseBracketToken(token: String): KeySpec {
        val upper = token.uppercase()
        if (upper.startsWith("4D:")) {
            val body = token.substring(3)
            val chars = body.toCharArray().map { it.toString() }
            return KeySpec.FourWay(
                center = chars.getOrElse(0) { "" },
                left = chars.getOrElse(1) { "" },
                up = chars.getOrElse(2) { "" },
                right = chars.getOrElse(3) { "" },
                down = chars.getOrElse(4) { "" },
            )
        }
        for (prefix in dynamicPrefixes) {
            if (upper.startsWith(prefix)) {
                return KeySpec.Dynamic(
                    prefix = prefix.removeSuffix(":"),
                    payload = token.substring(prefix.length),
                )
            }
        }
        val label = specialLabels[upper] ?: token
        return KeySpec.Special(token = upper, displayLabel = label)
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
                        is KeySpec.Literal -> key.copy(text = key.text.uppercase())
                        is KeySpec.FourWay -> key.copy(center = key.center.uppercase())
                        else -> key
                    }
                },
            )
        }

    fun defaultSymRows(): List<KeyboardRow> = listOf(
        "1234567890",
        "@#\$%&-+()/",
        "[SHIFT]*\"':;!?[DEL]",
        "[123][ALTGR:,][SPACE][][][SYM:.][ENTER]",
    ).map { KeyboardRow(parseRow(it)) }

    fun defaultQwerty(): KeyboardLayout = parse(
        """
        {
          "title": "QWERTY (Clean-Room)",
          "topBar": ["[TOOL][EMOJI][CLIPBOARD][UNDO][REDO][HIDE]"],
          "onScreen": {
            "prediction": { "swipe": true, "type": true },
            "main": [
              "qwertyuiop",
              "asdfghjkl",
              "[SHIFT]zxcvbnm[DEL]",
              "[SYM][ALTGR:,][SPACE][][][.][ENTER]"
            ],
            "sym": [
              "1234567890",
              "@#$%&-+()/",
              "[SHIFT]*\"':;!?[DEL]",
              "[123][,][SPACE][][][.][ENTER]"
            ],
            "num": [
              "123[+]",
              "456[-]",
              "789[*]",
              "[SYM]0=[DEL][ENTER]"
            ]
          }
        }
        """.trimIndent(),
    )
}
