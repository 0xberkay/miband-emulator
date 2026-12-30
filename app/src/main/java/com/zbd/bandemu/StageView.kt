package com.zbd.bandemu

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.opengl.EGL14
import android.opengl.EGLExt
import android.opengl.GLSurfaceView
import android.view.Choreographer
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.ViewConfiguration
import javax.microedition.khronos.egl.EGL10
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.egl.EGLDisplay
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * The band as a real 3D object: drag to turn it any way, flick to spin it, leave it alone and it
 * turns slowly by itself. [position] slides between models and is driven by the dock.
 *
 * It renders to its own surface, so the rest of the screen is not redrawn while it moves.
 */
class StageView(context: Context) : GLSurfaceView(context), Choreographer.FrameCallback {
    /** Continuous model position; also drives the dock and the title. */
    var position = 0f
        set(value) {
            val next = value.coerceIn(0f, BandModel.entries.lastIndex.toFloat())
            // A newly chosen band turns its face to the viewer before it idles again.
            if (next.roundToInt() != field.roundToInt()) homing = true
            field = next
            renderer.position = field
            busy = true
            onPosition(field)
        }
    var onPosition: (Float) -> Unit = {}
    var onOpen: () -> Unit = {}

    private val renderer = BandRenderer(context.applicationContext)
    private val density = resources.displayMetrics.density
    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    /** Follow the system "remove animations" setting: no motion the user did not start. */
    private val idleTurn = ValueAnimator.areAnimatorsEnabled()

    // Degrees and degrees per second.
    private var yaw = if (idleTurn) -150f else REST_YAW
    private var pitch = REST_PITCH
    private var yawSpeed = if (idleTurn) 330f else 0f
    private var pitchSpeed = 0f

    private var held = false
    private var homing = false
    private var dragging = false
    private var downX = 0f
    private var downY = 0f
    private var lastX = 0f
    private var lastY = 0f
    private var tracker: VelocityTracker? = null
    private var animator: ValueAnimator? = null
    private var running = false
    private var busy = true
    private var skipped = false
    private var lastFrame = 0L

    init {
        setEGLContextClientVersion(3)
        setEGLConfigChooser(::chooseConfig)
        setZOrderOnTop(true)
        holder.setFormat(PixelFormat.TRANSLUCENT)
        preserveEGLContextOnPause = true
        setRenderer(renderer)
        renderMode = RENDERMODE_WHEN_DIRTY
        isFocusable = true
    }

    /** Shows the running band's own screen on [model]'s glass; null returns to the stock face. */
    fun showLive(model: BandModel?, frame: Bitmap?) {
        renderer.liveFrame = frame
        renderer.liveModel = if (frame == null) -1 else model?.ordinal ?: -1
        busy = true
    }

    override fun onResume() {
        super.onResume()
        // Back from the emulator: show the face, which now carries the live screen.
        if (lastFrame != 0L) homing = true
        running = true
        busy = true
        lastFrame = 0L
        Choreographer.getInstance().postFrameCallback(this)
    }

