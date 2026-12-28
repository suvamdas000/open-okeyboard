package org.openokeyboard.prefs

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import org.openokeyboard.theme.KeyboardStyle
import org.openokeyboard.theme.MultilingSettingsMapper
import org.openokeyboard.theme.ThemePalette
import org.openokeyboard.theme.ThemeSettingsCodec

data class DiyLayoutEntry(
    val id: String,
    val title: String,
    val content: String,
)

class SettingsStore(context: Context) {

    val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun safeInt(key: String, default: Int): Int {
        val v = prefs.all[key] ?: return default
        return when (v) {
            is Int -> v
            is Number -> v.toInt()
            is String -> v.toIntOrNull() ?: v.toFloatOrNull()?.toInt() ?: default
            is Boolean -> if (v) 1 else 0
            else -> default
        }
    }

    private fun safeFloat(key: String, default: Float): Float {
        val v = prefs.all[key] ?: return default
        return when (v) {
            is Float -> v
            is Number -> v.toFloat()
            is String -> v.toFloatOrNull() ?: default
            else -> default
        }
    }

    private fun safeBool(key: String, default: Boolean): Boolean {
        val v = prefs.all[key] ?: return default
        return when (v) {
            is Boolean -> v
            is String -> v.startsWith("t", ignoreCase = true) || v == "1"
            is Number -> v.toInt() != 0
            else -> default
        }
    }

    private fun safeString(key: String, default: String?): String? {
        val v = prefs.all[key] ?: return default
        return v.toString()
    }

