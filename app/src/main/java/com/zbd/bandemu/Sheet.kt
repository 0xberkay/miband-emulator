package com.zbd.bandemu

import android.app.Activity
import android.app.Dialog
import android.content.res.ColorStateList
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView

private const val COLUMNS = 3

/** A plate that rises from the bottom edge, in place of the stock alert dialog. */
private fun Activity.sheet(title: CharSequence, body: (Dialog) -> View): Dialog {
    val dialog = Dialog(this)
    dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)

    val close = label(getString(R.string.close), 15f, resources.color(R.color.ink), bold = true).apply {
        gravity = Gravity.CENTER
        minWidth = dp(48f)
        minHeight = dp(48f)
        isClickable = true
        isFocusable = true
        setOnClickListener { dialog.dismiss() }
    }
    val header = LinearLayout(this).apply {
        gravity = Gravity.CENTER_VERTICAL
        addView(label(title, 26f, resources.color(R.color.ink), bold = true).apply {
            isAccessibilityHeading = true
        }, LinearLayout.LayoutParams(0, -2, 1f))
        addView(close)
    }
    val radius = dp(28f).toFloat()
    val panel = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(16f), dp(12f), dp(16f), dp(16f))
        background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(0xFFDDE0E3.toInt(), resources.color(R.color.plate))
        ).apply { cornerRadii = floatArrayOf(radius, radius, radius, radius, 0f, 0f, 0f, 0f) }
        addView(header, LinearLayout.LayoutParams(-1, -2).apply {
            marginStart = dp(8f)
            bottomMargin = dp(8f)
        })
        addView(ScrollView(this@sheet).apply { addView(body(dialog)) }, LinearLayout.LayoutParams(-1, -2))
    }

    dialog.setContentView(panel)
    dialog.window?.apply {
        setBackgroundDrawable(ColorDrawable(0))
        setGravity(Gravity.BOTTOM)
        attributes = attributes.apply { windowAnimations = android.R.style.Animation_InputMethod }
    }
    dialog.show()
    dialog.window?.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
    return dialog
}

private fun Activity.deviceTile(band: BandModel, selected: Boolean, onClick: () -> Unit): View {
    val ink = resources.color(R.color.ink)
    val ready = band.packReady(this)
    val state = getString(if (ready) R.string.device_ready else R.string.device_download)
    return LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        setPadding(dp(6f), dp(12f), dp(6f), dp(10f))
        val shape = GradientDrawable().apply {
            setColor(if (selected) ink else 0x80FFFFFF.toInt())
            cornerRadius = dp(18f).toFloat()
            if (selected) setStroke(dp(2f), resources.color(R.color.orange))
        }
        background = RippleDrawable(ColorStateList.valueOf(0x33FF6900), shape, null)
        isClickable = true
        isFocusable = true
        isSelected = selected
        contentDescription = "${getString(band.nameRes)}, $state"
        setOnClickListener { onClick() }

        addView(ImageView(this@deviceTile).apply {
            setImageBitmap(Art.decode(context, "${band.art}_front", dp(96f)))
            scaleType = ImageView.ScaleType.FIT_CENTER
        }, LinearLayout.LayoutParams(-1, dp(96f)))
        addView(label(getString(band.nameRes), 13f, if (selected) 0xFFFFFFFF.toInt() else ink, bold = true).apply {
            gravity = Gravity.CENTER
            setLines(2)
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8f) })
        addView(
            label(
                getString(if (ready) R.string.device_ready else R.string.device_not_downloaded),
                11f,
                if (selected) resources.color(R.color.plate) else resources.color(R.color.ink_dim)
            ).apply { gravity = Gravity.CENTER },
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(2f) }
        )
    }
}

fun Activity.showDeviceSheet(selected: BandModel, onPick: (BandModel) -> Unit) {
    sheet(getString(R.string.devices_title)) { dialog ->
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            for (bands in BandModel.entries.chunked(COLUMNS)) {
                val row = LinearLayout(this@showDeviceSheet)
                for (column in 0 until COLUMNS) {
                    val band = bands.getOrNull(column)
                    val tile = if (band == null) View(this@showDeviceSheet) else
                        deviceTile(band, band == selected) {
                            dialog.dismiss()
                            onPick(band)
                        }
                    row.addView(tile, LinearLayout.LayoutParams(0, -1, 1f).apply {
                        setMargins(dp(4f), dp(4f), dp(4f), dp(4f))
                    })
                }
                addView(row, LinearLayout.LayoutParams(-1, -2))
            }
        }
    }
}

fun Activity.showMessageSheet(title: CharSequence, message: CharSequence) {
    sheet(title) {
        label(message, 15f, resources.color(R.color.ink)).apply { setPadding(dp(8f), 0, dp(8f), dp(8f)) }
    }
}
