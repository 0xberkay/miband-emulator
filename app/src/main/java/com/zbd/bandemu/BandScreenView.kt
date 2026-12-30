package com.zbd.bandemu

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.View
import kotlin.math.roundToInt

/**
 * The band seen straight on: the rendered case and strap with the live framebuffer set into its
 * glass. Until the first picture arrives the glass shows boot progress.
 */
class BandScreenView(context: Context, private val model: BandModel) : View(context) {
    var bitmap: Bitmap? = null
        set(value) {
            field = value
            invalidate()
        }

    /** Front render of the case, or null while it is decoding. */
    var case: Bitmap? = null
        set(value) {
            field = value
            invalidate()
        }

    /** Boot progress in percent, shown instead of the framebuffer; null shows the framebuffer. */
    var progress: Int? = null
        set(value) {
            if (field == value) return
            field = value
            invalidate()
        }

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val glass = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF000000.toInt() }
    private val track = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val digits = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFF4F6F8.toInt()
        typeface = context.displayFont()
        textAlign = Paint.Align.CENTER
    }
    private val orange = resources.color(R.color.orange)
    private val caseRect = RectF()
    private val panel = RectF()
    private val ring = RectF()
    private val path = Path()

    /** Height of the case render on screen; animated when a panel opens or closes. */
    private var caseHeight = 0f
    private var animator: ValueAnimator? = null

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        val fit = minOf(h / VISIBLE_HEIGHT, w * 0.94f / (model.caseWidth * CASE_ASPECT))
        animator?.cancel()
        if (caseHeight == 0f) {
            place(fit)
        } else {
            animator = ValueAnimator.ofFloat(caseHeight, fit).apply {
                duration = 240
                interpolator = DockView.SETTLE
                addUpdateListener { place(it.animatedValue as Float); invalidate() }
                start()
            }
        }
    }

    private fun place(newHeight: Float) {
        caseHeight = newHeight
        val cx = width / 2f
        val cy = height / 2f
        val h = newHeight / 2
        val w = h * CASE_ASPECT
        caseRect.set(cx - w, cy - h, cx + w, cy + h)
        panel.set(cx - w * model.panelWidth, cy - h * model.panelHeight, cx + w * model.panelWidth, cy + h * model.panelHeight)
        path.rewind()
        val radius = panel.width() * model.cornerFraction
        path.addRoundRect(panel, radius, radius, Path.Direction.CW)
    }

    override fun onDraw(canvas: Canvas) {
        if (panel.isEmpty) return
        case?.let { canvas.drawBitmap(it, null, caseRect, paint) }
        canvas.drawPath(path, glass)
        val frame = bitmap
        val percent = progress
        if (percent != null) {
            drawProgress(canvas, percent)
        } else if (frame != null) {
            canvas.save()
            canvas.clipPath(path)
            canvas.drawBitmap(frame, null, panel, paint)
            canvas.restore()
        }
    }

    private fun drawProgress(canvas: Canvas, percent: Int) {
        val r = panel.width() * 0.33f
        ring.set(panel.centerX() - r, panel.centerY() - r, panel.centerX() + r, panel.centerY() + r)
        track.strokeWidth = r * 0.13f
        track.color = 0xFF26292D.toInt()
        canvas.drawArc(ring, 0f, 360f, false, track)
        track.color = orange
        canvas.drawArc(ring, -90f, 3.6f * percent, false, track)
        digits.textSize = r * 0.72f
        canvas.drawText("$percent", panel.centerX(), panel.centerY() - (digits.ascent() + digits.descent()) / 2, digits)
    }

    /** Maps a view touch to panel coordinates, or null outside the rendered screen. */
    fun mapTouch(x: Float, y: Float): IntArray? {
        if (panel.isEmpty || x < panel.left || x > panel.right || y < panel.top || y > panel.bottom) return null
        val px = ((x - panel.left) / panel.width() * (model.width - 1)).roundToInt().coerceIn(0, model.width - 1)
        val py = ((y - panel.top) / panel.height() * (model.height - 1)).roundToInt().coerceIn(0, model.height - 1)
        return intArrayOf(px, py)
    }

    private companion object {
        /** FRONT_CM in tools/render_ui.py, and the share of its height the strap loop fills. */
        const val CASE_ASPECT = 3.9f / 7.4f
        const val VISIBLE_HEIGHT = 0.89f
    }
}