    fun load(): KeyboardSettings {
        val slots = ThemePalette.O_SLATE.toSlots()
        for (i in 0 until 19) {
            if (prefs.contains("V.co$i")) {
                slots[i] = safeInt("V.co$i", slots[i])
            }
        }
        val enabledRaw = safeString("L.enabled", null)
        val enabledIds = enabledRaw
            ?.split(',')
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?.ifEmpty { null }
            ?: listOf("en_qwerty", "hi_devanagari", "bn_bengali", "en_dev_fn", "en_4d_compact")

        // Self-heal font sizes if an older version stored raw Multiling O percentages (e.g. K.fs=85 Int)
        val rawFs = safeFloat("K.fs", 17f)
        val mainFontSp = (if (rawFs > 40f) 19f * (rawFs / 100f) else rawFs).coerceIn(11f, 32f)
        val rawFs2 = safeFloat("K.fs2", 9f)
        val subFontSp = (if (rawFs2 > 25f) 10f * (rawFs2 / 100f) else rawFs2).coerceIn(7f, 16f)

        // Self-heal row height vs vertical gap (legacy Multiling O stores vertical gap in K.gh)
        val rowHeightDp = if (prefs.contains(MultilingSettingsMapper.KEY_ROW_HEIGHT_DP)) {
            safeInt(MultilingSettingsMapper.KEY_ROW_HEIGHT_DP, 46)
        } else {
            val legacyGh = safeInt("K.gh", 46)
            if (legacyGh in 34..84) legacyGh else 46
        }.coerceIn(34, 84)

        val keyGapVDp = if (prefs.contains("K.ghv")) {
            safeInt("K.ghv", 4)
        } else {
            val legacyGh = safeInt("K.gh", 8)
            if (legacyGh in 0..33) (legacyGh * 0.6f).toInt() else 4
        }.coerceIn(0, 16)

        return KeyboardSettings(
            palette = ThemePalette.fromSlots(slots),
            style = KeyboardStyle.fromId(safeInt("V.stl", KeyboardStyle.MINIMAL.id)),
            opacityPercent = safeInt("V.op", 100).coerceIn(30, 100),
            wallpaperUri = safeString("S.WPU", null)?.takeIf { it.isNotBlank() },
            wallpaperDimPercent = safeInt("V.wpdim", 45).coerceIn(0, 90),
            rowHeightDp = rowHeightDp,
            widthPercent = safeInt("V.Wp", 100).coerceIn(55, 100),
            horizontalOffsetPx = safeInt("V.X", 0),
            bottomMarginDp = safeInt("V.bm", 4).coerceIn(0, 64),
            suggestionBarHeightDp = safeInt("V.brh", 38).coerceIn(28, 64),
            keyGapHDp = safeInt("K.gw", 4).coerceIn(0, 14),
            keyGapVDp = keyGapVDp,
            outerPaddingDp = safeInt("K.pd", 4).coerceIn(0, 20),
            cornerRadiusDp = safeFloat("K.rx", 18f).coerceIn(0f, 24f),
            mainFontSizeSp = mainFontSp,
            subFontSizeSp = subFontSp,
            boldText = safeBool("V.FB", false),
            showSubLabels = safeBool("K.sal1", true),
            allCapsLabels = safeBool("K.auc", false),
            showSpaceLang = safeBool("K.sbl", true),
            longSpaceBar = safeBool("K.ls", false),
            shiftAtBottom = safeBool("K.skb", false),
            floatingMode = safeBool("V.fd", false),
            splitMode = safeBool("V.spl", false),
            splitGapDp = safeInt("V.splg", 48).coerceIn(16, 160),
            showTopBar = safeBool("C.tb", true),
            activeLayoutId = safeString("L.active", "en_qwerty") ?: "en_qwerty",
            enabledLayoutIds = enabledIds,
            predictionEnabled = safeBool("I.P", true),
            autoCorrectEnabled = safeBool("I.ac", true),
            autoCorrectExceptDigits = safeBool("I.acx", true),
            autoCorrectExceptUppercase = safeBool("I.acx2", true),
            backspaceUndoCorrection = safeBool("I.obc", true),
            autoCapEnabled = safeBool("I.aA", true),
            autoSaveNewWords = safeBool("I.asw", true),
            nextWordPrediction = safeBool("I.nwp", true),
            vowelOptional = safeBool("I.vo", false),
            guessMissingLetters = safeBool("I.gml", true),
            formatPunctuation = safeBool("I.AP", true),
            insertSpaceAfterPick = safeBool("I.ps", true),
            insertSpaceAfterSwipe = safeBool("I.sw", true),
            insertSpaceBeforeSwipe = safeBool("I.isbs", false),
            doubleSpaceSubstitution = safeString("I.sp2", ". ") ?: ". ",
            enterAsSendInIm = safeBool("I.es", true),
            predictInPasswords = safeBool("I.pw", false),
            inlineCalcEnabled = safeBool("I.calc", true),
            swipeTypingEnabled = safeBool("I.gs", true),
            gestureSensitivityPercent = safeInt("K.gs2", 55).coerceIn(10, 100),
            slidableModifiers = safeBool("K.sa", true),
            longPressAltEnabled = safeBool("K.lp", true),
            longPressLockEnabled = safeBool("K.lpl", true),
            longPressDelayMs = safeInt("TE.to", 340).coerceIn(160, 900),
            repeatDelayMs = safeInt("TE.rt", 55).coerceIn(25, 250),
            popupPreviewEnabled = safeBool("K.pp", true),
            spaceSlideAction = SpaceSlideAction.fromId(safeInt("K.scm", 0)),
            backspaceMode = BackspaceMode.fromId(safeInt("K.del", 0)),
            vibrationPercent = safeInt("K.vb", 35).coerceIn(0, 100),
            soundPercent = safeInt("K.snd", 20).coerceIn(0, 100),
            clipboardHistorySize = safeInt("CM.sz", 12).coerceIn(0, 16),
            clipboardEnabled = safeBool("CM.en", true),
            volumeCursorEnabled = safeBool("PK.vk", true),
            stickyModifiersEnabled = safeBool("PK.stk", false),
            shiftSpaceToggleOsk = safeBool("PK.tk", true),
            shiftBackspaceSwitchLang = safeBool("PK.tl", true),
            physicalRemap = PhysicalRemap.fromId(safeInt("PK.rk", 0)),
        )
    }