    override fun onPause() {
        running = false
        Choreographer.getInstance().removeFrameCallback(this)
        super.onPause()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w == 0 || h == 0) return
        // With 4x MSAA this is sharp enough on any phone and keeps weak GPUs at full frame rate.
        val scale = minOf(1f, MAX_WIDTH / w)
        holder.setFixedSize((w * scale).toInt(), (h * scale).toInt())
    }

    override fun doFrame(now: Long) {
        if (!running) return
        Choreographer.getInstance().postFrameCallback(this)
        // The slow idle turn needs only every second frame.
        val calm = !held && !busy && abs(yawSpeed) < 60f && abs(pitch - REST_PITCH) < 1f
        if (calm && !skipped) {
            skipped = true
            return
        }
        skipped = false
        val dt = if (lastFrame == 0L) 0f else ((now - lastFrame) / 1e9f).coerceAtMost(0.05f)
        lastFrame = now
        val before = yaw + pitch * 1000
        if (!held) advance(dt)
        renderer.yaw = yaw
        renderer.pitch = pitch
        if (busy || held || before != yaw + pitch * 1000) requestRender()
        busy = false
    }

    private fun advance(dt: Float) {
        // Linger on the face, pass over the strap more quickly.
        val idle = if (idleTurn) 13f + 12f * (1f - cos(Math.toRadians(yaw.toDouble())).toFloat()) else 0f
        val home = Math.floorMod((REST_YAW - yaw + 180f).roundToInt(), 360) - 180
        if (homing && abs(home) <= 2) homing = false
        val target = if (homing) home * 5f else idle
        yawSpeed = target + (yawSpeed - target) * exp(-dt * if (homing) 14f else 2.1f)
        if (idle == 0f && abs(yawSpeed) < 0.5f) yawSpeed = 0f
        yaw = (yaw + yawSpeed * dt) % 360f
        // The tilt springs back level so the band never rests on its side.
        pitchSpeed += ((REST_PITCH - pitch) * 14f - pitchSpeed * 6.5f) * dt
        pitch += pitchSpeed * dt
        if (abs(pitch - REST_PITCH) < 0.02f && abs(pitchSpeed) < 0.05f) {
            pitch = REST_PITCH
            pitchSpeed = 0f
        }
    }

    fun settle(index: Int) {
        animator?.cancel()
        animator = ValueAnimator.ofFloat(position, index.toFloat()).apply {
            duration = 420
            interpolator = DockView.SETTLE
            addUpdateListener { position = it.animatedValue as Float }
            start()
        }
    }

    fun stopSettling() { animator?.cancel() }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                held = true
                homing = false
                dragging = false
                downX = event.x
                downY = event.y
                lastX = event.x
                lastY = event.y
                tracker = VelocityTracker.obtain().also { it.addMovement(event) }
            }
            MotionEvent.ACTION_MOVE -> {
                tracker?.addMovement(event)
                if (!dragging && hypot(event.x - downX, event.y - downY) > slop) {
                    dragging = true
                    lastX = event.x
                    lastY = event.y
                }
                if (dragging) {
                    yaw += (event.x - lastX) / density * DEGREES_PER_DP
                    pitch = (pitch + (event.y - lastY) / density * DEGREES_PER_DP).coerceIn(-85f, 85f)
                    lastX = event.x
                    lastY = event.y
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                held = false
                val fling = tracker
                tracker = null
                if (dragging && fling != null) {
                    fling.addMovement(event)
                    fling.computeCurrentVelocity(1000)
                    yawSpeed = (fling.xVelocity / density * DEGREES_PER_DP).coerceIn(-900f, 900f)
                    pitchSpeed = (fling.yVelocity / density * DEGREES_PER_DP).coerceIn(-300f, 300f)
                } else if (event.actionMasked == MotionEvent.ACTION_UP) {
                    performClick()
                }
                fling?.recycle()
            }
        }
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        onOpen()
        return true
    }

    private fun chooseConfig(egl: EGL10, display: EGLDisplay): EGLConfig {
        val found = arrayOfNulls<EGLConfig>(1)
        val count = IntArray(1)
        for (samples in intArrayOf(4, 0)) {
            val wanted = intArrayOf(
                EGL14.EGL_RENDERABLE_TYPE, EGLExt.EGL_OPENGL_ES3_BIT_KHR,
                EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_ALPHA_SIZE, 8,
                EGL14.EGL_DEPTH_SIZE, 16, EGL14.EGL_SAMPLES, samples, EGL14.EGL_NONE,
            )
            if (egl.eglChooseConfig(display, wanted, found, 1, count) && count[0] > 0) return found[0]!!
        }
        error("No OpenGL ES 3 configuration")
    }

    private companion object {
        const val REST_YAW = -18f
        const val REST_PITCH = 5f
        const val DEGREES_PER_DP = 0.55f
        const val MAX_WIDTH = 800f
    }
}
