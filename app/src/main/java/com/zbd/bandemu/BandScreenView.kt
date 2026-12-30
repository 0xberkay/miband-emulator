package com.zbd.bandemu

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.View
import kotlin.math.roundToInt

/** Draws the band framebuffer letterboxed with its real panel corner radius. */
class BandScreenView(context: Context) : View(context) {
    var bitmap: Bitmap? = null
        set(value) {
            field = value
            invalidate()
        }

    var cornerFraction: Float = 0.5f
    var panelWidth: Int = 1
    var panelHeight: Int = 1

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = 0x26FFFFFF
    }
    private val placeholder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = 0xFF141211.toInt()
    }
    private val dest = RectF()
    private val path = Path()

    override fun onDraw(canvas: Canvas) {
        val bmp = bitmap
        val availW = width - paddingLeft - paddingRight
        val availH = height - paddingTop - paddingBottom
        if (availW <= 0 || availH <= 0) return
        if (bmp == null) {
            dest.set(paddingLeft.toFloat(), paddingTop.toFloat(), (width - paddingRight).toFloat(), (height - paddingBottom).toFloat())
            val r = minOf(dest.width(), dest.height()) * cornerFraction
            canvas.drawRoundRect(dest, r, r, placeholder)
            return
        }
        val scale = minOf(availW.toFloat() / bmp.width, availH.toFloat() / bmp.height)
        val dw = bmp.width * scale
        val dh = bmp.height * scale
        val left = paddingLeft + (availW - dw) / 2f
        val top = paddingTop + (availH - dh) / 2f
        dest.set(left, top, left + dw, top + dh)
        val radius = minOf(dest.width(), dest.height()) * cornerFraction
        path.reset()
        path.addRoundRect(dest, radius, radius, Path.Direction.CW)
        canvas.save()
        canvas.clipPath(path)
        canvas.drawBitmap(bmp, null, dest, paint)
        canvas.restore()
        border.strokeWidth = 1.5f * resources.displayMetrics.density
        canvas.drawRoundRect(dest, radius, radius, border)
    }

    /** Maps a view touch to panel coordinates, or null outside the rendered screen. */
    fun mapTouch(x: Float, y: Float): IntArray? {
        if (dest.isEmpty || x < dest.left || x > dest.right || y < dest.top || y > dest.bottom) return null
        val px = ((x - dest.left) / dest.width() * (panelWidth - 1)).roundToInt().coerceIn(0, panelWidth - 1)
        val py = ((y - dest.top) / dest.height() * (panelHeight - 1)).roundToInt().coerceIn(0, panelHeight - 1)
        return intArrayOf(px, py)
    }
}
