package org.openokeyboard.ui

import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import org.openokeyboard.dict.Suggestion
import org.openokeyboard.input.CalcSuggestion
import org.openokeyboard.prefs.KeyboardSettings

class CandidateBarView(context: Context) : LinearLayout(context) {

    interface Listener {
        fun onSuggestionClick(word: String)
        fun onSuggestionLongClick(word: String)
        fun onCalcClick(suggestion: CalcSuggestion)
        fun onToolbarAction(token: String)
        fun onOpenToolMenu()
    }

    var listener: Listener? = null

    private val density = resources.displayMetrics.density
    private val toolBtn: TextView
    private val scrollView: HorizontalScrollView
    private val itemsContainer: LinearLayout
    private var settings: KeyboardSettings = KeyboardSettings()

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL

        toolBtn = TextView(context).apply {
            text = "⚙"
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
            setPadding((10 * density).toInt(), 0, (10 * density).toInt(), 0)
            setOnClickListener { listener?.onOpenToolMenu() }
        }
        addView(toolBtn, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT))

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
    }

    fun applySettings(newSettings: KeyboardSettings) {
        settings = newSettings
        setBackgroundColor(newSettings.palette.suggestionBar)
        toolBtn.setTextColor(newSettings.palette.resolvedSuggestionBarText())
        minimumHeight = (newSettings.suggestionBarHeightDp * density).toInt()
        layoutParams = layoutParams?.apply {
            height = (newSettings.suggestionBarHeightDp * density).toInt()
        }
    }

    fun showToolbar() {
        itemsContainer.removeAllViews()
        val actions = listOf(
            "EMOJI" to "☺",
            "CLIPBOARD" to "📋",
            "TRANSFORM" to "Fx",
            "EDIT" to "←↑→",
            "UNDO" to "↶",
            "REDO" to "↷",
            "123" to "123",
            "LANG" to "🌐",
            "SIZE" to "⤢",
            "THEME" to "🎨",
            "HIDE" to "⌄",
        )
        for ((token, label) in actions) {
            val tv = TextView(context).apply {
                text = label
                gravity = Gravity.CENTER
                setTextColor(settings.palette.resolvedSuggestionBarText())
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                setPadding((12 * density).toInt(), 0, (12 * density).toInt(), 0)
                setOnClickListener { listener?.onToolbarAction(token) }
            }
            itemsContainer.addView(tv, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT))
        }
    }

    fun showSuggestions(
        suggestions: List<Suggestion>,
        calc: CalcSuggestion? = null,
        extraChips: List<String> = emptyList(),
    ) {
        itemsContainer.removeAllViews()
        scrollView.scrollTo(0, 0)

        if (calc != null) {
            val chip = TextView(context).apply {
                text = calc.display
                gravity = Gravity.CENTER
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(settings.palette.resolvedPopupText())
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                setPadding((12 * density).toInt(), (4 * density).toInt(), (12 * density).toInt(), (4 * density).toInt())
                background = GradientDrawable().apply {
                    setColor(settings.palette.highlight)
                    cornerRadius = 10f * density
                }
                setOnClickListener { listener?.onCalcClick(calc) }
            }
            val lp = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                setMargins((4 * density).toInt(), 0, (6 * density).toInt(), 0)
            }
            itemsContainer.addView(chip, lp)
        }

        if (suggestions.isEmpty() && extraChips.isEmpty() && calc == null) {
            showToolbar()
            return
        }

        for (sug in suggestions) {
            val tv = TextView(context).apply {
                text = sug.word
                gravity = Gravity.CENTER
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                val isHl = sug.isCorrection
                typeface = if (isHl) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                setTextColor(if (isHl) settings.palette.resolvedSuggestionHighlight() else settings.palette.resolvedSuggestionBarText())
                setPadding((12 * density).toInt(), 0, (12 * density).toInt(), 0)
                setOnClickListener { listener?.onSuggestionClick(sug.word) }
                setOnLongClickListener {
                    listener?.onSuggestionLongClick(sug.word)
                    true
                }
            }
            itemsContainer.addView(tv, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT))
            addDivider()
        }

        for (chipText in extraChips) {
            val tv = TextView(context).apply {
                text = chipText
                gravity = Gravity.CENTER
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                setTextColor(settings.palette.resolvedSubText1())
                setPadding((11 * density).toInt(), 0, (11 * density).toInt(), 0)
                setOnClickListener { listener?.onSuggestionClick(chipText) }
            }
            itemsContainer.addView(tv, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT))
            addDivider()
        }
    }

    private fun addDivider() {
        val v = View(context).apply {
            setBackgroundColor((0x22FFFFFF))
        }
        itemsContainer.addView(v, LayoutParams(1, (18 * density).toInt()))
    }
}
