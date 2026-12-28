package org.openokeyboard.ui

import android.app.AlertDialog
import android.content.Context
import android.graphics.Color
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import org.openokeyboard.theme.ThemeSettingsCodec

object ColorPickerDialog {

    fun show(
        context: Context,
        title: String,
        initialColor: Int,
        onSelected: (Int) -> Unit,
    ) {
        val pad = (16 * context.resources.displayMetrics.density).toInt()
        var current = initialColor
        var updatingFromText = false
        var updatingFromSlider = false

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }

        val swatch = View(context).apply {
            setBackgroundColor(current)
        }
        root.addView(swatch, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, (48 * context.resources.displayMetrics.density).toInt()))

        val hexInput = EditText(context).apply {
            setText(ThemeSettingsCodec.formatHex(current))
            hint = "#AARRGGBB"
        }
        root.addView(hexInput)

        val bars = mutableListOf<SeekBar>()
        val labels = listOf("Alpha", "Red", "Green", "Blue")
        val initialVals = listOf(Color.alpha(current), Color.red(current), Color.green(current), Color.blue(current))

        fun refreshSwatchAndHex() {
            swatch.setBackgroundColor(current)
            if (!updatingFromText) {
                updatingFromSlider = true
                hexInput.setText(ThemeSettingsCodec.formatHex(current))
                updatingFromSlider = false
            }
        }

        for (i in 0..3) {
            val tv = TextView(context).apply { text = "${labels[i]}: ${initialVals[i]}" }
            val sb = SeekBar(context).apply {
                max = 255
                progress = initialVals[i]
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                        tv.text = "${labels[i]}: $progress"
                        if (fromUser) {
                            current = Color.argb(bars[0].progress, bars[1].progress, bars[2].progress, bars[3].progress)
                            refreshSwatchAndHex()
                        }
                    }
                    override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                    override fun onStopTrackingTouch(seekBar: SeekBar?) {}
                })
            }
            bars += sb
            root.addView(tv)
            root.addView(sb)
        }

        hexInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                if (updatingFromSlider) return
                val parsed = ThemeSettingsCodec.parseHexColor(s?.toString() ?: return) ?: return
                updatingFromText = true
                current = parsed
                swatch.setBackgroundColor(current)
                bars[0].progress = Color.alpha(current)
                bars[1].progress = Color.red(current)
                bars[2].progress = Color.green(current)
                bars[3].progress = Color.blue(current)
                updatingFromText = false
            }
        })

        AlertDialog.Builder(context)
            .setTitle(title)
            .setView(root)
            .setPositiveButton("Apply") { _, _ -> onSelected(current) }
            .setNegativeButton("Cancel", null)
            .show()
    }
}
