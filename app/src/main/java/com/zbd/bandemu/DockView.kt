package com.zbd.bandemu

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.animation.PathInterpolator
import android.widget.Button
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Bottom bar built like the band itself: a metal case with black glass, a brushed key that slides
 * between destinations, and a separate power key. The parent paints everything in one pass; the
 * children are invisible hit targets that carry focus, clicks and accessibility.
 */
class DockView(context: Context, private val items: List<Item>) : ViewGroup(context) {
    enum class Glyph { SCREEN, GESTURES, SENSORS, BLUETOOTH, FACE, POWER, OPEN }
    class Item(val label: String, val glyph: Glyph? = null)

    /** Tapped destination. */
    var onSelect: (Int) -> Unit = {}
    /** Finger is dragging the key; fractional position. When null, dragging only moves the key. */
    var onScrub: ((Float) -> Unit)? = null
    /** Finger let go nearest to this destination. */
    var onScrubEnd: (Int) -> Unit = {}
    var onPower: () -> Unit = {}

    var powerGlyph = Glyph.POWER
        set(value) { if (field != value) { field = value; invalidate() } }
    var powerEnabled = true
        set(value) { if (field != value) { field = value; power.isEnabled = value; invalidate() } }
    var powerDescription: CharSequence
        get() = power.contentDescription
        set(value) { power.contentDescription = value }

    /** Where the key sits, in item units. */
    var position = 0f
        set(value) {
            val next = value.coerceIn(0f, items.lastIndex.toFloat())
            if (field == next) return
            if (field.roundToInt() != next.roundToInt()) {
                markSelected(next.roundToInt())
                if (dragging) performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            }
            field = next
            placeTargets()
            invalidate()
        }

    private val body = Art.dock(context, "dock_body")
    private val key = Art.dock(context, "dock_key")
    private val powerArt = Art.dock(context, "dock_power")

    private val margin = context.dp(12f).toFloat()
    private val barHeight = context.dp(68f).toFloat()
    private val gap = context.dp(10f).toFloat()
    private val keyInset = context.dp(7f).toFloat()
    private val keyMargin = context.dp(MetalKeyDrawable.KEY_MARGIN).toFloat()
    private val bodyCap = context.dp(12f + 36f)
    private val keyCap = context.dp(MetalKeyDrawable.KEY_MARGIN + 28f)
    private val stretch = context.dp(12f).toFloat()
    private val minItem = context.dp(64f).toFloat()
    private val glass = Path()

