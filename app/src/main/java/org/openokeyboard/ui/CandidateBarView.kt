package org.openokeyboard.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import org.openokeyboard.dict.Suggestion
import org.openokeyboard.input.CalcSuggestion
import org.openokeyboard.prefs.KeyboardSettings
import kotlin.math.abs

/**
 * Multiling O-style candidate & quick-action bar:
 * - Idle: Search, ?, !, :, ;, '...', "...", (...), {...}
 * - Single char / number: inline wrapper, circled, currency, percent & edit actions
 * - Typing words: bold highlighted correction + suggestions + subtle expand button
 * - Live math: highlighted inline result chip (e.g., = 14)
 * - Swipe down on bar (or tap expand) opens the expanded Transform/Wrapper matrix
 */
class CandidateBarView(context: Context) : LinearLayout(context) {

    interface Listener {
        fun onSuggestionClick(word: String)
        fun onSuggestionLongClick(word: String)
        fun onCalcClick(suggestion: CalcSuggestion)
        fun onToolbarAction(token: String)
        fun onInsertQuickText(text: String)
        fun onOpenToolMenu()
        fun onExpandCandidates()
    }

    var listener: Listener? = null

    private val density = resources.displayMetrics.density
    private val scrollView: HorizontalScrollView
    private val itemsContainer: LinearLayout
    private val expandBtn: TextView
    private var settings: KeyboardSettings = KeyboardSettings()
    private var touchDownY = 0f
    private var touchDownX = 0f

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL

        scrollView = HorizontalScrollView(context).apply {
            isHorizontalScrollBarEnabled = false
            isFillViewport = true
        }
        itemsContainer = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        scrollView.addView(itemsContainer, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT))
        addView(scrollView, LayoutParams(0, LayoutParams.MATCH_PARENT, 1f))

        expandBtn = TextView(context).apply {
            text = "▾"
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setPadding((6 * density).toInt(), 0, (7 * density).toInt(), 0)
            setOnClickListener { listener?.onExpandCandidates() }
            setOnLongClickListener {
                listener?.onOpenToolMenu()
                true
            }
        }
        addView(expandBtn, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT))
    }

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                touchDownX = ev.rawX
                touchDownY = ev.rawY
            }
            MotionEvent.ACTION_MOVE -> {
                val dy = ev.rawY - touchDownY
                val dx = ev.rawX - touchDownX
                if (dy > 20f * density && abs(dy) > abs(dx) * 1.2f) {
                    listener?.onExpandCandidates()
                    return true
                }
            }
        }
        return super.onInterceptTouchEvent(ev)
    }

    fun applySettings(newSettings: KeyboardSettings) {
        settings = newSettings
        setBackgroundColor(newSettings.palette.suggestionBar)
        expandBtn.setTextColor(newSettings.palette.resolvedSubText1())
        minimumHeight = (newSettings.suggestionBarHeightDp * density).toInt()
        layoutParams = layoutParams?.apply {
            height = (newSettings.suggestionBarHeightDp * density).toInt()
        }
    }

    /**
     * Idle bar matching Multiling O's top strip:
     * Search, ?, !, :, ;, '...', "...", (...), {...}
     */
    fun showToolbar() {
        itemsContainer.removeAllViews()
        scrollView.scrollTo(0, 0)
        val fg = settings.palette.resolvedSuggestionBarText()
        val items = listOf(
            QuickItem.Icon("SEARCH"),
            QuickItem.Text("?", "?"),
            QuickItem.Text("!", "!"),
            QuickItem.Text(":", ":"),
            QuickItem.Text(";", ";"),
            QuickItem.Wrap("'…'", "WRAP:''"),
            QuickItem.Wrap("\"…\"", "WRAP:\"\""),
            QuickItem.Wrap("(…)", "WRAP:()"),
            QuickItem.Wrap("{…}", "WRAP:{}"),
        )
        for (item in items) {
            when (item) {
                is QuickItem.Icon -> {
                    val v = VectorBarIcon(context, item.token, fg).apply {
                        setOnClickListener { listener?.onToolbarAction(item.token) }
                        setOnLongClickListener {
                            listener?.onOpenToolMenu()
                            true
                        }
                    }
                    itemsContainer.addView(v, LayoutParams(0, LayoutParams.MATCH_PARENT, 1f).apply {
                        minimumWidth = (36 * density).toInt()
                    })
                }
                is QuickItem.Text -> {
                    val tv = makeActionView(item.label, fg) {
                        listener?.onInsertQuickText(item.text)
                    }
                    itemsContainer.addView(tv, LayoutParams(0, LayoutParams.MATCH_PARENT, 1f).apply {
                        minimumWidth = (34 * density).toInt()
                    })
                }
                is QuickItem.Wrap -> {
                    val tv = makeActionView(item.label, fg) {
                        listener?.onToolbarAction(item.token)
                    }
                    itemsContainer.addView(tv, LayoutParams(0, LayoutParams.MATCH_PARENT, 1.15f).apply {
                        minimumWidth = (42 * density).toInt()
                    })
                }
            }
        }
    }

    fun showSuggestions(
        suggestions: List<Suggestion>,
        calc: CalcSuggestion? = null,
        extraChips: List<String> = emptyList(),
        activeToken: String = "",
        isNumberToken: Boolean = false,
    ) {
        itemsContainer.removeAllViews()
        scrollView.scrollTo(0, 0)
        val p = settings.palette
        val fg = p.resolvedSuggestionBarText()

        // Inline calculator / unit conversion pill
        if (calc != null) {
            val chip = TextView(context).apply {
                text = calc.display
                gravity = Gravity.CENTER
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(0xFF1A2226.toInt())
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                setPadding((12 * density).toInt(), (4 * density).toInt(), (12 * density).toInt(), (4 * density).toInt())
                background = GradientDrawable().apply {
                    setColor(p.highlight)
                    cornerRadius = 10f * density
                }
                setOnClickListener { listener?.onCalcClick(calc) }
            }
            val lp = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                setMargins((6 * density).toInt(), 0, (6 * density).toInt(), 0)
            }
            itemsContainer.addView(chip, lp)
        }

        // Number-specific quick chips matching Multiling O (e.g. 123, $123, 123%, Search, Check, Copy, Cut)
        if (isNumberToken && activeToken.isNotEmpty()) {
            addTextChip(activeToken, fg, isBold = false) { listener?.onExpandCandidates() }
            addTextChip("\$$activeToken", fg) { listener?.onInsertQuickText("REPLACE:\$$activeToken") }
            addTextChip("$activeToken%", fg) { listener?.onInsertQuickText("REPLACE:$activeToken%") }
            addIconChip("SEARCH", fg)
            addIconChip("CHECK", fg)
            addIconChip("COPY", fg)
            addIconChip("CUT", fg)
            addTextChip("[$activeToken]", fg) { listener?.onInsertQuickText("REPLACE:[$activeToken]") }
            return
        }

        // Single-letter quick chips matching Multiling O (e.g. h, (h), ⓗ, Ⓗ, Search, Check, Copy, Cut, [h])
        if (activeToken.length == 1 && activeToken[0].isLetter() && calc == null) {
            val ch = activeToken[0]
            val lower = ch.lowercaseChar()
            val circledLower = if (lower in 'a'..'z') (0x24D0 + (lower - 'a')).toChar().toString() else activeToken
            val circledUpper = if (lower in 'a'..'z') (0x24B6 + (lower - 'a')).toChar().toString() else activeToken.uppercase()
            addTextChip(activeToken, fg) { listener?.onExpandCandidates() }
            addTextChip("($activeToken)", fg) { listener?.onInsertQuickText("REPLACE:($activeToken)") }
            addTextChip(circledLower, fg) { listener?.onInsertQuickText("REPLACE:$circledLower") }
            addTextChip(circledUpper, fg) { listener?.onInsertQuickText("REPLACE:$circledUpper") }
            addIconChip("SEARCH", fg)
            addIconChip("CHECK", fg)
            addIconChip("COPY", fg)
            addIconChip("CUT", fg)
            addTextChip("[$activeToken]", fg) { listener?.onInsertQuickText("REPLACE:[$activeToken]") }
            for (sug in suggestions.take(4)) {
                addDivider()
                addSuggestionChip(sug)
            }
            return
        }

        if (suggestions.isEmpty() && extraChips.isEmpty() && calc == null) {
            showToolbar()
            return
        }

        for (sug in suggestions) {
            addSuggestionChip(sug)
            addDivider()
        }

        for (chipText in extraChips) {
            val tv = TextView(context).apply {
                text = chipText
                gravity = Gravity.CENTER
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                setTextColor(p.resolvedSubText1())
                setPadding((11 * density).toInt(), 0, (11 * density).toInt(), 0)
                setOnClickListener { listener?.onSuggestionClick(chipText) }
            }
            itemsContainer.addView(tv, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT))
            addDivider()
        }
    }

    private fun addSuggestionChip(sug: Suggestion) {
        val tv = TextView(context).apply {
            text = sug.word
            gravity = Gravity.CENTER
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            val isHl = sug.isCorrection
            typeface = if (isHl) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            setTextColor(
                if (isHl) settings.palette.resolvedSuggestionHighlight()
                else settings.palette.resolvedSuggestionBarText(),
            )
            setPadding((12 * density).toInt(), 0, (12 * density).toInt(), 0)
            setOnClickListener { listener?.onSuggestionClick(sug.word) }
            setOnLongClickListener {
                listener?.onSuggestionLongClick(sug.word)
                true
            }
        }
        itemsContainer.addView(tv, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT))
    }

    private fun addTextChip(label: String, color: Int, isBold: Boolean = false, onClick: () -> Unit) {
        val tv = makeActionView(label, color, onClick).apply {
            if (isBold) typeface = Typeface.DEFAULT_BOLD
            setPadding((10 * density).toInt(), 0, (10 * density).toInt(), 0)
        }
        itemsContainer.addView(tv, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT))
    }

    private fun addIconChip(token: String, color: Int) {
        val v = VectorBarIcon(context, token, color).apply {
            setOnClickListener { listener?.onToolbarAction(token) }
        }
        itemsContainer.addView(v, LayoutParams((38 * density).toInt(), LayoutParams.MATCH_PARENT))
    }

    private fun makeActionView(label: String, color: Int, onClick: () -> Unit): TextView =
        TextView(context).apply {
            text = label
            gravity = Gravity.CENTER
            maxLines = 1
            setTextColor(color)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setPadding((6 * density).toInt(), 0, (6 * density).toInt(), 0)
            setOnClickListener { onClick() }
        }

    private fun addDivider() {
        val v = View(context).apply { setBackgroundColor(0x1FFFFFFF) }
        itemsContainer.addView(v, LayoutParams(1, (18 * density).toInt()))
    }

    private sealed interface QuickItem {
        data class Icon(val token: String) : QuickItem
        data class Text(val label: String, val text: String) : QuickItem
        data class Wrap(val label: String, val token: String) : QuickItem
    }

    private class VectorBarIcon(
        context: Context,
        private val token: String,
        color: Int,
    ) : View(context) {
        private val density = resources.displayMetrics.density
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.STROKE
            strokeWidth = 1.6f * density
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val cx = width / 2f
            val cy = height / 2f
            val s = 7.2f * density
            when (token) {
                "SEARCH" -> {
                    canvas.drawCircle(cx - s * 0.15f, cy - s * 0.15f, s * 0.62f, paint)
                    canvas.drawLine(cx + s * 0.3f, cy + s * 0.3f, cx + s * 0.88f, cy + s * 0.88f, paint)
                }
                "CHECK" -> {
                    canvas.drawLine(cx - s * 0.7f, cy + s * 0.05f, cx - s * 0.18f, cy + s * 0.62f, paint)
                    canvas.drawLine(cx - s * 0.18f, cy + s * 0.62f, cx + s * 0.78f, cy - s * 0.55f, paint)
                }
                "COPY" -> {
                    canvas.drawRect(RectF(cx - s * 0.6f, cy - s * 0.35f, cx + s * 0.25f, cy + s * 0.65f), paint)
                    canvas.drawLine(cx - s * 0.25f, cy - s * 0.65f, cx + s * 0.6f, cy - s * 0.65f, paint)
                    canvas.drawLine(cx + s * 0.6f, cy - s * 0.65f, cx + s * 0.6f, cy + s * 0.35f, paint)
                }
                "CUT" -> {
                    canvas.drawCircle(cx - s * 0.42f, cy + s * 0.48f, s * 0.24f, paint)
                    canvas.drawCircle(cx + s * 0.42f, cy + s * 0.48f, s * 0.24f, paint)
                    canvas.drawLine(cx - s * 0.25f, cy + s * 0.28f, cx + s * 0.48f, cy - s * 0.68f, paint)
                    canvas.drawLine(cx + s * 0.25f, cy + s * 0.28f, cx - s * 0.48f, cy - s * 0.68f, paint)
                }
            }
        }
    }
}
