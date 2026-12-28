package org.openokeyboard.layout

object BuiltInLayouts {

    private val MULTILING_SUB_HINTS = mapOf(
        "q" to "~", "w" to "`", "e" to "{", "r" to "}", "t" to "%",
        "y" to "_", "u" to "-", "i" to "=", "o" to "|", "p" to "+",
        "a" to "@", "s" to "[", "d" to "]", "f" to "#", "g" to "/",
        "h" to "\\", "j" to "'", "k" to "\"", "l" to "*",
        "z" to "…", "x" to "<", "c" to ">", "v" to "!", "b" to ";",
        "n" to ":", "m" to "?",
    )

    private val QWERTY_SUB_HINTS = mapOf(
        "q" to "1", "w" to "2", "e" to "3", "r" to "4", "t" to "5",
        "y" to "6", "u" to "7", "i" to "8", "o" to "9", "p" to "0",
        "a" to "@", "s" to "#", "d" to "\$", "f" to "%", "g" to "&",
        "h" to "-", "j" to "+", "k" to "(", "l" to ")",
        "z" to "*", "x" to "\"", "c" to "'", "v" to ":", "b" to ";",
        "n" to "!", "m" to "?",
    )

    private fun withHints(layout: KeyboardLayout, hints: Map<String, String> = QWERTY_SUB_HINTS): KeyboardLayout {
        val main = layout.layers[LayerId.MAIN] ?: return layout
        val updated = layout.layers.toMutableMap()
        updated[LayerId.MAIN] = JsonLayoutParser.applySubHints(main, hints)
        return layout.copy(layers = updated)
    }

