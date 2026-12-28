package org.openokeyboard.ime

import android.app.AlertDialog
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.inputmethodservice.InputMethodService
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.text.InputType
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import org.openokeyboard.R
import org.openokeyboard.clipboard.ClipboardHistoryStore
import org.openokeyboard.dict.KeyPoint
import org.openokeyboard.dict.PredictionEngine
import org.openokeyboard.dict.Suggestion
import org.openokeyboard.input.CalcSuggestion
import org.openokeyboard.input.EditOp
import org.openokeyboard.input.InlineCalculator
import org.openokeyboard.input.KeyFeedbackManager
import org.openokeyboard.input.PhysicalKeyHandler
import org.openokeyboard.input.TextTransformMode
import org.openokeyboard.input.TextTransforms
import org.openokeyboard.input.UndoBuffer
import org.openokeyboard.input.VietnameseComposer
import org.openokeyboard.layout.BuiltInLayouts
import org.openokeyboard.layout.JsonLayoutParser
import org.openokeyboard.layout.KeySpec
import org.openokeyboard.layout.KeyboardLayout
import org.openokeyboard.layout.LayerId
import org.openokeyboard.prefs.KeyboardSettings
import org.openokeyboard.prefs.SettingsStore
import org.openokeyboard.theme.ThemePalette
import org.openokeyboard.ui.CandidateBarView
import org.openokeyboard.ui.ClipboardPanelView
import org.openokeyboard.ui.EmojiPanelView
import org.openokeyboard.ui.ImeContainerView
import org.openokeyboard.ui.KeyboardCanvasView
import org.openokeyboard.ui.MainActivity
import org.openokeyboard.ui.ThemePickerDialog
import org.openokeyboard.ui.ToolMenuView
import org.openokeyboard.ui.TransformPanelView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class OpenOKeyboardService : InputMethodService() {

    private lateinit var store: SettingsStore
    private lateinit var feedback: KeyFeedbackManager
    private val predictor = PredictionEngine()
    private val clipboardHistory = ClipboardHistoryStore()
    private val undoBuffer = UndoBuffer()

    private var container: ImeContainerView? = null
    private var clipboardManager: ClipboardManager? = null
    private var settings: KeyboardSettings = KeyboardSettings()
    private var currentLayout: KeyboardLayout = BuiltInLayouts.getById("en_qwerty")
    private var currentLayer: LayerId = LayerId.MAIN
    private var shiftLocked: Boolean = false
    private var ctrlActive: Boolean = false
    private var altActive: Boolean = false
    private var editLocked: Boolean = false
    private var liveTransformMode: TextTransformMode = TextTransformMode.NONE
    private var lastWallpaperUri: String? = null
    private var cachedWallpaper: Bitmap? = null

    private var isPasswordField: Boolean = false
    private var isEmailField: Boolean = false
    private var isUriField: Boolean = false
    private var enterKind: KeyboardCanvasView.EnterKind = KeyboardCanvasView.EnterKind.RETURN

    private var lastSpaceTimeMs: Long = 0L
    private var lastAutoCorrected: Pair<String, String>? = null // original -> corrected
    private var lastCommittedWord: String = ""
    private var currentComposingWord: String = ""
    private var lastCalcSuggestion: CalcSuggestion? = null
    private var autoSpacePending: Boolean = false

    private val clipListener = ClipboardManager.OnPrimaryClipChangedListener {
        if (!settings.clipboardEnabled) return@OnPrimaryClipChangedListener
        val clip = clipboardManager?.primaryClip ?: return@OnPrimaryClipChangedListener
        if (clip.itemCount > 0) {
            val txt = clip.getItemAt(0).coerceToText(this)?.toString().orEmpty()
            if (clipboardHistory.add(txt)) {
                store.prefs.edit().putString("clipboard_history_v1", clipboardHistory.toJson()).apply()
                refreshClipboardPanelIfVisible()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        store = SettingsStore(this)
        feedback = KeyFeedbackManager(this)
        settings = store.load()
        clipboardHistory.setMaxSize(settings.clipboardHistorySize)
        clipboardHistory.loadFromJson(store.prefs.getString("clipboard_history_v1", null))

        runCatching {
            resources.openRawResource(R.raw.words_en).bufferedReader().useLines { lines ->
                predictor.loadWordList(lines)
            }
        }
        predictor.importUserDataJson(store.prefs.getString("user_dict_v1", null))

        clipboardManager = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboardManager?.addPrimaryClipChangedListener(clipListener)
    }

    override fun onDestroy() {
        clipboardManager?.removePrimaryClipChangedListener(clipListener)
        persistUserData()
        super.onDestroy()
    }

    override fun onEvaluateFullscreenMode(): Boolean = false

    override fun onCreateInputView(): View {
        val view = ImeContainerView(this)
        wireListeners(view)
        container = view
        reloadSettingsAndLayout()
        return view
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        reloadSettingsAndLayout()
        configureForEditor(info)
        container?.showPanel(ImeContainerView.Panel.KEYBOARD)
        updateSuggestions()
        syncViewState()
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        persistUserData()
        lastCalcSuggestion = null
        currentComposingWord = ""
        autoSpacePending = false
        super.onFinishInputView(finishingInput)
    }

    override fun onUpdateSelection(
        oldSelStart: Int,
        oldSelEnd: Int,
        newSelStart: Int,
        newSelEnd: Int,
        candidatesStart: Int,
        candidatesEnd: Int,
    ) {
        super.onUpdateSelection(oldSelStart, oldSelEnd, newSelStart, newSelEnd, candidatesStart, candidatesEnd)
        // Re-sync composing word / auto-cap when cursor moves manually
        if (newSelStart == newSelEnd && absDiff(oldSelStart, newSelStart) > 1) {
            currentComposingWord = ""
            autoSpacePending = false
            maybeAutoCapitalize()
            updateSuggestions()
        }
    }

    private fun reloadSettingsAndLayout() {
        settings = store.load()
        clipboardHistory.setMaxSize(settings.clipboardHistorySize)
        currentLayout = resolveLayout(settings.activeLayoutId)

        if (settings.wallpaperUri != lastWallpaperUri) {
            lastWallpaperUri = settings.wallpaperUri
            cachedWallpaper = loadWallpaperBitmap(settings.wallpaperUri)
        }
        container?.applyContainerGeometry(settings)
    }

    private fun resolveLayout(id: String): KeyboardLayout {
        val diy = store.loadDiyLayouts().firstOrNull { it.id == id }
        if (diy != null) {
            return runCatching { JsonLayoutParser.parseAuto(diy.content, diy.id) }
                .getOrElse { BuiltInLayouts.getById("en_qwerty") }
        }
        return BuiltInLayouts.getById(id)
    }

    private fun allEnabledLayouts(): List<KeyboardLayout> {
        val out = mutableListOf<KeyboardLayout>()
        for (id in settings.enabledLayoutIds) {
            val l = resolveLayout(id)
            if (out.none { it.id == l.id }) out += l
        }
        if (out.isEmpty()) out += BuiltInLayouts.getById("en_qwerty")
        return out
    }

    private fun configureForEditor(info: EditorInfo?) {
        val inputType = info?.inputType ?: 0
        val cls = inputType and InputType.TYPE_MASK_CLASS
        val variation = inputType and InputType.TYPE_MASK_VARIATION

        isPasswordField = (cls == InputType.TYPE_CLASS_TEXT && (
            variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
            )) || (cls == InputType.TYPE_CLASS_NUMBER && variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD)
        isEmailField = cls == InputType.TYPE_CLASS_TEXT && (
            variation == InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS ||
                variation == InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS
            )
        isUriField = cls == InputType.TYPE_CLASS_TEXT && variation == InputType.TYPE_TEXT_VARIATION_URI

        enterKind = when (info?.imeOptions?.and(EditorInfo.IME_MASK_ACTION)) {
            EditorInfo.IME_ACTION_SEARCH -> KeyboardCanvasView.EnterKind.SEARCH
            EditorInfo.IME_ACTION_SEND -> KeyboardCanvasView.EnterKind.SEND
            EditorInfo.IME_ACTION_GO -> KeyboardCanvasView.EnterKind.GO
            EditorInfo.IME_ACTION_NEXT -> KeyboardCanvasView.EnterKind.NEXT
            EditorInfo.IME_ACTION_DONE -> KeyboardCanvasView.EnterKind.DONE
            else -> KeyboardCanvasView.EnterKind.RETURN
        }

        if (cls == InputType.TYPE_CLASS_NUMBER || cls == InputType.TYPE_CLASS_PHONE || cls == InputType.TYPE_CLASS_DATETIME) {
            currentLayer = LayerId.NUM
        } else if (!editLocked) {
            currentLayer = LayerId.MAIN
            maybeAutoCapitalize()
        }
    }

    private fun wireListeners(view: ImeContainerView) {
        view.keyboardView.listener = object : KeyboardCanvasView.Listener {
            override fun onKeyTap(key: KeySpec) = handleKeyTap(key)
            override fun onTextOutput(text: String, isAlternative: Boolean) {
                commitSmartText(text, recordUndo = true)
            }
            override fun onSpecialKey(token: String, repeated: Boolean) = handleSpecialKey(token, repeated)
            override fun onSwipeWord(path: List<KeyPoint>, keyCenters: Map<Char, KeyPoint>) = handleSwipeWord(path, keyCenters)
            override fun onMoveCursor(steps: Int) = moveCursor(steps)
            override fun onDeleteWord() = deletePreviousWord()
            override fun onCycleLanguage(delta: Int) = cycleLayout(delta)
            override fun onSpaceLongPress() = showQuickLayoutDialog()
            override fun onTwoFingerSwipe(direction: Int) = handleTwoFingerSwipe(direction)
            override fun onKeyDownFeedback(key: KeySpec) {
                val kind = when {
                    key is KeySpec.Special && key.token == "SPACE" -> KeyFeedbackManager.SoundKind.SPACE
                    key is KeySpec.Special && key.token in setOf("DEL", "FDEL", "WDEL") -> KeyFeedbackManager.SoundKind.DELETE
                    key is KeySpec.Special && key.token == "ENTER" -> KeyFeedbackManager.SoundKind.ENTER
                    else -> KeyFeedbackManager.SoundKind.STANDARD
                }
                feedback.performKeyFeedback(settings.vibrationPercent, settings.soundPercent, kind)
            }
            override fun onResizeDelta(dwPx: Int, dhPx: Int, dxPx: Int, dyPx: Int) {
                val d = resources.displayMetrics.density
                val screenW = resources.displayMetrics.widthPixels.coerceAtLeast(1)
                settings = store.update { s ->
                    s.copy(
                        rowHeightDp = (s.rowHeightDp + (dhPx / (4f * d)).toInt()).coerceIn(36, 80),
                        widthPercent = if (s.floatingMode) (s.widthPercent + (dwPx * 100f / screenW).toInt()).coerceIn(55, 100) else s.widthPercent,
                        horizontalOffsetPx = if (s.floatingMode) (s.horizontalOffsetPx + dxPx).coerceIn(-screenW / 3, screenW / 3) else 0,
                        bottomMarginDp = if (s.floatingMode) (s.bottomMarginDp - (dyPx / d).toInt()).coerceIn(0, 64) else s.bottomMarginDp,
                    )
                }
                container?.applyContainerGeometry(settings)
                syncViewState()
            }
            override fun onExitResizeMode() {
                container?.keyboardView?.applyState(
                    settings, currentLayout, currentLayer, shiftLocked, ctrlActive, altActive, editLocked, enterKind, cachedWallpaper, newResizeMode = false,
                )
            }
            override fun onToggleFloating() {
                settings = store.update { it.copy(floatingMode = !it.floatingMode, widthPercent = if (!it.floatingMode && it.widthPercent == 100) 88 else it.widthPercent) }
                container?.applyContainerGeometry(settings)
                syncViewState()
            }
            override fun onToggleSplit() {
                settings = store.update { it.copy(splitMode = !it.splitMode) }
                syncViewState()
            }
            override fun onToolMenuAction(action: String) = handleToolMenuAction(action)
            override fun onSwitchLayoutById(layoutId: String) = switchToLayout(layoutId)
        }

        view.candidateBar.listener = object : CandidateBarView.Listener {
            override fun onSuggestionClick(word: String) = acceptSuggestion(word)
            override fun onSuggestionLongClick(word: String) = promptUserWordAction(word)
            override fun onCalcClick(suggestion: CalcSuggestion) = acceptCalcSuggestion(suggestion)
            override fun onToolbarAction(token: String) {
                when {
                    token.startsWith("WRAP:") -> {
                        val pair = token.removePrefix("WRAP:")
                        if (pair.length >= 2) wrapWithPair(pair.substring(0, 1), pair.substring(1, 2))
                    }
                    else -> handleSpecialKey(token, repeated = false)
                }
            }
            override fun onInsertQuickText(text: String) {
                if (text.startsWith("REPLACE:")) {
                    val replacement = text.removePrefix("REPLACE:")
                    val ic = currentInputConnection ?: return
                    val active = getTokenBeforeCursor(ic)
                    if (active.isNotEmpty()) {
                        ic.deleteSurroundingText(active.length, 0)
                        undoBuffer.record(EditOp.Replace(active, replacement))
                    }
                    commitRaw(replacement)
                    currentComposingWord = ""
                    updateSuggestions()
                } else {
                    commitSmartText(text, recordUndo = true)
                }
            }
            override fun onOpenToolMenu() = togglePanel(ImeContainerView.Panel.TOOL_MENU)
            override fun onExpandCandidates() = openExpandedTransform()
        }

        view.emojiPanel.listener = object : EmojiPanelView.Listener {
            override fun onEmojiPicked(emoji: String) {
                feedback.performKeyFeedback(settings.vibrationPercent, settings.soundPercent)
                commitRaw(emoji)
                store.pushRecentEmoji(emoji)
                view.emojiPanel.applyData(settings, store.loadRecentEmojis(), loadCustomEmojis())
            }
            override fun onBackspace() = handleSpecialKey("DEL", repeated = false)
            override fun onClose() = view.showPanel(ImeContainerView.Panel.KEYBOARD)
        }

        view.clipboardPanel.listener = object : ClipboardPanelView.Listener {
            override fun onPasteClip(text: String) {
                feedback.performKeyFeedback(settings.vibrationPercent, settings.soundPercent)
                commitRaw(text)
                view.showPanel(ImeContainerView.Panel.KEYBOARD)
            }
            override fun onTogglePin(text: String) {
                clipboardHistory.togglePin(text)
                saveClipboard()
                refreshClipboardPanelIfVisible()
            }
            override fun onDeleteClip(text: String) {
                clipboardHistory.remove(text)
                saveClipboard()
                refreshClipboardPanelIfVisible()
            }
            override fun onClearUnpinned() {
                clipboardHistory.clearUnpinned()
                saveClipboard()
                refreshClipboardPanelIfVisible()
            }
            override fun onClose() = view.showPanel(ImeContainerView.Panel.KEYBOARD)
        }

        view.transformPanel.listener = object : TransformPanelView.Listener {
            override fun onApplyTransform(mode: TextTransformMode) = applyTransformAction(mode)
            override fun onCommitTransformed(text: String, replaceActiveLength: Int) {
                val ic = currentInputConnection ?: return
                val selected = ic.getSelectedText(0)?.toString().orEmpty()
                if (selected.isNotEmpty()) {
                    undoBuffer.record(EditOp.Replace(selected, text))
                    ic.commitText(text, 1)
                } else if (replaceActiveLength > 0) {
                    val old = ic.getTextBeforeCursor(replaceActiveLength, 0)?.toString().orEmpty()
                    undoBuffer.record(EditOp.Replace(old, text))
                    ic.deleteSurroundingText(replaceActiveLength, 0)
                    ic.commitText(text, 1)
                } else {
                    commitRaw(text)
                    undoBuffer.record(EditOp.Insert(text))
                }
                currentComposingWord = ""
                container?.showPanel(ImeContainerView.Panel.KEYBOARD)
                updateSuggestions()
            }
            override fun onWrapActive(open: String, close: String) {
                wrapWithPair(open, close)
                container?.showPanel(ImeContainerView.Panel.KEYBOARD)
            }
            override fun onActionToken(token: String) {
                handleSpecialKey(token, repeated = false)
                if (token in setOf("COPY", "CUT", "SEARCH", "CHECK")) {
                    container?.showPanel(ImeContainerView.Panel.KEYBOARD)
                }
            }
            override fun onClose() = view.showPanel(ImeContainerView.Panel.KEYBOARD)
        }

        view.toolMenu.listener = object : ToolMenuView.Listener {
            override fun onToolSelected(action: String) = handleToolMenuAction(action)
            override fun onClose() = returnToHomeQwerty()
        }
    }

    private fun handleKeyTap(key: KeySpec) {
        when (key) {
            is KeySpec.Literal -> {
                if (ctrlActive || altActive) {
                    sendModifiedChar(key.text)
                    return
                }
                commitSmartText(key.text, recordUndo = true)
            }
            is KeySpec.Special -> handleSpecialKey(key.token, repeated = false)
            is KeySpec.Dynamic -> handleDynamicKey(key)
            is KeySpec.FourWay -> commitSmartText(key.center, recordUndo = true)
        }
    }

    private fun handleDynamicKey(key: KeySpec.Dynamic) {
        when (key.prefix) {
            "ALTGR" -> if (key.payload.isNotEmpty() && currentLayer == LayerId.MAIN) {
                commitSmartText(key.payload, recordUndo = true)
            } else {
                toggleLayer(LayerId.ALT_GR)
            }
            "SYM" -> if (key.payload.isNotEmpty() && currentLayer == LayerId.MAIN) {
                commitSmartText(key.payload, recordUndo = true)
            } else {
                toggleLayer(LayerId.SYM)
            }
            "123" -> if (key.payload.isNotEmpty() && currentLayer == LayerId.MAIN) {
                commitSmartText(key.payload, recordUndo = true)
            } else {
                toggleLayer(LayerId.NUM)
            }
            "FN" -> toggleLayer(LayerId.FN)
            "EDIT" -> toggleLayer(LayerId.EDIT)
            "EMJ" -> {
                val idx = key.payload.toIntOrNull()
                val slotText = idx?.let { store.getCustomEmojiSlot(it).trim() }.orEmpty()
                if (slotText.isNotEmpty()) commitRaw(slotText.lines().first()) else togglePanel(ImeContainerView.Panel.EMOJI)
            }
            "LANG" -> {
                if (key.payload.isEmpty()) cycleLayout(1) else {
                    val target = BuiltInLayouts.ALL.firstOrNull { it.languageCode.equals(key.payload, ignoreCase = true) }
                    if (target != null) switchToLayout(target.id) else cycleLayout(1)
                }
            }
            "LAYOUT" -> {
                val targetId = store.loadDiyLayouts().firstOrNull { it.title.equals(key.payload, ignoreCase = true) }?.id
                    ?: BuiltInLayouts.ALL.firstOrNull { it.title.contains(key.payload, ignoreCase = true) }?.id
                if (targetId != null) {
                    switchToLayout(targetId)
                } else {
                    showQuickLayoutDialog()
                }
            }
            "MC" -> {
                val out = when {
                    key.payload.endsWith(":time", ignoreCase = true) ->
                        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
                    key.payload.endsWith(":date", ignoreCase = true) ->
                        SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
                    else -> key.payload
                }
                commitRaw(out)
            }
            "TR" -> togglePanel(ImeContainerView.Panel.TRANSFORM)
            else -> if (key.payload.isNotEmpty()) commitRaw(key.payload)
        }
    }

    private fun handleSpecialKey(token: String, repeated: Boolean) {
        val ic = currentInputConnection ?: return
        when (token) {
            "SHIFT" -> {
                if (currentLayer == LayerId.SHIFTED && !shiftLocked) {
                    shiftLocked = true
                } else if (currentLayer == LayerId.SHIFTED || shiftLocked) {
                    shiftLocked = false
                    currentLayer = LayerId.MAIN
                } else if (currentLayer == LayerId.SYM) {
                    currentLayer = LayerId.SYM_SHIFTED
                } else if (currentLayer == LayerId.SYM_SHIFTED) {
                    currentLayer = LayerId.SYM
                } else {
                    currentLayer = LayerId.SHIFTED
                }
                syncViewState()
            }
            "SHIFT_LOCK", "CAPS" -> {
                shiftLocked = !shiftLocked
                currentLayer = if (shiftLocked) LayerId.SHIFTED else LayerId.MAIN
                syncViewState()
            }
            "SYM" -> toggleLayer(LayerId.SYM)
            "SYM_LOCK" -> toggleLayer(LayerId.SYM)
            "SYM-X" -> toggleLayer(if (currentLayer == LayerId.SYM_SHIFTED) LayerId.SYM else LayerId.SYM_SHIFTED)
            "ALTGR", "ALTGR_LOCK" -> toggleLayer(LayerId.ALT_GR)
            "123" -> toggleLayer(LayerId.NUM)
            "FN" -> toggleLayer(LayerId.FN)
            "EDIT", "EDIT_LOCK" -> {
                if (token == "EDIT_LOCK") editLocked = !editLocked
                toggleLayer(LayerId.EDIT)
            }
            "LOCK" -> {
                editLocked = false
                shiftLocked = false
                if (currentLayer != LayerId.MAIN) {
                    currentLayer = LayerId.MAIN
                }
                syncViewState()
            }
            "CTRL", "CTRL_LOCK" -> { ctrlActive = !ctrlActive; syncViewState() }
            "ALT", "ALT_LOCK" -> { altActive = !altActive; syncViewState() }
            "SPACE" -> handleSpace()
            "DEL" -> handleBackspace(repeated)
            "FDEL" -> {
                val after = ic.getTextAfterCursor(1, 0)?.toString().orEmpty()
                if (after.isNotEmpty()) {
                    undoBuffer.record(EditOp.Delete(after))
                    ic.deleteSurroundingText(0, 1)
                } else {
                    sendDownUpKeyEvents(KeyEvent.KEYCODE_FORWARD_DEL)
                }
                updateSuggestions()
            }
            "WDEL" -> deletePreviousWord()
            "ENTER" -> handleEnter()
            "TAB" -> commitRaw("\t")
            "ESC" -> sendDownUpKeyEvents(KeyEvent.KEYCODE_ESCAPE)
            "LEFT" -> sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_LEFT)
            "RIGHT" -> sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_RIGHT)
            "UP" -> sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_UP)
            "DOWN" -> sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_DOWN)
            "W.LEFT" -> sendCtrlCombo(KeyEvent.KEYCODE_DPAD_LEFT)
            "W.RIGHT" -> sendCtrlCombo(KeyEvent.KEYCODE_DPAD_RIGHT)
            "HOME" -> sendDownUpKeyEvents(KeyEvent.KEYCODE_MOVE_HOME)
            "END" -> sendDownUpKeyEvents(KeyEvent.KEYCODE_MOVE_END)
            "PGUP" -> sendDownUpKeyEvents(KeyEvent.KEYCODE_PAGE_UP)
            "PGDN" -> sendDownUpKeyEvents(KeyEvent.KEYCODE_PAGE_DOWN)
            "COPY" -> ic.performContextMenuAction(android.R.id.copy)
            "CUT" -> ic.performContextMenuAction(android.R.id.cut)
            "PASTE" -> ic.performContextMenuAction(android.R.id.paste)
            "ALL" -> ic.performContextMenuAction(android.R.id.selectAll)
            "UNDO" -> performUndo()
            "REDO" -> performRedo()
            "EMOJI" -> togglePanel(ImeContainerView.Panel.EMOJI)
            "CLIPBOARD" -> togglePanel(ImeContainerView.Panel.CLIPBOARD)
            "TRANSFORM", "TRICK" -> togglePanel(ImeContainerView.Panel.TRANSFORM)
            "TOOL" -> togglePanel(ImeContainerView.Panel.TOOL_MENU)
            "SIZE" -> {
                container?.showPanel(ImeContainerView.Panel.KEYBOARD)
                container?.keyboardView?.applyState(
                    settings, currentLayout, currentLayer, shiftLocked, ctrlActive, altActive, editLocked, enterKind, cachedWallpaper, newResizeMode = true,
                )
            }
            "THEME" -> showQuickThemeDialog()
            "LANG", "LANGS", "LAYOUTS" -> showQuickLayoutDialog()
            "IME" -> (getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager)?.showInputMethodPicker()
            "VOICE" -> launchVoiceIme()
            "HIDE" -> requestHideSelf(0)
            "LB" -> commitSmartText("[", true)
            "RB" -> commitSmartText("]", true)
            "COLON" -> commitSmartText(":", true)
            "F1", "F2", "F3", "F4", "F5", "F6", "F7", "F8", "F9", "F10", "F11", "F12" -> {
                val n = token.removePrefix("F").toIntOrNull() ?: return
                sendDownUpKeyEvents(KeyEvent.KEYCODE_F1 + (n - 1))
            }
            "INSERT" -> sendDownUpKeyEvents(KeyEvent.KEYCODE_INSERT)
            "SYSRQ" -> sendDownUpKeyEvents(KeyEvent.KEYCODE_SYSRQ)
            "SCRLCK" -> sendDownUpKeyEvents(KeyEvent.KEYCODE_SCROLL_LOCK)
            "NUMLCK" -> sendDownUpKeyEvents(KeyEvent.KEYCODE_NUM_LOCK)
            "SEARCH" -> {
                val action = currentInputEditorInfo?.imeOptions?.and(EditorInfo.IME_MASK_ACTION) ?: 0
                if (action == EditorInfo.IME_ACTION_SEARCH) {
                    ic.performEditorAction(EditorInfo.IME_ACTION_SEARCH)
                } else {
                    sendDownUpKeyEvents(KeyEvent.KEYCODE_SEARCH)
                }
            }
            "CHECK" -> {
                ic.finishComposingText()
                val action = currentInputEditorInfo?.imeOptions?.and(EditorInfo.IME_MASK_ACTION) ?: 0
                if (action == EditorInfo.IME_ACTION_DONE) ic.performEditorAction(action)
                updateSuggestions()
            }
            "INFO" -> showAboutDialog()
            "PREDICT" -> {
                settings = store.update { it.copy(predictionEnabled = !it.predictionEnabled) }
                updateSuggestions()
            }
            "CORRECT" -> settings = store.update { it.copy(autoCorrectEnabled = !it.autoCorrectEnabled) }
            "FLOAT" -> {
                settings = store.update { it.copy(floatingMode = !it.floatingMode, widthPercent = if (!it.floatingMode && it.widthPercent == 100) 88 else it.widthPercent) }
                container?.applyContainerGeometry(settings)
                syncViewState()
            }
            "SPLIT" -> {
                settings = store.update { it.copy(splitMode = !it.splitMode) }
                syncViewState()
            }
        }
    }

    private fun handleToolMenuAction(action: String) {
        when (action) {
            "SETTINGS", "FONT" -> {
                startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            "ABOUT" -> showAboutDialog()
            "AUTOTEXT" -> Toast.makeText(this, "Double-space '${settings.doubleSpaceSubstitution}' • Math & unit calc active", Toast.LENGTH_SHORT).show()
            "RESTART" -> {
                currentLayer = LayerId.MAIN
                shiftLocked = false
                ctrlActive = false
                altActive = false
                editLocked = false
                liveTransformMode = TextTransformMode.NONE
                reloadSettingsAndLayout()
                container?.showPanel(ImeContainerView.Panel.KEYBOARD)
                syncViewState()
                updateSuggestions()
            }
            "SEARCH" -> handleSpecialKey("SEARCH", false)
            "THEMES" -> showQuickThemeDialog()
            "SIZE" -> handleSpecialKey("SIZE", false)
            "FLOAT" -> handleSpecialKey("FLOAT", false)
            "SPLIT" -> handleSpecialKey("SPLIT", false)
            "LANGS", "LAYOUTS" -> showQuickLayoutDialog()
            "EMOJI" -> togglePanel(ImeContainerView.Panel.EMOJI)
            "CLIPBOARD" -> togglePanel(ImeContainerView.Panel.CLIPBOARD)
            "TRANSFORM" -> togglePanel(ImeContainerView.Panel.TRANSFORM)
            "EDIT" -> {
                editLocked = true
                currentLayer = LayerId.EDIT
                container?.showPanel(ImeContainerView.Panel.KEYBOARD)
                syncViewState()
            }
            "123" -> {
                currentLayer = LayerId.NUM
                container?.showPanel(ImeContainerView.Panel.KEYBOARD)
                syncViewState()
            }
            "FN" -> {
                currentLayer = LayerId.FN
                container?.showPanel(ImeContainerView.Panel.KEYBOARD)
                syncViewState()
            }
            "PREDICT" -> {
                settings = store.update { it.copy(predictionEnabled = !it.predictionEnabled) }
                container?.toolMenu?.applyData(settings)
                updateSuggestions()
            }
            "AUTOCORRECT" -> {
                settings = store.update { it.copy(autoCorrectEnabled = !it.autoCorrectEnabled) }
                container?.toolMenu?.applyData(settings)
            }
            "SWIPE" -> {
                settings = store.update { it.copy(swipeTypingEnabled = !it.swipeTypingEnabled) }
                container?.toolMenu?.applyData(settings)
            }
            "VOICE" -> launchVoiceIme()
            "IME_PICKER" -> handleSpecialKey("IME", false)
            "HIDE" -> requestHideSelf(0)
            "CLOSE" -> returnToHomeQwerty()
        }
    }

    private fun returnToHomeQwerty() {
        editLocked = false
        shiftLocked = false
        currentLayer = LayerId.MAIN
        container?.showPanel(ImeContainerView.Panel.KEYBOARD)
        syncViewState()
        updateSuggestions()
    }

    private fun commitSmartText(rawText: String, recordUndo: Boolean) {
        val ic = currentInputConnection ?: return
        autoSpacePending = false

        // Live Vietnamese Telex / VNI composition
        if ((currentLayout.id == "vi_telex" || currentLayout.id == "vi_vni") && rawText.length == 1) {
            val ch = rawText[0]
            val before = getWordBeforeCursor(ic)
            val composed = if (currentLayout.id == "vi_telex") {
                VietnameseComposer.composeTelex(before, ch)
            } else {
                VietnameseComposer.composeVni(before, ch)
            }
            if (composed != null) {
                ic.deleteSurroundingText(before.length, 0)
                ic.commitText(composed, 1)
                currentComposingWord = composed
                resetTempShiftIfNeeded()
                updateSuggestions()
                return
            }
        }

        val text = if (liveTransformMode != TextTransformMode.NONE) {
            TextTransforms.apply(rawText, liveTransformMode)
        } else {
            rawText
        }

        // Format punctuation: trim preceding space before , . ! ? : ;
        if (settings.formatPunctuation && text.length == 1 && text[0] in ",.!?:;") {
            val prev2 = ic.getTextBeforeCursor(2, 0)?.toString().orEmpty()
            if (prev2.endsWith(" ") && prev2.length >= 2 && prev2[0].isLetterOrDigit()) {
                ic.deleteSurroundingText(1, 0)
            }
            commitRaw(text)
            if (recordUndo) undoBuffer.record(EditOp.Insert(text))
            finalizeWordBoundary(text)
            maybeAutoCapitalize()
            updateSuggestions()
            return
        }

        // Word boundary (non-letter punctuation/symbols)
        val isWordChar = text.all { it.isLetter() || it == '\'' }
        if (!isWordChar) {
            finalizeWordBoundary(text)
        } else {
            currentComposingWord += text
        }

        commitRaw(text)
        if (recordUndo) undoBuffer.record(EditOp.Insert(text))
        resetTempShiftIfNeeded()
        updateSuggestions()
    }

    private fun handleSpace() {
        val ic = currentInputConnection ?: return
        val now = SystemClock.uptimeMillis()

        // Double-space shortcut (default ". ")
        val sub = settings.doubleSpaceSubstitution
        if (sub.isNotEmpty() && now - lastSpaceTimeMs in 1..380L) {
            val before = ic.getTextBeforeCursor(2, 0)?.toString().orEmpty()
            if (before.endsWith(" ") && before.length >= 2 && before[before.length - 2].isLetterOrDigit()) {
                ic.deleteSurroundingText(1, 0)
                commitRaw(sub)
                undoBuffer.record(EditOp.Replace(" ", sub))
                lastSpaceTimeMs = 0L
                maybeAutoCapitalize()
                updateSuggestions()
                return
            }
        }
        lastSpaceTimeMs = now

        // Auto-correct the typed word on Space
        lastAutoCorrected = null
        val typed = getWordBeforeCursor(ic)
        if (shouldAutoCorrect(typed)) {
            val best = predictor.suggest(
                typed,
                limit = 3,
                vowelOptional = settings.vowelOptional,
                guessMissingLetters = settings.guessMissingLetters,
                autoCorrect = true,
            ).firstOrNull { it.isCorrection }
            if (best != null && !best.word.equals(typed, ignoreCase = false)) {
                ic.deleteSurroundingText(typed.length, 0)
                ic.commitText(best.word + " ", 1)
                undoBuffer.record(EditOp.Replace(typed, best.word + " "))
                lastAutoCorrected = typed to best.word
                predictor.learnWord(best.word, lastCommittedWord, saveNew = false)
                lastCommittedWord = best.word
                currentComposingWord = ""
                maybeAutoCapitalize()
                updateSuggestions()
                return
            }
        }

        if (typed.isNotEmpty()) {
            predictor.learnWord(typed, lastCommittedWord, saveNew = settings.autoSaveNewWords)
            lastCommittedWord = typed
        }
        currentComposingWord = ""
        autoSpacePending = false
        commitRaw(" ")
        undoBuffer.record(EditOp.Insert(" "))
        maybeAutoCapitalize()
        updateSuggestions()
    }

    private fun handleBackspace(repeated: Boolean) {
        val ic = currentInputConnection ?: return
        // Backspace-to-undo-autocorrect!
        val corr = lastAutoCorrected
        if (!repeated && settings.backspaceUndoCorrection && corr != null) {
            val (orig, replacement) = corr
            val tail = ic.getTextBeforeCursor(replacement.length + 1, 0)?.toString().orEmpty()
            if (tail == "$replacement ") {
                ic.deleteSurroundingText(replacement.length + 1, 0)
                ic.commitText(orig, 1)
                lastAutoCorrected = null
                currentComposingWord = orig
                updateSuggestions()
                return
            }
            lastAutoCorrected = null
        }

        val selected = ic.getSelectedText(0)?.toString().orEmpty()
        if (selected.isNotEmpty()) {
            undoBuffer.record(EditOp.Delete(selected))
            ic.commitText("", 1)
        } else {
            val prev = ic.getTextBeforeCursor(2, 0)?.toString().orEmpty()
            if (prev.isNotEmpty()) {
                val deleteCount = if (prev.length >= 2 && Character.isSurrogatePair(prev[prev.length - 2], prev[prev.length - 1])) 2 else 1
                val deleted = prev.takeLast(deleteCount)
                if (!repeated) undoBuffer.record(EditOp.Delete(deleted))
                ic.deleteSurroundingText(deleteCount, 0)
            } else {
                sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL)
            }
        }
        currentComposingWord = getWordBeforeCursor(ic)
        maybeAutoCapitalize()
        updateSuggestions()
    }

    private fun handleEnter() {
        val ic = currentInputConnection ?: return
        val info = currentInputEditorInfo
        val action = info?.imeOptions?.and(EditorInfo.IME_MASK_ACTION) ?: EditorInfo.IME_ACTION_NONE
        val isMultiLine = info != null && (info.inputType and InputType.TYPE_TEXT_FLAG_MULTI_LINE) != 0

        finalizeWordBoundary("\n")
        if (settings.enterAsSendInIm && !isMultiLine && action != EditorInfo.IME_ACTION_NONE && action != EditorInfo.IME_ACTION_UNSPECIFIED) {
            ic.performEditorAction(action)
        } else if (action == EditorInfo.IME_ACTION_SEARCH || action == EditorInfo.IME_ACTION_GO || action == EditorInfo.IME_ACTION_SEND || action == EditorInfo.IME_ACTION_NEXT) {
            ic.performEditorAction(action)
        } else {
            commitRaw("\n")
            undoBuffer.record(EditOp.Insert("\n"))
        }
        maybeAutoCapitalize()
        updateSuggestions()
    }

    private fun handleSwipeWord(path: List<KeyPoint>, keyCenters: Map<Char, KeyPoint>) {
        if (!canPredict() || !settings.swipeTypingEnabled) return
        val matches = predictor.predictSwipe(path, keyCenters, limit = 6)
        val best = matches.firstOrNull() ?: return
        val ic = currentInputConnection ?: return
        val prefixSpace = if (settings.insertSpaceBeforeSwipe) {
            val before = ic.getTextBeforeCursor(1, 0)?.toString().orEmpty()
            if (before.isNotEmpty() && !before[0].isWhitespace()) " " else ""
        } else {
            ""
        }
        val suffixSpace = if (settings.insertSpaceAfterSwipe) " " else ""
        val word = if (currentLayer == LayerId.SHIFTED || shiftLocked) {
            best.word.replaceFirstChar { it.titlecase() }
        } else {
            best.word
        }
        val output = prefixSpace + word + suffixSpace
        commitRaw(output)
        undoBuffer.record(EditOp.Insert(output))
        predictor.learnWord(word, lastCommittedWord, saveNew = false)
        lastCommittedWord = word
        currentComposingWord = ""
        resetTempShiftIfNeeded()
        container?.candidateBar?.showSuggestions(matches)
    }

    private fun acceptSuggestion(word: String) {
        val ic = currentInputConnection ?: return
        val typed = getWordBeforeCursor(ic)
        if (word.startsWith("@") || word.startsWith(".") || word.startsWith("http")) {
            commitRaw(word)
            undoBuffer.record(EditOp.Insert(word))
        } else {
            val suffix = if (settings.insertSpaceAfterPick) " " else ""
            if (typed.isNotEmpty()) {
                ic.deleteSurroundingText(typed.length, 0)
                undoBuffer.record(EditOp.Replace(typed, word + suffix))
            } else {
                undoBuffer.record(EditOp.Insert(word + suffix))
            }
            commitRaw(word + suffix)
            predictor.learnWord(word, lastCommittedWord, saveNew = true)
            lastCommittedWord = word
        }
        currentComposingWord = ""
        lastAutoCorrected = null
        resetTempShiftIfNeeded()
        updateSuggestions()
    }

    private fun acceptCalcSuggestion(calc: CalcSuggestion) {
        val ic = currentInputConnection ?: return
        val before = ic.getTextBeforeCursor(calc.replaceLength, 0)?.toString().orEmpty()
        ic.deleteSurroundingText(calc.replaceLength, 0)
        commitRaw(calc.value)
        undoBuffer.record(EditOp.Replace(before, calc.value))
        lastCalcSuggestion = null
        updateSuggestions()
    }

    private fun promptUserWordAction(word: String) {
        val known = predictor.isKnownWord(word)
        val actions = if (known) arrayOf("Save / Boost \"$word\"", "Remove \"$word\" from User Dict")
        else arrayOf("Save \"$word\" to User Dictionary")
        showImeDialog("Dictionary", actions) { which ->
            if (which == 0) {
                predictor.learnWord(word, saveNew = true)
                Toast.makeText(this, "Saved \"$word\"", Toast.LENGTH_SHORT).show()
            } else {
                predictor.removeUserWord(word)
                Toast.makeText(this, "Removed \"$word\"", Toast.LENGTH_SHORT).show()
            }
            persistUserData()
            updateSuggestions()
        }
    }

    private fun updateSuggestions() {
        val bar = container?.candidateBar ?: return
        val ic = currentInputConnection ?: run {
            bar.showToolbar()
            return
        }

        val beforeLine = ic.getTextBeforeCursor(64, 0)?.toString().orEmpty()

        // Live inline calculator & unit conversion chip (works both with and without '=')
        lastCalcSuggestion = if (settings.inlineCalcEnabled) InlineCalculator.evaluateLive(beforeLine) else null

        val extraChips = buildList {
            if (isEmailField) addAll(listOf("@gmail.com", "@outlook.com", "@yahoo.com", ".com", ".in"))
            if (isUriField) addAll(listOf("https://", "www.", ".com", ".org", ".in", "/"))
        }

        val numToken = if (!isPasswordField || settings.predictInPasswords) getNumberBeforeCursor(ic) else ""
        if (numToken.isNotEmpty()) {
            bar.showSuggestions(emptyList(), lastCalcSuggestion, extraChips, activeToken = numToken, isNumberToken = true)
            return
        }

        if (!canPredict() || !currentLayout.prediction.type) {
            if (lastCalcSuggestion != null || extraChips.isNotEmpty()) {
                bar.showSuggestions(emptyList(), lastCalcSuggestion, extraChips)
            } else {
                bar.showToolbar()
            }
            return
        }

        val typed = getWordBeforeCursor(ic)
        if (typed.isNotEmpty()) {
            val suggestions = predictor.suggest(
                typed = typed,
                limit = 8,
                vowelOptional = settings.vowelOptional,
                guessMissingLetters = settings.guessMissingLetters,
                autoCorrect = settings.autoCorrectEnabled,
            )
            bar.showSuggestions(suggestions, lastCalcSuggestion, extraChips, activeToken = typed)
        } else {
            val afterSpace = beforeLine.endsWith(" ")
            val prevWord = if (afterSpace && settings.nextWordPrediction) {
                beforeLine.trimEnd().takeLastWhile { it.isLetter() || it == '\'' }
            } else {
                ""
            }
            val nextWords = if (prevWord.isNotEmpty()) predictor.predictNext(prevWord, limit = 6) else emptyList()
            val puncChips = if (afterSpace) listOf(",", ".", "!", "?", ";", ":") else emptyList()
            if (nextWords.isNotEmpty() || lastCalcSuggestion != null || extraChips.isNotEmpty()) {
                bar.showSuggestions(nextWords, lastCalcSuggestion, extraChips + puncChips)
            } else {
                bar.showToolbar()
            }
        }
    }

    private fun applyTransformAction(mode: TextTransformMode) {
        val ic = currentInputConnection ?: return
        val selected = ic.getSelectedText(0)?.toString().orEmpty()
        if (selected.isNotEmpty()) {
            val transformed = TextTransforms.apply(selected, mode)
            ic.commitText(transformed, 1)
            undoBuffer.record(EditOp.Replace(selected, transformed))
            container?.showPanel(ImeContainerView.Panel.KEYBOARD)
            return
        }
        val prevWord = getWordBeforeCursor(ic)
        if (mode != TextTransformMode.NONE && prevWord.isNotEmpty() && liveTransformMode == TextTransformMode.NONE) {
            val transformed = TextTransforms.apply(prevWord, mode)
            ic.deleteSurroundingText(prevWord.length, 0)
            ic.commitText(transformed, 1)
            undoBuffer.record(EditOp.Replace(prevWord, transformed))
            container?.transformPanel?.applyData(settings, liveTransformMode)
            container?.showPanel(ImeContainerView.Panel.KEYBOARD)
        } else {
            liveTransformMode = if (liveTransformMode == mode) TextTransformMode.NONE else mode
            container?.transformPanel?.applyData(settings, liveTransformMode)
            Toast.makeText(
                this,
                if (liveTransformMode == TextTransformMode.NONE) "Transform Off" else "Live Transform: ${liveTransformMode.previewLabel}",
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    private fun performUndo() {
        val ic = currentInputConnection ?: return
        val op = undoBuffer.popUndo()
        if (op == null) {
            sendCtrlCombo(KeyEvent.KEYCODE_Z)
            return
        }
        when (op) {
            is EditOp.Insert -> ic.deleteSurroundingText(op.text.length, 0)
            is EditOp.Delete -> ic.commitText(op.text, 1)
            is EditOp.Replace -> {
                ic.deleteSurroundingText(op.newText.length, 0)
                ic.commitText(op.oldText, 1)
            }
        }
        updateSuggestions()
    }

    private fun performRedo() {
        val ic = currentInputConnection ?: return
        val op = undoBuffer.popRedo()
        if (op == null) {
            sendCtrlCombo(KeyEvent.KEYCODE_Y)
            return
        }
        when (op) {
            is EditOp.Insert -> ic.commitText(op.text, 1)
            is EditOp.Delete -> ic.deleteSurroundingText(op.text.length, 0)
            is EditOp.Replace -> {
                ic.deleteSurroundingText(op.oldText.length, 0)
                ic.commitText(op.newText, 1)
            }
        }
        updateSuggestions()
    }

    private fun deletePreviousWord() {
        val ic = currentInputConnection ?: return
        val before = ic.getTextBeforeCursor(40, 0)?.toString().orEmpty()
        if (before.isEmpty()) return
        var idx = before.length
        while (idx > 0 && before[idx - 1].isWhitespace()) idx--
        while (idx > 0 && !before[idx - 1].isWhitespace()) idx--
        val count = before.length - idx
        if (count > 0) {
            undoBuffer.record(EditOp.Delete(before.substring(idx)))
            ic.deleteSurroundingText(count, 0)
        }
        updateSuggestions()
    }

    private fun moveCursor(steps: Int) {
        val code = if (steps > 0) KeyEvent.KEYCODE_DPAD_RIGHT else KeyEvent.KEYCODE_DPAD_LEFT
        repeat(kotlin.math.abs(steps).coerceAtMost(8)) {
            sendDownUpKeyEvents(code)
        }
    }

    private fun handleTwoFingerSwipe(direction: Int) {
        when (direction) {
            0 -> performUndo()
            2 -> performRedo()
            3 -> requestHideSelf(0)
            1 -> togglePanel(ImeContainerView.Panel.EMOJI)
        }
    }

    private fun sendModifiedChar(text: String) {
        val ch = text.firstOrNull()?.lowercaseChar() ?: return
        val keyCode = KeyEvent.keyCodeFromString("KEYCODE_${ch.uppercaseChar()}")
        if (keyCode != KeyEvent.KEYCODE_UNKNOWN) {
            var meta = 0
            if (ctrlActive) meta = meta or KeyEvent.META_CTRL_ON or KeyEvent.META_CTRL_LEFT_ON
            if (altActive) meta = meta or KeyEvent.META_ALT_ON or KeyEvent.META_ALT_LEFT_ON
            if (currentLayer == LayerId.SHIFTED || shiftLocked) {
                meta = meta or KeyEvent.META_SHIFT_ON or KeyEvent.META_SHIFT_LEFT_ON
            }
            val now = SystemClock.uptimeMillis()
            currentInputConnection?.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0, meta))
            currentInputConnection?.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0, meta))
        }
        ctrlActive = false
        altActive = false
        syncViewState()
    }

    private fun sendCtrlCombo(keyCode: Int) {
        val now = SystemClock.uptimeMillis()
        val meta = KeyEvent.META_CTRL_ON or KeyEvent.META_CTRL_LEFT_ON
        currentInputConnection?.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0, meta))
        currentInputConnection?.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0, meta))
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (settings.volumeCursorEnabled && isInputViewShown) {
            val mapped = PhysicalKeyHandler.mapVolumeKeyToDpad(keyCode)
            if (mapped != null) {
                sendDownUpKeyEvents(mapped)
                return true
            }
        }
        if (settings.shiftSpaceToggleOsk && keyCode == KeyEvent.KEYCODE_SPACE && event.isShiftPressed) {
            if (isInputViewShown) requestHideSelf(0) else requestShowSelf(0)
            return true
        }
        if (settings.shiftBackspaceSwitchLang && keyCode == KeyEvent.KEYCODE_DEL && event.isShiftPressed) {
            cycleLayout(1)
            return true
        }
        if (settings.physicalRemap != org.openokeyboard.prefs.PhysicalRemap.NONE && event.unicodeChar > 0) {
            val ch = event.unicodeChar.toChar()
            val mapped = PhysicalKeyHandler.remapChar(ch, settings.physicalRemap)
            if (mapped != ch) {
                commitRaw(mapped.toString())
                return true
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    private fun cycleLayout(delta: Int) {
        val list = allEnabledLayouts()
        val idx = list.indexOfFirst { it.id == currentLayout.id }.takeIf { it >= 0 } ?: 0
        val next = list[(idx + delta + list.size) % list.size]
        switchToLayout(next.id)
    }

    private fun switchToLayout(id: String) {
        settings = store.update { it.copy(activeLayoutId = id) }
        currentLayout = resolveLayout(id)
        currentLayer = LayerId.MAIN
        shiftLocked = false
        syncViewState()
        updateSuggestions()
        Toast.makeText(this, currentLayout.title, Toast.LENGTH_SHORT).show()
    }

    private fun showQuickLayoutDialog() {
        val layouts = allEnabledLayouts() + store.loadDiyLayouts()
            .filter { diy -> allEnabledLayouts().none { it.id == diy.id } }
            .map { resolveLayout(it.id) }
        val names = (layouts.map { it.title } + "Manage Languages & DIY Layouts…").toTypedArray()
        showImeDialog("Switch Layout", names) { which ->
            if (which == layouts.size) {
                startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } else {
                switchToLayout(layouts[which].id)
            }
        }
    }

    private fun showQuickThemeDialog() {
        val token = container?.windowToken ?: window?.window?.attributes?.token ?: return
        ThemePickerDialog.show(
            context = this,
            windowToken = token,
            presets = ThemePalette.PRESETS,
            onSelectPreset = { chosenPalette, suggestedStyle ->
                settings = store.update { it.copy(palette = chosenPalette, style = suggestedStyle) }
                container?.applyContainerGeometry(settings)
                syncViewState()
                updateSuggestions()
            },
            onOpenMore = {
                startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            },
        )
    }

    private fun showAboutDialog() {
        showImeDialog(
            "Open O-Keyboard",
            arrayOf("v0.3.0 • 100% Offline • Zero INTERNET Permission", "Open Settings & Studio"),
        ) { which ->
            if (which == 1) {
                startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
    }

    private fun openExpandedTransform() {
        val view = container ?: return
        val ic = currentInputConnection
        val selected = ic?.getSelectedText(0)?.toString().orEmpty()
        val token = if (selected.isEmpty() && ic != null) getTokenBeforeCursor(ic) else ""
        val target = selected.ifEmpty { token }
        val replaceLen = if (selected.isEmpty()) token.length else 0
        view.transformPanel.applyData(settings, liveTransformMode, target, replaceLen)
        view.showPanel(ImeContainerView.Panel.TRANSFORM)
    }

    private fun wrapWithPair(open: String, close: String) {
        val ic = currentInputConnection ?: return
        val selected = ic.getSelectedText(0)?.toString().orEmpty()
        if (selected.isNotEmpty()) {
            val wrapped = "$open$selected$close"
            undoBuffer.record(EditOp.Replace(selected, wrapped))
            ic.commitText(wrapped, 1)
        } else {
            val pair = "$open$close"
            undoBuffer.record(EditOp.Insert(pair))
            ic.commitText(pair, 1)
            sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_LEFT)
        }
        updateSuggestions()
    }

    private fun showImeDialog(title: String, items: Array<String>, onPick: (Int) -> Unit) {
        val dialog = AlertDialog.Builder(this)
            .setTitle(title)
            .setItems(items) { _, which -> onPick(which) }
            .setNegativeButton("Cancel", null)
            .create()
        val token = container?.windowToken ?: window?.window?.attributes?.token ?: return
        dialog.window?.let { win ->
            val lp = win.attributes
            lp.token = token
            lp.type = WindowManager.LayoutParams.TYPE_APPLICATION_ATTACHED_DIALOG
            win.attributes = lp
            win.addFlags(WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM)
        }
        dialog.show()
    }

    private fun toggleLayer(target: LayerId) {
        currentLayer = if (currentLayer == target) LayerId.MAIN else target
        if (currentLayer != LayerId.EDIT) editLocked = false
        syncViewState()
    }

    private fun togglePanel(target: ImeContainerView.Panel) {
        val view = container ?: return
        if (view.currentPanel() == target) {
            view.showPanel(ImeContainerView.Panel.KEYBOARD)
            return
        }
        when (target) {
            ImeContainerView.Panel.EMOJI -> view.emojiPanel.applyData(settings, store.loadRecentEmojis(), loadCustomEmojis())
            ImeContainerView.Panel.CLIPBOARD -> refreshClipboardPanelIfVisible(force = true)
            ImeContainerView.Panel.TRANSFORM -> {
                val ic = currentInputConnection
                val selected = ic?.getSelectedText(0)?.toString().orEmpty()
                val token = if (selected.isEmpty() && ic != null) getTokenBeforeCursor(ic) else ""
                val targetTxt = selected.ifEmpty { token }
                val replaceLen = if (selected.isEmpty()) token.length else 0
                view.transformPanel.applyData(settings, liveTransformMode, targetTxt, replaceLen)
            }
            ImeContainerView.Panel.TOOL_MENU -> view.toolMenu.applyData(settings)
            ImeContainerView.Panel.KEYBOARD -> {}
        }
        view.showPanel(target)
    }

    private fun refreshClipboardPanelIfVisible(force: Boolean = false) {
        val view = container ?: return
        if (force || view.currentPanel() == ImeContainerView.Panel.CLIPBOARD) {
            view.clipboardPanel.applyData(settings, clipboardHistory.list())
        }
    }

    private fun saveClipboard() {
        store.prefs.edit().putString("clipboard_history_v1", clipboardHistory.toJson()).apply()
    }

    private fun loadCustomEmojis(): List<String> = buildList {
        for (i in 0..59) {
            val slot = store.getCustomEmojiSlot(i).trim()
            if (slot.isNotEmpty()) {
                addAll(slot.lines().map { it.trim() }.filter { it.isNotEmpty() })
            }
        }
    }

    private fun loadWallpaperBitmap(uriStr: String?): Bitmap? {
        if (uriStr.isNullOrBlank()) return null
        return runCatching {
            contentResolver.openInputStream(Uri.parse(uriStr))?.use { stream ->
                BitmapFactory.decodeStream(stream)
            }
        }.getOrNull()
    }

    private fun syncViewState() {
        val altLangs = allEnabledLayouts()
            .filter { it.id != currentLayout.id && !it.id.startsWith("en_qwerty") && it.id != "en_dev_fn" && it.id != "en_4d_compact" }
            .take(2)
            .map { it.id to it.title.substringBefore(" (") }
            .ifEmpty { listOf("hi_devanagari" to "हिन्दी", "bn_bengali" to "বাংলা") }
        container?.keyboardView?.setQuickLanguages(altLangs)
        container?.keyboardView?.applyState(
            newSettings = settings,
            newLayout = currentLayout,
            newLayer = currentLayer,
            newShiftLocked = shiftLocked,
            newCtrlActive = ctrlActive,
            newAltActive = altActive,
            newEditLocked = editLocked,
            newEnterKind = enterKind,
            newWallpaper = cachedWallpaper,
        )
    }

    private fun maybeAutoCapitalize() {
        if (!settings.autoCapEnabled || shiftLocked || currentLayer !in setOf(LayerId.MAIN, LayerId.SHIFTED)) return
        val ic = currentInputConnection ?: return
        val before = ic.getTextBeforeCursor(4, 0)?.toString().orEmpty()
        val shouldCap = before.isEmpty() || before.endsWith("\n") ||
            before.trimEnd().let { it.endsWith('.') || it.endsWith('!') || it.endsWith('?') } && before.endsWith(' ')
        currentLayer = if (shouldCap) LayerId.SHIFTED else LayerId.MAIN
        syncViewState()
    }

    private fun resetTempShiftIfNeeded() {
        if (currentLayer == LayerId.SHIFTED && !shiftLocked) {
            currentLayer = LayerId.MAIN
            syncViewState()
        }
    }

    private fun finalizeWordBoundary(separator: String) {
        val ic = currentInputConnection ?: return
        val w = getWordBeforeCursor(ic)
        if (w.isNotEmpty()) {
            predictor.learnWord(w, lastCommittedWord, saveNew = settings.autoSaveNewWords)
            lastCommittedWord = w
        }
        currentComposingWord = ""
        if (separator == "\n") lastCommittedWord = ""
    }

    private fun shouldAutoCorrect(typed: String): Boolean {
        if (!settings.autoCorrectEnabled || !canPredict() || typed.length < 2) return false
        if (settings.autoCorrectExceptDigits && typed.any { it.isDigit() }) return false
        if (settings.autoCorrectExceptUppercase && typed.drop(1).any { it.isUpperCase() }) return false
        return true
    }

    private fun canPredict(): Boolean =
        settings.predictionEnabled && (!isPasswordField || settings.predictInPasswords)

    private fun getWordBeforeCursor(ic: android.view.inputmethod.InputConnection): String {
        val before = ic.getTextBeforeCursor(32, 0)?.toString().orEmpty()
        return before.takeLastWhile { it.isLetter() || it == '\'' }
    }

    private fun getNumberBeforeCursor(ic: android.view.inputmethod.InputConnection): String {
        val before = ic.getTextBeforeCursor(24, 0)?.toString().orEmpty()
        val tok = before.takeLastWhile { !it.isWhitespace() }
        return if (tok.isNotEmpty() && tok.all { it.isDigit() || it == '.' || it == ',' }) tok else ""
    }

    private fun getTokenBeforeCursor(ic: android.view.inputmethod.InputConnection): String {
        val before = ic.getTextBeforeCursor(32, 0)?.toString().orEmpty()
        return before.takeLastWhile { it.isLetterOrDigit() || it == '\'' || it == '_' }
    }

    private fun commitRaw(text: String) {
        currentInputConnection?.commitText(text, 1)
    }

    private fun launchVoiceIme() {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager ?: return
        val switched = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                switchToNextInputMethod(false)
            } else {
                imm.showInputMethodPicker()
                true
            }
        }.getOrDefault(false)
        if (!switched) Toast.makeText(this, "No voice input method available", Toast.LENGTH_SHORT).show()
    }

    private fun persistUserData() {
        store.prefs.edit().putString("user_dict_v1", predictor.exportUserDataJson()).apply()
        saveClipboard()
    }

    private fun absDiff(a: Int, b: Int): Int = kotlin.math.abs(a - b)
}
