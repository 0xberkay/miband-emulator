package com.zbd.bandemu

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.os.SystemClock
import android.util.Log
import java.io.DataInputStream
import java.io.File
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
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
    sealed interface State {
        data object Off : State
        data object Preparing : State
        data class Booting(val seconds: Long) : State
        data object Ready : State
        data class Failed(val message: String) : State
    }

    data class Touch(val x: Int, val y: Int, val pressed: Boolean?)

    private const val TAG = "BandEmulator"
    private const val NAND_TOTAL = 4096L * 64L * (2048L + 64L) // 528 MiB page-major NAND

    private val mutableState = MutableStateFlow<State>(State.Off)
    val state: StateFlow<State> = mutableState

    private val mutableModel = MutableStateFlow<BandModel?>(null)
    val model: StateFlow<BandModel?> = mutableModel

    private val mutableFrame = MutableStateFlow<Bitmap?>(null)
    val frame: StateFlow<Bitmap?> = mutableFrame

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

    /** Boots [model], or does nothing when it is already the live session. */
    @Synchronized
    fun start(context: Context, model: BandModel) {
        val live = session?.closed == false
        if (live && mutableModel.value == model) return
        session?.close()
        session = null
        touches.clear()
        mutableFrame.value = null
        mutableModel.value = model
        mutableState.value = State.Preparing
        val next = Session(context.applicationContext, model)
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

    private fun tap(model: BandModel, x: Int, y: Int) {
        touches.add(Touch(x, y, true))
        touches.add(Touch(x, y, false))
    }

    private class Session(private val context: Context, val model: BandModel) : Runnable {
        @Volatile
        var closed = false
            private set

        @Volatile
        private var process: Process? = null
        private val folder = model.runtimeDir(context).apply { mkdirs() }

        // Used by the idle keep-alive helpers on the engine side.
        val width: Int get() = model.width
        val height: Int get() = model.height

        fun close() {
            closed = true
            process?.let { if (it.isAlive) it.destroy() }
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
            }
        }

        private fun copyAsset(asset: String, target: File) {
            val tmp = File(target.parentFile, target.name + ".tmp")
            if (tmp.exists()) tmp.delete()
            context.assets.open("${model.assetDir}/$asset").use { input ->
                tmp.outputStream().use { output -> input.copyTo(output, 256 * 1024) }
            }
            if (target.exists()) target.delete()
            check(tmp.renameTo(target)) { "Cannot stage $asset" }
        }

        /** Copies the staged pack once; later launches keep the writable NAND/NOR state. */
        private fun prepare() {
            val wanted = context.assets.open("${model.assetDir}/pack.version")
                .bufferedReader().use { it.readText() }.trim()
            val stamp = File(folder, "pack.version")
            val current = if (stamp.exists()) stamp.readText().trim() else ""
            val files = listOf(
                "vela_ap.bin" to "vela_ap.bin",
                "nor.img" to "nor.img",
                "nand_prefix.img" to "nand.img",
            )
            val missing = files.any { (_, name) -> !File(folder, name).exists() }
            if (current == wanted && !missing) return
            for ((asset, name) in files) copyAsset(asset, File(folder, name))
            stamp.writeText(wanted)
        }

        private fun boot() {
            prepare()
            if (closed) return
            val binary = File(context.applicationInfo.nativeLibraryDir, "libbandqemu.so")
            val ap = File(folder, "vela_ap.bin")
            val nor = File(folder, "nor.img")
            val nand = File(folder, "nand.img")
            val stderr = File(folder, "error.log")
            check(nand.length() <= NAND_TOTAL) {
                "NAND image is larger than the 528 MiB part: ${nand.length()}"
            }
            val machine = "miwear,profile=${model.board}," +
                "flash-image=${nor.path},nand-image=${nand.path}"
            val child = ProcessBuilder(
                binary.path,
                "-M", machine,
                "-kernel", ap.path,
                "-global", "driver=bes.btss,property=bdaddr,value=${model.mac}",
                "-display", "none",
                "-monitor", "none",
                "-serial", "null",
                "-serial", "null",
                "-serial", "null",
                "-qmp", "stdio",
                "-name", "MiBandEmulator-${model.id}",
            )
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

            val w = model.width
            val h = model.height
            val ppm = File(folder, "frame.ppm")
            val pixels = IntArray(w * h)
            val header = "P6\n$w $h\n255\n".toByteArray()
            val rgb = ByteArray(header.size + pixels.size * 3)
            val shown = ByteArray(rgb.size)
            val start = SystemClock.elapsedRealtime()
            var lastFrame = 0L
            var lastInput = start
            var lastSecond = -1L
            var ready = false
            var held = false
            var dark = true
            var shownBefore = true

            fun send(input: Touch) {
                val events = JSONArray()
                fun event(type: String, data: JSONObject) {
                    events.put(JSONObject().put("type", type).put("data", data))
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
                val show = visible
                if (ready && !show) {
                    shownBefore = false
                    held = false
                    touches.clear()
                    Thread.sleep(150)
                    check(child.isAlive) { "Process exited (${child.waitFor()})" }
                    continue
                }
                val now = SystemClock.elapsedRealtime()
                if (!shownBefore) {
                    shownBefore = true
                    lastInput = now - 1000
                }
                // The stock firmware sleeps after a few idle seconds. A short drag
                // in a dead corner keeps the screen lit; when dark, double tap wakes.
                if (ready && !held && touches.isEmpty() && now - lastInput >= if (dark) 1500 else 6000) {
                    if (dark) repeat(2) { tap(model, w / 2, h / 2) } else nudge()
                }
                val input = touches.poll()
                if (input != null) {
                    lastInput = now
                    input.pressed?.let { held = it }
                    send(input)
                    // Leave the guest time to sample both edges of a tap.
                    if (input.pressed != null) Thread.sleep(60)
                }
                if (now - lastFrame >= 40) {
                    lastFrame = now
                    capture()
                    if (!rgb.contentEquals(shown)) {
                        rgb.copyInto(shown)
                        var pos = header.size
                        var outsideBootLogo = false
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
                                val row = i / w
                                if (row < topGuard || row >= bottomGuard) outsideBootLogo = true
                            }
                        }
                        if (!ready && outsideBootLogo) {
                            ready = true
                            lastInput = now
                            lastSecond = -1
                        }
                        val bitmap = Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888)
                        publish(this) { mutableFrame.value = bitmap }
                    }
                    // Safety net for a boot screen that stays inside the logo band.
                    if (!ready && now - start > 150_000) {
                        ready = true
                        lastInput = now
                        lastSecond = -1
                    }
                    val seconds = (now - start) / 1000
                    if (seconds != lastSecond) {
                        lastSecond = seconds
                        publish(this) {
                            mutableState.value = if (!ready) State.Booting(seconds) else State.Ready
                        }
                    }
                }
                Thread.sleep(10)
            }
        }
    }
}
