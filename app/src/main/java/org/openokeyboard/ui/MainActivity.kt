package org.openokeyboard.ui

import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import org.openokeyboard.layout.BuiltInLayouts
import org.openokeyboard.layout.JsonLayoutParser
import org.openokeyboard.layout.LayerId
import org.openokeyboard.prefs.BackspaceMode
import org.openokeyboard.prefs.DiyLayoutEntry
import org.openokeyboard.prefs.KeyboardSettings
import org.openokeyboard.prefs.PhysicalRemap
import org.openokeyboard.prefs.SettingsStore
import org.openokeyboard.prefs.SpaceSlideAction
import org.openokeyboard.theme.KeyboardStyle
import org.openokeyboard.theme.ThemePalette
import org.openokeyboard.theme.ThemeSettingsCodec
import java.util.UUID

class MainActivity : AppCompatActivity() {

    private lateinit var store: SettingsStore
    private lateinit var contentContainer: LinearLayout
    private lateinit var tabBar: LinearLayout
    private var activeTab = "Setup"
    private val density get() = resources.displayMetrics.density

    private val tabs = listOf("Setup", "Layouts", "Themes", "Size", "Typing", "Backup")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = SettingsStore(this)
        handleIncomingIntent(intent)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFF0E1619.toInt())
        }

        val header = TextView(this).apply {
            text = "Open O-Keyboard"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
            setPadding(dp(16), dp(14), dp(16), dp(2))
        }
        val sub = TextView(this).apply {
            text = "Clean-room open-source • 100% Offline (no INTERNET permission)"
            setTextColor(0xFF7EC8C3.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setPadding(dp(16), 0, dp(16), dp(10))
        }
        root.addView(header)
        root.addView(sub)

        val tabScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            setBackgroundColor(0xFF142126.toInt())
        }
        tabBar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        tabScroll.addView(tabBar)
        root.addView(tabScroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))

        val bodyScroll = ScrollView(this)
        contentContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(28))
        }
        bodyScroll.addView(contentContainer)
        root.addView(bodyScroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))

        setContentView(root)
        renderTabs()
        renderActiveTab()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
        renderActiveTab()
    }

    private fun handleIncomingIntent(intent: Intent?) {
        val data = intent?.data ?: return
        runCatching {
            val scheme = data.scheme.orEmpty()
            when {
                scheme == "content" && intent.type?.startsWith("text/") == true -> {
                    val txt = contentResolver.openInputStream(data)?.bufferedReader()?.readText().orEmpty()
                    if (txt.contains("OK_Settings_")) {
                        val n = store.importText(txt)
                        toast("Imported $n settings")
                    } else {
                        val parsed = JsonLayoutParser.parseAuto(txt)
                        store.saveDiyLayout(DiyLayoutEntry("diy_${UUID.randomUUID().toString().take(8)}", parsed.title, txt))
                        toast("Imported layout: ${parsed.title}")
                    }
                }
                scheme == "okeyboard" || data.host == "okbdtheme.appspot.com" || data.host == "ok-layout.appspot.com" -> {
                    val raw = data.schemeSpecificPart.substringAfter("e.html?").trim()
                    if (raw.contains("OK_Settings_")) {
                        val n = store.importText(raw, themeOnly = true)
                        toast("Imported $n theme entries")
                    } else if (raw.startsWith("{") || raw.contains("OK_Layout")) {
                        val parsed = JsonLayoutParser.parseAuto(raw)
                        store.saveDiyLayout(DiyLayoutEntry("diy_${UUID.randomUUID().toString().take(8)}", parsed.title, raw))
                        toast("Imported layout: ${parsed.title}")
                    }
                }
            }
        }.onFailure {
            toast("Import failed: ${it.message}")
        }
    }

    private fun renderTabs() {
        tabBar.removeAllViews()
        for (name in tabs) {
            val active = name == activeTab
            val tv = TextView(this).apply {
                text = name
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                setTextColor(if (active) 0xFF0A191E.toInt() else 0xFFD0DFE4.toInt())
                setPadding(dp(16), dp(10), dp(16), dp(10))
                if (active) {
                    background = GradientDrawable().apply {
                        setColor(0xFF4ECDC4.toInt())
                        cornerRadius = dp(8).toFloat()
                    }
                }
                setOnClickListener {
                    activeTab = name
                    renderTabs()
                    renderActiveTab()
                }
            }
            val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                setMargins(dp(4), dp(6), dp(4), dp(6))
            }
            tabBar.addView(tv, lp)
        }
    }

    private fun renderActiveTab() {
        contentContainer.removeAllViews()
        when (activeTab) {
            "Setup" -> buildSetupTab()
            "Layouts" -> buildLayoutsTab()
            "Themes" -> buildThemesTab()
            "Size" -> buildSizeTab()
            "Typing" -> buildTypingTab()
            "Backup" -> buildBackupTab()
        }
    }

    private fun buildSetupTab() {
        addSectionTitle("Quick Setup")
        addActionButton("1. Enable Open O-Keyboard in System Settings") {
            startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
        }
        addActionButton("2. Switch Active Keyboard") {
            (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).showInputMethodPicker()
        }

        addSectionTitle("Test Sandbox")
        val normalBox = addTestInput("Normal text (try typing, swiping, or (1+2)*3= or 70kg)", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE)
        normalBox.minLines = 2
        addTestInput("Email field (shows domain chips)", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS)
        addTestInput("Number field (auto-opens Numpad)", InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL)
        addTestInput("Password field (prediction disabled)", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)

        addSectionTitle("What's Inside")
        addNote(
            "• Tool Grid (⚙): 20 quick actions right inside the keyboard\n" +
                "• Gestures: Spacebar slide (cursor or language), Del swipe-delete-word, 4D/8D directional keys, slidable Shift/Sym/AltGr/Ctrl, glide/swipe typing\n" +
                "• Panels: 11-category Emoji + Kaomoji + Math + custom S.emj slots, Clipboard history (0–16, pin/delete), 20 Text Transforms\n" +
                "• Smart Typing: Offline English dictionary, typo correction, vowel-optional, guess missing letters, next-word bigrams, inline calc & unit converter\n" +
                "• Layouts: 22 built-in layouts + full DIY JSON & legacy OK_Layout_Begin editor\n" +
                "• Themes: 6 curated presets, 6 styles, all 19 ARGB color slots, custom wallpaper, OK_Settings_Begin/End import/export",
        )
    }

    private fun buildLayoutsTab() {
        val s = store.load()
        addSectionTitle("Active Layout")
        val diyList = store.loadDiyLayouts()
        val allNames = (BuiltInLayouts.ALL.map { it.title } + diyList.map { "DIY: ${it.title}" }).toTypedArray()
        val allIds = BuiltInLayouts.ALL.map { it.id } + diyList.map { it.id }
        val activeName = BuiltInLayouts.ALL.firstOrNull { it.id == s.activeLayoutId }?.title
            ?: diyList.firstOrNull { it.id == s.activeLayoutId }?.let { "DIY: ${it.title}" }
            ?: s.activeLayoutId
        addActionButton("Active: $activeName  (Tap to Change)") {
            AlertDialog.Builder(this)
                .setTitle("Select Active Layout")
                .setItems(allNames) { _, which ->
                    store.update { it.copy(activeLayoutId = allIds[which]) }
                    renderActiveTab()
                }.show()
        }

        addSectionTitle("Enabled Layouts (Spacebar Switcher)")
        for (layout in BuiltInLayouts.ALL) {
            val cb = CheckBox(this).apply {
                text = "${layout.title}  [${layout.languageCode}]"
                setTextColor(Color.WHITE)
                isChecked = layout.id in s.enabledLayoutIds
                setOnCheckedChangeListener { _, checked ->
                    store.update { cur ->
                        val next = cur.enabledLayoutIds.toMutableList()
                        if (checked && layout.id !in next) next += layout.id
                        if (!checked && next.size > 1) next.remove(layout.id)
                        cur.copy(enabledLayoutIds = next)
                    }
                }
            }
            contentContainer.addView(cb)
        }

        addSectionTitle("DIY Layouts (JSON or OK_Layout_Begin)")
        addActionButton("+ Add / Paste New DIY Layout") {
            openDiyEditor(null)
        }
        for (entry in diyList) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            val btn = Button(this).apply {
                text = "${entry.title} (Edit)"
                setOnClickListener { openDiyEditor(entry) }
            }
            val useBtn = Button(this).apply {
                text = "Use"
                setOnClickListener {
                    store.update { cur ->
                        val en = cur.enabledLayoutIds.toMutableList()
                        if (entry.id !in en) en += entry.id
                        cur.copy(activeLayoutId = entry.id, enabledLayoutIds = en)
                    }
                    toast("Activated: ${entry.title}")
                    renderActiveTab()
                }
            }
            val delBtn = Button(this).apply {
                text = "✕"
                setOnClickListener {
                    store.deleteDiyLayout(entry.id)
                    renderActiveTab()
                }
            }
            row.addView(btn, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            row.addView(useBtn)
            row.addView(delBtn)
            contentContainer.addView(row)
        }
    }

    private fun openDiyEditor(existing: DiyLayoutEntry?) {
        val sample = """
            {
              "title": "My Custom Layout",
              "onScreen": {
                "prediction": { "swipe": true, "type": true },
                "main": [
                  "qwertyuiop",
                  "asdfghjkl",
                  "[SHIFT]zxcvbnm[DEL]",
                  "[SYM][ALTGR:,][SPACE][][][.][ENTER]"
                ]
              }
            }
        """.trimIndent()
        val input = EditText(this).apply {
            setText(existing?.content ?: sample)
            minLines = 10
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        }
        AlertDialog.Builder(this)
            .setTitle(if (existing == null) "New DIY Layout" else "Edit: ${existing.title}")
            .setView(input)
            .setPositiveButton("Save & Use") { _, _ ->
                val raw = input.text.toString().trim()
                runCatching { JsonLayoutParser.parseAuto(raw) }
                    .onSuccess { parsed ->
                        val id = existing?.id ?: "diy_${UUID.randomUUID().toString().take(8)}"
                        store.saveDiyLayout(DiyLayoutEntry(id, parsed.title, raw))
                        store.update { cur ->
                            val en = cur.enabledLayoutIds.toMutableList()
                            if (id !in en) en += id
                            cur.copy(activeLayoutId = id, enabledLayoutIds = en)
                        }
                        toast("Saved & activated: ${parsed.title}")
                        renderActiveTab()
                    }
                    .onFailure { toast("Invalid layout: ${it.message}") }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun buildThemesTab() {
        val s = store.load()
        addSectionTitle("Live Preview")
        val preview = KeyboardCanvasView(this).apply {
            applyState(
                s,
                BuiltInLayouts.getById(s.activeLayoutId),
                LayerId.MAIN,
                false, false, false, false,
                KeyboardCanvasView.EnterKind.RETURN,
            )
        }
        contentContainer.addView(preview, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(190)))

        fun refreshPreview() {
            val cur = store.load()
            preview.applyState(
                cur, BuiltInLayouts.getById(cur.activeLayoutId), LayerId.MAIN,
                false, false, false, false, KeyboardCanvasView.EnterKind.RETURN,
            )
        }

        addSectionTitle("Theme Presets")
        for ((name, palette) in ThemePalette.PRESETS) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(10), dp(8), dp(10), dp(8))
                background = GradientDrawable().apply {
                    setColor(palette.background)
                    cornerRadius = dp(8).toFloat()
                    setStroke(dp(1), palette.highlight)
                }
                setOnClickListener {
                    store.update { it.copy(palette = palette) }
                    refreshPreview()
                    toast("Applied: $name")
                }
            }
            val label = TextView(this).apply {
                text = name
                setTextColor(palette.text1)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            }
            val dot = View(this).apply {
                background = GradientDrawable().apply { setColor(palette.highlight); cornerRadius = dp(10).toFloat() }
            }
            row.addView(label, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            row.addView(dot, LinearLayout.LayoutParams(dp(20), dp(20)))
            contentContainer.addView(row, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(6)
            })
        }

        addSectionTitle("Key Style")
        addActionButton("Style: ${s.style.label}  (Tap to Change)") {
            val labels = KeyboardStyle.entries.map { it.label }.toTypedArray()
            AlertDialog.Builder(this)
                .setTitle("Select Key Style")
                .setItems(labels) { _, which ->
                    store.update { it.copy(style = KeyboardStyle.entries[which]) }
                    renderActiveTab()
                }.show()
        }

        addSectionTitle("Wallpaper & Appearance")
        addActionButton(if (s.wallpaperUri.isNullOrBlank()) "Pick Background Wallpaper" else "Change Wallpaper") {
            val pick = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "image/*"
                addFlags(Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            @Suppress("DEPRECATION")
            startActivityForResult(pick, REQ_WALLPAPER)
        }
        if (!s.wallpaperUri.isNullOrBlank()) {
            addActionButton("Clear Wallpaper") {
                store.update { it.copy(wallpaperUri = null) }
                renderActiveTab()
            }
        }
        addSlider("Wallpaper Dim", s.wallpaperDimPercent, 0, 90, "%") { v ->
            store.update { it.copy(wallpaperDimPercent = v) }
        }
        addSlider("Keyboard Opacity", s.opacityPercent, 30, 100, "%") { v ->
            store.update { it.copy(opacityPercent = v) }
            refreshPreview()
        }
        addSlider("Main Font Size", s.mainFontSizeSp.toInt(), 11, 32, "sp") { v ->
            store.update { it.copy(mainFontSizeSp = v.toFloat()) }
            refreshPreview()
        }
        addSlider("Sub-label Font Size", s.subFontSizeSp.toInt(), 7, 16, "sp") { v ->
            store.update { it.copy(subFontSizeSp = v.toFloat()) }
            refreshPreview()
        }
        addToggle("Bold key labels", s.boldText) { b -> store.update { it.copy(boldText = b) }; refreshPreview() }
        addToggle("Show sub-labels / hints", s.showSubLabels) { b -> store.update { it.copy(showSubLabels = b) }; refreshPreview() }
        addToggle("ALL CAPS key labels", s.allCapsLabels) { b -> store.update { it.copy(allCapsLabels = b) }; refreshPreview() }
        addToggle("Show language name on Spacebar", s.showSpaceLang) { b -> store.update { it.copy(showSpaceLang = b) }; refreshPreview() }

        addSectionTitle("All 19 Color Slots (ARGB Mixer)")
        val slots = s.palette.toSlots()
        ThemePalette.SLOT_NAMES.forEachIndexed { idx, slotName ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(8), dp(8), dp(8), dp(8))
                setOnClickListener {
                    ColorPickerDialog.show(this@MainActivity, "Slot ${idx + 1}: $slotName", slots[idx]) { chosen ->
                        val nextSlots = store.load().palette.toSlots()
                        nextSlots[idx] = chosen
                        store.update { it.copy(palette = ThemePalette.fromSlots(nextSlots)) }
                        renderActiveTab()
                    }
                }
            }
            val swatch = View(this).apply {
                background = GradientDrawable().apply {
                    setColor(slots[idx])
                    setStroke(dp(1), 0x66FFFFFF)
                    cornerRadius = dp(4).toFloat()
                }
            }
            val tv = TextView(this).apply {
                text = "  $slotName  (${ThemeSettingsCodec.formatHex(slots[idx])})"
                setTextColor(Color.WHITE)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            }
            row.addView(swatch, LinearLayout.LayoutParams(dp(28), dp(22)))
            row.addView(tv)
            contentContainer.addView(row)
        }
    }

    private fun buildSizeTab() {
        val s = store.load()
        addSectionTitle("Size & Position")
        addSlider("Row Height", s.rowHeightDp, 34, 84, "dp") { v -> store.update { it.copy(rowHeightDp = v) } }
        addSlider("Keyboard Width", s.widthPercent, 55, 100, "%") { v -> store.update { it.copy(widthPercent = v) } }
        addSlider("Bottom Margin (above nav bar)", s.bottomMarginDp, 0, 64, "dp") { v -> store.update { it.copy(bottomMarginDp = v) } }
        addSlider("Suggestion Bar Height", s.suggestionBarHeightDp, 28, 64, "dp") { v -> store.update { it.copy(suggestionBarHeightDp = v) } }
        addSlider("Key Horizontal Gap", s.keyGapHDp, 0, 14, "dp") { v -> store.update { it.copy(keyGapHDp = v) } }
        addSlider("Key Vertical Gap", s.keyGapVDp, 0, 16, "dp") { v -> store.update { it.copy(keyGapVDp = v) } }
        addSlider("Outer Padding", s.outerPaddingDp, 0, 20, "dp") { v -> store.update { it.copy(outerPaddingDp = v) } }
        addSlider("Key Corner Radius", s.cornerRadiusDp.toInt(), 0, 24, "dp") { v -> store.update { it.copy(cornerRadiusDp = v.toFloat()) } }
        addSlider("Split Center Gap", s.splitGapDp, 16, 160, "dp") { v -> store.update { it.copy(splitGapDp = v) } }
        addToggle("Show Suggestion / Toolbar Strip", s.showTopBar) { b -> store.update { it.copy(showTopBar = b) } }
        addToggle("Floating Mode (resizable & draggable)", s.floatingMode) { b -> store.update { it.copy(floatingMode = b) } }
        addToggle("Split Keyboard Mode", s.splitMode) { b -> store.update { it.copy(splitMode = b) } }
        addToggle("Long Space Bar", s.longSpaceBar) { b -> store.update { it.copy(longSpaceBar = b) } }
        addToggle("Shift Key on Bottom Row", s.shiftAtBottom) { b -> store.update { it.copy(shiftAtBottom = b) } }
        addActionButton("Reset Geometry Defaults") {
            store.update {
                it.copy(
                    rowHeightDp = 52, widthPercent = 100, horizontalOffsetPx = 0, bottomMarginDp = 4,
                    suggestionBarHeightDp = 40, keyGapHDp = 4, keyGapVDp = 6, outerPaddingDp = 4,
                    cornerRadiusDp = 7f, splitGapDp = 48, floatingMode = false, splitMode = false,
                )
            }
            renderActiveTab()
        }
    }

    private fun buildTypingTab() {
        val s = store.load()
        addSectionTitle("Prediction & Auto-Correction")
        addToggle("Word prediction", s.predictionEnabled) { b -> store.update { it.copy(predictionEnabled = b) } }
        addToggle("Auto-correction", s.autoCorrectEnabled) { b -> store.update { it.copy(autoCorrectEnabled = b) } }
        addToggle("Except words with digits (e.g. 4D, 100th)", s.autoCorrectExceptDigits) { b -> store.update { it.copy(autoCorrectExceptDigits = b) } }
        addToggle("Except mixed uppercase (e.g. OKeyboard)", s.autoCorrectExceptUppercase) { b -> store.update { it.copy(autoCorrectExceptUppercase = b) } }
        addToggle("Backspace undoes last autocorrect", s.backspaceUndoCorrection) { b -> store.update { it.copy(backspaceUndoCorrection = b) } }
        addToggle("Auto-capitalization", s.autoCapEnabled) { b -> store.update { it.copy(autoCapEnabled = b) } }
        addToggle("Save new typed words", s.autoSaveNewWords) { b -> store.update { it.copy(autoSaveNewWords = b) } }
        addToggle("Next-word prediction (bigrams)", s.nextWordPrediction) { b -> store.update { it.copy(nextWordPrediction = b) } }
        addToggle("Vowel-optional matching (fbls → fabulous)", s.vowelOptional) { b -> store.update { it.copy(vowelOptional = b) } }
        addToggle("Guess missing letters (nsary → necessary)", s.guessMissingLetters) { b -> store.update { it.copy(guessMissingLetters = b) } }
        addToggle("Format punctuation (trim space before , . ! ?)", s.formatPunctuation) { b -> store.update { it.copy(formatPunctuation = b) } }
        addToggle("Insert space after picking word", s.insertSpaceAfterPick) { b -> store.update { it.copy(insertSpaceAfterPick = b) } }
        addToggle("Insert space after swipe", s.insertSpaceAfterSwipe) { b -> store.update { it.copy(insertSpaceAfterSwipe = b) } }
        addToggle("Insert space before swipe", s.insertSpaceBeforeSwipe) { b -> store.update { it.copy(insertSpaceBeforeSwipe = b) } }
        addToggle("Inline calculator & unit converter", s.inlineCalcEnabled) { b -> store.update { it.copy(inlineCalcEnabled = b) } }
        addToggle("Enter acts as Send in IM fields", s.enterAsSendInIm) { b -> store.update { it.copy(enterAsSendInIm = b) } }
        addToggle("Predict in password fields", s.predictInPasswords) { b -> store.update { it.copy(predictInPasswords = b) } }

        addSectionTitle("Gestures, Touch & Feedback")
        addToggle("Glide / Swipe typing", s.swipeTypingEnabled) { b -> store.update { it.copy(swipeTypingEnabled = b) } }
        addSlider("Gesture Sensitivity", s.gestureSensitivityPercent, 10, 100, "%") { v -> store.update { it.copy(gestureSensitivityPercent = v) } }
        addToggle("Slidable modifier keys (Shift, Sym, AltGr, Ctrl)", s.slidableModifiers) { b -> store.update { it.copy(slidableModifiers = b) } }
        addToggle("Long-press for alternate chars", s.longPressAltEnabled) { b -> store.update { it.copy(longPressAltEnabled = b) } }
        addToggle("Long-press Shift/Sym/Ctrl to lock", s.longPressLockEnabled) { b -> store.update { it.copy(longPressLockEnabled = b) } }
        addToggle("Key popup preview bubble", s.popupPreviewEnabled) { b -> store.update { it.copy(popupPreviewEnabled = b) } }
        addSlider("Long-press Delay", s.longPressDelayMs, 160, 900, "ms") { v -> store.update { it.copy(longPressDelayMs = v) } }
        addSlider("Repeat Delay", s.repeatDelayMs, 25, 250, "ms") { v -> store.update { it.copy(repeatDelayMs = v) } }
        addSlider("Vibration Strength", s.vibrationPercent, 0, 100, "%") { v -> store.update { it.copy(vibrationPercent = v) } }
        addSlider("Key Click Sound Volume", s.soundPercent, 0, 100, "%") { v -> store.update { it.copy(soundPercent = v) } }

        addActionButton("Spacebar Slide: ${s.spaceSlideAction.label}") {
            val labels = SpaceSlideAction.entries.map { it.label }.toTypedArray()
            AlertDialog.Builder(this).setTitle("Spacebar Slide").setItems(labels) { _, w ->
                store.update { it.copy(spaceSlideAction = SpaceSlideAction.entries[w]) }
                renderActiveTab()
            }.show()
        }
        addActionButton("Backspace Swipe: ${s.backspaceMode.label}") {
            val labels = BackspaceMode.entries.map { it.label }.toTypedArray()
            AlertDialog.Builder(this).setTitle("Backspace Swipe").setItems(labels) { _, w ->
                store.update { it.copy(backspaceMode = BackspaceMode.entries[w]) }
                renderActiveTab()
            }.show()
        }

        addSectionTitle("Clipboard & Custom Emoji")
        addToggle("Clipboard History enabled", s.clipboardEnabled) { b -> store.update { it.copy(clipboardEnabled = b) } }
        addSlider("Clipboard History Size", s.clipboardHistorySize, 0, 16, " items") { v -> store.update { it.copy(clipboardHistorySize = v) } }
        addActionButton("Edit Custom Emoji Slot (S.emj0 / Favorites)") {
            val input = EditText(this).apply {
                setText(store.getCustomEmojiSlot(0))
                hint = "One emoji or kaomoji per line"
                minLines = 5
            }
            AlertDialog.Builder(this)
                .setTitle("Custom Emoji Slot (S.emj0)")
                .setView(input)
                .setPositiveButton("Save") { _, _ ->
                    store.setCustomEmojiSlot(0, input.text.toString())
                    toast("Saved custom emoji slot")
                }
                .setNegativeButton("Cancel", null)
                .show()
        }

        addSectionTitle("Physical Keyboard")
        addToggle("Volume keys move cursor", s.volumeCursorEnabled) { b -> store.update { it.copy(volumeCursorEnabled = b) } }
        addToggle("Shift+Space toggles keyboard", s.shiftSpaceToggleOsk) { b -> store.update { it.copy(shiftSpaceToggleOsk = b) } }
        addToggle("Shift+Backspace switches language", s.shiftBackspaceSwitchLang) { b -> store.update { it.copy(shiftBackspaceSwitchLang = b) } }
        addActionButton("Hardware Key Remap: ${s.physicalRemap.label}") {
            val labels = PhysicalRemap.entries.map { it.label }.toTypedArray()
            AlertDialog.Builder(this).setTitle("Remap Physical Keys").setItems(labels) { _, w ->
                store.update { it.copy(physicalRemap = PhysicalRemap.entries[w]) }
                renderActiveTab()
            }.show()
        }
    }

    private fun buildBackupTab() {
        addSectionTitle("Import | Export (OK_Settings_Begin/End)")
        addNote("Compatible with Multiling O Keyboard theme & settings export blocks. Paste a theme or full backup below to import, or tap Export to inspect/copy.")

        val box = EditText(this).apply {
            minLines = 8
            setTextColor(Color.WHITE)
            setHintTextColor(0x88FFFFFF.toInt())
            hint = "OK_Settings_Begin\n__V.co0::e60a191e::X\n...\nOK_Settings_End"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            background = GradientDrawable().apply {
                setColor(0xFF142126.toInt())
                cornerRadius = dp(8).toFloat()
            }
            setPadding(dp(10), dp(10), dp(10), dp(10))
        }
        contentContainer.addView(box, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = dp(8)
        })

        addActionButton("Export Theme Only") {
            val txt = store.exportText(themeOnly = true)
            box.setText(txt)
            copyToClipboard("Open O-Keyboard Theme", txt)
            toast("Theme exported & copied")
        }
        addActionButton("Export All Settings") {
            val txt = store.exportText(themeOnly = false)
            box.setText(txt)
            copyToClipboard("Open O-Keyboard Settings", txt)
            toast("Settings exported & copied")
        }
        addActionButton("Import From Text Box") {
            runCatching { store.importText(box.text.toString(), themeOnly = false) }
                .onSuccess { n -> toast("Imported $n settings") }
                .onFailure { toast("Invalid format: ${it.message}") }
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION")
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_WALLPAPER && resultCode == Activity.RESULT_OK) {
            val uri: Uri = data?.data ?: return
            runCatching {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            store.update { it.copy(wallpaperUri = uri.toString()) }
            toast("Wallpaper saved")
            renderActiveTab()
        }
    }

    private fun copyToClipboard(label: String, text: String) {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    private fun addSectionTitle(title: String) {
        val tv = TextView(this).apply {
            text = title
            setTextColor(0xFF4ECDC4.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            setPadding(0, dp(14), 0, dp(6))
        }
        contentContainer.addView(tv)
    }

    private fun addNote(text: String) {
        val tv = TextView(this).apply {
            this.text = text
            setTextColor(0xFFB8CAD0.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            setPadding(dp(2), dp(2), dp(2), dp(8))
        }
        contentContainer.addView(tv)
    }

    private fun addActionButton(label: String, onClick: () -> Unit) {
        val btn = Button(this).apply {
            text = label
            isAllCaps = false
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                setColor(0xFF1D323A.toInt())
                cornerRadius = dp(8).toFloat()
            }
            setOnClickListener { onClick() }
        }
        contentContainer.addView(btn, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = dp(6)
        })
    }

    private fun addTestInput(hintText: String, type: Int): EditText {
        val et = EditText(this).apply {
            hint = hintText
            inputType = type
            setTextColor(Color.WHITE)
            setHintTextColor(0x88CFD8DC.toInt())
            background = GradientDrawable().apply {
                setColor(0xFF16252B.toInt())
                cornerRadius = dp(8).toFloat()
            }
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        contentContainer.addView(et, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = dp(8)
        })
        return et
    }

    private fun addToggle(label: String, initial: Boolean, onChange: (Boolean) -> Unit) {
        val cb = CheckBox(this).apply {
            text = label
            isChecked = initial
            setTextColor(Color.WHITE)
            setOnCheckedChangeListener { _, checked -> onChange(checked) }
        }
        contentContainer.addView(cb)
    }

    private fun addSlider(label: String, initial: Int, minVal: Int, maxVal: Int, unit: String, onChange: (Int) -> Unit) {
        val tv = TextView(this).apply {
            text = "$label: $initial$unit"
            setTextColor(0xFFE0ECEF.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        }
        val sb = SeekBar(this).apply {
            max = (maxVal - minVal).coerceAtLeast(1)
            progress = (initial - minVal).coerceIn(0, max)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    val v = minVal + progress
                    tv.text = "$label: $v$unit"
                    if (fromUser) onChange(v)
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: SeekBar?) {}
            })
        }
        contentContainer.addView(tv)
        contentContainer.addView(sb)
    }

    private fun dp(v: Int): Int = (v * density).toInt()
    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()

    companion object {
        private const val REQ_WALLPAPER = 4001
    }
}
