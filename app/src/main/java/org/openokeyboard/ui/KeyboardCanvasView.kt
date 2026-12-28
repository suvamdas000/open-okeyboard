package org.openokeyboard.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import org.openokeyboard.layout.JsonLayoutParser
import org.openokeyboard.layout.KeySpec
import org.openokeyboard.layout.KeyboardLayout
import org.openokeyboard.layout.KeyboardRow
import org.openokeyboard.layout.LayerId
import org.openokeyboard.theme.ThemePalette
import kotlin.math.abs

class KeyboardCanvasView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    enum class SwipeDirection { NONE, LEFT, UP, RIGHT, DOWN }

    interface Listener {
        fun onKeyAction(key: KeySpec, swipe: SwipeDirection)
    }

    var listener: Listener? = null

    private var layout: KeyboardLayout = JsonLayoutParser.defaultQwerty()
    private var activeLayer: LayerId = LayerId.MAIN
    private var palette: ThemePalette = ThemePalette.DARK

    private data class KeyHitbox(val rect: RectF, val key: KeySpec)

    private val hitboxes = mutableListOf<KeyHitbox>()
    private var pressedHitbox: KeyHitbox? = null
    private var downX = 0f
    private var downY = 0f

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val keyPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
    }
    private val subTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.RIGHT
    }

    private val density = resources.displayMetrics.density
    private val rowHeightPx = 50f * density
    private val topBarHeightPx = 36f * density
    private val keyGapPx = 4f * density
    private val swipeThresholdPx = 28f * density

    fun setKeyboardLayout(newLayout: KeyboardLayout) {
        layout = newLayout
        requestLayout()
        invalidate()
    }

    fun setLayer(layer: LayerId) {
        activeLayer = layer
        invalidate()
    }

    fun setThemePalette(newPalette: ThemePalette) {
        palette = newPalette
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val rows = layout.rowsFor(activeLayer).size.coerceAtLeast(1)
        val topBar = if (layout.topBar.isNotEmpty()) topBarHeightPx else 0f
        val totalHeight = (topBar + rows * rowHeightPx + keyGapPx * 2).toInt()
        setMeasuredDimension(width, totalHeight)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        hitboxes.clear()

        bgPaint.color = palette.background
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        var y = keyGapPx
        if (layout.topBar.isNotEmpty()) {
            drawRow(canvas, KeyboardRow(layout.topBar), y, topBarHeightPx - keyGapPx, isTopBar = true)
            y += topBarHeightPx
        }

        val rows = layout.rowsFor(activeLayer)
        for (row in rows) {
            drawRow(canvas, row, y, rowHeightPx - keyGapPx, isTopBar = false)
            y += rowHeightPx
        }
    }

    private fun drawRow(
        canvas: Canvas,
        row: KeyboardRow,
        top: Float,
        height: Float,
        isTopBar: Boolean,
    ) {
        if (row.keys.isEmpty()) return
        val totalWeight = row.keys.sumOf { it.weight.toDouble() }.toFloat().coerceAtLeast(1f)
        val usableWidth = width - keyGapPx * 2
        val unitWidth = usableWidth / totalWeight
        val radius = palette.cornerRadiusDp * density

        var x = keyGapPx
        for (key in row.keys) {
            val w = unitWidth * key.weight
            val rect = RectF(
                x + keyGapPx * 0.5f,
                top,
                x + w - keyGapPx * 0.5f,
                top + height,
            )
            hitboxes += KeyHitbox(rect, key)

            val isPressed = pressedHitbox?.key === key
            val isSpecial = key is KeySpec.Special
            val isSpace = key is KeySpec.Special && key.token == "SPACE"

            keyPaint.color = when {
                isPressed -> palette.highlight
                isSpace -> palette.spaceBar
                isTopBar -> palette.suggestionBar
                isSpecial -> palette.key2
                else -> palette.key1
            }
            canvas.drawRoundRect(rect, radius, radius, keyPaint)

            textPaint.color = when {
                isSpace -> palette.spaceBarText
                isTopBar -> palette.suggestionBarText
                isSpecial -> palette.text2
                else -> palette.text1
            }
            textPaint.textSize = (if (isTopBar) 14f else 18f) * density
            val textY = rect.centerY() - (textPaint.descent() + textPaint.ascent()) / 2f
            canvas.drawText(key.primaryLabel, rect.centerX(), textY, textPaint)

            key.secondaryLabel?.let { sub ->
                subTextPaint.color = palette.subText1
                subTextPaint.textSize = 10f * density
                canvas.drawText(sub, rect.right - 6f * density, rect.top + 12f * density, subTextPaint)
            }

            x += w
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
                pressedHitbox = hitboxes.firstOrNull { it.rect.contains(event.x, event.y) }
                invalidate()
                return true
            }

            MotionEvent.ACTION_UP -> {
                val hit = pressedHitbox
                pressedHitbox = null
                invalidate()
                if (hit != null) {
                    val dx = event.x - downX
                    val dy = event.y - downY
                    val dir = when {
                        abs(dx) < swipeThresholdPx && abs(dy) < swipeThresholdPx -> SwipeDirection.NONE
                        abs(dx) >= abs(dy) -> if (dx > 0) SwipeDirection.RIGHT else SwipeDirection.LEFT
                        else -> if (dy > 0) SwipeDirection.DOWN else SwipeDirection.UP
                    }
                    listener?.onKeyAction(hit.key, dir)
                }
                return true
            }

            MotionEvent.ACTION_CANCEL -> {
                pressedHitbox = null
                invalidate()
                return true
            }
        }
        return super.onTouchEvent(event)
    }
}
