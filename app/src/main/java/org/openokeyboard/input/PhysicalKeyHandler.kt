package org.openokeyboard.input

import android.view.KeyEvent
import org.openokeyboard.prefs.PhysicalRemap

object PhysicalKeyHandler {

    private const val QWERTY = "qwertyuiopasdfghjkl;zxcvbnm,./"
    private const val DVORAK = "',.pyfgcrlaoeuidhtns;qjkxbmwvz"
    private const val COLEMAK = "qwfpgjluy;arstdhneiozxcvbkm,./"
    private const val QWERTZ = "qwertzuiopasdfghjkl;yxcvbnm,./"

    fun remapChar(ch: Char, remap: PhysicalRemap): Char {
        if (remap == PhysicalRemap.NONE) return ch
        val lower = ch.lowercaseChar()
        val idx = QWERTY.indexOf(lower)
        if (idx == -1) return ch
        val target = when (remap) {
            PhysicalRemap.DVORAK -> DVORAK[idx]
            PhysicalRemap.COLEMAK -> COLEMAK[idx]
            PhysicalRemap.QWERTZ -> QWERTZ[idx]
            PhysicalRemap.NONE -> lower
        }
        return if (ch.isUpperCase()) target.uppercaseChar() else target
    }

    fun mapVolumeKeyToDpad(keyCode: Int): Int? = when (keyCode) {
        KeyEvent.KEYCODE_VOLUME_UP -> KeyEvent.KEYCODE_DPAD_LEFT
        KeyEvent.KEYCODE_VOLUME_DOWN -> KeyEvent.KEYCODE_DPAD_RIGHT
        else -> null
    }
}
