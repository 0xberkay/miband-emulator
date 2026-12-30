package com.zbd.bandemu

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import com.zbd.bandemu.EmulatorEngine.State
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Band picker: slide the dock key, then press the orange key. */
class MainActivity : Activity() {
    private val scope = MainScope()
    private lateinit var stage: StageView
    private lateinit var dock: DockView
    private lateinit var title: TextView
    private lateinit var spec: TextView
    private lateinit var status: TextView
    private lateinit var bluetooth: Switch
    private var shown = -1

    private val selected: BandModel get() = BandModel.entries[stage.position.roundToInt()]

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        EmulatorEngine.init(this)
        val ink = resources.color(R.color.ink)
        val inkDim = resources.color(R.color.ink_dim)
        val side = dp(24f)

        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        title = label("", 36f, ink, bold = true).apply { isAccessibilityHeading = true }
        val about = label(getString(R.string.about), 15f, ink, bold = true).apply {
            gravity = Gravity.CENTER
            minWidth = dp(48f)
            minHeight = dp(48f)
            setOnClickListener { showAbout() }
        }
        root.addView(LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(side, dp(12f), side, 0)
            addView(title, LinearLayout.LayoutParams(0, -2, 1f))
            addView(about)
        })
        spec = label("", 15f, inkDim)
        val allDevices = label(getString(R.string.all_devices), 14f, ink, bold = true).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12f), dp(8f), dp(12f), dp(8f))
            minHeight = dp(40f)
            isClickable = true
            isFocusable = true
            setOnClickListener { showDevices() }
        }
        root.addView(LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(side, dp(2f), side - dp(12f), 0)
            addView(spec, LinearLayout.LayoutParams(0, -2, 1f))
            addView(allDevices)
        })

        stage = StageView(this).apply {
            onPosition = ::onStagePosition
            onOpen = ::openSelected
        }
        root.addView(stage, LinearLayout.LayoutParams(-1, 0, 1f).apply {
            topMargin = dp(8f)
            bottomMargin = dp(8f)
        })

        status = label("", 17f, ink, bold = true).apply { setPadding(side, 0, side, dp(12f)) }
        root.addView(status)

        bluetooth = metalSwitch().apply {
            contentDescription = getString(R.string.bluetooth_passthrough)
            isChecked = EmulatorEngine.bluetoothEnabled.value
            setOnCheckedChangeListener { _, on -> EmulatorEngine.setBluetoothEnabled(this@MainActivity, on) }
        }
        root.addView(LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(side, 0, side, dp(8f))
            addView(LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.VERTICAL
                addView(label(getString(R.string.bluetooth_passthrough), 15f, ink, bold = true))
                addView(label(getString(R.string.bluetooth_short_hint), 13f, inkDim))
            }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(16f) })
            addView(bluetooth)
        })

        dock = DockView(this, BandModel.entries.map { DockView.Item(getString(it.shortNameRes)) }).apply {
            onSelect = { stage.settle(it) }
            onScrub = { stage.stopSettling(); stage.position = it }
            onScrubEnd = { stage.settle(it) }
            onPower = ::openSelected
        }
        root.addView(dock, LinearLayout.LayoutParams(-1, -2).apply { marginStart = dp(4f); marginEnd = dp(4f) })

        edgeToEdge(root)
        setContentView(root)
        Art.applyPlate(this, scope)

        stage.position = (EmulatorEngine.model.value?.ordinal ?: 0).toFloat()
        scope.launch { EmulatorEngine.state.collect { refresh() } }
        scope.launch {
            combine(EmulatorEngine.model, EmulatorEngine.state, EmulatorEngine.frame) { model, state, frame ->
                model to frame.takeIf { (state is State.Booting && state.bootLogo) || state is State.Ready }
            }.collect { (model, frame) -> stage.showLive(model, frame) }
        }
        scope.launch { EmulatorEngine.bluetoothEnabled.collect { bluetooth.isChecked = it } }
    }

    override fun onStart() {
        super.onStart()
        stage.onResume()
        refresh()
    }

    override fun onStop() {
        stage.onPause()
        super.onStop()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun onStagePosition(position: Float) {
        dock.position = position
        // Text changes once, at the midpoint, so that only the dock is redrawn while sliding.
        if (position.roundToInt() != shown) refresh()
    }

    private fun refresh() {
        val model = selected
        shown = model.ordinal
        val state = EmulatorEngine.state.value
        val live = EmulatorEngine.model.value == model && state !is State.Off
        val available = EmulatorEngine.available(this, model)
        val name = getString(model.nameRes)
        title.text = name
        spec.text = getString(R.string.band_spec, model.width, model.height, model.firmware)
        stage.contentDescription = name
        status.text = when {
            !available -> getString(R.string.status_missing)
            !live && !model.packReady(this) -> getString(R.string.status_download_needed)
            !live -> getString(R.string.status_off)
            state is State.Preparing -> getString(R.string.status_preparing_percent, state.percent)
            state is State.Booting -> getString(R.string.status_booting_percent, state.percent)
            state is State.Failed -> getString(R.string.status_failed_short)
            else -> getString(R.string.status_running)
        }
        dock.powerEnabled = available
        dock.powerGlyph = if (live) DockView.Glyph.OPEN else DockView.Glyph.POWER
        dock.powerDescription = getString(if (live) R.string.show_emulator else R.string.start_emulator)
    }

    private fun showDevices() {
        showDeviceSheet(selected) { stage.settle(it.ordinal) }
    }

    private fun showAbout() {
        showMessageSheet(getString(R.string.app_title), getString(R.string.app_disclaimer))
    }

    private fun openSelected() {
        val model = selected
        if (!EmulatorEngine.available(this, model)) {
            Toast.makeText(this, getString(R.string.toast_unavailable, getString(model.nameRes)), Toast.LENGTH_LONG).show()
            return
        }
        if (EmulatorEngine.model.value != model || EmulatorEngine.state.value is State.Off) {
            EmulatorEngine.start(this, model)
        }
        startActivity(Intent(this, EmulatorActivity::class.java).putExtra(EmulatorActivity.EXTRA_MODEL, model.id))
        @Suppress("DEPRECATION")
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
    }
}