    private fun latinLayout(
        id: String,
        title: String,
        lang: String,
        rows: List<String>,
        hints: Map<String, String> = QWERTY_SUB_HINTS,
        includeNumRow: Boolean = false,
        rtl: Boolean = false,
        t9: Boolean = false,
        symRows: List<String>? = null,
    ): KeyboardLayout {
        val mainRows = if (includeNumRow) listOf("1234567890") + rows else rows
        val mainJson = mainRows.joinToString(",") { "\"${it.replace("\\", "\\\\").replace("\"", "\\\"")}\"" }
        val symBlock = if (symRows != null) {
            ""","sym":[${symRows.joinToString(",") { "\"${it.replace("\\", "\\\\").replace("\"", "\\\"")}\"" }}]"""
        } else {
            ""
        }
        val json = """
            {
              "title": "$title",
              "lang": "$lang",
              "rtl": $rtl,
              "onScreen": {
                "prediction": { "swipe": ${!t9}, "type": true, "T9": $t9 }$symBlock,
                "main": [$mainJson]
              }
            }
        """.trimIndent()
        val parsed = JsonLayoutParser.parse(json, id = id, languageCode = lang)
        return if (includeNumRow || hints.isEmpty()) parsed else withHints(parsed, hints)
    }

    val ALL: List<KeyboardLayout> by lazy {
        listOf(
            latinLayout(
                id = "en_qwerty",
                title = "English (QWERTY)",
                lang = "en",
                hints = MULTILING_SUB_HINTS,
                rows = listOf(
                    "[4D:12345][4D: [HOME][COPY][END][PASTE]][4D: [LEFT][UP][RIGHT][DOWN]][4D: [DEL][CUT][FDEL][ALL]][4D:67890]",
                    "qwertyuiop",
                    "asdfghjkl",
                    "[SHIFT]zxcvbnm[DEL]",
                    "[TOOL][ALTGR:,][SPACE][][][SYM:.][ENTER]",
                ),
            ),
            latinLayout(
                id = "en_qwerty_4row",
                title = "English (QWERTY 4-Row)",
                lang = "en",
                rows = listOf(
                    "qwertyuiop",
                    "asdfghjkl",
                    "[SHIFT]zxcvbnm[DEL]",
                    "[SYM][ALTGR:,][SPACE][][][.][ENTER]",
                ),
            ),
            latinLayout(
                id = "en_qwerty_num",
                title = "English (QWERTY + 123)",
                lang = "en",
                includeNumRow = true,
                rows = listOf(
                    "qwertyuiop",
                    "asdfghjkl",
                    "[SHIFT]zxcvbnm[DEL]",
                    "[TOOL][ALTGR:,][SPACE][][][SYM:.][ENTER]",
                ),
            ),
            latinLayout(
                id = "en_dvorak",
                title = "English (Dvorak)",
                lang = "en",
                hints = emptyMap(),
                rows = listOf(
                    "',.pyfgcrl",
                    "aoeuidhtns",
                    "[SHIFT];qjkxbmwvz[DEL]",
                    "[SYM][ALTGR:,][SPACE][][][.][ENTER]",
                ),
            ),
            latinLayout(
                id = "en_colemak",
                title = "English (Colemak)",
                lang = "en",
                rows = listOf(
                    "qwfpgjluy;",
                    "arstdhneio",
                    "[SHIFT]zxcvbkm[DEL]",
                    "[SYM][ALTGR:,][SPACE][][][.][ENTER]",
                ),
            ),
            latinLayout(
                id = "en_workman",
                title = "English (Workman)",
                lang = "en",
                rows = listOf(
                    "qdrwbjfup;",
                    "ashtgyneoi",
                    "[SHIFT]zxmcvkl[DEL]",
                    "[SYM][ALTGR:,][SPACE][][][.][ENTER]",
                ),
            ),
            JsonLayoutParser.parse(
                """
                {
                  "title": "4D Swipe (Compact)",
                  "lang": "en",
                  "onScreen": {
                    "prediction": { "swipe": false, "type": true },
                    "main": [
                      "[4D:a-+(/)][4D:n!#?@][4D:i=%&*]",
                      "[4D:h\"'_,][4D:o:;. ][4D:r~`\\|]",
                      "[SHIFT][4D:t^$€₹][4D:e<>{}][4D:s[LB][RB]][DEL]",
                      "[SYM][ALTGR:,][SPACE][][][4D:.?!,;:][ENTER]"
                    ]
                  }
                }
                """.trimIndent(),
                id = "en_4d_compact",
                languageCode = "en",
            ),
            JsonLayoutParser.parse(
                """
                {
                  "title": "2ABC / T9 (4D)",
                  "lang": "en",
                  "onScreen": {
                    "prediction": { "swipe": false, "type": true, "T9": true },
                    "main": [
                      "[4D:0 [CUT][ALL]][4D:1'@\"*][4D:2abcæ][4D:3def#][DEL]",
                      "[4D:+[LEFT][UP][RIGHT][DOWN]][4D:4ghi`][4D:5jkl÷][4D:6mnoœ][ENTER]",
                      "[SHIFT][4D:7pqrs][4D:8tuv~][4D:9wxyz][SPACE]",
                      "[TOOL][ALTGR:,][SPACE][][SYM][.][ENTER]"
                    ]
                  }
                }
                """.trimIndent(),
                id = "en_t9_4d",
                languageCode = "en",
            ),
            JsonLayoutParser.parse(
                """
                {
                  "title": "Developer / Termux (Fn)",
                  "lang": "en",
                  "onScreen": {
                    "prediction": { "swipe": false, "type": false },
                    "main": [
                      "[ESC][TAB][CTRL][ALT][LEFT][DOWN][UP][RIGHT]",
                      "1234567890",
                      "qwertyuiop",
                      "asdfghjkl",
                      "[SHIFT]zxcvbnm[DEL]",
                      "[SYM]-[SPACE][][]/|=[ENTER]"
                    ]
                  }
                }
                """.trimIndent(),
                id = "en_dev_fn",
                languageCode = "en",
            ),
            latinLayout(
                id = "hi_devanagari",
                title = "हिन्दी (Hindi)",
                lang = "hi",
                hints = emptyMap(),
                rows = listOf(
                    "ौैाीूबहगदजड",
                    "ोे्िुपरकतचट",
                    "[SHIFT]ंमनवलसय़[DEL]",
                    "[SYM][ALTGR:।][SPACE][][][.][ENTER]",
                ),
                symRows = listOf(
                    "१२३४५६७८९०",
                    "₹@#%&-+()/",
                    "[SHIFT]*\"':;!?[DEL]",
                    "[123][ALTGR:।][SPACE][][][SYM:.][ENTER]",
                ),
            ),
            latinLayout(
                id = "bn_bengali",
                title = "বাংলা (Bengali)",
                lang = "bn",
                hints = emptyMap(),
                rows = listOf(
                    "ৌৈাীূবহগদজড",
                    "োে্িুপরকতচট",
                    "[SHIFT]ংমনযলসয়[DEL]",
                    "[SYM][ALTGR:।][SPACE][][][.][ENTER]",
                ),
            ),
            latinLayout(
                id = "es_qwerty",
                title = "Español (Spanish)",
                lang = "es",
                rows = listOf(
                    "qwertyuiop",
                    "asdfghjklñ",
                    "[SHIFT]zxcvbnm[DEL]",
                    "[SYM][ALTGR:¿][SPACE][][][.][ENTER]",
                ),
            ),
            latinLayout(
                id = "fr_azerty",
                title = "Français (AZERTY)",
                lang = "fr",
                rows = listOf(
                    "azertyuiop",
                    "qsdfghjklm",
                    "[SHIFT]wxcvbn'[DEL]",
                    "[SYM][ALTGR:,][SPACE][][][.][ENTER]",
                ),
            ),
            latinLayout(
                id = "de_qwertz",
                title = "Deutsch (QWERTZ)",
                lang = "de",
                rows = listOf(
                    "qwertzuiopü",
                    "asdfghjklöä",
                    "[SHIFT]yxcvbnmß[DEL]",
                    "[SYM][ALTGR:,][SPACE][][][.][ENTER]",
                ),
            ),
            latinLayout(
                id = "pt_qwerty",
                title = "Português (Portuguese)",
                lang = "pt",
                rows = listOf(
                    "qwertyuiop",
                    "asdfghjklç",
                    "[SHIFT]zxcvbnm[DEL]",
                    "[SYM][ALTGR:,][SPACE][][][.][ENTER]",
                ),
            ),
            latinLayout(
                id = "tr_qwerty",
                title = "Türkçe (Turkish)",
                lang = "tr",
                rows = listOf(
                    "qwertyuıopğü",
                    "asdfghjklşi",
                    "[SHIFT]zxcvbnmöç[DEL]",
                    "[SYM][ALTGR:,][SPACE][][][.][ENTER]",
                ),
            ),
            latinLayout(
                id = "pl_qwerty",
                title = "Polski (Polish)",
                lang = "pl",
                rows = listOf(
                    "qwertyuiop",
                    "asdfghjkl",
                    "[SHIFT]zxcvbnm[DEL]",
                    "[SYM][ALTGR:,][SPACE][][][.][ENTER]",
                ),
            ),
            latinLayout(
                id = "ru_jcuken",
                title = "Русский (Russian)",
                lang = "ru",
                hints = emptyMap(),
                rows = listOf(
                    "йцукенгшщзх",
                    "фывапролджэ",
                    "[SHIFT]ячсмитьбю[DEL]",
                    "[SYM][ALTGR:,][SPACE][][][.][ENTER]",
                ),
            ),
            latinLayout(
                id = "uk_jcuken",
                title = "Українська (Ukrainian)",
                lang = "uk",
                hints = emptyMap(),
                rows = listOf(
                    "йцукенгшщзхї",
                    "фівапролджє",
                    "[SHIFT]ячсмитьбю[DEL]",
                    "[SYM][ALTGR:,][SPACE][][][.][ENTER]",
                ),
            ),
            latinLayout(
                id = "ar_arabic",
                title = "العربية (Arabic)",
                lang = "ar",
                rtl = true,
                hints = emptyMap(),
                rows = listOf(
                    "ضصثقفغعهخحجد",
                    "شسيبلاتنمكط",
                    "[SHIFT]ئءؤرلاىةوزظ[DEL]",
                    "[SYM][ALTGR:،][SPACE][][][.][ENTER]",
                ),
            ),
            latinLayout(
                id = "el_greek",
                title = "Ελληνικά (Greek)",
                lang = "el",
                hints = emptyMap(),
                rows = listOf(
                    "ερτυθιοπ",
                    "ασδφγηξκλ",
                    "[SHIFT]ζχψωβνμ[DEL]",
                    "[SYM][ALTGR:,][SPACE][][][.][ENTER]",
                ),
            ),
            latinLayout(
                id = "vi_telex",
                title = "Tiếng Việt (Telex)",
                lang = "vi",
                rows = listOf(
                    "qwertyuiop",
                    "asdfghjkl",
                    "[SHIFT]zxcvbnm[DEL]",
                    "[SYM][ALTGR:,][SPACE][][][.][ENTER]",
                ),
            ),
            latinLayout(
                id = "vi_vni",
                title = "Tiếng Việt (VNI)",
                lang = "vi",
                includeNumRow = true,
                rows = listOf(
                    "qwertyuiop",
                    "asdfghjkl",
                    "[SHIFT]zxcvbnm[DEL]",
                    "[SYM][ALTGR:,][SPACE][][][.][ENTER]",
                ),
            ),
        )
    }

    fun getById(id: String): KeyboardLayout =
        ALL.firstOrNull { it.id == id } ?: ALL.first()
}
