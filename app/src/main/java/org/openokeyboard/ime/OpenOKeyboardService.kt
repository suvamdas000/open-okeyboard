package org.openokeyboard.ime

import android.content.Intent
import android.inputmethodservice.InputMethodService
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import org.openokeyboard.layout.JsonLayoutParser
import org.openokeyboard.layout.KeySpec
import org.openokeyboard.layout.KeyboardLayout
import org.openokeyboard.layout.LayerId
import org.openokeyboard.theme.ThemePalette
import org.openokeyboard.theme.ThemeSettingsCodec
import org.openokeyboard.ui.KeyboardCanvasView
import org.openokeyboard.ui.MainActivity

class OpenOKeyboardService : InputMethodService(), KeyboardCanvasView.Listener {

    private var keyboardView: KeyboardCanvasView? = null
    private var currentLayout: KeyboardLayout = JsonLayoutParser.defaultQwerty()
    private var currentLayer: LayerId = LayerId.MAIN
    private var shiftLocked: Boolean = false

    override fun onCreateInputView(): View {
        val view = KeyboardCanvasView(this)
        view.listener = this
        loadSavedConfig(view)
        keyboardView = view
        return view
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        keyboardView?.let { loadSavedConfig(it) }
    }

    private fun loadSavedConfig(view: KeyboardCanvasView) {
        val prefs = getSharedPreferences("open_okeyboard_prefs", MODE_PRIVATE)
        val layoutJson = prefs.getString("diy_layout_json", null)
        currentLayout = if (!layoutJson.isNullOrBlank()) {
            runCatching { JsonLayoutParser.parse(layoutJson) }.getOrElse { JsonLayoutParser.defaultQwerty() }
        } else {
            JsonLayoutParser.defaultQwerty()
        }

        val themeText = prefs.getString("theme_settings", null)
        val palette = if (!themeText.isNullOrBlank()) {
            runCatching {
                ThemeSettingsCodec.applyColors(ThemePalette.DARK, ThemeSettingsCodec.decodeSettings(themeText))
            }.getOrElse { ThemePalette.DARK }
        } else {
            ThemePalette.DARK
        }

        view.setKeyboardLayout(currentLayout)
        view.setThemePalette(palette)
        view.setLayer(currentLayer)
    }

    override fun onKeyAction(key: KeySpec, swipe: KeyboardCanvasView.SwipeDirection) {
        val ic = currentInputConnection ?: return
        when (key) {
            is KeySpec.Literal -> {
                ic.commitText(key.text, 1)
                if (currentLayer == LayerId.SHIFTED && !shiftLocked) {
                    setLayer(LayerId.MAIN)
                }
            }

            is KeySpec.FourWay -> {
                val out = when (swipe) {
                    KeyboardCanvasView.SwipeDirection.NONE -> key.center
                    KeyboardCanvasView.SwipeDirection.LEFT -> key.left.ifEmpty { key.center }
                    KeyboardCanvasView.SwipeDirection.UP -> key.up.ifEmpty { key.center }
                    KeyboardCanvasView.SwipeDirection.RIGHT -> key.right.ifEmpty { key.center }
                    KeyboardCanvasView.SwipeDirection.DOWN -> key.down.ifEmpty { key.center }
                }
                if (out.isNotEmpty()) ic.commitText(out, 1)
            }

            is KeySpec.Special -> handleSpecialKey(key.token)

            is KeySpec.Dynamic -> {
                when (key.prefix) {
                    "ALTGR", "SYM", "123" -> {
                        if (key.payload.isNotEmpty()) ic.commitText(key.payload, 1)
                        else toggleLayer(LayerId.SYM)
                    }
                    "EMJ" -> ic.commitText("😀", 1)
                }
            }
        }
    }

    private fun handleSpecialKey(token: String) {
        val ic = currentInputConnection ?: return
        when (token) {
            "SHIFT" -> {
                if (currentLayer == LayerId.SHIFTED) {
                    shiftLocked = !shiftLocked
                    if (!shiftLocked) setLayer(LayerId.MAIN)
                } else {
                    shiftLocked = false
                    setLayer(LayerId.SHIFTED)
                }
            }
            "SYM", "123" -> toggleLayer(if (token == "123") LayerId.NUM else LayerId.SYM)
            "ALTGR" -> toggleLayer(LayerId.ALT_GR)
            "EDIT" -> toggleLayer(LayerId.EDIT)
            "FN" -> toggleLayer(LayerId.FN)
            "DEL" -> ic.deleteSurroundingText(1, 0)
            "FDEL" -> ic.deleteSurroundingText(0, 1)
            "SPACE" -> ic.commitText(" ", 1)
            "TAB" -> ic.commitText("\t", 1)
            "ENTER" -> ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER))
            "HIDE" -> requestHideSelf(0)
            "EMOJI" -> ic.commitText("😊", 1)
            "TOOL" -> {
                val intent = Intent(this, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                startActivity(intent)
            }
            "LEFT" -> sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_LEFT)
            "RIGHT" -> sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_RIGHT)
            "UP" -> sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_UP)
            "DOWN" -> sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_DOWN)
        }
    }

    private fun toggleLayer(target: LayerId) {
        setLayer(if (currentLayer == target) LayerId.MAIN else target)
    }

    private fun setLayer(layer: LayerId) {
        currentLayer = layer
        keyboardView?.setLayer(layer)
    }
}
