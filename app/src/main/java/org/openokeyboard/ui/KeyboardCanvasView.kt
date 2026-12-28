package org.openokeyboard.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import org.openokeyboard.dict.KeyPoint
import org.openokeyboard.input.AltChars
import org.openokeyboard.layout.JsonLayoutParser
import org.openokeyboard.layout.KeySpec
import org.openokeyboard.layout.KeyboardLayout
import org.openokeyboard.layout.KeyboardRow
import org.openokeyboard.layout.LayerId
import org.openokeyboard.prefs.BackspaceMode
import org.openokeyboard.prefs.KeyboardSettings
import org.openokeyboard.prefs.SpaceSlideAction
import org.openokeyboard.theme.KeyboardStyle
import java.util.Locale
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt

class KeyboardCanvasView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    enum class EnterKind { RETURN, SEARCH, SEND, GO, NEXT, DONE }

    interface Listener {
        fun onKeyTap(key: KeySpec)
        fun onTextOutput(text: String, isAlternative: Boolean = false)
        fun onSpecialKey(token: String, repeated: Boolean = false)
        fun onSwipeWord(path: List<KeyPoint>, keyCenters: Map<Char, KeyPoint>)
        fun onMoveCursor(steps: Int)
        fun onDeleteWord()
        fun onCycleLanguage(delta: Int)
        fun onSpaceLongPress()
        fun onTwoFingerSwipe(direction: Int) // 0=left, 1=up, 2=right, 3=down
        fun onKeyDownFeedback(key: KeySpec)
        fun onResizeDelta(dwPx: Int, dhPx: Int, dxPx: Int, dyPx: Int)
        fun onExitResizeMode()
        fun onToggleFloating()
        fun onToggleSplit()
    }

    var listener: Listener? = null

    private var settings: KeyboardSettings = KeyboardSettings()
    private var layout: KeyboardLayout = JsonLayoutParser.defaultQwerty()
    private var activeLayer: LayerId = LayerId.MAIN
    private var shiftLocked: Boolean = false
    private var ctrlActive: Boolean = false
    private var altActive: Boolean = false
    private var editLocked: Boolean = false
    private var enterKind: EnterKind = EnterKind.RETURN
    private var wallpaperBitmap: Bitmap? = null
    private var resizeMode: Boolean = false
    private var languagePreviewText: String? = null
    private var isSlidingModifier: Boolean = false

    private data class KeyHitbox(val rect: RectF, val key: KeySpec, val isRowShift: Boolean = false)

    private val hitboxes = mutableListOf<KeyHitbox>()
    private val keyCenters = LinkedHashMap<Char, KeyPoint>()

    private data class PointerState(
        val id: Int,
        val downX: Float,
        val downY: Float,
        var lastX: Float,
        var lastY: Float,
        var hitbox: KeyHitbox?,
        var isSwipingWord: Boolean = false,
        val trail: MutableList<KeyPoint> = mutableListOf(),
        var spaceAccumX: Float = 0f,
        var spaceConsumed: Boolean = false,
        var delAccumX: Float = 0f,
        var delConsumed: Boolean = false,
        var altPopupItems: List<String>? = null,
        var altSelectedIdx: Int = 0,
        var fourWayPreview: String? = null,
        var slideModifierOrigin: KeySpec.Special? = null,
        var longPressTriggered: Boolean = false,
        var downTimeMs: Long = 0L,
    )

    private val pointers = LinkedHashMap<Int, PointerState>()
    private var activeTwoFinger: Boolean = false
    private var twoFingerStartX = 0f
    private var twoFingerStartY = 0f
    private var resizeDragCorner: Int = 0 // 1=move, 2=resize
    private var resizeLastX = 0f
    private var resizeLastY = 0f

    private val handler = Handler(Looper.getMainLooper())
    private var pendingLongPress: Runnable? = null
    private var pendingRepeat: Runnable? = null

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val keyPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.RIGHT }
    private val hintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val iconPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val iconFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val trailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val trailPath = Path()
    private val popupRect = RectF()
    private val resizeMoveRect = RectF()
    private val resizeCornerRect = RectF()
    private val resizeDoneRect = RectF()
    private val resizeFloatRect = RectF()
    private val resizeSplitRect = RectF()

    private val density = resources.displayMetrics.density
    private val scaledDensity = resources.displayMetrics.scaledDensity

    fun applyState(
        newSettings: KeyboardSettings,
        newLayout: KeyboardLayout,
        newLayer: LayerId,
        newShiftLocked: Boolean,
        newCtrlActive: Boolean,
        newAltActive: Boolean,
        newEditLocked: Boolean,
        newEnterKind: EnterKind,
        newWallpaper: Bitmap? = wallpaperBitmap,
        newResizeMode: Boolean = resizeMode,
    ) {
        val heightChanged = newSettings.rowHeightDp != settings.rowHeightDp ||
            newSettings.keyGapVDp != settings.keyGapVDp ||
            newSettings.outerPaddingDp != settings.outerPaddingDp ||
            newLayout.rowsFor(newLayer).size != layout.rowsFor(activeLayer).size
        settings = newSettings
        layout = newLayout
        activeLayer = newLayer
        shiftLocked = newShiftLocked
        ctrlActive = newCtrlActive
        altActive = newAltActive
        editLocked = newEditLocked
        enterKind = newEnterKind
        wallpaperBitmap = newWallpaper
        resizeMode = newResizeMode
        alpha = (settings.opacityPercent / 100f).coerceIn(0.3f, 1f)
        if (heightChanged) requestLayout()
        invalidate()
    }

    fun getKeyCenters(): Map<Char, KeyPoint> = keyCenters

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val rows = layout.rowsFor(activeLayer).size.coerceAtLeast(1)
        val rowH = settings.rowHeightDp * density
        val gapV = settings.keyGapVDp * density
        val pad = settings.outerPaddingDp * density
        val total = (pad * 2 + rows * rowH + max(0, rows - 1) * gapV).roundToInt()
        setMeasuredDimension(width, total)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val p = settings.palette
        val style = settings.style

        // Background + optional wallpaper
        bgPaint.color = p.background
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)
        wallpaperBitmap?.let { bmp ->
            val dst = RectF(0f, 0f, width.toFloat(), height.toFloat())
            canvas.drawBitmap(bmp, null, dst, null)
            bgPaint.color = ((settings.wallpaperDimPercent * 2.55f).toInt().coerceIn(0, 230) shl 24)
            canvas.drawRect(dst, bgPaint)
        }

        hitboxes.clear()
        keyCenters.clear()

        val rows = layout.rowsFor(activeLayer)
        if (rows.isEmpty()) return

        val pad = settings.outerPaddingDp * density
        val gapH = settings.keyGapHDp * density
        val gapV = settings.keyGapVDp * density
        val rowH = settings.rowHeightDp * density
        val radius = if (style == KeyboardStyle.PILL) rowH * 0.45f else settings.cornerRadiusDp * density
        val splitGap = if (settings.splitMode) settings.splitGapDp * density else 0f

        textPaint.typeface = if (settings.boldText) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        textPaint.textSize = settings.mainFontSizeSp * scaledDensity
        subPaint.typeface = Typeface.DEFAULT
        subPaint.textSize = settings.subFontSizeSp * scaledDensity
        hintPaint.textSize = (settings.subFontSizeSp - 1.5f).coerceAtLeast(7f) * scaledDensity

        val pressedKeys = pointers.values.mapNotNull { it.hitbox?.key }.toSet()

        var y = pad
        for (rowIdx in rows.indices) {
            val row = rows[rowIdx]
            if (row.keys.isNotEmpty()) {
                val keys = adjustBottomRow(row, rowIdx == rows.lastIndex)
                val totalWeight = keys.sumOf { it.weight.toDouble() }.toFloat().coerceAtLeast(1f)
                val usableW = (width - pad * 2 - splitGap).coerceAtLeast(1f)
                val unitW = usableW / totalWeight
                val midWeight = totalWeight / 2f

                var accWeight = 0f
                var x = pad
                var splitApplied = false
                for (key in keys) {
                    if (splitGap > 0f && !splitApplied && accWeight >= midWeight - 0.01f) {
                        x += splitGap
                        splitApplied = true
                    }
                    val w = unitW * key.weight
                    val rect = RectF(
                        x + gapH * 0.5f,
                        y,
                        x + w - gapH * 0.5f,
                        y + rowH,
                    )
                    val hb = KeyHitbox(rect, key)
                    hitboxes += hb

                    if (key is KeySpec.Literal && key.text.length == 1) {
                        keyCenters[key.text[0].lowercaseChar()] = KeyPoint(rect.centerX(), rect.centerY())
                    }

                    val isPressed = key in pressedKeys
                    drawKey(canvas, rect, key, isPressed, radius, style)
                    x += w
                    accWeight += key.weight
                }
            }
            y += rowH + gapV
        }

        // Draw glide / swipe typing trail
        drawSwipeTrails(canvas)

        // Draw floating key preview bubbles & alt-char pickers
        drawPopups(canvas)

        // Draw floating language switch indicator badge while sliding spacebar
        languagePreviewText?.let { langBadge ->
            val bw = 180f * density
            val bh = 38f * density
            popupRect.set(width / 2f - bw / 2f, 6f * density, width / 2f + bw / 2f, 6f * density + bh)
            keyPaint.color = p.popup
            canvas.drawRoundRect(popupRect, 10f * density, 10f * density, keyPaint)
            textPaint.color = p.popupText
            textPaint.textSize = 15f * scaledDensity
            val ty = popupRect.centerY() - (textPaint.descent() + textPaint.ascent()) / 2f
            canvas.drawText(langBadge, popupRect.centerX(), ty, textPaint)
        }

        if (resizeMode) {
            drawResizeOverlay(canvas)
        }
    }

    private fun adjustBottomRow(row: KeyboardRow, isLastRow: Boolean): List<KeySpec> {
        if (!isLastRow) return row.keys
        val list = row.keys.toMutableList()
        if (settings.longSpaceBar) {
            val idx = list.indexOfFirst { it is KeySpec.Special && it.token == "SPACE" }
            if (idx >= 0) {
                val sp = list[idx] as KeySpec.Special
                list[idx] = sp.copy(weight = sp.weight + 1.5f)
            }
        }
        if (settings.shiftAtBottom && list.none { it is KeySpec.Special && it.token == "SHIFT" }) {
            list.add(0, KeySpec.Special("SHIFT", "Shift", 1.1f))
        }
        return list
    }

    private fun drawKey(
        canvas: Canvas,
        rect: RectF,
        key: KeySpec,
        isPressed: Boolean,
        radius: Float,
        style: KeyboardStyle,
    ) {
        val p = settings.palette
        val isSpace = key is KeySpec.Special && key.token == "SPACE"
        val isEnter = key is KeySpec.Special && key.token == "ENTER"
        val isFunc = key is KeySpec.Special || (key is KeySpec.Dynamic && key.prefix in setOf("SYM", "ALTGR", "123", "FN", "EDIT"))
        val isActiveMod = isModifierActive(key)

        val fillColor = when {
            isPressed -> p.highlight
            isActiveMod -> p.highlight
            isEnter -> p.highlight
            isSpace -> p.spaceBar
            isFunc -> p.key2
            else -> p.key1
        }
        val fgColor = when {
            isPressed || isActiveMod || isEnter -> p.resolvedPopupText()
            isSpace -> p.resolvedSpaceBarText()
            isFunc -> p.resolvedText2()
            else -> p.text1
        }

        // Shadow for Raised 3D / Outlined
        if (style == KeyboardStyle.RAISED_3D || style == KeyboardStyle.OUTLINED) {
            val sColor = if (isFunc) p.key2Shadow else p.key1Shadow
            if ((sColor ushr 24) > 0) {
                shadowPaint.color = sColor
                val offset = if (style == KeyboardStyle.RAISED_3D) 2.5f * density else 1.2f * density
                canvas.drawRoundRect(
                    RectF(rect.left, rect.top + offset, rect.right, rect.bottom + offset),
                    radius,
                    radius,
                    shadowPaint,
                )
            }
        }

        // Key body
        if (style != KeyboardStyle.MINIMAL || isPressed || isSpace || isActiveMod || isEnter) {
            keyPaint.color = fillColor
            canvas.drawRoundRect(rect, radius, radius, keyPaint)
        }

        // Key border
        if (style == KeyboardStyle.OUTLINED || style == KeyboardStyle.HIGH_CONTRAST) {
            strokePaint.strokeWidth = if (style == KeyboardStyle.HIGH_CONTRAST) 1.6f * density else 0.8f * density
            strokePaint.color = if (style == KeyboardStyle.HIGH_CONTRAST) p.text1 else adjustAlpha(fgColor, 0x33)
            canvas.drawRoundRect(rect, radius, radius, strokePaint)
        }

        // Draw active lock bar for locked modifiers
        if (isActiveMod && (
                (key is KeySpec.Special && key.token == "SHIFT" && shiftLocked) ||
                    (key is KeySpec.Special && key.token == "EDIT" && editLocked)
                )
        ) {
            iconFillPaint.color = p.popupText
            val barW = rect.width() * 0.36f
            canvas.drawRoundRect(
                RectF(rect.centerX() - barW / 2f, rect.bottom - 5f * density, rect.centerX() + barW / 2f, rect.bottom - 2.5f * density),
                2f * density,
                2f * density,
                iconFillPaint,
            )
        }

        // Draw Spacebar content
        if (isSpace) {
            val label = if (settings.showSpaceLang) {
                "‹  ${layout.title.substringBefore(" (")}  ›"
            } else {
                ""
            }
            if (label.isNotEmpty()) {
                textPaint.color = fgColor
                textPaint.textSize = (settings.mainFontSizeSp * 0.68f) * scaledDensity
                val ty = rect.centerY() - (textPaint.descent() + textPaint.ascent()) / 2f
                canvas.drawText(label, rect.centerX(), ty, textPaint)
                textPaint.textSize = settings.mainFontSizeSp * scaledDensity
            }
            return
        }

        // Draw vector icons for common special keys
        if (key is KeySpec.Special && drawSpecialIcon(canvas, rect, key.token, fgColor)) {
            return
        }

        // Draw 4D/8D directional key mini-hints
        if (key is KeySpec.FourWay) {
            val center = formatLabel(key.center)
            textPaint.color = fgColor
            textPaint.textSize = (settings.mainFontSizeSp * 0.92f) * scaledDensity
            val ty = rect.centerY() - (textPaint.descent() + textPaint.ascent()) / 2f
            canvas.drawText(center, rect.centerX(), ty, textPaint)

            if (settings.showSubLabels) {
                hintPaint.color = if (isPressed) p.popupText else p.subText1
                val mx = rect.width() * 0.28f
                val my = rect.height() * 0.30f
                val baseY = rect.centerY() - (hintPaint.descent() + hintPaint.ascent()) / 2f
                if (key.up.isNotEmpty()) canvas.drawText(compactHint(key.up), rect.centerX(), baseY - my, hintPaint)
                if (key.down.isNotEmpty()) canvas.drawText(compactHint(key.down), rect.centerX(), baseY + my, hintPaint)
                if (key.left.isNotEmpty()) canvas.drawText(compactHint(key.left), rect.centerX() - mx, baseY, hintPaint)
                if (key.right.isNotEmpty()) canvas.drawText(compactHint(key.right), rect.centerX() + mx, baseY, hintPaint)
            }
            textPaint.textSize = settings.mainFontSizeSp * scaledDensity
            return
        }

        // Regular label
        val rawLabel = formatLabel(key.primaryLabel)
        val scale = when {
            rawLabel.length >= 4 -> 0.58f
            rawLabel.length >= 2 -> 0.72f
            else -> 1f
        }
        textPaint.color = fgColor
        textPaint.textSize = settings.mainFontSizeSp * scale * scaledDensity
        val textShadow = if (isFunc) p.text2Shadow else p.text1Shadow
        if ((textShadow ushr 24) > 0 && !isPressed) {
            textPaint.setShadowLayer(2f * density, 0f, 1f * density, textShadow)
        } else {
            textPaint.clearShadowLayer()
        }
        val ty = rect.centerY() - (textPaint.descent() + textPaint.ascent()) / 2f
        canvas.drawText(rawLabel, rect.centerX(), ty, textPaint)
        textPaint.clearShadowLayer()
        textPaint.textSize = settings.mainFontSizeSp * scaledDensity

        // Corner sub-label hint
        if (settings.showSubLabels) {
            val sub = key.secondaryLabel
            if (!sub.isNullOrEmpty()) {
                subPaint.color = if (isPressed) p.popupText else p.subText1
                canvas.drawText(sub, rect.right - 4.5f * density, rect.top + 11f * density, subPaint)
            }
        }
    }

    private fun compactHint(token: String): String =
        if (token.startsWith("[") && token.endsWith("]")) {
            val t = token.substring(1, token.length - 1).uppercase(Locale.ENGLISH)
            when (t) {
                "LEFT" -> "←"
                "RIGHT" -> "→"
                "UP" -> "↑"
                "DOWN" -> "↓"
                "COPY" -> "Cp"
                "PASTE" -> "Ps"
                "CUT" -> "Ct"
                "ALL" -> "Al"
                "DEL" -> "⌫"
                "FDEL" -> "⌦"
                "WDEL" -> "⌫W"
                "HOME" -> "Hm"
                "END" -> "En"
                "LB" -> "["
                "RB" -> "]"
                else -> t.take(2)
            }
        } else {
            token
        }

    private fun formatLabel(label: String): String =
        if (settings.allCapsLabels && label.length == 1 && label[0].isLetter()) {
            label.uppercase(Locale.ROOT)
        } else {
            label
        }

    private fun isModifierActive(key: KeySpec): Boolean = when (key) {
        is KeySpec.Special -> when (key.token) {
            "SHIFT" -> activeLayer == LayerId.SHIFTED || activeLayer == LayerId.SYM_SHIFTED || shiftLocked
            "CAPS" -> shiftLocked
            "CTRL" -> ctrlActive
            "ALT" -> altActive
            "ALTGR" -> activeLayer == LayerId.ALT_GR || activeLayer == LayerId.ALT_GR_SHIFTED
            "SYM", "SYM-X" -> activeLayer == LayerId.SYM || activeLayer == LayerId.SYM_SHIFTED
            "123" -> activeLayer == LayerId.NUM
            "EDIT" -> activeLayer == LayerId.EDIT || editLocked
            "FN" -> activeLayer == LayerId.FN
            "LOCK" -> editLocked || shiftLocked
            else -> false
        }
        else -> false
    }

    private fun drawSpecialIcon(canvas: Canvas, rect: RectF, token: String, color: Int): Boolean {
        val cx = rect.centerX()
        val cy = rect.centerY()
        val s = (minOf(rect.width(), rect.height()) * 0.25f).coerceAtMost(12f * density)
        iconPaint.color = color
        iconPaint.strokeWidth = 1.9f * density
        iconFillPaint.color = color

        when (token) {
            "SHIFT" -> {
                val path = Path().apply {
                    moveTo(cx, cy - s)
                    lineTo(cx + s, cy + s * 0.1f)
                    lineTo(cx + s * 0.42f, cy + s * 0.1f)
                    lineTo(cx + s * 0.42f, cy + s * 0.9f)
                    lineTo(cx - s * 0.42f, cy + s * 0.9f)
                    lineTo(cx - s * 0.42f, cy + s * 0.1f)
                    lineTo(cx - s, cy + s * 0.1f)
                    close()
                }
                if (activeLayer == LayerId.SHIFTED || shiftLocked) {
                    canvas.drawPath(path, iconFillPaint)
                } else {
                    canvas.drawPath(path, iconPaint)
                }
                return true
            }
            "DEL" -> {
                val path = Path().apply {
                    moveTo(cx - s * 1.15f, cy)
                    lineTo(cx - s * 0.45f, cy - s * 0.7f)
                    lineTo(cx + s * 1.05f, cy - s * 0.7f)
                    lineTo(cx + s * 1.05f, cy + s * 0.7f)
                    lineTo(cx - s * 0.45f, cy + s * 0.7f)
                    close()
                }
                canvas.drawPath(path, iconPaint)
                canvas.drawLine(cx - s * 0.15f, cy - s * 0.3f, cx + s * 0.55f, cy + s * 0.3f, iconPaint)
                canvas.drawLine(cx + s * 0.55f, cy - s * 0.3f, cx - s * 0.15f, cy + s * 0.3f, iconPaint)
                return true
            }
            "ENTER" -> {
                when (enterKind) {
                    EnterKind.SEARCH -> {
                        canvas.drawCircle(cx - s * 0.15f, cy - s * 0.15f, s * 0.62f, iconPaint)
                        canvas.drawLine(cx + s * 0.3f, cy + s * 0.3f, cx + s * 0.9f, cy + s * 0.9f, iconPaint)
                    }
                    EnterKind.SEND -> {
                        val p = Path().apply {
                            moveTo(cx - s, cy - s * 0.75f)
                            lineTo(cx + s * 1.1f, cy)
                            lineTo(cx - s, cy + s * 0.75f)
                            lineTo(cx - s * 0.45f, cy)
                            close()
                        }
                        canvas.drawPath(p, iconFillPaint)
                    }
                    EnterKind.DONE -> {
                        canvas.drawLine(cx - s * 0.8f, cy + s * 0.05f, cx - s * 0.2f, cy + s * 0.65f, iconPaint)
                        canvas.drawLine(cx - s * 0.2f, cy + s * 0.65f, cx + s * 0.9f, cy - s * 0.55f, iconPaint)
                    }
                    EnterKind.NEXT, EnterKind.GO -> {
                        canvas.drawLine(cx - s * 0.9f, cy, cx + s * 0.8f, cy, iconPaint)
                        canvas.drawLine(cx + s * 0.2f, cy - s * 0.6f, cx + s * 0.8f, cy, iconPaint)
                        canvas.drawLine(cx + s * 0.2f, cy + s * 0.6f, cx + s * 0.8f, cy, iconPaint)
                    }
                    EnterKind.RETURN -> {
                        canvas.drawLine(cx + s * 0.85f, cy - s * 0.5f, cx + s * 0.85f, cy + s * 0.2f, iconPaint)
                        canvas.drawLine(cx + s * 0.85f, cy + s * 0.2f, cx - s * 0.75f, cy + s * 0.2f, iconPaint)
                        canvas.drawLine(cx - s * 0.25f, cy - s * 0.28f, cx - s * 0.75f, cy + s * 0.2f, iconPaint)
                        canvas.drawLine(cx - s * 0.25f, cy + s * 0.68f, cx - s * 0.75f, cy + s * 0.2f, iconPaint)
                    }
                }
                return true
            }
            "LEFT" -> {
                canvas.drawLine(cx + s * 0.7f, cy, cx - s * 0.7f, cy, iconPaint)
                canvas.drawLine(cx - s * 0.1f, cy - s * 0.6f, cx - s * 0.7f, cy, iconPaint)
                canvas.drawLine(cx - s * 0.1f, cy + s * 0.6f, cx - s * 0.7f, cy, iconPaint)
                return true
            }
            "RIGHT" -> {
                canvas.drawLine(cx - s * 0.7f, cy, cx + s * 0.7f, cy, iconPaint)
                canvas.drawLine(cx + s * 0.1f, cy - s * 0.6f, cx + s * 0.7f, cy, iconPaint)
                canvas.drawLine(cx + s * 0.1f, cy + s * 0.6f, cx + s * 0.7f, cy, iconPaint)
                return true
            }
            "UP" -> {
                canvas.drawLine(cx, cy + s * 0.7f, cx, cy - s * 0.7f, iconPaint)
                canvas.drawLine(cx - s * 0.6f, cy - s * 0.1f, cx, cy - s * 0.7f, iconPaint)
                canvas.drawLine(cx + s * 0.6f, cy - s * 0.1f, cx, cy - s * 0.7f, iconPaint)
                return true
            }
            "DOWN" -> {
                canvas.drawLine(cx, cy - s * 0.7f, cx, cy + s * 0.7f, iconPaint)
                canvas.drawLine(cx - s * 0.6f, cy + s * 0.1f, cx, cy + s * 0.7f, iconPaint)
                canvas.drawLine(cx + s * 0.6f, cy + s * 0.1f, cx, cy + s * 0.7f, iconPaint)
                return true
            }
            "HIDE" -> {
                canvas.drawLine(cx - s * 0.75f, cy - s * 0.25f, cx, cy + s * 0.45f, iconPaint)
                canvas.drawLine(cx, cy + s * 0.45f, cx + s * 0.75f, cy - s * 0.25f, iconPaint)
                return true
            }
            "EMOJI" -> {
                canvas.drawCircle(cx, cy, s * 0.85f, iconPaint)
                canvas.drawCircle(cx - s * 0.3f, cy - s * 0.22f, s * 0.11f, iconFillPaint)
                canvas.drawCircle(cx + s * 0.3f, cy - s * 0.22f, s * 0.11f, iconFillPaint)
                canvas.drawArc(
                    RectF(cx - s * 0.42f, cy - s * 0.2f, cx + s * 0.42f, cy + s * 0.48f),
                    15f,
                    150f,
                    false,
                    iconPaint,
                )
                return true
            }
            "TOOL" -> {
                canvas.drawCircle(cx, cy, s * 0.42f, iconPaint)
                for (k in 0 until 6) {
                    val ang = Math.toRadians(k * 60.0)
                    val x1 = cx + (Math.cos(ang) * s * 0.52f).toFloat()
                    val y1 = cy + (Math.sin(ang) * s * 0.52f).toFloat()
                    val x2 = cx + (Math.cos(ang) * s * 0.85f).toFloat()
                    val y2 = cy + (Math.sin(ang) * s * 0.85f).toFloat()
                    canvas.drawLine(x1, y1, x2, y2, iconPaint)
                }
                return true
            }
            else -> return false
        }
    }

    private fun drawSwipeTrails(canvas: Canvas) {
        val p = settings.palette
        trailPaint.color = adjustAlpha(p.highlight, 0xCC)
        trailPaint.strokeWidth = 5f * density
        for (ps in pointers.values) {
            if (!ps.isSwipingWord || ps.trail.size < 2) continue
            trailPath.reset()
            trailPath.moveTo(ps.trail[0].x, ps.trail[0].y)
            for (i in 1 until ps.trail.size) {
                trailPath.lineTo(ps.trail[i].x, ps.trail[i].y)
            }
            canvas.drawPath(trailPath, trailPaint)
        }
    }

    private fun drawPopups(canvas: Canvas) {
        val p = settings.palette
        for (ps in pointers.values) {
            val hb = ps.hitbox ?: continue
            val altItems = ps.altPopupItems
            if (!altItems.isNullOrEmpty()) {
                val cellW = 40f * density
                val stripW = cellW * altItems.size
                val stripH = 44f * density
                val left = (hb.rect.centerX() - stripW / 2f).coerceIn(4f * density, (width - stripW - 4f * density).coerceAtLeast(4f * density))
                val top = (hb.rect.top - stripH - 6f * density).coerceAtLeast(2f * density)
                popupRect.set(left, top, left + stripW, top + stripH)
                keyPaint.color = p.popup
                canvas.drawRoundRect(popupRect, 10f * density, 10f * density, keyPaint)
                altItems.forEachIndexed { idx, txt ->
                    val cellLeft = left + idx * cellW
                    if (idx == ps.altSelectedIdx) {
                        keyPaint.color = p.highlight
                        canvas.drawRoundRect(
                            RectF(cellLeft + 2f * density, top + 2f * density, cellLeft + cellW - 2f * density, top + stripH - 2f * density),
                            8f * density,
                            8f * density,
                            keyPaint,
                        )
                    }
                    textPaint.color = p.popupText
                    textPaint.textSize = 18f * scaledDensity
                    val ty = top + stripH / 2f - (textPaint.descent() + textPaint.ascent()) / 2f
                    canvas.drawText(txt, cellLeft + cellW / 2f, ty, textPaint)
                }
                continue
            }

            if (!settings.popupPreviewEnabled || ps.isSwipingWord) continue
            val preview = ps.fourWayPreview ?: when (val k = hb.key) {
                is KeySpec.Literal -> formatLabel(k.text)
                is KeySpec.FourWay -> formatLabel(k.center)
                else -> continue
            }
            val pw = 48f * density
            val ph = 48f * density
            val left = (hb.rect.centerX() - pw / 2f).coerceIn(2f * density, (width - pw - 2f * density).coerceAtLeast(2f * density))
            val top = (hb.rect.top - ph - 6f * density).coerceAtLeast(0f)
            popupRect.set(left, top, left + pw, top + ph)
            keyPaint.color = p.popup
            canvas.drawRoundRect(popupRect, 10f * density, 10f * density, keyPaint)
            textPaint.color = p.popupText
            textPaint.textSize = 22f * scaledDensity
            val ty = popupRect.centerY() - (textPaint.descent() + textPaint.ascent()) / 2f
            canvas.drawText(compactHint(preview), popupRect.centerX(), ty, textPaint)
        }
    }

    private fun drawResizeOverlay(canvas: Canvas) {
        val p = settings.palette
        keyPaint.color = adjustAlpha(0xFF000000.toInt(), 0x88)
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), keyPaint)

        strokePaint.color = p.highlight
        strokePaint.strokeWidth = 3f * density
        canvas.drawRect(2f * density, 2f * density, width - 2f * density, height - 2f * density, strokePaint)

        val btnH = 40f * density
        val btnW = 86f * density
        val cx = width / 2f
        val cy = height / 2f

        resizeMoveRect.set(6f * density, 6f * density, 106f * density, 6f * density + btnH)
        resizeCornerRect.set(width - 106f * density, height - btnH - 6f * density, width - 6f * density, height - 6f * density)
        resizeFloatRect.set(cx - btnW * 1.6f, cy - btnH / 2f, cx - btnW * 0.55f, cy + btnH / 2f)
        resizeSplitRect.set(cx - btnW * 0.45f, cy - btnH / 2f, cx + btnW * 0.45f, cy + btnH / 2f)
        resizeDoneRect.set(cx + btnW * 0.55f, cy - btnH / 2f, cx + btnW * 1.6f, cy + btnH / 2f)

        val buttons = listOf(
            resizeMoveRect to "✥ MOVE",
            resizeCornerRect to "⤢ SIZE",
            resizeFloatRect to if (settings.floatingMode) "Dock" else "Float",
            resizeSplitRect to if (settings.splitMode) "Unsplit" else "Split",
            resizeDoneRect to "✓ DONE",
        )
        for ((r, label) in buttons) {
            keyPaint.color = if (r === resizeDoneRect) p.highlight else p.popup
            canvas.drawRoundRect(r, 8f * density, 8f * density, keyPaint)
            textPaint.color = p.popupText
            textPaint.textSize = 13f * scaledDensity
            val ty = r.centerY() - (textPaint.descent() + textPaint.ascent()) / 2f
            canvas.drawText(label, r.centerX(), ty, textPaint)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (resizeMode) return handleResizeTouch(event)

        val action = event.actionMasked
        val actionIndex = event.actionIndex
        val pointerId = event.getPointerId(actionIndex)

        when (action) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val x = event.getX(actionIndex)
                val y = event.getY(actionIndex)
                val hb = findHitbox(x, y)
                val ps = PointerState(
                    id = pointerId,
                    downX = x,
                    downY = y,
                    lastX = x,
                    lastY = y,
                    hitbox = hb,
                    downTimeMs = System.currentTimeMillis(),
                )
                ps.trail += KeyPoint(x, y)
                pointers[pointerId] = ps

                if (pointers.size == 2) {
                    cancelTimers()
                    activeTwoFinger = true
                    twoFingerStartX = (event.getX(0) + event.getX(1)) / 2f
                    twoFingerStartY = (event.getY(0) + event.getY(1)) / 2f
                }

                hb?.let {
                    listener?.onKeyDownFeedback(it.key)
                    if (isSlidableModifier(it.key) && settings.slidableModifiers) {
                        ps.slideModifierOrigin = it.key as KeySpec.Special
                    }
                    scheduleLongPressAndRepeat(ps)
                }
                invalidate()
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                if (activeTwoFinger && event.pointerCount >= 2) {
                    invalidate()
                    return true
                }
                for (i in 0 until event.pointerCount) {
                    val pid = event.getPointerId(i)
                    val ps = pointers[pid] ?: continue
                    val x = event.getX(i)
                    val y = event.getY(i)
                    val dx = x - ps.downX
                    val dy = y - ps.downY
                    val stepX = x - ps.lastX
                    ps.lastX = x
                    ps.lastY = y

                    // Active alt-char picker drag selection
                    val alt = ps.altPopupItems
                    if (!alt.isNullOrEmpty()) {
                        val cellW = (40f * density).coerceAtMost((width - 8f * density).coerceAtLeast(32f) / alt.size)
                        val stripW = cellW * alt.size
                        val left = ((ps.hitbox?.rect?.centerX() ?: x) - stripW / 2f)
                            .coerceIn(4f * density, (width - stripW - 4f * density).coerceAtLeast(4f * density))
                        ps.altSelectedIdx = ((x - left) / cellW).toInt().coerceIn(0, alt.lastIndex)
                        invalidate()
                        continue
                    }

                    val key = ps.hitbox?.key ?: continue

                    // Spacebar horizontal slide (Cursor or Language)
                    if (key is KeySpec.Special && key.token == "SPACE") {
                        val stepPx = 18f * density
                        if (settings.spaceSlideAction == SpaceSlideAction.CURSOR) {
                            ps.spaceAccumX += stepX
                            if (abs(ps.spaceAccumX) >= stepPx) {
                                val steps = (ps.spaceAccumX / stepPx).toInt()
                                if (steps != 0) {
                                    ps.spaceConsumed = true
                                    cancelTimers()
                                    listener?.onMoveCursor(steps)
                                    ps.spaceAccumX -= steps * stepPx
                                }
                            }
                        } else if (abs(dx) > 38f * density) {
                            ps.spaceConsumed = true
                            cancelTimers()
                            languagePreviewText = if (dx > 0) "Next layout ›" else "‹ Previous layout"
                            invalidate()
                        }
                        continue
                    }

                    // Backspace swipe to delete word or move cursor
                    if (key is KeySpec.Special && key.token == "DEL" && abs(dx) > 22f * density) {
                        val stepPx = 30f * density
                        ps.delAccumX += stepX
                        if (abs(ps.delAccumX) >= stepPx) {
                            val steps = (ps.delAccumX / stepPx).toInt()
                            if (steps != 0) {
                                ps.delConsumed = true
                                cancelTimers()
                                if (settings.backspaceMode == BackspaceMode.CURSOR_SLIDE) {
                                    listener?.onMoveCursor(steps)
                                } else if (steps < 0) {
                                    listener?.onDeleteWord()
                                }
                                ps.delAccumX -= steps * stepPx
                            }
                        }
                        continue
                    }

                    // 4D/8D directional key preview
                    if (key is KeySpec.FourWay) {
                        if (hypot(dx, dy) > 18f * density) {
                            cancelTimers()
                            ps.fourWayPreview = resolveFourWay(key, dx, dy)
                        } else {
                            ps.fourWayPreview = null
                        }
                        invalidate()
                        continue
                    }

                    // Slidable modifier key (Shift / Sym / AltGr / Ctrl / Fn)
                    if (ps.slideModifierOrigin != null && settings.slidableModifiers) {
                        val target = findHitbox(x, y)
                        if (target != null && target.key !== ps.slideModifierOrigin) {
                            if (!isSlidingModifier) {
                                isSlidingModifier = true
                                cancelTimers()
                                listener?.onSpecialKey(ps.slideModifierOrigin!!.token)
                            }
                            ps.hitbox = target
                            invalidate()
                            continue
                        }
                    }

                    // Swipe / glide typing on letter keys
                    val dist = hypot(dx, dy)
                    val swipeThresh = ((110 - settings.gestureSensitivityPercent) * 0.48f).coerceIn(18f, 52f) * density
                    if (key is KeySpec.Literal && key.text.length == 1 && key.text[0].isLetter() &&
                        settings.swipeTypingEnabled && layout.prediction.swipe && !ps.longPressTriggered
                    ) {
                        ps.trail += KeyPoint(x, y)
                        if (dist > swipeThresh) {
                            // Vertical short swipe on single letter if not moving across horizontal keys
                            ps.isSwipingWord = true
                            cancelTimers()
                        }
                    }
                }
                invalidate()
                return true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                val ps = pointers.remove(pointerId)
                if (pointers.isEmpty()) cancelTimers()

                if (activeTwoFinger && event.pointerCount >= 2) {
                    val curX = (event.getX(0) + event.getX(1)) / 2f
                    val curY = (event.getY(0) + event.getY(1)) / 2f
                    val dx = curX - twoFingerStartX
                    val dy = curY - twoFingerStartY
                    if (hypot(dx, dy) > 65f * density) {
                        val dir = if (abs(dx) >= abs(dy)) {
                            if (dx > 0) 2 else 0
                        } else {
                            if (dy > 0) 3 else 1
                        }
                        listener?.onTwoFingerSwipe(dir)
                    }
                    activeTwoFinger = false
                    invalidate()
                    return true
                }

                if (ps != null) {
                    handlePointerRelease(ps, event.getX(actionIndex), event.getY(actionIndex))
                }
                if (pointers.isEmpty()) {
                    languagePreviewText = null
                    isSlidingModifier = false
                }
                invalidate()
                return true
            }

            MotionEvent.ACTION_CANCEL -> {
                cancelTimers()
                pointers.clear()
                activeTwoFinger = false
                languagePreviewText = null
                isSlidingModifier = false
                invalidate()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    private fun handlePointerRelease(ps: PointerState, upX: Float, upY: Float) {
        val alt = ps.altPopupItems
        if (!alt.isNullOrEmpty()) {
            val chosen = alt.getOrNull(ps.altSelectedIdx) ?: alt.first()
            listener?.onTextOutput(chosen, isAlternative = true)
            return
        }
        if (ps.longPressTriggered) return

        val hb = ps.hitbox ?: return
        val key = hb.key
        val dx = upX - ps.downX
        val dy = upY - ps.downY

        if (key is KeySpec.Special && key.token == "SPACE" && ps.spaceConsumed) {
            if (settings.spaceSlideAction == SpaceSlideAction.LANGUAGE && abs(dx) > 38f * density) {
                listener?.onCycleLanguage(if (dx > 0) 1 else -1)
            }
            return
        }
        if (key is KeySpec.Special && key.token == "DEL" && ps.delConsumed) {
            return
        }

        if (key is KeySpec.FourWay) {
            val chosen = if (hypot(dx, dy) > 18f * density) resolveFourWay(key, dx, dy) else key.center
            if (chosen.startsWith("[") && chosen.endsWith("]")) {
                listener?.onSpecialKey(chosen.substring(1, chosen.length - 1).uppercase(Locale.ENGLISH))
            } else if (chosen.isNotEmpty()) {
                listener?.onTextOutput(chosen)
            }
            return
        }

        // Slide-out from modifier key onto a letter/symbol key
        if (ps.slideModifierOrigin != null && key !== ps.slideModifierOrigin && isSlidingModifier) {
            if (ps.slideModifierOrigin?.token == "SHIFT" && key is KeySpec.Literal) {
                listener?.onTextOutput(key.text.uppercase(Locale.ROOT))
            } else {
                listener?.onKeyTap(key)
            }
            return
        }

        // Glide typing word swipe
        if (ps.isSwipingWord) {
            // Check if it was a short crisp vertical swipe on a single key for its alt hint
            val upHint = if (key is KeySpec.Literal) key.altHint else null
            if (abs(dy) > 28f * density && abs(dx) < abs(dy) * 0.55f && !upHint.isNullOrEmpty() && dy < 0) {
                listener?.onTextOutput(upHint, isAlternative = true)
                return
            }
            listener?.onSwipeWord(ps.trail.toList(), keyCenters)
            return
        }

        listener?.onKeyTap(key)
    }

    private fun handleResizeTouch(event: MotionEvent): Boolean {
        val x = event.x
        val y = event.y
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                resizeLastX = x
                resizeLastY = y
                resizeDragCorner = when {
                    resizeDoneRect.contains(x, y) -> { listener?.onExitResizeMode(); 0 }
                    resizeFloatRect.contains(x, y) -> { listener?.onToggleFloating(); 0 }
                    resizeSplitRect.contains(x, y) -> { listener?.onToggleSplit(); 0 }
                    resizeCornerRect.contains(x, y) -> 2
                    resizeMoveRect.contains(x, y) -> 1
                    else -> 2
                }
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = (x - resizeLastX).roundToInt()
                val dy = (y - resizeLastY).roundToInt()
                if (resizeDragCorner == 1) {
                    listener?.onResizeDelta(0, 0, dx, dy)
                } else if (resizeDragCorner == 2) {
                    listener?.onResizeDelta(dx, dy, 0, 0)
                }
                resizeLastX = x
                resizeLastY = y
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                resizeDragCorner = 0
                return true
            }
        }
        return true
    }

    private fun resolveFourWay(key: KeySpec.FourWay, dx: Float, dy: Float): String {
        val angleDeg = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble()))
        // East=0, South=90, West=±180, North=-90
        val pick = when {
            angleDeg in -22.5..22.5 -> key.right
            angleDeg in 22.5..67.5 -> key.downRight.ifEmpty { key.right.ifEmpty { key.down } }
            angleDeg in 67.5..112.5 -> key.down
            angleDeg in 112.5..157.5 -> key.downLeft.ifEmpty { key.left.ifEmpty { key.down } }
            angleDeg in -67.5..-22.5 -> key.upRight.ifEmpty { key.right.ifEmpty { key.up } }
            angleDeg in -112.5..-67.5 -> key.up
            angleDeg in -157.5..-112.5 -> key.upLeft.ifEmpty { key.left.ifEmpty { key.up } }
            else -> key.left
        }
        return pick.ifEmpty { key.center }
    }

    private fun scheduleLongPressAndRepeat(ps: PointerState) {
        cancelTimers()
        val key = ps.hitbox?.key ?: return

        if (key is KeySpec.Special && key.token in setOf("DEL", "FDEL", "WDEL", "LEFT", "RIGHT", "UP", "DOWN")) {
            val rep = object : Runnable {
                override fun run() {
                    if (pointers[ps.id] == null || ps.delConsumed) return
                    ps.longPressTriggered = true
                    listener?.onSpecialKey(key.token, repeated = true)
                    handler.postDelayed(this, settings.repeatDelayMs.toLong())
                }
            }
            pendingRepeat = rep
            handler.postDelayed(rep, settings.longPressDelayMs.toLong())
            return
        }

        val lp = Runnable {
            if (pointers[ps.id] == null || ps.isSwipingWord || ps.spaceConsumed) return@Runnable
            when {
                key is KeySpec.Special && key.token == "SPACE" -> {
                    ps.longPressTriggered = true
                    listener?.onSpaceLongPress()
                }
                key is KeySpec.Special && key.token in setOf("SHIFT", "SYM", "ALTGR", "CTRL", "ALT", "EDIT") && settings.longPressLockEnabled -> {
                    ps.longPressTriggered = true
                    listener?.onSpecialKey("${key.token}_LOCK")
                }
                key is KeySpec.Literal && settings.longPressAltEnabled -> {
                    val alts = AltChars.forKey(key.text, key.altHint, activeLayer == LayerId.SHIFTED)
                    if (alts.isNotEmpty()) {
                        ps.longPressTriggered = true
                        ps.altPopupItems = alts
                        ps.altSelectedIdx = 0
                        invalidate()
                    }
                }
            }
        }
        pendingLongPress = lp
        handler.postDelayed(lp, settings.longPressDelayMs.toLong())
    }

    private fun cancelTimers() {
        pendingLongPress?.let { handler.removeCallbacks(it) }
        pendingRepeat?.let { handler.removeCallbacks(it) }
        pendingLongPress = null
        pendingRepeat = null
    }

    private fun isSlidableModifier(key: KeySpec): Boolean =
        key is KeySpec.Special && key.token in setOf("SHIFT", "SYM", "ALTGR", "CTRL", "ALT", "FN")

    private fun findHitbox(x: Float, y: Float): KeyHitbox? {
        hitboxes.firstOrNull { it.rect.contains(x, y) }?.let { return it }
        // Nearest key fallback inside padding gaps so fast typing never drops a tap
        return hitboxes.minByOrNull { hypot(it.rect.centerX() - x, it.rect.centerY() - y) }
    }

    private fun adjustAlpha(color: Int, alpha: Int): Int =
        (alpha.coerceIn(0, 255) shl 24) or (color and 0x00FFFFFF)
}
