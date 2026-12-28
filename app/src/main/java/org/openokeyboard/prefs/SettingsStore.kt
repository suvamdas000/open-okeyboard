package org.openokeyboard.prefs

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import org.openokeyboard.theme.KeyboardStyle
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

    fun load(): KeyboardSettings {
        val slots = ThemePalette.O_DARK_TEAL.toSlots()
        for (i in 0 until 19) {
            if (prefs.contains("V.co$i")) {
                slots[i] = prefs.getInt("V.co$i", slots[i])
            }
        }
        val enabledRaw = prefs.getString("L.enabled", null)
        val enabledIds = enabledRaw
            ?.split(',')
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?.ifEmpty { null }
            ?: listOf("en_qwerty", "hi_devanagari", "en_dev_fn", "en_4d_compact")

        return KeyboardSettings(
            palette = ThemePalette.fromSlots(slots),
            style = KeyboardStyle.fromId(prefs.getInt("V.stl", KeyboardStyle.OUTLINED.id)),
            opacityPercent = prefs.getInt("V.op", 100).coerceIn(30, 100),
            wallpaperUri = prefs.getString("S.WPU", null)?.takeIf { it.isNotBlank() },
            wallpaperDimPercent = prefs.getInt("V.wpdim", 45).coerceIn(0, 90),
            rowHeightDp = prefs.getInt("K.gh", 52).coerceIn(34, 84),
            widthPercent = prefs.getInt("V.Wp", 100).coerceIn(55, 100),
            horizontalOffsetPx = prefs.getInt("V.X", 0),
            bottomMarginDp = prefs.getInt("V.bm", 4).coerceIn(0, 64),
            suggestionBarHeightDp = prefs.getInt("V.brh", 40).coerceIn(28, 64),
            keyGapHDp = prefs.getInt("K.gw", 4).coerceIn(0, 14),
            keyGapVDp = prefs.getInt("K.ghv", 6).coerceIn(0, 16),
            outerPaddingDp = prefs.getInt("K.pd", 4).coerceIn(0, 20),
            cornerRadiusDp = prefs.getFloat("K.rx", 7f).coerceIn(0f, 24f),
            mainFontSizeSp = prefs.getFloat("K.fs", 19f).coerceIn(11f, 32f),
            subFontSizeSp = prefs.getFloat("K.fs2", 10f).coerceIn(7f, 16f),
            boldText = prefs.getBoolean("V.FB", false),
            showSubLabels = prefs.getBoolean("K.sal1", true),
            allCapsLabels = prefs.getBoolean("K.auc", false),
            showSpaceLang = prefs.getBoolean("K.sbl", true),
            longSpaceBar = prefs.getBoolean("K.ls", false),
            shiftAtBottom = prefs.getBoolean("K.skb", false),
            floatingMode = prefs.getBoolean("V.fd", false),
            splitMode = prefs.getBoolean("V.spl", false),
            splitGapDp = prefs.getInt("V.splg", 48).coerceIn(16, 160),
            showTopBar = prefs.getBoolean("C.tb", true),
            activeLayoutId = prefs.getString("L.active", "en_qwerty") ?: "en_qwerty",
            enabledLayoutIds = enabledIds,
            predictionEnabled = prefs.getBoolean("I.P", true),
            autoCorrectEnabled = prefs.getBoolean("I.ac", true),
            autoCorrectExceptDigits = prefs.getBoolean("I.acx", true),
            autoCorrectExceptUppercase = prefs.getBoolean("I.acx2", true),
            backspaceUndoCorrection = prefs.getBoolean("I.obc", true),
            autoCapEnabled = prefs.getBoolean("I.aA", true),
            autoSaveNewWords = prefs.getBoolean("I.asw", true),
            nextWordPrediction = prefs.getBoolean("I.nwp", true),
            vowelOptional = prefs.getBoolean("I.vo", false),
            guessMissingLetters = prefs.getBoolean("I.gml", true),
            formatPunctuation = prefs.getBoolean("I.AP", true),
            insertSpaceAfterPick = prefs.getBoolean("I.ps", true),
            insertSpaceAfterSwipe = prefs.getBoolean("I.sw", true),
            insertSpaceBeforeSwipe = prefs.getBoolean("I.isbs", false),
            doubleSpaceSubstitution = prefs.getString("I.sp2", ". ") ?: ". ",
            enterAsSendInIm = prefs.getBoolean("I.es", true),
            predictInPasswords = prefs.getBoolean("I.pw", false),
            inlineCalcEnabled = prefs.getBoolean("I.calc", true),
            swipeTypingEnabled = prefs.getBoolean("I.gs", true),
            gestureSensitivityPercent = prefs.getInt("K.gs2", 55).coerceIn(10, 100),
            slidableModifiers = prefs.getBoolean("K.sa", true),
            longPressAltEnabled = prefs.getBoolean("K.lp", true),
            longPressLockEnabled = prefs.getBoolean("K.lpl", true),
            longPressDelayMs = prefs.getInt("TE.to", 340).coerceIn(160, 900),
            repeatDelayMs = prefs.getInt("TE.rt", 55).coerceIn(25, 250),
            popupPreviewEnabled = prefs.getBoolean("K.pp", true),
            spaceSlideAction = SpaceSlideAction.fromId(prefs.getInt("K.scm", 0)),
            backspaceMode = BackspaceMode.fromId(prefs.getInt("K.del", 0)),
            vibrationPercent = prefs.getInt("K.vb", 35).coerceIn(0, 100),
            soundPercent = prefs.getInt("K.snd", 20).coerceIn(0, 100),
            clipboardHistorySize = prefs.getInt("CM.sz", 12).coerceIn(0, 16),
            clipboardEnabled = prefs.getBoolean("CM.en", true),
            volumeCursorEnabled = prefs.getBoolean("PK.vk", true),
            stickyModifiersEnabled = prefs.getBoolean("PK.stk", false),
            shiftSpaceToggleOsk = prefs.getBoolean("PK.tk", true),
            shiftBackspaceSwitchLang = prefs.getBoolean("PK.tl", true),
            physicalRemap = PhysicalRemap.fromId(prefs.getInt("PK.rk", 0)),
        )
    }

    fun save(s: KeyboardSettings) {
        val e = prefs.edit()
        s.palette.toSlots().forEachIndexed { idx, color -> e.putInt("V.co$idx", color) }
        e.putInt("V.stl", s.style.id)
        e.putInt("V.op", s.opacityPercent)
        if (s.wallpaperUri.isNullOrBlank()) e.remove("S.WPU") else e.putString("S.WPU", s.wallpaperUri)
        e.putInt("V.wpdim", s.wallpaperDimPercent)
        e.putInt("K.gh", s.rowHeightDp)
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
            if (v != null && k != "diy_layouts_v1" && k != "clipboard_history_v1") {
                map[k] = v
            }
        }
        return ThemeSettingsCodec.encodeMap(map, themeOnly = themeOnly)
    }

    fun importText(text: String, themeOnly: Boolean = false): Int {
        val decoded = ThemeSettingsCodec.decodeSettings(text)
        val e = prefs.edit()
        var count = 0
        for ((k, v) in decoded) {
            if (themeOnly && !k.contains("V.co") && k != "V.stl" && k != "K.rx" && k != "K.fs" && k != "V.FB") {
                continue
            }
            when (v) {
                is Boolean -> e.putBoolean(k, v)
                is Float -> e.putFloat(k, v)
                is Int -> e.putInt(k, v)
                is Long -> e.putLong(k, v)
                is String -> e.putString(k, v)
                else -> continue
            }
            count++
        }
        e.apply()
        return count
    }

    // Named DIY layouts storage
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
