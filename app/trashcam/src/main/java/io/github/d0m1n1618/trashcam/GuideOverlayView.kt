package io.github.d0m1n1618.trashcam

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import kotlin.math.min

/**
 * Ramka pokazująca, który fragment obrazu z kamery trafia do modelu.
 * Podgląd działa w trybie FIT_CENTER, więc cała klatka z kamery jest widoczna na ekranie.
 * Przy przetwarzaniu "crop" model widzi środkowy kwadrat klatki, przy "stretch" i "pad" całą klatkę.
 */
class GuideOverlayView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    var mode: String = "crop"
        set(value) { field = value; invalidate() }

    private var frameWidth = 3f
    private var frameHeight = 4f

    private val density = resources.displayMetrics.density
    private val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f * density
        color = Color.WHITE
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 16f * density
        textAlign = Paint.Align.CENTER
        setShadowLayer(4f * density, 0f, 0f, Color.BLACK)
    }
    private val rect = RectF()

    /** Rozmiar klatki w orientacji, w jakiej widzi ją użytkownik (pionowo). */
    fun setFrameSize(width: Int, height: Int) {
        if (width <= 0 || height <= 0) return
        if (width.toFloat() != frameWidth || height.toFloat() != frameHeight) {
            frameWidth = width.toFloat()
            frameHeight = height.toFloat()
            invalidate()
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (width == 0 || height == 0) return
        val scale = min(width / frameWidth, height / frameHeight)
        val fw = frameWidth * scale
        val fh = frameHeight * scale
        val left = (width - fw) / 2f
        val top = (height - fh) / 2f
        if (mode == "crop") {
            val s = min(fw, fh)
            rect.set(left + (fw - s) / 2f, top + (fh - s) / 2f, left + (fw + s) / 2f, top + (fh + s) / 2f)
        } else {
            rect.set(left, top, left + fw, top + fh)
        }
        val inset = framePaint.strokeWidth / 2f
        rect.inset(inset, inset)
        canvas.drawRect(rect, framePaint)

        val hint = context.getString(R.string.guide_hint)
        val textY = if (rect.top > textPaint.textSize * 2) rect.top - textPaint.textSize / 2f else rect.top + textPaint.textSize * 1.5f
        canvas.drawText(hint, rect.centerX(), textY, textPaint)
    }
}
