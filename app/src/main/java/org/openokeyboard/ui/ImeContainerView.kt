package org.openokeyboard.ui

import android.content.Context
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import org.openokeyboard.prefs.KeyboardSettings

class ImeContainerView(context: Context) : FrameLayout(context) {

    enum class Panel { KEYBOARD, EMOJI, CLIPBOARD, TRANSFORM, TOOL_MENU }

    val panelRoot = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
    val candidateBar = CandidateBarView(context)
    val keyboardView = KeyboardCanvasView(context)
    val emojiPanel = EmojiPanelView(context)
    val clipboardPanel = ClipboardPanelView(context)
    val transformPanel = TransformPanelView(context)
    val toolMenu = ToolMenuView(context)

    private val bodySlot = FrameLayout(context)
    private val density = resources.displayMetrics.density
    private var navBarBottomPx = 0
    private var activePanel = Panel.KEYBOARD
    private var lastSettings = KeyboardSettings()

    init {
        panelRoot.addView(
            candidateBar,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, (40 * density).toInt()),
        )
        bodySlot.addView(keyboardView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        bodySlot.addView(emojiPanel, LayoutParams(LayoutParams.MATCH_PARENT, (230 * density).toInt()).apply {})
        bodySlot.addView(clipboardPanel, LayoutParams(LayoutParams.MATCH_PARENT, (230 * density).toInt()))
        bodySlot.addView(transformPanel, LayoutParams(LayoutParams.MATCH_PARENT, (230 * density).toInt()))
        bodySlot.addView(toolMenu, LayoutParams(LayoutParams.MATCH_PARENT, (230 * density).toInt()))
        panelRoot.addView(bodySlot, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))

        addView(panelRoot, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM))
        showPanel(Panel.KEYBOARD)

        ViewCompat.setOnApplyWindowInsetsListener(this) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            navBarBottomPx = bars.bottom
            applyContainerGeometry(lastSettings)
            insets
        }
    }

    fun showPanel(panel: Panel) {
        activePanel = panel
        keyboardView.visibility = if (panel == Panel.KEYBOARD) View.VISIBLE else View.GONE
        emojiPanel.visibility = if (panel == Panel.EMOJI) View.VISIBLE else View.GONE
        clipboardPanel.visibility = if (panel == Panel.CLIPBOARD) View.VISIBLE else View.GONE
        transformPanel.visibility = if (panel == Panel.TRANSFORM) View.VISIBLE else View.GONE
        toolMenu.visibility = if (panel == Panel.TOOL_MENU) View.VISIBLE else View.GONE
        syncPanelHeight()
    }

    fun currentPanel(): Panel = activePanel

    fun applyContainerGeometry(settings: KeyboardSettings) {
        lastSettings = settings
        val screenW = resources.displayMetrics.widthPixels
        val targetW = if (settings.floatingMode || settings.widthPercent < 100) {
            (screenW * (settings.widthPercent.coerceIn(55, 100) / 100f)).toInt()
        } else {
            LayoutParams.MATCH_PARENT
        }

        val bottomPad = navBarBottomPx + (settings.bottomMarginDp * density).toInt()
        setPadding(0, 0, 0, bottomPad)
        setBackgroundColor(if (settings.floatingMode) 0x00000000 else settings.palette.background)
        panelRoot.setBackgroundColor(settings.palette.background)

        val lp = (panelRoot.layoutParams as? LayoutParams) ?: LayoutParams(targetW, LayoutParams.WRAP_CONTENT)
        lp.width = targetW
        lp.gravity = Gravity.BOTTOM or (if (settings.floatingMode) Gravity.CENTER_HORIZONTAL else Gravity.NO_GRAVITY)
        lp.leftMargin = if (settings.floatingMode) settings.horizontalOffsetPx.coerceIn(-screenW / 3, screenW / 3) else 0
        panelRoot.layoutParams = lp

        candidateBar.visibility = if (settings.showTopBar) View.VISIBLE else View.GONE
        candidateBar.applySettings(settings)
        syncPanelHeight()
    }

    private fun syncPanelHeight() {
        val rows = maxOf(5, keyboardView.currentRowCount())
        val h = (lastSettings.rowHeightDp * rows + lastSettings.keyGapVDp * (rows - 1) + lastSettings.outerPaddingDp * 2) * density
        val panelH = h.toInt().coerceAtLeast((225 * density).toInt())
        listOf(emojiPanel, clipboardPanel, transformPanel, toolMenu).forEach { v ->
            v.layoutParams = v.layoutParams?.apply { height = panelH }
        }
    }
}
