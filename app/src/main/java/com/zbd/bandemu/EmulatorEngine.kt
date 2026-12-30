package com.zbd.bandemu

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.os.SystemClock
import android.util.Log
import java.io.DataInputStream
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import org.json.JSONArray
import org.json.JSONObject

/**
 * Runs stock Xiaomi Smart Band firmware in a qemu-miwear child process and
 * streams its display over QMP. One model runs at a time; QMP stays on pipes,
 * never on a network port.
 */
object EmulatorEngine {
    enum class BootStage {
        STAGING_RUNTIME,
        DOWNLOADING,
        BLUETOOTH,
        STARTING_QEMU,
        BOOT_LOGO,
    }

    sealed interface State {
        data object Off : State
        data class Preparing(
            val percent: Int,
            val stage: BootStage,
            val filesDone: Int = 0,
            val filesTotal: Int = 3,
            val bytesDone: Long = 0,
            val bytesTotal: Long = 0,
        ) : State
        data class Booting(
            val seconds: Long,
            val percent: Int,
            val stage: BootStage,
            val bootLogo: Boolean = false,
            val frameUpdates: Int = 0,
        ) : State
        data object Ready : State
        data class Failed(val message: String) : State
    }

    data class Touch(val x: Int, val y: Int, val pressed: Boolean?, val holdMs: Long = 60, val key: Key? = null)

    /** Hardware buttons of the watch models, by QEMU key code. */
    enum class Key(val code: String) { HOME("home"), SIDE("pgdn") }

    enum class Gesture(val dx: Int = 0, val dy: Int = 0) {
        LEFT(-1), RIGHT(1), UP(dy = -1), DOWN(dy = 1), TAP, DOUBLE_TAP, HOLD
    }

    data class Sensors(val battery: Int, val charging: Boolean, val ntcMv: Int) {
        init {
            require(battery in 0..100 && ntcMv in 100..800)
        }
    }

    @Synchronized
    fun gesture(action: Gesture) {
        val band = session?.model ?: return
        if (state.value != State.Ready || touches.isNotEmpty()) return
        val x = band.width / 2
        val y = band.height / 2
        when (action) {
            Gesture.TAP -> tap(x, y)
            Gesture.DOUBLE_TAP -> repeat(2) { tap(x, y) }
            Gesture.HOLD -> {
                touches.add(Touch(x, y, true, 1100))
                touches.add(Touch(x, y, false))
            }
            else -> {
                val dx = action.dx * band.width / 3
                val dy = action.dy * band.height / 3
                touches.add(Touch(x - dx, y - dy, true))
                for (i in -4..5) touches.add(Touch(x + dx * i / 5, y + dy * i / 5, null))
                touches.add(Touch(x + dx, y + dy, false))
            }
        }
    }

    /** Presses a hardware button; models without buttons ignore it. */
    @Synchronized
    fun key(key: Key) {
        if (session?.model?.hasKeys == true && state.value == State.Ready) press(key)
    }

    private fun press(key: Key) {
        touches.add(Touch(0, 0, true, 100, key))
        touches.add(Touch(0, 0, false, key = key))
    }

    @Synchronized
    fun sensors(): Sensors? = session?.sensors

    @Synchronized
    fun setSensors(values: Sensors) {
        if (state.value == State.Ready) session?.sensors = values
    }

    private const val TAG = "BandEmulator"
    private const val NAND_TOTAL = 4096L * 64L * (2048L + 64L) // 528 MiB page-major NAND
    private const val PREFS = "settings"
    private const val KEY_BLUETOOTH = "bluetooth_passthrough"
    private const val HCI_DEVICE = "/dev/scsc_h4_0"

    private val mutableState = MutableStateFlow<State>(State.Off)
    val state: StateFlow<State> = mutableState

    private val mutableModel = MutableStateFlow<BandModel?>(null)
    val model: StateFlow<BandModel?> = mutableModel

    private val mutableFrame = MutableStateFlow<Bitmap?>(null)
    val frame: StateFlow<Bitmap?> = mutableFrame

    private val mutableBluetoothEnabled = MutableStateFlow(false)
    val bluetoothEnabled: StateFlow<Boolean> = mutableBluetoothEnabled
    private var preferencesLoaded = false

    val running: StateFlow<Boolean> = state
        .map { it is State.Preparing || it is State.Booting || it is State.Ready }
        .stateIn(CoroutineScope(Dispatchers.Default), SharingStarted.Eagerly, false)

