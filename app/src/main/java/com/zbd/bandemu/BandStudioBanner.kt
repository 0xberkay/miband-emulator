package com.zbd.bandemu

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout

/** Promo card for the companion watch-face studio; opens its Google Play listing. */
fun Context.bandStudioBanner(onClick: () -> Unit): View {
    val card = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(12f), dp(10f), dp(10f), dp(10f))
        background = RippleDrawable(
            ColorStateList.valueOf(0x33FFFFFF),
            GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(18f).toFloat()
                setColor(0xFF12151A.toInt())
                setStroke(dp(1f), 0x26FFFFFF)
            },
            null,
        )
        isClickable = true
        isFocusable = true
        contentDescription = getString(R.string.promo_desc)
        setOnClickListener { onClick() }
    }

    card.addView(ImageView(this).apply {
        setImageResource(R.drawable.ic_bandstudio_promo)
        scaleType = ImageView.ScaleType.FIT_CENTER
        contentDescription = null
    }, LinearLayout.LayoutParams(dp(44f), dp(44f)))

    val text = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(12f), 0, dp(8f), 0)
    }
    text.addView(label(getString(R.string.promo_title), 15.5f, 0xFFF4F6F8.toInt(), bold = true).apply {
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
    })
    text.addView(label(getString(R.string.promo_subtitle), 12.5f, 0xFF9AA3AD.toInt()).apply {
        setPadding(0, dp(3f), 0, 0)
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
    })
    card.addView(text, LinearLayout.LayoutParams(0, -2, 1f))

    card.addView(label(getString(R.string.promo_cta), 13f, 0xFF1A0C00.toInt(), bold = true).apply {
        gravity = Gravity.CENTER
        setPadding(dp(14f), dp(9f), dp(14f), dp(9f))
        background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(0xFFFF8F33.toInt(), 0xFFFF6A00.toInt()),
        ).apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(16f).toFloat()
        }
    }, LinearLayout.LayoutParams(-2, -2))

    return card
}