    fun save(s: KeyboardSettings) {
        val e = prefs.edit()
        s.palette.toSlots().forEachIndexed { idx, color -> e.putInt("V.co$idx", color) }
        e.putInt("V.stl", s.style.id)
        e.putInt("V.op", s.opacityPercent)
        if (s.wallpaperUri.isNullOrBlank()) e.remove("S.WPU") else e.putString("S.WPU", s.wallpaperUri)
        e.putInt("V.wpdim", s.wallpaperDimPercent)
        e.putInt(MultilingSettingsMapper.KEY_ROW_HEIGHT_DP, s.rowHeightDp)
        e.remove("K.gh") // keep clean; legacy K.gh is vertical gap, not row height
        e.putInt("V.Wp", s.widthPercent)
        e.putInt("V.X", s.horizontalOffsetPx)
        e.putInt("V.bm", s.bottomMarginDp)
        e.putInt("V.brh", s.suggestionBarHeightDp)
        e.putInt("K.gw", s.keyGapHDp)
        e.putInt("K.ghv", s.keyGapVDp)
        e.putInt("K.pd", s.outerPaddingDp)
        e.putFloat("K.rx", s.cornerRadiusDp)
        e.putFloat("K.fs", s.mainFontSizeSp)
        e.putFloat("K.fs2", s.subFontSizeSp)
        e.putBoolean("V.FB", s.boldText)
        e.putBoolean("K.sal1", s.showSubLabels)
        e.putBoolean("K.auc", s.allCapsLabels)
        e.putBoolean("K.sbl", s.showSpaceLang)
        e.putBoolean("K.ls", s.longSpaceBar)
        e.putBoolean("K.skb", s.shiftAtBottom)
        e.putBoolean("V.fd", s.floatingMode)
        e.putBoolean("V.spl", s.splitMode)
        e.putInt("V.splg", s.splitGapDp)
        e.putBoolean("C.tb", s.showTopBar)
        e.putString("L.active", s.activeLayoutId)
        e.putString("L.enabled", s.enabledLayoutIds.joinToString(","))
        e.putBoolean("I.P", s.predictionEnabled)
        e.putBoolean("I.ac", s.autoCorrectEnabled)
        e.putBoolean("I.acx", s.autoCorrectExceptDigits)
        e.putBoolean("I.acx2", s.autoCorrectExceptUppercase)
        e.putBoolean("I.obc", s.backspaceUndoCorrection)
        e.putBoolean("I.aA", s.autoCapEnabled)
        e.putBoolean("I.asw", s.autoSaveNewWords)
        e.putBoolean("I.nwp", s.nextWordPrediction)
        e.putBoolean("I.vo", s.vowelOptional)
        e.putBoolean("I.gml", s.guessMissingLetters)
        e.putBoolean("I.AP", s.formatPunctuation)
        e.putBoolean("I.ps", s.insertSpaceAfterPick)
        e.putBoolean("I.sw", s.insertSpaceAfterSwipe)
        e.putBoolean("I.isbs", s.insertSpaceBeforeSwipe)
        e.putString("I.sp2", s.doubleSpaceSubstitution)
        e.putBoolean("I.es", s.enterAsSendInIm)
        e.putBoolean("I.pw", s.predictInPasswords)
        e.putBoolean("I.calc", s.inlineCalcEnabled)
        e.putBoolean("I.gs", s.swipeTypingEnabled)
        e.putInt("K.gs2", s.gestureSensitivityPercent)
        e.putBoolean("K.sa", s.slidableModifiers)
        e.putBoolean("K.lp", s.longPressAltEnabled)
        e.putBoolean("K.lpl", s.longPressLockEnabled)
        e.putInt("TE.to", s.longPressDelayMs)
        e.putInt("TE.rt", s.repeatDelayMs)
        e.putBoolean("K.pp", s.popupPreviewEnabled)
        e.putInt("K.scm", s.spaceSlideAction.id)
        e.putInt("K.del", s.backspaceMode.id)
        e.putInt("K.vb", s.vibrationPercent)
        e.putInt("K.snd", s.soundPercent)
        e.putInt("CM.sz", s.clipboardHistorySize)
        e.putBoolean("CM.en", s.clipboardEnabled)
        e.putBoolean("PK.vk", s.volumeCursorEnabled)
        e.putBoolean("PK.stk", s.stickyModifiersEnabled)
        e.putBoolean("PK.tk", s.shiftSpaceToggleOsk)
        e.putBoolean("PK.tl", s.shiftBackspaceSwitchLang)
        e.putInt("PK.rk", s.physicalRemap.id)
        e.apply()
    }

