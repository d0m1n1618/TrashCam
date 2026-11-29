package pl.trashcam.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import kotlin.math.min
import pl.trashcam.core.Box
import pl.trashcam.core.RoiMath

/**
 * Stały kwadrat na środku podglądu. Model ocenia tylko to, co jest w środku
 * (analizator wycina ten sam kwadrat, [RoiMath.scanSquare]).
 * Poza kwadratem obraz jest przyciemniony, a rogi mają kolor pojemnika.
 */
class FocusSquareView(context: Context, attrs: AttributeSet?) : View(context, attrs) {

    private var accent = Color.WHITE

    private val density = resources.displayMetrics.density
    private val scrimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(115, 0, 0, 0) }
    private val outlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.5f * density
    }
    private val bracketPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 4f * density
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 7.5f * density
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = Color.argb(95, 0, 0, 0)
    }
    private val scrimPath = Path().apply { fillType = Path.FillType.EVEN_ODD }
    private val bracketPath = Path()
    private val rect = RectF()

    /** Kolor rogów kwadratu (kolor pojemnika albo szary, gdy nie rozpoznano). */
    fun setColor(color: Int) {
        if (color == accent) return
        accent = color
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val sq = RoiMath.scanSquare(Box(0f, 0f, w, h))
        rect.set(sq.left, sq.top, sq.right, sq.bottom)
        val side = rect.width()
        val radius = min(18f * density, side / 4f)

        // przyciemnienie poza kwadratem
        scrimPath.reset()
        scrimPath.addRect(0f, 0f, w, h, Path.Direction.CW)
        scrimPath.addRoundRect(rect, radius, radius, Path.Direction.CW)
        canvas.drawPath(scrimPath, scrimPaint)

        // cienki obrys i rogi w kolorze pojemnika
        outlinePaint.color = Color.argb(150, Color.red(accent), Color.green(accent), Color.blue(accent))
        canvas.drawRoundRect(rect, radius, radius, outlinePaint)
        buildBrackets(rect, radius, len = (side * 0.22f).coerceIn(16f * density, 40f * density))
        bracketPaint.color = accent
        canvas.drawPath(bracketPath, haloPaint)
        canvas.drawPath(bracketPath, bracketPaint)
    }

    private fun buildBrackets(r: RectF, c: Float, len: Float) {
        val p = bracketPath
        p.reset()
        // lewy górny
        p.moveTo(r.left, r.top + len)
        p.lineTo(r.left, r.top + c)
        p.quadTo(r.left, r.top, r.left + c, r.top)
        p.lineTo(r.left + len, r.top)
        // prawy górny
        p.moveTo(r.right - len, r.top)
        p.lineTo(r.right - c, r.top)
        p.quadTo(r.right, r.top, r.right, r.top + c)
        p.lineTo(r.right, r.top + len)
        // prawy dolny
        p.moveTo(r.right, r.bottom - len)
        p.lineTo(r.right, r.bottom - c)
        p.quadTo(r.right, r.bottom, r.right - c, r.bottom)
        p.lineTo(r.right - len, r.bottom)
        // lewy dolny
        p.moveTo(r.left + len, r.bottom)
        p.lineTo(r.left + c, r.bottom)
        p.quadTo(r.left, r.bottom, r.left, r.bottom - c)
        p.lineTo(r.left, r.bottom - len)
    }
}
