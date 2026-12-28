package org.openokeyboard.ui

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import org.openokeyboard.input.TextTransformMode
import org.openokeyboard.prefs.KeyboardSettings

class TransformPanelView(context: Context) : LinearLayout(context) {

    interface Listener {
        fun onApplyTransform(mode: TextTransformMode)
        fun onClose()
    }

    var listener: Listener? = null

    private val density = resources.displayMetrics.density
    private val header: LinearLayout
    private val titleView: TextView
    private val closeBtn: TextView
    private val grid: GridLayout
    private var settings = KeyboardSettings()
    private var activeMode = TextTransformMode.NONE

    init {
        orientation = VERTICAL
        val hPad = (10 * density).toInt()
        header = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(hPad, (6 * density).toInt(), hPad, (6 * density).toInt())
        }
        titleView = TextView(context).apply {
            text = "Text Transform (Selection / Live Typing)"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        }
        header.addView(titleView, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        closeBtn = TextView(context).apply {
            text = "ABC"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setPadding(hPad, (4 * density).toInt(), hPad, (4 * density).toInt())
            setOnClickListener { listener?.onClose() }
        }
        header.addView(closeBtn)
        addView(header, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))

        val scroll = ScrollView(context)
        grid = GridLayout(context).apply {
            columnCount = 4
            setPadding((6 * density).toInt(), (6 * density).toInt(), (6 * density).toInt(), (6 * density).toInt())
        }
        scroll.addView(grid, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        addView(scroll, LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f))
    }

    fun applyData(newSettings: KeyboardSettings, liveMode: TextTransformMode) {
        settings = newSettings
        activeMode = liveMode
        val p = settings.palette
        setBackgroundColor(p.background)
        header.setBackgroundColor(p.suggestionBar)
        titleView.setTextColor(p.suggestionBarText)
        closeBtn.setTextColor(p.suggestionBarText)

        grid.removeAllViews()
        val cols = 4
        val availW = if (width > 0) width else resources.displayMetrics.widthPixels
        val cellW = (availW - (28 * density).toInt()) / cols
        val cellH = (44 * density).toInt()
        for (mode in TextTransformMode.entries) {
            val isSelected = mode == activeMode && mode != TextTransformMode.NONE
            val tv = TextView(context).apply {
                text = mode.previewLabel
                gravity = Gravity.CENTER
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                setTextColor(if (isSelected) p.popupText else p.text1)
                background = GradientDrawable().apply {
                    setColor(if (isSelected) p.highlight else p.key1)
                    cornerRadius = settings.cornerRadiusDp * density
                }
                setOnClickListener { listener?.onApplyTransform(mode) }
            }
            val lp = GridLayout.LayoutParams().apply {
                width = cellW.coerceAtLeast((64 * density).toInt())
                height = cellH
                setMargins((3 * density).toInt(), (3 * density).toInt(), (3 * density).toInt(), (3 * density).toInt())
            }
            grid.addView(tv, lp)
        }
    }
}
