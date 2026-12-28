package org.openokeyboard.ui

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import org.openokeyboard.input.TextTransformMode
import org.openokeyboard.input.TextTransforms
import org.openokeyboard.prefs.KeyboardSettings

/**
 * Multiling O-style expanded candidate / wrapper / text-transform matrix.
 * Replaces the keyboard area when the candidate bar is expanded or Transform is tapped,
 * with a clean bottom bar: [Lock]  <  [  ...  ]  >  [Del]  [Enter].
 */
class TransformPanelView(context: Context) : LinearLayout(context) {

    interface Listener {
        fun onApplyTransform(mode: TextTransformMode)
        fun onCommitTransformed(text: String, replaceActiveLength: Int)
        fun onWrapActive(open: String, close: String)
        fun onActionToken(token: String)
        fun onClose()
    }

    var listener: Listener? = null

    private val density = resources.displayMetrics.density
    private val scroll: ScrollView
    private val grid: GridLayout
    private val bottomBar: LinearLayout
    private var settings = KeyboardSettings()
    private var activeMode = TextTransformMode.NONE
    private var activeText = ""
    private var replaceLen = 0

    init {
        orientation = VERTICAL
        scroll = ScrollView(context).apply { isVerticalScrollBarEnabled = false }
        grid = GridLayout(context).apply {
            columnCount = 5
            setPadding((4 * density).toInt(), (4 * density).toInt(), (4 * density).toInt(), (2 * density).toInt())
        }
        scroll.addView(grid, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        addView(scroll, LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f))

        bottomBar = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding((6 * density).toInt(), (4 * density).toInt(), (6 * density).toInt(), (6 * density).toInt())
        }
        addView(bottomBar, LayoutParams(LayoutParams.MATCH_PARENT, (46 * density).toInt()))
    }

    fun applyData(
        newSettings: KeyboardSettings,
        liveMode: TextTransformMode,
        targetText: String = "",
        targetReplaceLen: Int = 0,
    ) {
        settings = newSettings
        activeMode = liveMode
        activeText = targetText
        replaceLen = targetReplaceLen

        val p = settings.palette
        setBackgroundColor(p.background)
        rebuildGrid(p.text1, p.resolvedText2(), p.highlight, p.popupText)
        rebuildBottomBar()
    }

    private fun rebuildGrid(fg: Int, fg2: Int, highlight: Int, onHighlight: Int) {
        grid.removeAllViews()
        val availW = if (width > 0) width else resources.displayMetrics.widthPixels
        val cellW = ((availW - (12 * density).toInt()) / 5).coerceAtLeast((54 * density).toInt())
        val cellH = (44 * density).toInt()

        fun addCell(label: String, textColor: Int = fg, selected: Boolean = false, onClick: () -> Unit) {
            val tv = TextView(context).apply {
                text = label
                gravity = Gravity.CENTER
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                setTextColor(if (selected) onHighlight else textColor)
                setPadding((4 * density).toInt(), 0, (4 * density).toInt(), 0)
                if (selected) {
                    background = GradientDrawable().apply {
                        setColor(highlight)
                        cornerRadius = 8f * density
                    }
                }
                setOnClickListener { onClick() }
            }
            val lp = GridLayout.LayoutParams().apply {
                width = cellW
                height = cellH
                setMargins(0, 0, 0, 0)
            }
            grid.addView(tv, lp)
        }

        // Row 0: Quick edit actions
        addCell("⚙", fg2) { listener?.onActionToken("TOOL") }
        addCell("🔍", fg2) { listener?.onActionToken("SEARCH") }
        addCell("✓", fg2) { listener?.onActionToken("CHECK") }
        addCell("📋", fg2) { listener?.onActionToken("COPY") }
        addCell("✂", fg2) { listener?.onActionToken("CUT") }

        val sample = activeText
        if (sample.isNotEmpty()) {
            val wrappers = listOf(
                "[" to "]", "'" to "'", "\"" to "\"", "(" to ")", "{" to "}",
                "<" to ">", "«" to "»", "《" to "》", "「" to "」", "『" to "』",
            )
            for ((o, c) in wrappers) {
                addCell("$o$sample$c") { listener?.onCommitTransformed("$o$sample$c", replaceLen) }
            }

            // Number & chemical formula helpers (subscript/superscript, currency, percent)
            if (sample.any { it.isDigit() }) {
                if (sample.all { it.isDigit() || it == '.' || it == ',' }) {
                    addCell("\$$sample") { listener?.onCommitTransformed("\$$sample", replaceLen) }
                    addCell("$sample%") { listener?.onCommitTransformed("$sample%", replaceLen) }
                    addCell("$sample)") { listener?.onCommitTransformed("$sample)", replaceLen) }
                    addCell("$sample.") { listener?.onCommitTransformed("$sample.", replaceLen) }
                    val spaced = sample.toCharArray().joinToString(" ")
                    addCell(spaced) { listener?.onCommitTransformed(spaced, replaceLen) }
                }
                val sub = toSubscript(sample)
                val sup = toSuperscript(sample)
                if (sub != sample) addCell(sub) { listener?.onCommitTransformed(sub, replaceLen) }
                if (sup != sample) addCell(sup) { listener?.onCommitTransformed(sup, replaceLen) }
            }

            // Live transformed previews of the active word (skip NONE)
            for (mode in TextTransformMode.entries) {
                if (mode == TextTransformMode.NONE) continue
                val converted = TextTransforms.apply(sample, mode)
                addCell(converted, selected = mode == activeMode) {
                    listener?.onCommitTransformed(converted, replaceLen)
                }
            }
        } else {
            // Empty context: wrapper templates matching Multiling O (frame_075.png)
            val templates = listOf(
                "[" to "]", "'" to "'", "\"" to "\"", "(" to ")", "{" to "}",
                "<" to ">", "《" to "》", "「" to "」", "『" to "』", "«" to "»",
            )
            for ((o, c) in templates) {
                addCell("$o…$c") { listener?.onWrapActive(o, c) }
            }

            // Live typing style toggles
            for (mode in TextTransformMode.entries) {
                val isSelected = mode == activeMode && mode != TextTransformMode.NONE
                addCell(mode.previewLabel, selected = isSelected) {
                    listener?.onApplyTransform(mode)
                }
            }
        }
    }

    private fun rebuildBottomBar() {
        bottomBar.removeAllViews()
        val p = settings.palette
        val fg2 = p.resolvedText2()

        fun addBarBtn(label: String, weight: Float = 1f, isPill: Boolean = false, active: Boolean = false, onClick: () -> Unit) {
            val tv = TextView(context).apply {
                text = label
                gravity = Gravity.CENTER
                setTextSize(TypedValue.COMPLEX_UNIT_SP, if (isPill) 16f else 15f)
                setTextColor(if (active) p.popupText else if (isPill) p.resolvedSpaceBarText() else fg2)
                if (isPill || active) {
                    background = GradientDrawable().apply {
                        setColor(if (active) p.highlight else p.spaceBar)
                        cornerRadius = settings.cornerRadiusDp.coerceAtLeast(10f) * density
                    }
                }
                setOnClickListener { onClick() }
            }
            val lp = LayoutParams(0, LayoutParams.MATCH_PARENT, weight).apply {
                if (isPill) setMargins((6 * density).toInt(), (2 * density).toInt(), (6 * density).toInt(), (2 * density).toInt())
            }
            bottomBar.addView(tv, lp)
        }

        addBarBtn("🔒", weight = 1f, active = activeMode != TextTransformMode.NONE) {
            listener?.onApplyTransform(if (activeMode == TextTransformMode.NONE) TextTransformMode.UPPER else TextTransformMode.NONE)
        }
        addBarBtn("‹", weight = 0.9f) { listener?.onActionToken("LEFT") }
        addBarBtn("···", weight = 2.6f, isPill = true) { listener?.onClose() }
        addBarBtn("›", weight = 0.9f) { listener?.onActionToken("RIGHT") }
        addBarBtn("⌫", weight = 1f) { listener?.onActionToken("DEL") }
        addBarBtn("⏎", weight = 1f) { listener?.onActionToken("ENTER") }
    }

    private fun toSubscript(s: String): String = buildString {
        for (ch in s) {
            append(
                when (ch) {
                    '0' -> '₀'; '1' -> '₁'; '2' -> '₂'; '3' -> '₃'; '4' -> '₄'
                    '5' -> '₅'; '6' -> '₆'; '7' -> '₇'; '8' -> '₈'; '9' -> '₉'
                    '+' -> '₊'; '-' -> '₋'; '=' -> '₌'; '(' -> '₍'; ')' -> '₎'
                    else -> ch
                },
            )
        }
    }

    private fun toSuperscript(s: String): String = buildString {
        for (ch in s) {
            append(
                when (ch) {
                    '0' -> '⁰'; '1' -> '¹'; '2' -> '²'; '3' -> '³'; '4' -> '⁴'
                    '5' -> '⁵'; '6' -> '⁶'; '7' -> '⁷'; '8' -> '⁸'; '9' -> '⁹'
                    '+' -> '⁺'; '-' -> '⁻'; '=' -> '⁼'; '(' -> '⁽'; ')' -> '⁾'
                    else -> ch
                },
            )
        }
    }
}
