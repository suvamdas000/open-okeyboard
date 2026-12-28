package org.openokeyboard.prefs

import org.openokeyboard.theme.KeyboardStyle
import org.openokeyboard.theme.ThemePalette

enum class SpaceSlideAction(val id: Int, val label: String) {
    CURSOR(0, "Move cursor"),
    LANGUAGE(1, "Switch language");

    companion object {
        fun fromId(id: Int): SpaceSlideAction = entries.firstOrNull { it.id == id } ?: CURSOR
    }
}

enum class BackspaceMode(val id: Int, val label: String) {
    CHAR_DELETE(0, "Delete + swipe word"),
    CURSOR_SLIDE(1, "Swipe arrows"),
    WORD_DELETE(2, "Word delete");

    companion object {
        fun fromId(id: Int): BackspaceMode = entries.firstOrNull { it.id == id } ?: CHAR_DELETE
    }
}

enum class PhysicalRemap(val id: Int, val label: String) {
    NONE(0, "Off"),
    DVORAK(1, "Dvorak"),
    COLEMAK(2, "Colemak"),
    QWERTZ(3, "QWERTZ");

    companion object {
        fun fromId(id: Int): PhysicalRemap = entries.firstOrNull { it.id == id } ?: NONE
    }
}

data class KeyboardSettings(
    // Active theme & style
    val palette: ThemePalette = ThemePalette.O_DARK_TEAL,
    val style: KeyboardStyle = KeyboardStyle.OUTLINED,
    val opacityPercent: Int = 100,
    val wallpaperUri: String? = null,
    val wallpaperDimPercent: Int = 45,

    // Geometry & sizing
    val rowHeightDp: Int = 52,
    val widthPercent: Int = 100,
    val horizontalOffsetPx: Int = 0,
    val bottomMarginDp: Int = 4,
    val suggestionBarHeightDp: Int = 40,
    val keyGapHDp: Int = 4,
    val keyGapVDp: Int = 6,
    val outerPaddingDp: Int = 4,
    val cornerRadiusDp: Float = 7f,
    val mainFontSizeSp: Float = 19f,
    val subFontSizeSp: Float = 10f,
    val boldText: Boolean = false,
    val showSubLabels: Boolean = true,
    val allCapsLabels: Boolean = false,
    val showSpaceLang: Boolean = true,
    val longSpaceBar: Boolean = false,
    val shiftAtBottom: Boolean = false,
    val floatingMode: Boolean = false,
    val splitMode: Boolean = false,
    val splitGapDp: Int = 48,
    val showTopBar: Boolean = true,

    // Layouts & languages
    val activeLayoutId: String = "en_qwerty",
    val enabledLayoutIds: List<String> = listOf("en_qwerty", "hi_devanagari", "en_dev_fn", "en_4d_compact"),

    // Prediction & typing behavior
    val predictionEnabled: Boolean = true,
    val autoCorrectEnabled: Boolean = true,
    val autoCorrectExceptDigits: Boolean = true,
    val autoCorrectExceptUppercase: Boolean = true,
    val backspaceUndoCorrection: Boolean = true,
    val autoCapEnabled: Boolean = true,
    val autoSaveNewWords: Boolean = true,
    val nextWordPrediction: Boolean = true,
    val vowelOptional: Boolean = false,
    val guessMissingLetters: Boolean = true,
    val formatPunctuation: Boolean = true,
    val insertSpaceAfterPick: Boolean = true,
    val insertSpaceAfterSwipe: Boolean = true,
    val insertSpaceBeforeSwipe: Boolean = false,
    val doubleSpaceSubstitution: String = ". ",
    val enterAsSendInIm: Boolean = true,
    val predictInPasswords: Boolean = false,
    val inlineCalcEnabled: Boolean = true,

    // Gestures, touch & feedback
    val swipeTypingEnabled: Boolean = true,
    val gestureSensitivityPercent: Int = 55,
    val slidableModifiers: Boolean = true,
    val longPressAltEnabled: Boolean = true,
    val longPressLockEnabled: Boolean = true,
    val longPressDelayMs: Int = 340,
    val repeatDelayMs: Int = 55,
    val popupPreviewEnabled: Boolean = true,
    val spaceSlideAction: SpaceSlideAction = SpaceSlideAction.CURSOR,
    val backspaceMode: BackspaceMode = BackspaceMode.CHAR_DELETE,
    val vibrationPercent: Int = 35,
    val soundPercent: Int = 20,

    // Clipboard & emoji
    val clipboardHistorySize: Int = 12,
    val clipboardEnabled: Boolean = true,

    // Physical keyboard
    val volumeCursorEnabled: Boolean = true,
    val stickyModifiersEnabled: Boolean = false,
    val shiftSpaceToggleOsk: Boolean = true,
    val shiftBackspaceSwitchLang: Boolean = true,
    val physicalRemap: PhysicalRemap = PhysicalRemap.NONE,
)
