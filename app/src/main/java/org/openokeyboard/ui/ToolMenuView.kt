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
 * Multiling O Keyboard's borderless 4×5 Tool Overlay Grid (matches original video frame_048):
 * Row 0: About       Settings   Autotext    Theme
 * Row 1: Transform   Fn         ◀ ▲ ▶       Restart
 * Row 2: Emoji       123        Clipboard   Fullscreen
 * Row 3: Autocorrect Predict    Font        Languages…
 * Row 4: [ABC Pill]  🎤         🔍          ⌨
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
            columnCount = 4
            rowCount = 5
            setPadding((6 * density).toInt(), (4 * density).toInt(), (6 * density).toInt(), (4 * density).toInt())
        }
        addView(grid, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
    }

    fun applyData(settings: KeyboardSettings) {
        val p = settings.palette
        setBackgroundColor(p.background)
        grid.removeAllViews()

        val tiles = listOf(
            "ABOUT" to "About",
            "SETTINGS" to "Settings",
            "AUTOTEXT" to "Autotext",
            "THEMES" to "Theme",
            "TRANSFORM" to "Transform",
            "FN" to "Fn",
            "EDIT" to "◀ ▲ ▶",
            "RESTART" to "Restart",
            "EMOJI" to "Emoji ☺",
            "123" to "123",
            "CLIPBOARD" to "Clipboard",
            "SIZE" to if (settings.floatingMode) "Dock" else "Size / Float",
            "AUTOCORRECT" to if (settings.autoCorrectEnabled) "Autocorrect •" else "Autocorrect",
            "PREDICT" to if (settings.predictionEnabled) "Predict •" else "Predict",
            "FONT" to "Font",
            "LANGS" to "Languages…",
            "CLOSE" to "ABC",
            "VOICE" to "🎤",
            "SEARCH" to "🔍",
            "IME_PICKER" to "⌨",
        )

        val availW = if (width > 0) width else resources.displayMetrics.widthPixels
        val cellW = ((availW - (16 * density).toInt()) / 4).coerceAtLeast((64 * density).toInt())
        val availH = if (height > 0) height else (settings.rowHeightDp * 5 * density).toInt()
        val cellH = ((availH - (16 * density).toInt()) / 5).coerceAtLeast((40 * density).toInt())

        for ((action, label) in tiles) {
            val isClose = action == "CLOSE"
            val isIconRow = action in setOf("VOICE", "SEARCH", "IME_PICKER")
            val isToggleOn = (action == "PREDICT" && settings.predictionEnabled) ||
                (action == "AUTOCORRECT" && settings.autoCorrectEnabled)

            val tv = TextView(context).apply {
                text = label
                gravity = Gravity.CENTER
                setTextSize(TypedValue.COMPLEX_UNIT_SP, if (isIconRow) 18f else 12.5f)
                setTextColor(
                    when {
                        isClose -> p.resolvedSpaceBarText()
                        isToggleOn -> p.highlight
                        else -> p.resolvedText2()
                    },
                )
                if (isClose) {
                    background = GradientDrawable().apply {
                        setColor(p.spaceBar)
                        cornerRadius = settings.cornerRadiusDp.coerceAtLeast(10f) * density
                    }
                }
                setOnClickListener {
                    if (isClose) listener?.onClose() else listener?.onToolSelected(action)
                }
            }
            val lp = GridLayout.LayoutParams().apply {
                width = cellW
                height = cellH
                if (isClose) {
                    setMargins((6 * density).toInt(), (4 * density).toInt(), (6 * density).toInt(), (4 * density).toInt())
                }
            }
            grid.addView(tv, lp)
        }
    }
}
