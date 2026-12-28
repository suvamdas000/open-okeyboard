package org.openokeyboard.ui

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.widget.GridLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import org.openokeyboard.emoji.EmojiCatalog
import org.openokeyboard.prefs.KeyboardSettings

class EmojiPanelView(context: Context) : LinearLayout(context) {

    interface Listener {
        fun onEmojiPicked(emoji: String)
        fun onBackspace()
        fun onClose()
    }

    var listener: Listener? = null

    private val density = resources.displayMetrics.density
    private val tabRow: LinearLayout
    private val grid: GridLayout
    private val gridScroll: ScrollView
    private var settings = KeyboardSettings()
    private var recentEmojis: List<String> = emptyList()
    private var customEmojis: List<String> = emptyList()
    private var activeTabId: String = "smileys"
    private val handler = Handler(Looper.getMainLooper())
    private var repeatTask: Runnable? = null

    init {
        orientation = VERTICAL
        val barH = (40 * density).toInt()

        gridScroll = ScrollView(context).apply {
            isVerticalScrollBarEnabled = true
        }
        grid = GridLayout(context).apply {
            columnCount = 7
            setPadding((4 * density).toInt(), (4 * density).toInt(), (4 * density).toInt(), (4 * density).toInt())
        }
        gridScroll.addView(grid, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        addView(gridScroll, LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f))

        val bottomBar = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val abcBtn = TextView(context).apply {
            text = "ABC"
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setPadding((12 * density).toInt(), 0, (12 * density).toInt(), 0)
            setOnClickListener { listener?.onClose() }
        }
        bottomBar.addView(abcBtn, LayoutParams(LayoutParams.WRAP_CONTENT, barH))

        val tabScroll = HorizontalScrollView(context).apply { isHorizontalScrollBarEnabled = false }
        tabRow = LinearLayout(context).apply { orientation = HORIZONTAL }
        tabScroll.addView(tabRow, LayoutParams(LayoutParams.WRAP_CONTENT, barH))
        bottomBar.addView(tabScroll, LayoutParams(0, barH, 1f))

        val delBtn = TextView(context).apply {
            text = "⌫"
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            setPadding((14 * density).toInt(), 0, (14 * density).toInt(), 0)
            setOnTouchListener { _, ev ->
                when (ev.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        listener?.onBackspace()
                        val r = object : Runnable {
                            override fun run() {
                                listener?.onBackspace()
                                handler.postDelayed(this, 65L)
                            }
                        }
                        repeatTask = r
                        handler.postDelayed(r, 340L)
                        true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        repeatTask?.let { handler.removeCallbacks(it) }
                        repeatTask = null
                        true
                    }
                    else -> false
                }
            }
        }
        bottomBar.addView(delBtn, LayoutParams(LayoutParams.WRAP_CONTENT, barH))

        addView(bottomBar, LayoutParams(LayoutParams.MATCH_PARENT, barH))
        setTag(bottomBar)
    }

    fun applyData(
        newSettings: KeyboardSettings,
        recents: List<String>,
        custom: List<String>,
    ) {
        settings = newSettings
        recentEmojis = recents
        customEmojis = custom
        setBackgroundColor(settings.palette.background)
        val bottomBar = tag as? LinearLayout
        bottomBar?.setBackgroundColor(settings.palette.suggestionBar)
        bottomBar?.getChildAt(0)?.let { (it as? TextView)?.setTextColor(settings.palette.suggestionBarText) }
        bottomBar?.getChildAt(2)?.let { (it as? TextView)?.setTextColor(settings.palette.suggestionBarText) }
        rebuildTabs()
        renderActiveCategory()
    }

    private fun rebuildTabs() {
        tabRow.removeAllViews()
        val tabs = buildList {
            add("recents" to "⏱")
            EmojiCatalog.CATEGORIES.forEach { add(it.id to it.icon) }
            if (customEmojis.isNotEmpty()) add("custom" to "★")
        }
        for ((id, icon) in tabs) {
            val active = id == activeTabId
            val tv = TextView(context).apply {
                text = icon
                gravity = Gravity.CENTER
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
                setTextColor(if (active) settings.palette.popupText else settings.palette.suggestionBarText)
                setPadding((10 * density).toInt(), 0, (10 * density).toInt(), 0)
                if (active) {
                    background = GradientDrawable().apply {
                        setColor(settings.palette.highlight)
                        cornerRadius = 8f * density
                    }
                }
                setOnClickListener {
                    activeTabId = id
                    rebuildTabs()
                    renderActiveCategory()
                }
            }
            tabRow.addView(tv, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT))
        }
    }

    private fun renderActiveCategory() {
        grid.removeAllViews()
        gridScroll.scrollTo(0, 0)
        val isKaomoji = activeTabId == "kaomoji"
        val cols = if (isKaomoji) 3 else 7
        grid.columnCount = cols

        val items = when (activeTabId) {
            "recents" -> recentEmojis.ifEmpty { listOf("😀", "😂", "❤️", "👍", "🙏", "🔥", "🎉", "🇮🇳") }
            "custom" -> customEmojis
            else -> EmojiCatalog.CATEGORIES.firstOrNull { it.id == activeTabId }?.items.orEmpty()
        }

        val availW = if (width > 0) width else resources.displayMetrics.widthPixels
        val cellW = (availW - (12 * density).toInt()) / cols
        val cellH = ((if (isKaomoji) 44 else 42) * density).toInt()

        for (item in items) {
            val tv = TextView(context).apply {
                text = item
                gravity = Gravity.CENTER
                setTextColor(settings.palette.text1)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, if (isKaomoji) 13f else 22f)
                setOnClickListener { listener?.onEmojiPicked(item) }
            }
            val lp = GridLayout.LayoutParams().apply {
                width = cellW.coerceAtLeast((36 * density).toInt())
                height = cellH
            }
            grid.addView(tv, lp)
        }
    }
}
