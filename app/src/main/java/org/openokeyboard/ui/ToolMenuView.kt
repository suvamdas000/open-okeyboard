package org.openokeyboard.ui

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.TextView
import org.openokeyboard.prefs.KeyboardSettings

/**
 * Multiling O Keyboard's signature 4×5 (20-tile) Tool Grid inside the keyboard.
 */
class ToolMenuView(context: Context) : LinearLayout(context) {

    interface Listener {
        fun onToolSelected(action: String)
        fun onClose()
    }

    var listener: Listener? = null

    private val density = resources.displayMetrics.density
    private val grid: GridLayout

    init {
        orientation = VERTICAL
        grid = GridLayout(context).apply {
            columnCount = 5
            rowCount = 4
            setPadding((6 * density).toInt(), (6 * density).toInt(), (6 * density).toInt(), (6 * density).toInt())
        }
        addView(grid, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
    }

    fun applyData(settings: KeyboardSettings) {
        val p = settings.palette
        setBackgroundColor(p.background)
        grid.removeAllViews()

        val tiles = listOf(
            "SETTINGS" to "⚙\nSettings",
            "THEMES" to "🎨\nTheme",
            "SIZE" to "⤢\nSize|Pos",
            "FLOAT" to if (settings.floatingMode) "▣\nDock" else "❏\nFloat",
            "SPLIT" to if (settings.splitMode) "↔\nMerge" else "⇆\nSplit",
            "LANGS" to "🌐\nLangs",
            "LAYOUTS" to "⌨\nLayouts",
            "EMOJI" to "☺\nEmoji",
            "CLIPBOARD" to "📋\nClip",
            "TRANSFORM" to "Fx\nTricks",
            "EDIT" to "←↑→\nEdit",
            "123" to "123\nNumpad",
            "FN" to "Fn\nTermux",
            "PREDICT" to if (settings.predictionEnabled) "✓\nPredict" else "○\nPredict",
            "AUTOCORRECT" to if (settings.autoCorrectEnabled) "✓\nAutoCor" else "○\nAutoCor",
            "SWIPE" to if (settings.swipeTypingEnabled) "✓\nSwipe" else "○\nSwipe",
            "VOICE" to "🎤\nVoice",
            "IME_PICKER" to "⊞\nSwitch",
            "HIDE" to "⌄\nHide",
            "CLOSE" to "ABC\nBack",
        )

        val availW = if (width > 0) width else resources.displayMetrics.widthPixels
        val cellW = (availW - (22 * density).toInt()) / 5
        val cellH = (settings.rowHeightDp * density).toInt().coerceAtLeast((48 * density).toInt())

        for ((action, label) in tiles) {
            val isBack = action == "CLOSE"
            val isOn = (action == "PREDICT" && settings.predictionEnabled) ||
                (action == "AUTOCORRECT" && settings.autoCorrectEnabled) ||
                (action == "SWIPE" && settings.swipeTypingEnabled) ||
                (action == "FLOAT" && settings.floatingMode) ||
                (action == "SPLIT" && settings.splitMode)

            val tv = TextView(context).apply {
                text = label
                gravity = Gravity.CENTER
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                setTextColor(if (isBack) p.popupText else p.text1)
                background = GradientDrawable().apply {
                    setColor(
                        when {
                            isBack -> p.highlight
                            isOn -> p.spaceBar
                            else -> p.key1
                        },
                    )
                    cornerRadius = settings.cornerRadiusDp * density
                    setStroke(1, if (isOn) p.highlight else (0x22FFFFFF))
                }
                setOnClickListener {
                    if (action == "CLOSE") listener?.onClose() else listener?.onToolSelected(action)
                }
            }
            val lp = GridLayout.LayoutParams().apply {
                width = cellW.coerceAtLeast((52 * density).toInt())
                height = cellH
                setMargins((3 * density).toInt(), (3 * density).toInt(), (3 * density).toInt(), (3 * density).toInt())
            }
            grid.addView(tv, lp)
        }
    }
}