    val touches = ConcurrentLinkedQueue<Touch>()

    /** Set by the emulator screen while it is on display. */
    @Volatile
    var visible = false

    private val executor = Executors.newSingleThreadExecutor()
    private var session: Session? = null

    fun available(context: Context, model: BandModel): Boolean = model.available(context)

    @Synchronized
    fun init(context: Context) {
        if (preferencesLoaded) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        mutableBluetoothEnabled.value = prefs.getBoolean(KEY_BLUETOOTH, false)
        preferencesLoaded = true
    }

    /**
     * Persists the Bluetooth passthrough preference. A running band is restarted
     * so the new HCI transport takes effect immediately.
     */
    @Synchronized
    fun setBluetoothEnabled(context: Context, enabled: Boolean) {
        init(context)
        if (mutableBluetoothEnabled.value == enabled) return
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_BLUETOOTH, enabled).apply()
        mutableBluetoothEnabled.value = enabled
        val live = session
        val currentModel = mutableModel.value
        if (live != null && !live.closed && currentModel != null) {
            start(context, currentModel)
        }
    }

    /** Boots [model], or does nothing when it is already the live session. */
    @Synchronized
    fun start(context: Context, model: BandModel) {
        val bluetooth = mutableBluetoothEnabled.value
        val faceKey = WatchFace.key(context, model)
        val live = session
        if (live != null && !live.closed && live.model == model &&
            live.bluetooth == bluetooth && live.faceKey == faceKey
        ) return
        session?.close()
        session = null
        touches.clear()
        mutableFrame.value = null
        mutableModel.value = model
        mutableState.value = State.Preparing(percent = 2, stage = BootStage.STAGING_RUNTIME)
        val next = Session(context.applicationContext, model, bluetooth, faceKey)
        session = next
        executor.execute(next)
    }

    @Synchronized
    fun stop() {
        session?.close()
        session = null
        touches.clear()
        mutableFrame.value = null
        mutableModel.value = null
        mutableState.value = State.Off
    }

    @Synchronized
    private fun ended(ended: Session, error: Exception?) {
        val current = session === ended && !ended.closed
        if (!current) return
        session = null
        mutableState.value = error?.let { State.Failed(it.message ?: it.javaClass.simpleName) }
            ?: State.Failed("Emulator stopped")
    }

    /** A session that was just closed must not turn the state back on. */
    @Synchronized
    private fun publish(from: Session, update: () -> Unit) {
        if (session === from && !from.closed) update()
    }

    private fun nudge() {
        val h = session?.model?.height ?: 520
        touches.add(Touch(2, h - 1, true))
        for (x in 7..22 step 5) touches.add(Touch(x, h - 1, null))
        touches.add(Touch(22, h - 1, false))
    }

    private fun tap(x: Int, y: Int) {
        touches.add(Touch(x, y, true))
        touches.add(Touch(x, y, false))
    }

    private class Session(
        private val context: Context,
        val model: BandModel,
        val bluetooth: Boolean,
        val faceKey: String,
    ) : Runnable {
        @Volatile
        var sensors = Sensors(80, false, model.ntcMv ?: 450)

        @Volatile
        var closed = false
            private set

        @Volatile
        private var process: Process? = null
        @Volatile
        private var relay: Process? = null
        @Volatile
        private var relayPid: Int = -1
        @Volatile
        private var bluetoothWasOn = false
        private val folder = model.runtimeDir(context, bluetooth).apply { mkdirs() }

        // Used by the idle keep-alive helpers on the engine side.
        val width: Int get() = model.width
        val height: Int get() = model.height

        private fun reportPreparing(
            percent: Int,
            stage: BootStage,
            done: Int = 3,
            total: Int = 3,
            bytesDone: Long = 0,
            bytesTotal: Long = 0,
        ) {
            publish(this) {
                mutableState.value = State.Preparing(
                    percent = percent.coerceIn(0, 100),
                    stage = stage,
                    filesDone = done,
                    filesTotal = total,
                    bytesDone = bytesDone,
                    bytesTotal = bytesTotal,
                )
            }
        }

        fun close() {
            closed = true
            process?.let { if (it.isAlive) it.destroy() }
            relay?.let { if (it.isAlive) it.destroy() }
        }

        override fun run() {
            if (closed) return
            var error: Exception? = null
            try {
                boot()
            } catch (e: Exception) {
                error = e
                if (!closed) Log.e(TAG, "QEMU ${model.id}", e)
            } finally {
                ended(this, error)
                process?.let { child ->
                    try {
                        if (!child.waitFor(1500, TimeUnit.MILLISECONDS)) child.destroyForcibly()
                    } catch (_: Exception) {
                        child.destroyForcibly()
                    }
                }
                process = null
                finishBluetooth()
            }
        }

        /** Builds the runtime pack once; later launches keep the writable NAND/NOR state. */
        private fun prepare() {
            if (RuntimePack.isReady(context, model, bluetooth)) {
                reportPreparing(18, BootStage.STAGING_RUNTIME, 3, 3)
                return
            }
            reportPreparing(2, BootStage.STAGING_RUNTIME, 0, 3)
            RuntimePack.ensure(
                context = context,
                model = model,
                bluetooth = bluetooth,
                folder = folder,
                onDownload = { done, total ->
                    val frac = if (total > 0) (done * 100 / total).toInt() else 0
                    reportPreparing(2 + frac * 12 / 100, BootStage.DOWNLOADING, 0, 3, done, total)
                },
                onPack = { percent ->
                    reportPreparing(14 + percent * 4 / 100, BootStage.STAGING_RUNTIME, percent * 3 / 100, 3)
                },
                isCancelled = { closed },
            )
        }

        private fun shellQuote(value: String): String =
            "'" + value.replace("'", "'\\''") + "'"

        private fun rootOutput(command: String, timeoutMs: Long): String {
            val p = ProcessBuilder("su", "-c", command)
                .redirectErrorStream(true)
                .start()
            if (!p.waitFor(timeoutMs, TimeUnit.MILLISECONDS)) {
                p.destroyForcibly()
                throw IllegalStateException(context.getString(R.string.bt_root_timeout))
            }
            val out = p.inputStream.use { it.readBytes().toString(Charsets.UTF_8) }
            if (p.exitValue() != 0) {
                val msg = out.trim().lines().lastOrNull { it.isNotBlank() }
                throw IllegalStateException(msg ?: "exit ${p.exitValue()}")
            }
            return out.trim()
        }

        private fun checkRoot() {
            val uid = try {
                rootOutput("id -u", 60_000)
            } catch (e: Exception) {
                throw IllegalStateException(context.getString(R.string.bt_root_required), e)
            }
            if (uid.trim() != "0") {
                throw IllegalStateException(context.getString(R.string.bt_root_required))
            }
        }

        /** Starts the root H4 relay and returns the Unix socket path QEMU should connect to. */
        private fun startBluetoothRelay(): String {
            val helper = File(context.applicationInfo.nativeLibraryDir, "libh4relay.so")
            if (!helper.canExecute()) {
                throw IllegalStateException(context.getString(R.string.bt_relay_missing))
            }
            if (!File(HCI_DEVICE).exists()) {
                throw IllegalStateException(context.getString(R.string.bt_device_missing, HCI_DEVICE))
            }
            checkRoot()
            if (closed) throw IllegalStateException("closed")
            reportPreparing(22, BootStage.BLUETOOTH)
            val socket = File(folder, "hci.sock")
            val wasOn = try {
                rootOutput("settings get global bluetooth_on", 10_000) == "1"
            } catch (_: Exception) {
                false
            }
            if (wasOn) {
                bluetoothWasOn = true
                rootOutput("svc bluetooth disable", 10_000)
                val deadline = SystemClock.elapsedRealtime() + 8000
                while (SystemClock.elapsedRealtime() < deadline) {
                    val state = try {
                        rootOutput("settings get global bluetooth_on", 10_000)
                    } catch (_: Exception) {
                        "0"
                    }
                    if (state == "0") break
                    Thread.sleep(200)
                }
                Thread.sleep(800)
            }
            socket.delete()
            reportPreparing(25, BootStage.BLUETOOTH)
            val command = "exec ${shellQuote(helper.path)} " +
                "${shellQuote(HCI_DEVICE)} ${shellQuote(socket.path)}"
            val p = ProcessBuilder("su", "-c", command)
                .directory(folder)
                .redirectErrorStream(true)
                .start()
            relay = p
            val input = p.inputStream
            val deadline = SystemClock.elapsedRealtime() + 45_000
            val line = StringBuilder()
            var lastError: String? = null
            fun handleLine(raw: String): Boolean {
                val text = raw.trim()
                if (text.startsWith("READY ")) {
                    val parts = text.split(' ')
                    val pid = parts.getOrNull(1)?.toIntOrNull()
                    if (pid != null && pid > 0) {
                        relayPid = pid
                        return true
                    }
                } else if (text.startsWith("ERROR ")) {
                    lastError = text.removePrefix("ERROR ")
                } else if (text.startsWith("ERROR:")) {
                    lastError = text.removePrefix("ERROR:").trim()
                }
                return false
            }
            while (SystemClock.elapsedRealtime() < deadline && !closed) {
                var progress = false
                while (input.available() > 0) {
                    val c = input.read()
                    if (c < 0) break
                    progress = true
                    if (c == '\n'.code) {
                        val ready = handleLine(line.toString())
                        line.setLength(0)
                        if (ready) {
                            reportPreparing(27, BootStage.BLUETOOTH)
                            return socket.path
                        }
                    } else if (c != '\r'.code) {
                        line.append(c.toChar())
                    }
                }
                if (!p.isAlive) {
                    if (line.isNotEmpty()) {
                        val ready = handleLine(line.toString())
                        line.setLength(0)
                        if (ready) {
                            reportPreparing(27, BootStage.BLUETOOTH)
                            return socket.path
                        }
                    }
                    break
                }
                if (!progress) Thread.sleep(40)
            }
            val pid = relayPid
            relayPid = -1
            relay = null
            try { p.destroyForcibly() } catch (_: Exception) {}
            if (pid > 0) {
                try { rootOutput("kill -9 $pid 2>/dev/null; true", 5000) } catch (_: Exception) {}
            }
            socket.delete()
            if (closed) throw IllegalStateException("closed")
            val detail = lastError
            if (detail != null) {
                throw IllegalStateException(context.getString(R.string.bt_relay_failed, detail))
            }
            throw IllegalStateException(context.getString(R.string.bt_relay_timeout))
        }

        private fun finishBluetooth() {
            val p = relay
            relay = null
            if (p != null) {
                try { p.destroy() } catch (_: Exception) {}
            }
            val pid = relayPid
            relayPid = -1
            if (pid > 0) {
                // Give the relay a moment to see the closed socket and reset
                // the controller before force-killing it as a fallback.
                try { Thread.sleep(120) } catch (_: Exception) {}
                try { rootOutput("kill -9 $pid 2>/dev/null; true", 5000) } catch (_: Exception) {}
            }
            if (bluetoothWasOn) {
                bluetoothWasOn = false
                try { rootOutput("svc bluetooth enable", 10_000) } catch (_: Exception) {}
            }
            File(folder, "hci.sock").delete()
        }

        private fun boot() {
            prepare()
            if (closed) return
            val bluetoothSocket = if (bluetooth) {
                reportPreparing(20, BootStage.BLUETOOTH)
                startBluetoothRelay()
            } else {
                null
            }
            if (closed) return
            reportPreparing(28, BootStage.STARTING_QEMU)
            val binary = File(context.applicationInfo.nativeLibraryDir, "libbandqemu.so")
            val ap = File(folder, "vela_ap.bin")
            val nor = File(folder, "nor.img")
            val stderr = File(folder, "error.log")
            val emmc = File(folder, "emmc.img").takeIf { model.nand == "emmc" }
            val storage = if (emmc != null) {
                "sensor-nor=${File(folder, "sensor-nor.img").path}"
            } else {
                val nand = File(folder, "nand.img")
                check(nand.length() <= NAND_TOTAL) {
                    "NAND image is larger than the 528 MiB part: ${nand.length()}"
                }
                "nand-image=${nand.path}"
            }
            val machine = "miwear,profile=${model.board},flash-image=${nor.path},$storage"
            // The prebound firmware displays its RTC in UTC+8 on every model.
            val rtc = LocalDateTime.now().minusHours(8).withNano(0)
                .format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)
            val args = mutableListOf(
                binary.path,
                "-M", machine,
                "-rtc", "base=$rtc,clock=host",
                "-kernel", ap.path,
                "-global", "driver=bes.btss,property=bdaddr,value=${model.mac}",
            )
            if (emmc != null) {
                args += listOf("-drive", "if=sd,index=0,format=raw,file=${emmc.path}")
            }
            if (bluetoothSocket != null) {
                args += listOf(
                    "-chardev", "socket,id=hci,path=$bluetoothSocket,server=off",
                    "-global", "driver=bes.btss,property=hci-chardev,value=hci",
                )
            }
            args += listOf(
                "-display", "none",
                "-monitor", "none",
                "-serial", "null",
                "-serial", "null",
                "-serial", "null",
                "-qmp", "stdio",
                "-name", "MiBandEmulator-${model.id}",
            )
            val child = ProcessBuilder(args)
                .directory(folder)
                .redirectError(stderr)
                .start()
            process = child
            if (closed) {
                child.destroyForcibly()
                return
            }

            val reader = child.inputStream.bufferedReader()
            val writer = child.outputStream.bufferedWriter()
            fun receive(): JSONObject {
                val line = reader.readLine() ?: error(
                    stderr.readText().take(240).ifBlank { "Process exited (${child.waitFor()})" }
                )
                return JSONObject(line)
            }
            fun command(name: String, args: JSONObject = JSONObject()) {
                writer.write(JSONObject().put("execute", name).put("arguments", args).toString())
                writer.newLine()
                writer.flush()
                while (true) {
                    val reply = receive()
                    if (reply.has("error")) error(reply.getJSONObject("error").getString("desc"))
                    if (reply.has("return")) return
                }
            }
            check(receive().has("QMP")) { "QEMU did not speak QMP" }
            command("qmp_capabilities")
            var applied = sensors
            fun sensor(name: String, value: Any) {
                command("qom-set", JSONObject().put("path", "/machine")
                    .put("property", name).put("value", value))
            }

            val w = model.width
            val h = model.height
            val ppm = File(folder, "frame.ppm")
            val pixels = IntArray(w * h)
            val header = "P6\n$w $h\n255\n".toByteArray()
            val rgb = ByteArray(header.size + pixels.size * 3)
            val shown = ByteArray(rgb.size)
            val start = SystemClock.elapsedRealtime()
            var lastFrame = 0L
            var captureMs = 0L
            var lastInput = start
            var lastSecond = -1L
            var lastPercent = -1
            var progress = 30
            var ready = false
            var held = false
            var nextTouch = 0L
            var dark = true
            var shownBefore = true
            var bootLogo = false
            var frameUpdates = 0
            publish(this) {
                mutableState.value = State.Booting(
                    seconds = 0,
                    percent = progress,
                    stage = BootStage.STARTING_QEMU,
                )
            }

            fun send(input: Touch) {
                val events = JSONArray()
                fun event(type: String, data: JSONObject) {
                    events.put(JSONObject().put("type", type).put("data", data))
                }
                if (input.key != null) {
                    event("key", JSONObject().put("down", input.pressed)
                        .put("key", JSONObject().put("type", "qcode").put("data", input.key.code)))
                    command("input-send-event", JSONObject().put("events", events))
                    return
                }
                event("abs", JSONObject().put("axis", "x").put("value", input.x * 32767 / (w - 1)))
                event("abs", JSONObject().put("axis", "y").put("value", input.y * 32767 / (h - 1)))
                input.pressed?.let { event("btn", JSONObject().put("button", "left").put("down", it)) }
                command("input-send-event", JSONObject().put("events", events))
            }

            fun capture() {
                command("screendump", JSONObject().put("filename", ppm.name))
                ppm.inputStream().use { DataInputStream(it).readFully(rgb) }
                check(header.indices.all { header[it] == rgb[it] }) { "Unexpected frame format" }
            }

            val topGuard = (h * 0.22).toInt()
            val bottomGuard = (h * 0.78).toInt()

            while (!closed) {
                if (bluetooth) check(relay?.isAlive == true) { "Bluetooth relay disconnected" }
                val show = visible
                if (ready && !show) {
                    shownBefore = false
                    if (held) send(Touch(w / 2, h / 2, false))
                    held = false
                    nextTouch = 0L
                    touches.clear()
                    Thread.sleep(150)
                    check(child.isAlive) { "Process exited (${child.waitFor()})" }
                    continue
                }
                val now = SystemClock.elapsedRealtime()
                val requested = sensors
                if (requested != applied) {
                    if (requested.battery != applied.battery) sensor("battery-level", requested.battery)
                    if (requested.charging != applied.charging) sensor("battery-charging", requested.charging)
                    if (requested.ntcMv != applied.ntcMv) sensor("ntc-mv", requested.ntcMv)
                    applied = requested
                }
                if (!shownBefore) {
                    shownBefore = true
                    lastInput = now - 1000
                }
                // The stock firmware sleeps after a few idle seconds. A short drag
                // in a dead corner keeps the screen lit; when dark, double tap or the home key
                // wakes. A second home press would leave the watch face, so allow it more time.
                val wakeAfter = if (!dark) 4000 else if (model.hasKeys) 4000 else 1500
                if (ready && !held && touches.isEmpty() && now - lastInput >= wakeAfter) {
                    if (!dark) nudge() else if (model.hasKeys) press(Key.HOME) else repeat(2) { tap(w / 2, h / 2) }
                }
                val input = if (now >= nextTouch) touches.poll() else null
                if (input != null) {
                    lastInput = now
                    input.pressed?.let { held = it }
                    send(input)
                    // Leave the guest time to sample both edges of a tap.
                    if (input.pressed != null) nextTouch = SystemClock.elapsedRealtime() + input.holdMs
                }
                // During the Band 10 NAND scan each screendump competes with guest I/O.
                val slowBoot = model.slowBoot
                // A capture stalls the guest, so on a slow phone it may take only a small share of
                // the boot and at most half the time afterwards.
                val frameInterval = if (!ready) maxOf(200L, captureMs * 10) else maxOf(40L, captureMs * 2)
                if (now - lastFrame >= frameInterval) {
                    lastFrame = now
                    capture()
                    captureMs = (SystemClock.elapsedRealtime() - now).coerceAtMost(200L)
                    if (!rgb.contentEquals(shown)) {
                        rgb.copyInto(shown)
                        frameUpdates++
                        var pos = header.size
                        var outsideBootLogo = false
                        var anyNonBlack = false
                        dark = true
                        for (i in pixels.indices) {
                            val color = Color.rgb(
                                rgb[pos++].toInt() and 255,
                                rgb[pos++].toInt() and 255,
                                rgb[pos++].toInt() and 255,
                            )
                            pixels[i] = color
                            if (color != Color.BLACK) {
                                dark = false
                                anyNonBlack = true
                                val row = i / w
                                if (row < topGuard || row >= bottomGuard) outsideBootLogo = true
                            }
                        }
                        if (!ready && anyNonBlack && !bootLogo) {
                            bootLogo = true
                            progress = maxOf(progress, 50)
                        }
                        if (!ready && outsideBootLogo) {
                            ready = true
                            lastInput = now
                            lastSecond = -1
                            progress = 100
                            publish(this) { mutableState.value = State.Ready }
                        }
                        val bitmap = Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888)
                        publish(this) { mutableFrame.value = bitmap }
                    }
                    // Band 10 can still be scanning NAND at 150 s. Its language
                    // picker extends beyond the logo, so wait for that signal.
                    if (!ready && !slowBoot && now - start > maxOf(150_000L, model.bootSeconds * 4000L)) {
                        ready = true
                        lastInput = now
                        lastSecond = -1
                        publish(this) { mutableState.value = State.Ready }
                    }
                    if (!ready) {
                        val seconds = (now - start) / 1000
                        val elapsed = now - start
                        val timePercent = 30 + ((elapsed * 58) / (model.bootSeconds * 1000L)).toInt()
                        var nextPercent = timePercent.coerceAtMost(92)
                        if (bootLogo) nextPercent = maxOf(nextPercent, 53)
                        if (frameUpdates > 1) {
                            nextPercent = maxOf(nextPercent, 58 + minOf(14, (frameUpdates - 1) * 2))
                        }
                        progress = maxOf(progress, nextPercent.coerceAtMost(95))
                        if (seconds != lastSecond || progress != lastPercent) {
                            lastSecond = seconds
                            lastPercent = progress
                            val stage = if (bootLogo) BootStage.BOOT_LOGO else BootStage.STARTING_QEMU
                            publish(this) {
                                mutableState.value = State.Booting(
                                    seconds = seconds,
                                    percent = progress,
                                    stage = stage,
                                    bootLogo = bootLogo,
                                    frameUpdates = frameUpdates,
                                )
                            }
                        }
                    }
                }
                Thread.sleep(10)
            }
        }
    }
}