    private val bitmapPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val hasGlyphs = items.any { it.glyph != null }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = context.displayFont()
        textAlign = Paint.Align.CENTER
        textSize = context.sp(if (hasGlyphs) 11.5f else 19f)
    }
    private val glyphPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        strokeWidth = 1.9f
    }
    private val onGlass = 0xFFC9CED3.toInt()
    private val onMetal = resources.color(R.color.ink)
    private val glyphs = Glyph.entries.associateWith { glyphPath(it) }

    private val bar = RectF()
    private val keyRect = RectF()
    private val dst = RectF()
    private val part = RectF()
    private val src = Rect()
    private val keyClip = Path()

    private var animator: ValueAnimator? = null
    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private var downX = 0f
    private var downPosition = 0f
    private var dragging = false

    private val targets = items.mapIndexed { index, item ->
        target(item.label) { onSelect(index) }
    }
    private val power = target("") {
        performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
        onPower()
    }

    init {
        setWillNotDraw(false)
        markSelected(0)
    }

    private fun target(description: String, click: () -> Unit): View = object : View(context) {
        override fun drawableStateChanged() {
            super.drawableStateChanged()
            this@DockView.invalidate()
        }
        override fun getAccessibilityClassName(): CharSequence = Button::class.java.name
    }.apply {
        contentDescription = description
        isFocusable = true
        setOnClickListener { click() }
        this@DockView.addView(this)
    }

    private fun markSelected(index: Int) = targets.forEachIndexed { i, view -> view.isSelected = i == index }

    /** Slides the key to [index]. */
    fun slideTo(index: Int) {
        animator?.cancel()
        if (!isLaidOut) { position = index.toFloat(); return }
        animator = ValueAnimator.ofFloat(position, index.toFloat()).apply {
            duration = 260
            interpolator = SETTLE
            addUpdateListener { position = it.animatedValue as Float }
            start()
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val exact = MeasureSpec.EXACTLY
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), (barHeight + 2 * margin).toInt())
        bar.set(margin, margin, measuredWidth - margin - gap - barHeight, margin + barHeight)
        val item = MeasureSpec.makeMeasureSpec(itemWidth().toInt(), exact)
        val height = MeasureSpec.makeMeasureSpec(barHeight.toInt(), exact)
        targets.forEach { it.measure(item, height) }
        power.measure(height, height)
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        targets.forEachIndexed { i, view ->
            val x = (bar.left + keyInset + i * itemWidth()).toInt()
            view.layout(x, bar.top.toInt(), x + view.measuredWidth, bar.bottom.toInt())
        }
        placeTargets()
        glass.rewind()
        glass.addRoundRect(bar.left + keyInset, bar.top, bar.right - keyInset, bar.bottom,
            barHeight / 2, barHeight / 2, Path.Direction.CW)
        val x = (bar.right + gap).toInt()
        power.layout(x, bar.top.toInt(), x + power.measuredWidth, bar.bottom.toInt())
    }

    /** Width available to items; more items than fit scroll underneath it. */
    private fun viewport() = bar.width() - 2 * keyInset

    private fun itemWidth() = maxOf(viewport() / items.size, minItem)

    /** Keeps the key centred while items scroll, and pins the row's ends to the bar's. */
    private fun scrollOffset(): Float {
        val item = itemWidth()
        val overflow = maxOf(0f, item * items.size - viewport())
        return ((position + 0.5f) * item - viewport() / 2).coerceIn(0f, overflow)
    }

    private fun placeTargets() {
        val offset = scrollOffset()
        targets.forEach { it.translationX = -offset }
    }

    override fun onDraw(canvas: Canvas) {
        dst.set(bar)
        dst.inset(-margin, -margin)
        Art.drawPill(canvas, body, dst, bodyCap, bitmapPaint, src, part)
        canvas.save()
        canvas.clipPath(glass)
        drawLabels(canvas, onGlass)
        canvas.restore()

        // The key lengthens a little mid-travel, as if carried by momentum.
        val item = itemWidth()
        val carry = stretch * sin(PI * abs(position - position.roundToInt()) * 1.0).toFloat()
        val left = bar.left + keyInset + position * item - scrollOffset()
        keyRect.set(left - carry / 2, bar.top + keyInset, left + item + carry / 2, bar.bottom - keyInset)
        keyRect.left = maxOf(keyRect.left, bar.left + keyInset)
        keyRect.right = minOf(keyRect.right, bar.right - keyInset)
        dst.set(keyRect)
        dst.inset(-keyMargin, -keyMargin)
        Art.drawPill(canvas, key, dst, keyCap, bitmapPaint, src, part)
        keyClip.rewind()
        keyClip.addRoundRect(keyRect, keyRect.height() / 2, keyRect.height() / 2, Path.Direction.CW)
        canvas.save()
        canvas.clipPath(keyClip)
        drawLabels(canvas, onMetal)
        canvas.restore()

        val scale = if (power.isPressed) 0.95f else 1f
        val cx = bar.right + gap + barHeight / 2
        val cy = bar.centerY()
        val half = (barHeight / 2 + margin) * scale
        dst.set(cx - half, cy - half, cx + half, cy + half)
        bitmapPaint.alpha = if (powerEnabled) 255 else 120
        canvas.drawBitmap(powerArt, null, dst, bitmapPaint)
        bitmapPaint.alpha = 255
        drawGlyph(canvas, powerGlyph, cx, cy, 1.15f * scale, if (powerEnabled) 0xFFFFFFFF.toInt() else 0x99FFFFFF.toInt())
    }

    private fun drawLabels(canvas: Canvas, color: Int) {
        val item = itemWidth()
        val density = resources.displayMetrics.density
        val offset = scrollOffset()
        textPaint.color = color
        for (i in items.indices) {
            val cx = bar.left + keyInset + (i + 0.5f) * item - offset
            val glyph = items[i].glyph
            if (glyph == null) {
                val baseline = bar.centerY() - (textPaint.ascent() + textPaint.descent()) / 2
                canvas.drawText(items[i].label, cx, baseline, textPaint)
            } else {
                drawGlyph(canvas, glyph, cx, bar.centerY() - 8f * density, 0.92f, color)
                canvas.drawText(items[i].label, cx, bar.centerY() + 18f * density, textPaint)
            }
        }
    }

    private fun drawGlyph(canvas: Canvas, glyph: Glyph, cx: Float, cy: Float, scale: Float, color: Int) {
        glyphPaint.color = color
        val s = resources.displayMetrics.density * scale
        canvas.save()
        canvas.translate(cx, cy)
        canvas.scale(s, s)
        canvas.drawPath(glyphs.getValue(glyph), glyphPaint)
        canvas.restore()
    }

    /** 24-unit line glyphs centred on the origin. */
    private fun glyphPath(glyph: Glyph) = Path().apply {
        when (glyph) {
            Glyph.SCREEN -> addRoundRect(-5.5f, -10f, 5.5f, 10f, 5.5f, 5.5f, Path.Direction.CW)
            Glyph.GESTURES -> {
                moveTo(-10f, 0f); lineTo(10f, 0f); moveTo(0f, -10f); lineTo(0f, 10f)
                moveTo(-7f, -3f); lineTo(-10f, 0f); lineTo(-7f, 3f)
                moveTo(7f, -3f); lineTo(10f, 0f); lineTo(7f, 3f)
                moveTo(-3f, -7f); lineTo(0f, -10f); lineTo(3f, -7f)
                moveTo(-3f, 7f); lineTo(0f, 10f); lineTo(3f, 7f)
            }
            Glyph.SENSORS -> {
                moveTo(-10f, -5f); lineTo(0f, -5f); moveTo(6f, -5f); lineTo(10f, -5f)
                addCircle(3f, -5f, 3f, Path.Direction.CW)
                moveTo(-10f, 5f); lineTo(-6f, 5f); moveTo(0f, 5f); lineTo(10f, 5f)
                addCircle(-3f, 5f, 3f, Path.Direction.CW)
            }
            Glyph.BLUETOOTH -> {
                moveTo(-5.5f, -5f); lineTo(5.5f, 5f); lineTo(0f, 10f); lineTo(0f, -10f)
                lineTo(5.5f, -5f); lineTo(-5.5f, 5f)
            }
            Glyph.FACE -> {
                addCircle(0f, 0f, 10f, Path.Direction.CW)
                moveTo(0f, -6f); lineTo(0f, 0f); lineTo(4f, 3f)
            }
            Glyph.POWER -> {
                addArc(-9f, -8f, 9f, 10f, -52f, 284f)
                moveTo(0f, -10.5f); lineTo(0f, 0f)
            }
            Glyph.OPEN -> {
                moveTo(2f, -9f); lineTo(9f, -9f); lineTo(9f, -2f); moveTo(9f, -9f); lineTo(1.5f, -1.5f)
                moveTo(-2f, 9f); lineTo(-9f, 9f); lineTo(-9f, 2f); moveTo(-9f, 9f); lineTo(-1.5f, 1.5f)
            }
        }
    }

    override fun onInterceptTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> { downX = event.x; downPosition = position; dragging = false }
            MotionEvent.ACTION_MOVE ->
                if (downX < bar.right && abs(event.x - downX) > slop) {
                    animator?.cancel()
                    dragging = true
                }
        }
        return dragging
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!dragging) return false
        when (event.actionMasked) {
            MotionEvent.ACTION_MOVE -> {
                position = downPosition + (event.x - downX) / (viewport() / items.size)
                onScrub?.invoke(position)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                dragging = false
                onScrubEnd(position.roundToInt())
            }
        }
        return true
    }

    companion object {
        val SETTLE = PathInterpolator(0.2f, 0.9f, 0.25f, 1f)
    }
}
