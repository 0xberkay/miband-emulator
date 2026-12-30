package com.zbd.bandemu

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.widget.LinearLayout
import android.widget.Toast
import com.zbd.bandemu.EmulatorEngine.State
import com.zbd.bandemu.EmulatorEngine.Touch
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/** Window onto [EmulatorEngine]. Leaving it keeps the band running; only "Turn off" stops it. */
class EmulatorActivity : Activity() {
    private val scope = MainScope()
    private lateinit var model: BandModel
    private lateinit var screen: BandScreenView
    private lateinit var title: android.widget.TextView
    private lateinit var status: android.widget.TextView
    private var pointerDown = false
    private var lastX = 0
    private var lastY = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val selected = BandModel.fromId(intent.getStringExtra(EXTRA_MODEL))
        if (selected == null) {
            finish()
            return
        }
        model = selected
        if (EmulatorEngine.model.value != model) {
            finish()
            return
        }
        val bg = resources.color(R.color.bg)
        val surface = resources.color(R.color.surface)
        val stroke = resources.color(R.color.stroke)
        val text = resources.color(R.color.text)
        val textDim = resources.color(R.color.text_dim)
        val red = resources.color(R.color.red)
        val green = resources.color(R.color.green)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
            setPadding(dp(16f), dp(14f), dp(16f), dp(14f))
        }
        val baseLeft = dp(16f); val baseTop = dp(14f); val baseRight = dp(16f); val baseBottom = dp(14f)
        root.setOnApplyWindowInsetsListener { view, insets ->
            val bars = insets.getInsets(WindowInsets.Type.systemBars())
            view.setPadding(baseLeft + bars.left, baseTop + bars.top, baseRight + bars.right, baseBottom + bars.bottom)
            insets
        }

        title = label(getString(model.nameRes), 20f, text, bold = true)
        root.addView(title)
        root.addView(label("${model.id} · ${model.width} × ${model.height} · ${model.firmware}", 12f, textDim).apply {
            setPadding(0, dp(4f), 0, dp(6f))
        })

        screen = BandScreenView(this).apply {
            cornerFraction = model.cornerFraction
            panelWidth = model.width
            panelHeight = model.height
            setPadding(dp(8f), dp(8f), dp(8f), dp(8f))
            contentDescription = getString(R.string.band_emulator_desc)
            setOnTouchListener { _, event -> onScreenTouch(event) }
        }
        root.addView(screen, LinearLayout.LayoutParams(-1, 0, 1f))

        status = label("", 14f, textDim).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(10f), 0, dp(12f))
            minHeight = dp(42f)
        }
        root.addView(status, LinearLayout.LayoutParams(-1, -2))

        val buttons = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        buttons.addView(
            actionButton(getString(R.string.turn_off), red) {
                EmulatorEngine.stop()
                finish()
            },
            LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(6f) }
        )
        buttons.addView(
            actionButton(getString(R.string.keep_running), green) {
                Toast.makeText(this, R.string.background_running_toast, Toast.LENGTH_SHORT).show()
                finish()
            },
            LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(6f) }
        )
        root.addView(buttons, LinearLayout.LayoutParams(-1, -2))
        setContentView(root)

        scope.launch {
            EmulatorEngine.frame.collect { bitmap -> screen.bitmap = bitmap }
        }
        scope.launch {
            EmulatorEngine.state.collect { state ->
                when (state) {
                    State.Off -> finish()
                    State.Preparing -> status.text = getString(R.string.status_preparing)
                    is State.Booting -> status.text = getString(R.string.status_booting, state.seconds)
                    State.Ready -> status.text = getString(R.string.status_ready, model.width, model.height)
                    is State.Failed -> status.text = getString(R.string.status_failed, state.message)
                }
            }
        }
    }

    private fun actionButton(text: String, color: Int, onClick: () -> Unit): View =
        label(text, 14f, color, bold = true).apply {
            gravity = Gravity.CENTER
            setPadding(dp(10f), dp(14f), dp(10f), dp(14f))
            background = roundedDrawable(tint(color, 0.15f), dp(14f).toFloat(), tint(color, 0.35f), dp(1f))
            isClickable = true
            isFocusable = true
            setOnClickListener { onClick() }
        }

    private fun onScreenTouch(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val p = screen.mapTouch(event.x, event.y) ?: return false
                pointerDown = true
                lastX = p[0]
                lastY = p[1]
                EmulatorEngine.touches.add(Touch(p[0], p[1], true))
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (!pointerDown) return false
                val p = screen.mapTouch(event.x, event.y)
                if (p != null) {
                    lastX = p[0]
                    lastY = p[1]
                    if (EmulatorEngine.touches.size < 12) {
                        EmulatorEngine.touches.add(Touch(p[0], p[1], null))
                    }
                }
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (!pointerDown) return false
                pointerDown = false
                EmulatorEngine.touches.add(Touch(lastX, lastY, false))
                return true
            }
            else -> return true
        }
    }

    override fun onResume() {
        super.onResume()
        EmulatorEngine.visible = true
    }

    override fun onPause() {
        EmulatorEngine.visible = false
        super.onPause()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_MODEL = "model"
    }
}
