package org.openokeyboard.ui

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import org.openokeyboard.layout.JsonLayoutParser
import org.openokeyboard.theme.ThemePalette
import org.openokeyboard.theme.ThemeSettingsCodec

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences("open_okeyboard_prefs", MODE_PRIVATE)
        val pad = (16 * resources.displayMetrics.density).toInt()

        val root = ScrollView(this)
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }

        val header = TextView(this).apply {
            text = "Open O-Keyboard (Clean-Room Alpha)\n100% Offline • DIY JSON Layouts • 19-Slot Themes"
            textSize = 18f
        }
        col.addView(header)

        val enableBtn = Button(this).apply {
            text = "1. Enable Open O-Keyboard in System Settings"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
            }
        }
        col.addView(enableBtn)

        val pickBtn = Button(this).apply {
            text = "2. Switch Active Keyboard"
            setOnClickListener {
                val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
                imm.showInputMethodPicker()
            }
        }
        col.addView(pickBtn)

        val testInput = EditText(this).apply {
            hint = "3. Tap here to test typing..."
        }
        col.addView(testInput)

        val layoutLabel = TextView(this).apply {
            text = "\nDIY Layout JSON (optional):"
        }
        col.addView(layoutLabel)

        val layoutInput = EditText(this).apply {
            setText(prefs.getString("diy_layout_json", "") ?: "")
            hint = """{"title":"My Layout","onScreen":{"main":["qwertyuiop","asdfghjkl","[SHIFT]zxcvbnm[DEL]","[SYM][SPACE][][][ENTER]"]}}"""
            minLines = 4
        }
        col.addView(layoutInput)

        val applyLayoutBtn = Button(this).apply {
            text = "Save DIY Layout JSON"
            setOnClickListener {
                val raw = layoutInput.text.toString().trim()
                if (raw.isEmpty()) {
                    prefs.edit().remove("diy_layout_json").apply()
                    Toast.makeText(this@MainActivity, "Reset to default QWERTY", Toast.LENGTH_SHORT).show()
                } else {
                    runCatching { JsonLayoutParser.parse(raw) }
                        .onSuccess {
                            prefs.edit().putString("diy_layout_json", raw).apply()
                            Toast.makeText(this@MainActivity, "Saved layout: ${it.title}", Toast.LENGTH_SHORT).show()
                        }
                        .onFailure {
                            Toast.makeText(this@MainActivity, "Invalid JSON: ${it.message}", Toast.LENGTH_LONG).show()
                        }
                }
            }
        }
        col.addView(applyLayoutBtn)

        val lightThemeBtn = Button(this).apply {
            text = "Apply Light Theme Preset"
            setOnClickListener {
                prefs.edit().putString("theme_settings", ThemeSettingsCodec.encodeTheme(ThemePalette.LIGHT)).apply()
                Toast.makeText(this@MainActivity, "Applied Light theme", Toast.LENGTH_SHORT).show()
            }
        }
        col.addView(lightThemeBtn)

        val darkThemeBtn = Button(this).apply {
            text = "Apply Dark Theme Preset"
            setOnClickListener {
                prefs.edit().putString("theme_settings", ThemeSettingsCodec.encodeTheme(ThemePalette.DARK)).apply()
                Toast.makeText(this@MainActivity, "Applied Dark theme", Toast.LENGTH_SHORT).show()
            }
        }
        col.addView(darkThemeBtn)

        root.addView(col)
        setContentView(root)
    }
}
