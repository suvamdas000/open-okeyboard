package org.openokeyboard.ui

import android.app.AlertDialog
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.IBinder
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import org.openokeyboard.theme.KeyboardStyle
import org.openokeyboard.theme.ThemePalette

/**
 * Compact floating Material Theme Picker dialog with live Canvas mini-keyboard previews,
 * matching Multiling O Keyboard's Theme dialog (Title + mini keyboards + More... / Cancel).
 */
object ThemePickerDialog {

    fun show(
        context: Context,
        windowToken: IBinder,
        presets: List<Pair<String, ThemePalette>>,
        onSelectPreset: (ThemePalette, KeyboardStyle) -> Unit,
        onOpenMore: () -> Unit,
    ) {
        val d = context.resources.displayMetrics.density
        val dialogBg = 0xFFFDF2EE.toInt()
        val accentText = 0xFF7D4B3A.toInt()

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                setColor(dialogBg)
                cornerRadius = 24f * d
            }
            setPadding((18 * d).toInt(), (18 * d).toInt(), (18 * d).toInt(), (12 * d).toInt())
        }

        val title = TextView(context).apply {
            text = "Theme"
            setTextColor(0xFF1F1A18.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding((4 * d).toInt(), 0, 0, (12 * d).toInt())
        }
        root.addView(title)

        val scroll = ScrollView(context).apply {
            isVerticalScrollBarEnabled = false
        }
        val list = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
        }
        scroll.addView(list)
        root.addView(
            scroll,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                (340 * d).toInt(),
            ),
        )

        val dialog = AlertDialog.Builder(context)
            .setView(root)
            .create()

        for ((name, palette) in presets) {
            val isMinimal = name.startsWith("O-Slate")
            val suggestedStyle = when {
                isMinimal -> KeyboardStyle.MINIMAL
                name.startsWith("O-Light") -> KeyboardStyle.RAISED_3D
                name.startsWith("AMOLED") -> KeyboardStyle.OUTLINED
                else -> KeyboardStyle.FLAT
            }
            val card = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(0, 0, 0, (12 * d).toInt())
                setOnClickListener {
                    onSelectPreset(palette, suggestedStyle)
                    dialog.dismiss()
                }
            }
            val preview = MiniKeyboardPreviewView(context, palette, suggestedStyle)
            card.addView(
                preview,
                LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, (128 * d).toInt()),
            )
            list.addView(card)
        }

        val footer = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding((4 * d).toInt(), (8 * d).toInt(), (4 * d).toInt(), 0)
        }
        val moreBtn = TextView(context).apply {
            text = "More…"
            setTextColor(accentText)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding((8 * d).toInt(), (10 * d).toInt(), (12 * d).toInt(), (10 * d).toInt())
            setOnClickListener {
                dialog.dismiss()
                onOpenMore()
            }
        }
        val spacer = View(context)
        val cancelBtn = TextView(context).apply {
            text = "Cancel"
            setTextColor(accentText)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding((12 * d).toInt(), (10 * d).toInt(), (8 * d).toInt(), (10 * d).toInt())
            setOnClickListener { dialog.dismiss() }
        }
        footer.addView(moreBtn)
        footer.addView(spacer, LinearLayout.LayoutParams(0, 1, 1f))
        footer.addView(cancelBtn)
        root.addView(footer)

        dialog.window?.let { win ->
            win.setBackgroundDrawableResource(android.R.color.transparent)
            val lp = win.attributes
            lp.token = windowToken
            lp.type = WindowManager.LayoutParams.TYPE_APPLICATION_ATTACHED_DIALOG
            win.attributes = lp
            win.addFlags(WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM)
        }
        dialog.show()
    }

    private class MiniKeyboardPreviewView(
        context: Context,
        private val palette: ThemePalette,
        private val style: KeyboardStyle,
    ) : View(context) {

        private val d = resources.displayMetrics.density
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 0.8f * d
        }
        private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            textSize = 7.5f * d
        }
        private val rect = RectF()

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 0f || h <= 0f) return

            // Background
            paint.color = (0xFF000000.toInt() or (palette.background and 0x00FFFFFF))
            canvas.drawRect(0f, 0f, w, h, paint)

            // Suggestion bar
            val barH = h * 0.16f
            paint.color = palette.suggestionBar
            canvas.drawRect(0f, 0f, w, barH, paint)
            val barSymbols = listOf("🔍", "?", "!", ":", ";", "…", "✓")
            textPaint.color = palette.resolvedSuggestionBarText()
            textPaint.textSize = 7f * d
            val bStep = w / barSymbols.size
            val bY = barH / 2f - (textPaint.descent() + textPaint.ascent()) / 2f
            barSymbols.forEachIndexed { i, sym ->
                canvas.drawText(sym, bStep * i + bStep / 2f, bY, textPaint)
            }

            // 5 compact rows
            val rows = listOf(
                listOf("1", "⊕", "↕", "✂", "6"),
                listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p"),
                listOf("a", "s", "d", "f", "g", "h", "j", "k", "l"),
                listOf("⇧", "z", "x", "c", "v", "b", "n", "m", "⌫"),
                listOf("⚙", ",", " ", ".", "⏎"),
            )
            val pad = 4f * d
            val gap = 2f * d
            val bodyTop = barH + pad
            val rowH = ((h - bodyTop - pad) - gap * (rows.size - 1)) / rows.size
            val corner = if (style == KeyboardStyle.MINIMAL || style == KeyboardStyle.PILL) rowH * 0.45f else 3f * d

            rows.forEachIndexed { rIdx, keys ->
                val y = bodyTop + rIdx * (rowH + gap)
                val weights = keys.map {
                    when {
                        rIdx == 4 && it == " " -> 3f
                        rIdx == 3 && (it == "⇧" || it == "⌫") -> 1.3f
                        else -> 1f
                    }
                }
                val totalW = weights.sum()
                val unitW = (w - pad * 2) / totalW
                var x = pad
                keys.forEachIndexed { kIdx, label ->
                    val kw = unitW * weights[kIdx]
                    rect.set(x + gap * 0.5f, y, x + kw - gap * 0.5f, y + rowH)
                    val isSpace = rIdx == 4 && label == " "
                    val isFunc = label in setOf("⇧", "⌫", "⚙", ",", ".", "⏎") || rIdx == 0
                    if (style != KeyboardStyle.MINIMAL || isSpace) {
                        paint.color = when {
                            isSpace -> palette.spaceBar
                            isFunc -> palette.key2
                            else -> palette.key1
                        }
                        canvas.drawRoundRect(rect, corner, corner, paint)
                        if (style == KeyboardStyle.OUTLINED || style == KeyboardStyle.HIGH_CONTRAST) {
                            strokePaint.color = if (style == KeyboardStyle.HIGH_CONTRAST) palette.text1 else 0x33FFFFFF
                            canvas.drawRoundRect(rect, corner, corner, strokePaint)
                        }
                    }
                    textPaint.color = when {
                        isSpace -> palette.resolvedSpaceBarText()
                        isFunc -> palette.resolvedText2()
                        else -> palette.text1
                    }
                    textPaint.textSize = (if (rIdx == 0) 6f else 7.5f) * d
                    val ty = rect.centerY() - (textPaint.descent() + textPaint.ascent()) / 2f
                    canvas.drawText(if (isSpace) "English" else label, rect.centerX(), ty, textPaint)
                    x += kw
                }
            }
        }
    }
}
