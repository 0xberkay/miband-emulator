package com.zbd.bandemu

import android.app.Activity
import android.content.Context
import android.content.res.Resources
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ClipDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.StateListDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import kotlin.math.roundToInt

fun Context.dp(value: Float): Int = TypedValue.applyDimension(
    TypedValue.COMPLEX_UNIT_DIP, value, resources.displayMetrics
).roundToInt()

fun Context.sp(value: Float): Float =
    TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, value, resources.displayMetrics)

fun Context.displayFont(): Typeface = resources.getFont(R.font.barlow_semibold)

fun Context.label(text: CharSequence, sizeSp: Float, color: Int, bold: Boolean = false): TextView =
    TextView(this).apply {
        this.text = text
        setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
        setTextColor(color)
        typeface = resources.getFont(if (bold) R.font.barlow_semibold else R.font.barlow_medium)
        includeFontPadding = false
        setLineSpacing(0f, 1.18f)
    }

private fun Context.pill(color: Int, width: Float, height: Float) = GradientDrawable().apply {
    setColor(color)
    cornerRadius = dp(height) / 2f
    setSize(dp(width), dp(height))
}

/** A small turned-metal knob, used for switches and sliders. */
private fun Context.knob(size: Float) = GradientDrawable(
    GradientDrawable.Orientation.TL_BR, intArrayOf(0xFFFFFFFF.toInt(), 0xFFD5D8DB.toInt(), 0xFFA6ABB0.toInt())
).apply {
    shape = GradientDrawable.OVAL
    setSize(dp(size), dp(size))
    setStroke(dp(1f), 0xFF8D9399.toInt())
}

/** Black-glass track that turns orange when on, with a metal knob. */
fun Context.metalSwitch(): Switch = Switch(this).apply {
    trackDrawable = StateListDrawable().apply {
        addState(intArrayOf(android.R.attr.state_checked), pill(resources.color(R.color.orange), 58f, 34f))
        addState(intArrayOf(), pill(resources.color(R.color.ink), 58f, 34f))
    }
    thumbDrawable = InsetDrawable(knob(26f), dp(4f))
    thumbTintList = null
    trackTintList = null
    switchMinWidth = dp(58f)
    minimumHeight = dp(48f)
}

fun Context.metalSlider(): SeekBar = SeekBar(this).apply {
    val fill = ClipDrawable(pill(resources.color(R.color.orange), 0f, 8f), Gravity.START, ClipDrawable.HORIZONTAL)
    progressDrawable = LayerDrawable(arrayOf(pill(resources.color(R.color.ink), 0f, 8f), fill)).apply {
        setId(0, android.R.id.background)
        setId(1, android.R.id.progress)
        for (i in 0..1) {
            setLayerHeight(i, dp(8f))
            setLayerGravity(i, Gravity.CENTER_VERTICAL or Gravity.FILL_HORIZONTAL)
        }
    }
    thumb = knob(28f)
    thumbOffset = dp(14f)
    setPadding(dp(14f), 0, dp(14f), 0)
    splitTrack = false
}

/** Draws behind the system bars and keeps [content] clear of them. */
fun Activity.edgeToEdge(content: View) {
    window.setDecorFitsSystemWindows(false)
    window.statusBarColor = Color.TRANSPARENT
    // One UI paints a fully transparent bar white, so keep one step of alpha.
    window.navigationBarColor = 0x01C3C8CB
    window.isNavigationBarContrastEnforced = false
    content.setOnApplyWindowInsetsListener { view, insets ->
        val bars = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
        view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
        insets
    }
}

fun Resources.color(id: Int): Int = getColor(id, null)
