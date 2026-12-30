package com.zbd.bandemu

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import com.zbd.bandemu.EmulatorEngine.BootStage
import com.zbd.bandemu.EmulatorEngine.Gesture
import com.zbd.bandemu.EmulatorEngine.Key
import com.zbd.bandemu.EmulatorEngine.State
import com.zbd.bandemu.EmulatorEngine.Touch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Window onto [EmulatorEngine]. Leaving it keeps the band running; only the power key stops it. */
class EmulatorActivity : Activity() {
    private enum class Tab { SCREEN, GESTURES, SENSORS, BLUETOOTH, FACE }

    private val scope = MainScope()
    private lateinit var model: BandModel
    private lateinit var screen: BandScreenView
    private lateinit var status: TextView
    private lateinit var hint: TextView
    private lateinit var panel: FrameLayout
    private lateinit var dock: DockView
    private var tab = Tab.SCREEN
    private var pointerDown = false
    private var lastX = 0
    private var lastY = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        EmulatorEngine.init(this)
        val selected = BandModel.fromId(intent.getStringExtra(EXTRA_MODEL))
        if (selected == null || EmulatorEngine.model.value != selected) {
            finish()
            return
        }
        model = selected
        val ink = resources.color(R.color.ink)
        val side = dp(24f)

        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(label(getString(model.nameRes), 20f, ink, bold = true).apply {
            gravity = Gravity.CENTER_VERTICAL
            minHeight = dp(52f)
            compoundDrawablePadding = dp(10f)
            setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_back, 0, 0, 0)
            setPadding(dp(16f), 0, side, 0)
            contentDescription = getString(R.string.back_to_bands)
            setOnClickListener { leave() }
        }, LinearLayout.LayoutParams(-2, -2))

        screen = BandScreenView(this, model).apply {
            contentDescription = getString(R.string.band_emulator_desc)
            setOnTouchListener { _, event -> onScreenTouch(event) }
        }
        root.addView(screen, LinearLayout.LayoutParams(-1, 0, 1f))

        status = label("", 17f, ink, bold = true).apply {
            gravity = Gravity.CENTER
            setPadding(side, dp(8f), side, 0)
        }
        hint = label("", 14f, resources.color(R.color.ink_dim)).apply {
            gravity = Gravity.CENTER
            setPadding(side, dp(4f), side, dp(8f))
        }
        root.addView(status, LinearLayout.LayoutParams(-1, -2))
        root.addView(hint, LinearLayout.LayoutParams(-1, -2))

        panel = FrameLayout(this).apply { setPadding(dp(16f), dp(8f), dp(16f), 0) }
        root.addView(panel, LinearLayout.LayoutParams(-1, -2))

        dock = DockView(this, listOf(
            DockView.Item(getString(R.string.tab_screen), DockView.Glyph.SCREEN),
            DockView.Item(getString(R.string.tab_gestures), DockView.Glyph.GESTURES),
            DockView.Item(getString(R.string.sensors), DockView.Glyph.SENSORS),
            DockView.Item(getString(R.string.tab_bluetooth), DockView.Glyph.BLUETOOTH),
            DockView.Item(getString(R.string.tab_face), DockView.Glyph.FACE),
        )).apply {
            powerDescription = getString(R.string.turn_off)
            onSelect = ::show
            onScrubEnd = ::show
            onPower = {
                EmulatorEngine.stop()
                finish()
            }
        }
        root.addView(dock, LinearLayout.LayoutParams(-1, -2).apply { marginStart = dp(4f); marginEnd = dp(4f) })

        edgeToEdge(root)
        setContentView(root)
        Art.applyPlate(this, scope)
        show(savedInstanceState?.getInt(STATE_TAB) ?: 0)

        scope.launch {
            screen.case = withContext(Dispatchers.Default) { Art.decode(applicationContext, "${model.art}_front") }
        }
        scope.launch {
            EmulatorEngine.frame.collect { bitmap -> screen.bitmap = bitmap }
        }
        scope.launch {
            var ready = EmulatorEngine.state.value == State.Ready
            EmulatorEngine.state.collect { state ->
                // Sensors and gestures only exist once the firmware is up.
                if ((state == State.Ready) != ready) {
                    ready = state == State.Ready
                    fillPanel()
                }
                when (state) {
                    State.Off -> finish()
                    is State.Preparing -> {
                        val detail = when (state.stage) {
                            BootStage.STAGING_RUNTIME ->
                                getString(R.string.loading_detail_runtime, state.filesDone, state.filesTotal)
                            BootStage.DOWNLOADING -> getString(
                                R.string.loading_detail_download,
                                state.bytesDone / (1024 * 1024),
                                state.bytesTotal / (1024 * 1024),
                            )
                            BootStage.BLUETOOTH -> getString(R.string.loading_detail_bluetooth)
                            BootStage.STARTING_QEMU -> getString(R.string.loading_detail_qemu)
                            BootStage.BOOT_LOGO -> getString(R.string.loading_detail_boot_logo)
                        }
                        val hint = when (state.stage) {
                            BootStage.STAGING_RUNTIME -> getString(R.string.loading_detail_runtime_hint)
                            BootStage.DOWNLOADING -> getString(R.string.loading_detail_download_hint)
                            BootStage.BLUETOOTH -> getString(R.string.loading_detail_bluetooth_hint)
                            BootStage.STARTING_QEMU ->
                                getString(R.string.loading_detail_qemu_hint, 0, model.width, model.height)
                            BootStage.BOOT_LOGO ->
                                bootTimeHint(0)
                        }
                        showLoading(state.percent, state.stage, detail, hint, pictureVisible = false)
                    }
                    is State.Booting -> {
                        val detail = if (state.bootLogo) {
                            getString(R.string.loading_detail_boot_logo)
                        } else {
                            getString(R.string.loading_detail_wait_logo)
                        }
                        showLoading(
                            state.percent,
                            state.stage,
                            detail,
                            bootTimeHint(state.seconds),
                            pictureVisible = state.bootLogo,
                        )
                    }
                    State.Ready -> {
                        screen.progress = null
                        showStatus("", "")
                    }
                    is State.Failed -> {
                        screen.progress = null
                        showStatus(getString(R.string.status_failed_short), state.message)
                    }
                }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(STATE_TAB, tab.ordinal)
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() = leave()

    private fun leave() {
        val state = EmulatorEngine.state.value
        if (state !is State.Off && state !is State.Failed) {
            Toast.makeText(this, R.string.background_running_toast, Toast.LENGTH_SHORT).show()
        }
        finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
    }

    private fun stageTitle(stage: BootStage): String = getString(
        when (stage) {
            BootStage.STAGING_RUNTIME -> R.string.loading_stage_runtime
            BootStage.DOWNLOADING -> R.string.loading_stage_download
            BootStage.BLUETOOTH -> R.string.loading_stage_bluetooth
            BootStage.STARTING_QEMU -> R.string.loading_stage_qemu
            BootStage.BOOT_LOGO -> R.string.loading_stage_boot_logo
        }
    )

    private fun bootTimeHint(seconds: Long): String =
        if (model.slowBoot) {
            getString(R.string.loading_hint_band10, seconds)
        } else {
            getString(R.string.loading_hint_elapsed, seconds, model.bootSeconds)
        }

    private fun showLoading(percent: Int, stage: BootStage, detail: String, hint: String, pictureVisible: Boolean) {
        val value = percent.coerceIn(0, 100)
        screen.progress = value.takeIf { !pictureVisible }
        showStatus(getString(R.string.loading_title, stageTitle(stage), value), "$detail\n$hint")
    }

    private fun showStatus(title: String, detail: String) {
        status.text = title
        hint.text = detail
        val visibility = if (title.isEmpty()) View.GONE else View.VISIBLE
        status.visibility = visibility
        hint.visibility = visibility
    }

    private fun show(index: Int) {
        dock.slideTo(index)
        val next = Tab.entries[index]
        if (next == tab && panel.childCount > 0) return
        tab = next
        fillPanel()
    }

    private fun fillPanel() {
        panel.removeAllViews()
        val ready = EmulatorEngine.state.value == State.Ready
        val content = when (tab) {
            Tab.SCREEN -> null
            Tab.GESTURES -> if (ready) gestures() else notReady()
            Tab.SENSORS -> if (ready) sensors() ?: notReady() else notReady()
            Tab.BLUETOOTH -> bluetooth()
            Tab.FACE -> face()
        }
        panel.visibility = if (content == null) View.GONE else View.VISIBLE
        content?.let { panel.addView(it, ViewGroup.LayoutParams(-1, -2)) }
    }

    private fun column() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(8f), 0, dp(8f), 0)
    }

    private fun notReady(): View = label(getString(R.string.panel_not_ready), 15f, resources.color(R.color.ink)).apply {
        gravity = Gravity.CENTER
        minHeight = dp(64f)
    }

    private fun gestures(): View {
        val rows = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        fun row(vararg keys: View) = rows.addView(LinearLayout(this).apply {
            keys.forEachIndexed { i, key ->
                addView(key, LinearLayout.LayoutParams(0, dp(54f), 1f).apply { if (i > 0) marginStart = dp(8f) })
            }
        }, LinearLayout.LayoutParams(-1, -2).apply { if (rows.childCount > 0) topMargin = dp(8f) })

        fun arrow(rotation: Float, description: Int, gesture: Gesture) = FrameLayout(this).apply {
            addView(View(this@EmulatorActivity).apply {
                setBackgroundResource(R.drawable.ic_arrow)
                this.rotation = rotation
            }, FrameLayout.LayoutParams(dp(24f), dp(24f), Gravity.CENTER))
        }.also { asKey(it, getString(description)) { EmulatorEngine.gesture(gesture) } }

        fun word(text: Int, gesture: Gesture) = label(getString(text), 16f, resources.color(R.color.ink), bold = true)
            .apply { gravity = Gravity.CENTER }
            .also { asKey(it, getString(text)) { EmulatorEngine.gesture(gesture) } }

        fun button(text: Int, key: Key) = label(getString(text), 16f, resources.color(R.color.ink), bold = true)
            .apply { gravity = Gravity.CENTER }
            .also { asKey(it, getString(text)) { EmulatorEngine.key(key) } }

        row(
            arrow(180f, R.string.swipe_left, Gesture.LEFT),
            arrow(270f, R.string.swipe_up, Gesture.UP),
            arrow(90f, R.string.swipe_down, Gesture.DOWN),
            arrow(0f, R.string.swipe_right, Gesture.RIGHT),
        )
        row(
            word(R.string.tap, Gesture.TAP),
            word(R.string.double_tap, Gesture.DOUBLE_TAP),
            word(R.string.hold, Gesture.HOLD),
        )
        if (model.hasKeys) row(button(R.string.key_home, Key.HOME), button(R.string.key_side, Key.SIDE))
        return rows
    }

    private fun asKey(view: View, description: String, action: () -> Unit) = view.run {
        background = MetalKeyDrawable(this@EmulatorActivity)
        contentDescription = description
        isFocusable = true
        setOnClickListener { if (!pointerDown) action() }
    }

    /** Live sensor inputs; each change reaches the band as soon as the finger lifts. */
    private fun sensors(): View? {
        val current = EmulatorEngine.sensors() ?: return null
        val ink = resources.color(R.color.ink)
        val column = column()
        lateinit var apply: () -> Unit
        fun slider(title: Int, range: IntRange, value: Int): SeekBar {
            val caption = label(getString(title, value), 15f, ink, bold = true)
            val slider = metalSlider().apply {
                min = range.first
                max = range.last
                progress = value
                contentDescription = caption.text
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    private var held = false
                    override fun onProgressChanged(bar: SeekBar, progress: Int, user: Boolean) {
                        caption.text = getString(title, progress)
                        bar.contentDescription = caption.text
                        // Keyboard and accessibility steps arrive without a touch.
                        if (user && !held) apply()
                    }
                    override fun onStartTrackingTouch(bar: SeekBar) { held = true }
                    override fun onStopTrackingTouch(bar: SeekBar) { held = false; apply() }
                })
            }
            column.addView(caption)
            column.addView(slider, -1, dp(48f))
            return slider
        }
        val battery = slider(R.string.battery_level, 0..100, current.battery)
        // Only the bands read their thermistor from the channel this slider drives.
        val ntc = if (model.ntcMv != null) slider(R.string.ntc_voltage, 100..800, current.ntcMv) else null
        val charger = metalSwitch().apply {
            setText(R.string.charger)
            setTextColor(ink)
            textSize = 15f
            typeface = displayFont()
            isChecked = current.charging
        }
        apply = { EmulatorEngine.setSensors(EmulatorEngine.Sensors(battery.progress, charger.isChecked, ntc?.progress ?: current.ntcMv)) }
        charger.setOnCheckedChangeListener { _, _ -> apply() }
        column.addView(charger, -1, dp(48f))
        return column
    }

    private fun bluetooth(): View = column().apply {
        addView(metalSwitch().apply {
            setText(R.string.bluetooth_passthrough)
            setTextColor(resources.color(R.color.ink))
            textSize = 15f
            typeface = displayFont()
            isChecked = EmulatorEngine.bluetoothEnabled.value
            setOnCheckedChangeListener { _, on -> EmulatorEngine.setBluetoothEnabled(this@EmulatorActivity, on) }
        }, -1, dp(48f))
        addView(label(getString(R.string.bluetooth_toggle_hint), 14f, resources.color(R.color.ink_dim)))
    }

    /** Watch face import; the picked .bin is validated and embedded the next time the pack is built. */
    private fun face(): View {
        val ink = resources.color(R.color.ink)
        val dim = resources.color(R.color.ink_dim)
        val column = column()
        val promo = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(14f) }
        if (!WatchFace.supported(model)) {
            column.addView(label(getString(R.string.face_unsupported), 15f, ink).apply {
                setPadding(0, dp(4f), 0, 0)
            })
            column.addView(bandStudioBanner(::openBandStudio), promo)
            return column
        }
        val info = WatchFace.info(this, model)
        column.addView(label(
            if (info == null) getString(R.string.face_current_builtin)
            else getString(R.string.face_current_imported, info.name),
            16f, ink, bold = true,
        ).apply { setPadding(0, dp(4f), 0, dp(4f)) })

        fun key(text: Int, action: () -> Unit): View = label(getString(text), 16f, ink, bold = true)
            .apply { gravity = Gravity.CENTER }
            .also { view -> asKey(view, getString(text), action) }

        column.addView(LinearLayout(this).apply {
            addView(key(R.string.face_import, ::pickFace), LinearLayout.LayoutParams(0, dp(54f), 1f))
            if (info != null) {
                addView(key(R.string.face_reset, ::resetFace), LinearLayout.LayoutParams(0, dp(54f), 1f)
                    .apply { marginStart = dp(8f) })
            }
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(4f) })
        column.addView(label(getString(R.string.face_hint, getString(model.nameRes)), 14f, dim).apply {
            setPadding(0, dp(8f), 0, 0)
        })
        column.addView(bandStudioBanner(::openBandStudio), promo)
        return column
    }

    /** Opens the BandStudio companion app's Play Store page (falls back to the web link). */
    private fun openBandStudio() {
        val pkg = "com.zbd.bandstudio"
        val opened = runCatching {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkg")))
        }.isSuccess
        if (!opened) {
            runCatching {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$pkg")))
            }
        }
    }

    private fun pickFace() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType("*/*")
        @Suppress("DEPRECATION")
        startActivityForResult(intent, REQUEST_FACE)
    }

    private fun displayName(uri: Uri): String {
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val value = cursor.getString(0)
                if (!value.isNullOrBlank()) return value
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "${model.id}.bin"
    }

    private fun importFace(uri: Uri) {
        val name = displayName(uri)
        Toast.makeText(this, R.string.face_importing, Toast.LENGTH_SHORT).show()
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val input = contentResolver.openInputStream(uri)
                        ?: error("Cannot open the selected file")
                    input.use { WatchFace.import(applicationContext, model, name, it) }
                }
            }
            result.onSuccess {
                Toast.makeText(this@EmulatorActivity, R.string.face_imported, Toast.LENGTH_SHORT).show()
                fillPanel()
                EmulatorEngine.start(this@EmulatorActivity, model)
            }.onFailure { error ->
                Toast.makeText(
                    this@EmulatorActivity,
                    getString(R.string.face_import_failed, error.message ?: error.javaClass.simpleName),
                    Toast.LENGTH_LONG,
                ).show()
            }
        }
    }

    private fun resetFace() {
        WatchFace.clear(this, model)
        Toast.makeText(this, R.string.face_reset_done, Toast.LENGTH_SHORT).show()
        fillPanel()
        EmulatorEngine.start(this, model)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQUEST_FACE || resultCode != RESULT_OK) return
        data?.data?.let(::importFace)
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
        private const val STATE_TAB = "tab"
        private const val REQUEST_FACE = 41
    }
}
