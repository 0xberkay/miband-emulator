package com.zbd.bandemu

import android.content.Context
import android.content.res.Resources
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.widget.TextView
import kotlin.math.roundToInt

fun Context.dp(value: Float): Int = TypedValue.applyDimension(
    TypedValue.COMPLEX_UNIT_DIP, value, resources.displayMetrics
).roundToInt()

fun roundedDrawable(color: Int, radiusPx: Float, strokeColor: Int? = null, strokePx: Int = 0): GradientDrawable =
    GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = radiusPx
        setColor(color)
        if (strokeColor != null && strokePx > 0) setStroke(strokePx, strokeColor)
    }

fun Context.tint(color: Int, alpha: Float): Int = Color.argb(
    (255 * alpha).roundToInt().coerceIn(0, 255),
    Color.red(color), Color.green(color), Color.blue(color)
)

fun Context.label(
    text: CharSequence,
    sizeSp: Float,
    color: Int,
    bold: Boolean = false,
    mono: Boolean = false,
): TextView = TextView(this).apply {
    this.text = text
    setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
    setTextColor(color)
    typeface = when {
        mono -> Typeface.MONOSPACE
        bold -> Typeface.create("sans-serif-medium", Typeface.NORMAL)
        else -> Typeface.DEFAULT
    }
    includeFontPadding = false
    setLineSpacing(0f, 1.15f)
}

fun Resources.color(id: Int): Int = getColor(id, null)