    fun update(transform: (KeyboardSettings) -> KeyboardSettings): KeyboardSettings {
        val next = transform(load())
        save(next)
        return next
    }

    fun exportText(themeOnly: Boolean): String {
        val map = linkedMapOf<String, Any>()
        for ((k, v) in prefs.all) {
            if (v != null && k != "diy_layouts_v1" && k != "clipboard_history_v1" && k != "user_dict_v1") {
                map[k] = v
            }
        }
        return ThemeSettingsCodec.encodeMap(map, themeOnly = themeOnly)
    }

    fun importText(text: String, themeOnly: Boolean = false): Int {
        val decoded = ThemeSettingsCodec.decodeSettings(text)
        val normalized = MultilingSettingsMapper.normalize(decoded, themeOnly = themeOnly)
        val e = prefs.edit()
        for ((k, v) in normalized) {
            when (v) {
                is MultilingSettingsMapper.TypedValue.Bool -> e.putBoolean(k, v.value)
                is MultilingSettingsMapper.TypedValue.FloatVal -> e.putFloat(k, v.value)
                is MultilingSettingsMapper.TypedValue.IntVal -> e.putInt(k, v.value)
                is MultilingSettingsMapper.TypedValue.LongVal -> e.putLong(k, v.value)
                is MultilingSettingsMapper.TypedValue.StrVal -> e.putString(k, v.value)
            }
        }
        // Clear any previously imported raw K.gh conflict
        if (normalized.containsKey(MultilingSettingsMapper.KEY_KEY_GAP_V_DP)) {
            e.remove("K.gh")
        }
        e.apply()
        return normalized.size
    }

    fun loadDiyLayouts(): List<DiyLayoutEntry> {
        val raw = prefs.getString("diy_layouts_v1", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { idx ->
                val obj = arr.getJSONObject(idx)
                DiyLayoutEntry(
                    id = obj.getString("id"),
                    title = obj.getString("title"),
                    content = obj.getString("content"),
                )
            }
        }.getOrDefault(emptyList())
    }

    fun saveDiyLayout(entry: DiyLayoutEntry) {
        val list = loadDiyLayouts().toMutableList()
        val existing = list.indexOfFirst { it.id == entry.id }
        if (existing >= 0) list[existing] = entry else list += entry
        persistDiyList(list)
    }

    fun deleteDiyLayout(id: String) {
        persistDiyList(loadDiyLayouts().filterNot { it.id == id })
    }

    private fun persistDiyList(list: List<DiyLayoutEntry>) {
        val arr = JSONArray()
        for (item in list) {
            arr.put(
                JSONObject()
                    .put("id", item.id)
                    .put("title", item.title)
                    .put("content", item.content),
            )
        }
        prefs.edit().putString("diy_layouts_v1", arr.toString()).apply()
    }

    fun getCustomEmojiSlot(index: Int): String =
        prefs.getString("S.emj$index", "") ?: ""

    fun setCustomEmojiSlot(index: Int, value: String) {
        prefs.edit().putString("S.emj$index", value).apply()
    }

    fun loadRecentEmojis(): List<String> =
        (prefs.getString("E.recent", "") ?: "")
            .split('\n')
            .filter { it.isNotEmpty() }

    fun pushRecentEmoji(emoji: String) {
        val current = loadRecentEmojis().toMutableList()
        current.remove(emoji)
        current.add(0, emoji)
        val trimmed = current.take(36)
        prefs.edit().putString("E.recent", trimmed.joinToString("\n")).apply()
    }

    companion object {
        const val PREFS_NAME = "open_okeyboard_prefs"
    }
}
