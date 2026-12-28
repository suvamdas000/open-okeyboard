package org.openokeyboard.ui

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import org.openokeyboard.clipboard.ClipItem
import org.openokeyboard.prefs.KeyboardSettings

class ClipboardPanelView(context: Context) : LinearLayout(context) {

    interface Listener {
        fun onPasteClip(text: String)
        fun onTogglePin(text: String)
        fun onDeleteClip(text: String)
        fun onClearUnpinned()
        fun onClose()
    }

    var listener: Listener? = null

    private val density = resources.displayMetrics.density
    private val header: LinearLayout
    private val titleView: TextView
    private val clearBtn: TextView
    private val closeBtn: TextView
    private val listContainer: LinearLayout
    private var settings = KeyboardSettings()

    init {
        orientation = VERTICAL
        val hPad = (10 * density).toInt()
        header = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(hPad, (6 * density).toInt(), hPad, (6 * density).toInt())
        }
        titleView = TextView(context).apply {
            text = "Clipboard History"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
        }
        header.addView(titleView, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))

        clearBtn = TextView(context).apply {
            text = "Clear"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setPadding(hPad, (4 * density).toInt(), hPad, (4 * density).toInt())
            setOnClickListener { listener?.onClearUnpinned() }
        }
        header.addView(clearBtn)

        closeBtn = TextView(context).apply {
            text = "ABC"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setPadding(hPad, (4 * density).toInt(), hPad, (4 * density).toInt())
            setOnClickListener { listener?.onClose() }
        }
        header.addView(closeBtn)
        addView(header, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))

        val scroll = ScrollView(context)
        listContainer = LinearLayout(context).apply {
            orientation = VERTICAL
            setPadding((6 * density).toInt(), (4 * density).toInt(), (6 * density).toInt(), (8 * density).toInt())
        }
        scroll.addView(listContainer, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        addView(scroll, LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f))
    }

    fun applyData(newSettings: KeyboardSettings, items: List<ClipItem>) {
        settings = newSettings
        val p = settings.palette
        setBackgroundColor(p.background)
        header.setBackgroundColor(p.suggestionBar)
        titleView.setTextColor(p.suggestionBarText)
        clearBtn.setTextColor(p.highlight)
        closeBtn.setTextColor(p.suggestionBarText)

        listContainer.removeAllViews()
        if (items.isEmpty()) {
            val empty = TextView(context).apply {
                text = "Clipboard is empty.\nCopy text anywhere and it appears here (100% offline)."
                gravity = Gravity.CENTER
                setTextColor(p.text2)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                setPadding(0, (32 * density).toInt(), 0, (32 * density).toInt())
            }
            listContainer.addView(empty)
            return
        }

        for (item in items) {
            val row = LinearLayout(context).apply {
                orientation = HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding((10 * density).toInt(), (8 * density).toInt(), (6 * density).toInt(), (8 * density).toInt())
                background = GradientDrawable().apply {
                    setColor(if (item.pinned) p.spaceBar else p.key1)
                    cornerRadius = settings.cornerRadiusDp * density
                }
            }
            val textView = TextView(context).apply {
                text = item.text.replace('\n', ' ')
                maxLines = 2
                ellipsize = TextUtils.TruncateAt.END
                setTextColor(p.text1)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                setOnClickListener { listener?.onPasteClip(item.text) }
            }
            row.addView(textView, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))

            val pinBtn = TextView(context).apply {
                text = if (item.pinned) "📌" else "📍"
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                setPadding((8 * density).toInt(), (4 * density).toInt(), (8 * density).toInt(), (4 * density).toInt())
                setOnClickListener { listener?.onTogglePin(item.text) }
            }
            row.addView(pinBtn)

            val delBtn = TextView(context).apply {
                text = "✕"
                setTextColor(p.text2)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                setPadding((8 * density).toInt(), (4 * density).toInt(), (8 * density).toInt(), (4 * density).toInt())
                setOnClickListener { listener?.onDeleteClip(item.text) }
            }
            row.addView(delBtn)

            val lp = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = (5 * density).toInt()
            }
            listContainer.addView(row, lp)
        }
    }
}
