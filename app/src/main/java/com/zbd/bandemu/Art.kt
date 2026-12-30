package com.zbd.bandemu

import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.Drawable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Pre-rendered Blender artwork from assets/ui (see tools/render_ui.py). Everything is decoded
 * once to a hardware bitmap at its display size, so drawing is a plain textured quad.
 */
object Art {
    /** Dock renders are 4 px per dp. */
    private const val DOCK_SCALE = 4f

    private var plate: Bitmap? = null
    private val dock = HashMap<String, Bitmap>()

    fun decode(context: Context, name: String, targetHeight: Int = 0): Bitmap =
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.assets, "ui/$name.webp")) { decoder, info, _ ->
            if (targetHeight in 1 until info.size.height) {
                decoder.setTargetSize(
                    (info.size.width * targetHeight / info.size.height).coerceAtLeast(1), targetHeight
                )
            }
        }

    @Synchronized
    fun dock(context: Context, name: String): Bitmap = dock.getOrPut(name) {
        val source = context.assets.open("ui/$name.webp").use {
            BitmapFactory.Options().apply { inJustDecodeBounds = true }
                .also { o -> BitmapFactory.decodeStream(it, null, o) }.outHeight
        }
        decode(context, name, context.dp(source / DOCK_SCALE))
    }

    /** Makes the brushed plate the window's own opaque background, so it is painted only once. */
    fun applyPlate(activity: Activity, scope: CoroutineScope) {
        plate?.let { activity.window.setBackgroundDrawable(PlateDrawable(it)); return }
        val app = activity.applicationContext
        scope.launch {
            val bitmap = withContext(Dispatchers.Default) { decode(app, "plate") }
            plate = bitmap
            activity.window.setBackgroundDrawable(PlateDrawable(bitmap))
        }
    }

    /** Draws a pill-shaped render at any width: fixed round ends, stretched middle. */
    fun drawPill(canvas: Canvas, bitmap: Bitmap, dst: RectF, cap: Int, paint: Paint, src: Rect, part: RectF) {
        val end = minOf(cap.toFloat(), dst.width() / 2f)
        src.set(0, 0, cap, bitmap.height)
        part.set(dst.left, dst.top, dst.left + end, dst.bottom)
        canvas.drawBitmap(bitmap, src, part, paint)
        if (dst.width() > 2 * end) {
            src.set(cap, 0, bitmap.width - cap, bitmap.height)
            part.set(dst.left + end, dst.top, dst.right - end, dst.bottom)
            canvas.drawBitmap(bitmap, src, part, paint)
        }
        src.set(bitmap.width - cap, 0, bitmap.width, bitmap.height)
        part.set(dst.right - end, dst.top, dst.right, dst.bottom)
        canvas.drawBitmap(bitmap, src, part, paint)
    }
}

/** Centre-cropped full-screen bitmap. */
private class PlateDrawable(private val bitmap: Bitmap) : Drawable() {
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val src = Rect()

    override fun onBoundsChange(bounds: Rect) {
        if (bounds.isEmpty) return
        val scale = maxOf(bounds.width().toFloat() / bitmap.width, bounds.height().toFloat() / bitmap.height)
        val w = (bounds.width() / scale).toInt()
        val h = (bounds.height() / scale).toInt()
        src.set((bitmap.width - w) / 2, (bitmap.height - h) / 2, (bitmap.width + w) / 2, (bitmap.height + h) / 2)
    }

    override fun draw(canvas: Canvas) = canvas.drawBitmap(bitmap, src, bounds, paint)
    override fun setAlpha(alpha: Int) = Unit
    override fun setColorFilter(filter: ColorFilter?) = Unit
    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.OPAQUE
}

/** The dock's brushed key as a button background; darkens while pressed. */
class MetalKeyDrawable(context: Context) : Drawable() {
    private val bitmap = Art.dock(context, "dock_key")
    private val cap = context.dp(KEY_MARGIN + 28f)
    private val margin = context.dp(KEY_MARGIN).toFloat()
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x30000000 }
    private val drop = context.dp(1.5f).toFloat()
    private val dst = RectF()
    private val part = RectF()
    private val src = Rect()
    private val dark = android.graphics.LightingColorFilter(0xFFC4C6C8.toInt(), 0)

    override fun draw(canvas: Canvas) {
        dst.set(bounds)
        dst.offset(0f, drop)
        canvas.drawRoundRect(dst, dst.height() / 2, dst.height() / 2, shadow)
        dst.set(bounds)
        dst.inset(-margin, -margin)
        Art.drawPill(canvas, bitmap, dst, cap, paint, src, part)
    }

    override fun isStateful() = true
    override fun onStateChange(state: IntArray): Boolean {
        val filter = if (android.R.attr.state_pressed in state) dark else null
        if (paint.colorFilter === filter) return false
        paint.colorFilter = filter
        invalidateSelf()
        return true
    }

    override fun setAlpha(alpha: Int) = Unit
    override fun setColorFilter(filter: ColorFilter?) = Unit
    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT

    companion object {
        /** Empty border around the key render, in dp. */
        const val KEY_MARGIN = 7f
    }
}
