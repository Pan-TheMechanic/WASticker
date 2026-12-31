package com.nsa.stickers

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import kotlin.math.hypot

data class OverlayItem(
    var text: String,
    var x: Float,
    var y: Float,
    var size: Float = 68f,
    var rotation: Float = 0f,
    var color: Int = Color.WHITE,
    var isPill: Boolean = false,
    var pillColor: Int = Color.parseColor("#0D9488")
)

class StickerCanvasView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    var baseBitmap: Bitmap? = null
        set(value) {
            field = value
            invalidate()
        }

    var whiteOutline: Boolean = true
        set(value) {
            field = value
            invalidate()
        }

    var flipBaseX: Boolean = false
        set(value) {
            field = value
            invalidate()
        }

    val overlays = mutableListOf<OverlayItem>()
    var selectedIndex = -1
        private set
    private var lastTouchX = 0f
    private var lastTouchY = 0f

    private val checkerLight = Paint().apply { color = Color.parseColor("#1E293B") }
    private val checkerDark = Paint().apply { color = Color.parseColor("#0F172A") }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
        color = Color.BLACK
    }
    private val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pillBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }
    private val selRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#38BDF8")
        style = Paint.Style.STROKE
        strokeWidth = 3f
        pathEffect = DashPathEffect(floatArrayOf(10f, 8f), 0f)
    }

    fun addTextOverlay(text: String, color: Int, size: Float = 72f) {
        overlays.add(OverlayItem(text = text, x = 0.5f, y = 0.84f, size = size, color = color))
        selectedIndex = overlays.lastIndex
        invalidate()
    }

    fun addJerseyPillOverlay(nameAndNumber: String, pillColor: Int) {
        overlays.add(
            OverlayItem(
                text = nameAndNumber.uppercase(),
                x = 0.5f,
                y = 0.86f,
                size = 50f,
                color = Color.WHITE,
                isPill = true,
                pillColor = pillColor
            )
        )
        selectedIndex = overlays.lastIndex
        invalidate()
    }

    fun addEmojiOverlay(emoji: String) {
        overlays.add(OverlayItem(text = emoji, x = 0.78f, y = 0.24f, size = 104f, color = Color.WHITE))
        selectedIndex = overlays.lastIndex
        invalidate()
    }

    fun updateSelectedSize(newSize: Float) {
        if (selectedIndex in overlays.indices) {
            overlays[selectedIndex].size = newSize.coerceIn(24f, 180f)
            invalidate()
        }
    }

    fun updateSelectedRotation(deg: Float) {
        if (selectedIndex in overlays.indices) {
            overlays[selectedIndex].rotation = deg.coerceIn(-45f, 45f)
            invalidate()
        }
    }

    fun updateSelectedColor(col: Int) {
        if (selectedIndex in overlays.indices) {
            val item = overlays[selectedIndex]
            if (item.isPill) item.pillColor = col else item.color = col
            invalidate()
        }
    }

    fun removeLastOverlay() {
        if (selectedIndex in overlays.indices) {
            overlays.removeAt(selectedIndex)
            selectedIndex = -1
            invalidate()
        } else if (overlays.isNotEmpty()) {
            overlays.removeAt(overlays.lastIndex)
            invalidate()
        }
    }

    fun clearAll() {
        overlays.clear()
        baseBitmap = null
        flipBaseX = false
        selectedIndex = -1
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val size = minOf(width, height).toFloat()
        val offX = (width - size) / 2f
        val offY = (height - size) / 2f

        val step = size / 12f
        for (r in 0..11) {
            for (c in 0..11) {
                val p = if ((r + c) % 2 == 0) checkerLight else checkerDark
                canvas.drawRect(offX + c * step, offY + r * step, offX + (c + 1) * step, offY + (r + 1) * step, p)
            }
        }
        renderStickerContent(canvas, offX, offY, size, showSelection = true)
    }

    private fun renderStickerContent(canvas: Canvas, offX: Float, offY: Float, size: Float, showSelection: Boolean) {
        val scale = size / 512f
        baseBitmap?.let { bmp ->
            canvas.save()
            if (flipBaseX) {
                canvas.scale(-1f, 1f, offX + size / 2f, offY + size / 2f)
            }
            val dest = RectF(offX, offY, offX + size, offY + size)
            if (whiteOutline) {
                val whitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    colorFilter = PorterDuffColorFilter(Color.WHITE, PorterDuff.Mode.SRC_IN)
                }
                val pad = 7f * scale
                for (dx in arrayOf(-pad, 0f, pad)) {
                    for (dy in arrayOf(-pad, 0f, pad)) {
                        if (dx == 0f && dy == 0f) continue
                        canvas.drawBitmap(bmp, null, RectF(dest.left + dx, dest.top + dy, dest.right + dx, dest.bottom + dy), whitePaint)
                    }
                }
            }
            canvas.drawBitmap(bmp, null, dest, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            canvas.restore()
        }

        overlays.forEachIndexed { idx, item ->
            val cx = offX + item.x * size
            val cy = offY + item.y * size
            val fontSize = item.size * scale
            textPaint.textSize = fontSize
            textPaint.color = item.color

            canvas.save()
            canvas.rotate(item.rotation, cx, cy)
            if (item.isPill) {
                val tw = textPaint.measureText(item.text)
                val pw = maxOf(tw + 62f * scale, 220f * scale)
                val ph = fontSize + 36f * scale
                val rect = RectF(cx - pw / 2f, cy - ph / 2f, cx + pw / 2f, cy + ph / 2f)
                val borderPad = 6f * scale
                canvas.drawRoundRect(
                    RectF(rect.left - borderPad, rect.top - borderPad, rect.right + borderPad, rect.bottom + borderPad),
                    (ph / 2f) + borderPad, (ph / 2f) + borderPad, pillBorderPaint
                )
                pillPaint.color = item.pillColor
                canvas.drawRoundRect(rect, ph / 2f, ph / 2f, pillPaint)
                val baseline = cy - (textPaint.descent() + textPaint.ascent()) / 2f
                canvas.drawText(item.text, cx, baseline, textPaint)
                if (showSelection && idx == selectedIndex) {
                    canvas.drawRoundRect(RectF(rect.left - 12f, rect.top - 12f, rect.right + 12f, rect.bottom + 12f), 24f, 24f, selRingPaint)
                }
            } else {
                val baseline = cy - (textPaint.descent() + textPaint.ascent()) / 2f
                strokePaint.textSize = fontSize
                strokePaint.strokeWidth = maxOf(6f * scale, fontSize * 0.16f)
                canvas.drawText(item.text, cx, baseline, strokePaint)
                canvas.drawText(item.text, cx, baseline, textPaint)
                if (showSelection && idx == selectedIndex) {
                    val tw = maxOf(textPaint.measureText(item.text), 60f)
                    canvas.drawRect(cx - tw / 2f - 10f, cy - fontSize / 2f - 8f, cx + tw / 2f + 10f, cy + fontSize / 2f + 8f, selRingPaint)
                }
            }
            canvas.restore()
        }
    }

    fun exportStickerBitmap(): Bitmap {
        val out = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        renderStickerContent(c, 0f, 0f, 512f, showSelection = false)
        return out
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val size = minOf(width, height).toFloat().coerceAtLeast(1f)
        val offX = (width - size) / 2f
        val offY = (height - size) / 2f
        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                var best = -1
                var bestDist = 120f
                for (i in overlays.indices.reversed()) {
                    val ox = offX + overlays[i].x * size
                    val oy = offY + overlays[i].y * size
                    val d = hypot(event.x - ox, event.y - oy)
                    if (d < bestDist) {
                        bestDist = d
                        best = i
                    }
                }
                selectedIndex = best
                lastTouchX = event.x
                lastTouchY = event.y
                invalidate()
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (selectedIndex in overlays.indices) {
                    val dx = (event.x - lastTouchX) / size
                    val dy = (event.y - lastTouchY) / size
                    overlays[selectedIndex].x = (overlays[selectedIndex].x + dx).coerceIn(0.08f, 0.92f)
                    overlays[selectedIndex].y = (overlays[selectedIndex].y + dy).coerceIn(0.08f, 0.92f)
                    lastTouchX = event.x
                    lastTouchY = event.y
                    invalidate()
                    return true
                }
            }
        }
        return super.onTouchEvent(event)
    }
}
