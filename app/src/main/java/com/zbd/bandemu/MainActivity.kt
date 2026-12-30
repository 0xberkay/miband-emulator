package com.zbd.bandemu

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class MainActivity : Activity() {
    private val scope = MainScope()
    private lateinit var cards: LinearLayout
    private var bg: Int = 0
    private var surface: Int = 0
    private var stroke: Int = 0
    private var text: Int = 0
    private var textDim: Int = 0
    private var accent: Int = 0
    private var green: Int = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        bg = resources.color(R.color.bg)
        surface = resources.color(R.color.surface)
        stroke = resources.color(R.color.stroke)
        text = resources.color(R.color.text)
        textDim = resources.color(R.color.text_dim)
        accent = resources.color(R.color.accent)
        green = resources.color(R.color.green)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
            setPadding(dp(20f), dp(20f), dp(20f), 0)
        }
        val baseLeft = dp(20f); val baseTop = dp(20f); val baseRight = dp(20f)
        root.setOnApplyWindowInsetsListener { view, insets ->
            val bars = insets.getInsets(WindowInsets.Type.systemBars())
            view.setPadding(baseLeft + bars.left, baseTop + bars.top, baseRight + bars.right, bars.bottom)
            insets
        }
        root.addView(label(getString(R.string.app_title), 30f, text, bold = true))
        root.addView(label(getString(R.string.app_subtitle), 13f, accent).apply {
            setPadding(0, dp(6f), 0, dp(18f))
        })

        val scroll = ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
        }
        cards = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 0, 0, dp(24f))
        }
        scroll.addView(cards)
        root.addView(scroll, LinearLayout.LayoutParams(-1, -1))
        setContentView(root)

        scope.launch { EmulatorEngine.state.collect { refreshCards() } }
        refreshCards()
    }

    override fun onResume() {
        super.onResume()
        refreshCards()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun refreshCards() {
        val liveModel = EmulatorEngine.model.value
        val state = EmulatorEngine.state.value
        cards.removeAllViews()
        for (model in BandModel.entries) {
            val available = EmulatorEngine.available(this, model)
            val isRunningModel = liveModel == model && state !is EmulatorEngine.State.Off
            val card = buildCard(model, available, isRunningModel, state)
            cards.addView(card, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(14f) })
        }
        cards.addView(
            label(getString(R.string.app_disclaimer), 11f, tint(textDim, 0.78f)).apply {
                setPadding(dp(4f), dp(10f), dp(4f), dp(10f))
            }
        )
    }

    private fun buildCard(
        model: BandModel,
        available: Boolean,
        isRunningModel: Boolean,
        state: EmulatorEngine.State,
    ): View {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18f), dp(16f), dp(18f), dp(16f))
            background = roundedDrawable(surface, dp(18f).toFloat(), tint(model.accent, 0.32f), dp(1f))
            isClickable = true
            isFocusable = true
            setOnClickListener { open(model, available) }
        }

        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        top.addView(label(getString(model.nameRes), 19f, text, bold = true), LinearLayout.LayoutParams(0, -2, 1f))
        when {
            isRunningModel -> top.addView(badge(getString(R.string.running_label), green))
            !available -> top.addView(badge(getString(R.string.unavailable_label), textDim))
            else -> top.addView(badge(getString(R.string.chip_label), model.accent))
        }
        card.addView(top)
        card.addView(label(getString(model.descriptionRes), 13f, textDim).apply {
            setPadding(0, dp(8f), 0, dp(14f))
        })

        val bottom = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val statusText = when {
            !available -> getString(R.string.unavailable_label)
            isRunningModel && state is EmulatorEngine.State.Booting -> getString(R.string.status_booting, state.seconds)
            isRunningModel && state !is EmulatorEngine.State.Ready -> getString(R.string.status_preparing)
            isRunningModel -> getString(R.string.ready_label)
            else -> "${model.id} · ${model.firmware}"
        }
        bottom.addView(label(statusText, 11f, if (isRunningModel) green else textDim, bold = true))
        bottom.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        val action = when {
            !available -> getString(R.string.unavailable_label)
            isRunningModel -> getString(R.string.show_emulator)
            else -> getString(R.string.start_emulator)
        }
        bottom.addView(
            label("$action  →", 13f, when {
                !available -> textDim
                isRunningModel -> green
                else -> model.accent
            }, bold = true)
        )
        card.addView(bottom)
        return card
    }

    private fun badge(text: String, color: Int) = label(text, 11f, color, bold = true).apply {
        setPadding(dp(8f), dp(4f), dp(8f), dp(4f))
        background = roundedDrawable(tint(color, 0.16f), dp(8f).toFloat())
    }

    private fun open(model: BandModel, available: Boolean) {
        if (!available) {
            Toast.makeText(this, getString(R.string.toast_unavailable, getString(model.nameRes)), Toast.LENGTH_LONG).show()
            return
        }
        val liveModel = EmulatorEngine.model.value
        val state = EmulatorEngine.state.value
        if (liveModel != model || state is EmulatorEngine.State.Off) {
            EmulatorEngine.start(this, model)
        }
        startActivity(
            Intent(this, EmulatorActivity::class.java).putExtra(EmulatorActivity.EXTRA_MODEL, model.id)
        )
    }
}
