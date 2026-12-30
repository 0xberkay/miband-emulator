package com.zbd.bandemu

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.opengl.GLES30.*
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
import android.opengl.Matrix
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.abs

/**
 * Draws the three bands in real time. Meshes carry ambient occlusion baked in Blender, and light
 * comes from pre-filtered maps of the same studio that lit the still renders, so one or two
 * texture reads per pixel are enough (tools/render_ui.py: do_mesh, do_studio).
 *
 * World axes follow the meshes: +x towards the viewer, +y right, +z up, in centimetres.
 */
class BandRenderer(private val context: Context) : GLSurfaceView.Renderer {
    // Written by the UI thread, read once per frame.
    @Volatile var position = 0f
    @Volatile var yaw = 0f
    @Volatile var pitch = 0f
    /** Model whose glass shows [liveFrame] instead of its stock face, or -1. */
    @Volatile var liveModel = -1
    @Volatile var liveFrame: Bitmap? = null

    private class Mesh(val vao: Int, val counts: IntArray, val face: Int)

    private val models = BandModel.entries
    private var meshes = emptyList<Mesh>()
    private var environment = emptyMap<String, Int>()
    private var program = 0
    private var shadowProgram = 0
    private var emptyVao = 0
    private var liveTexture = 0
    private var uploaded: Bitmap? = null
    private var width = 1
    private var height = 1

    private var uModel = 0
    private var uProjection = 0
    private var uKind = 0
    private var uAlbedo = 0
    private var uPanel = 0
    private var uShadow = 0

    private val model = FloatArray(16)
    private val turn = FloatArray(16)
    private val projection = FloatArray(16)

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        program = link(VERTEX, FRAGMENT)
        shadowProgram = link(SHADOW_VERTEX, SHADOW_FRAGMENT)
        uModel = glGetUniformLocation(program, "uModel")
        uProjection = glGetUniformLocation(program, "uProjection")
        uKind = glGetUniformLocation(program, "uKind")
        uAlbedo = glGetUniformLocation(program, "uAlbedo")
        uPanel = glGetUniformLocation(program, "uPanel")
        uShadow = glGetUniformLocation(shadowProgram, "uShadow")
        glUseProgram(program)
        glUniform1i(glGetUniformLocation(program, "uSpecular"), 0)
        glUniform1i(glGetUniformLocation(program, "uDiffuse"), 1)
        glUniform1i(glGetUniformLocation(program, "uFace"), 2)

        environment = listOf("diffuse", "rubber", "metal", "glass").associateWith { texture("env_$it") }
        meshes = models.map { loadMesh(it.art) }
        liveTexture = newTexture()
        uploaded = null
        val ids = IntArray(1)
        glGenVertexArrays(1, ids, 0)
        emptyVao = ids[0]
        glClearColor(0f, 0f, 0f, 0f)
        glEnable(GL_CULL_FACE)
        glBlendFunc(GL_ONE, GL_ONE_MINUS_SRC_ALPHA)
    }

    override fun onSurfaceChanged(gl: GL10?, w: Int, h: Int) {
        width = w
        height = h
        glViewport(0, 0, w, h)
    }

    override fun onDrawFrame(gl: GL10?) {
        glClear(GL_COLOR_BUFFER_BIT or GL_DEPTH_BUFFER_BIT)
        uploadLiveFrame()
        // A full turn of the loop has to fit the width, its height the height.
        val unitsHigh = maxOf(7.3f, 6.75f * height / width)
        val unitsWide = unitsHigh * width / height
        val near = 10f
        val k = near / DISTANCE / 2
        Matrix.frustumM(projection, 0, -unitsWide * k, unitsWide * k, -unitsHigh * k, unitsHigh * k, near, 80f)

        for (i in models.indices) {
            val offset = i - position
            if (abs(offset) >= 1f) continue
            val shift = offset * unitsWide * 1.02f
            drawShadow(shift / unitsWide * 2, 1f / unitsWide, 1f / unitsHigh)
            drawBand(i, shift, yaw + offset * 110f)
        }
    }

    private fun uploadLiveFrame() {
        val frame = liveFrame ?: return
        if (frame === uploaded) return
        glActiveTexture(GL_TEXTURE2)
        glBindTexture(GL_TEXTURE_2D, liveTexture)
        GLUtils.texImage2D(GL_TEXTURE_2D, 0, frame, 0)
        uploaded = frame
    }

    private fun drawShadow(x: Float, sx: Float, sy: Float) {
        glDisable(GL_DEPTH_TEST)
        glEnable(GL_BLEND)
        glUseProgram(shadowProgram)
        glUniform4f(uShadow, x + 0.05f, -0.07f, 7.2f * sx, 7.4f * sy)
        glBindVertexArray(emptyVao)
        glDrawArrays(GL_TRIANGLE_STRIP, 0, 4)
        glDisable(GL_BLEND)
        glEnable(GL_DEPTH_TEST)
    }

    private fun drawBand(index: Int, shift: Float, yaw: Float) {
        val band = models[index]
        val mesh = meshes[index]
        Matrix.setIdentityM(model, 0)
        Matrix.translateM(model, 0, 0f, shift, 0f)
        Matrix.setRotateM(turn, 0, pitch, 0f, 1f, 0f)
        multiply(turn)
        Matrix.setRotateM(turn, 0, yaw, 0f, 0f, 1f)
        multiply(turn)
        Matrix.translateM(model, 0, -LOOP_X, 0f, 0f)

        glUseProgram(program)
        glUniformMatrix4fv(uModel, 1, false, model, 0)
        glUniformMatrix4fv(uProjection, 1, false, projection, 0)
        glUniform3f(uPanel, band.panelWidth * FRONT_W, band.panelHeight * FRONT_H, band.panelWidth * FRONT_W * band.cornerFraction)
        bind(GL_TEXTURE1, environment.getValue("diffuse"))
        bind(GL_TEXTURE2, if (index == liveModel && uploaded != null) liveTexture else mesh.face)
        glBindVertexArray(mesh.vao)
        var start = 0
        for (kind in mesh.counts.indices) {
            bind(GL_TEXTURE0, environment.getValue(MAPS[kind]))
            glUniform1i(uKind, kind)
            when (kind) {
                METAL -> glUniform3f(uAlbedo, 0.80f, 0.81f, 0.82f)
                RUBBER -> glUniform3f(uAlbedo, band.strap[0], band.strap[1], band.strap[2])
                else -> glUniform3f(uAlbedo, 0.004f, 0.004f, 0.004f)
            }
            glDrawElements(GL_TRIANGLES, mesh.counts[kind], GL_UNSIGNED_SHORT, start * 2)
            start += mesh.counts[kind]
        }
        glBindVertexArray(0)
    }

    private val product = FloatArray(16)
    private fun multiply(right: FloatArray) {
        Matrix.multiplyMM(product, 0, model, 0, right, 0)
        product.copyInto(model)
    }

    private fun bind(unit: Int, texture: Int) {
        glActiveTexture(unit)
        glBindTexture(GL_TEXTURE_2D, texture)
    }

    private fun loadMesh(art: String): Mesh {
        val bytes = context.assets.open("ui/$art.mesh").use { it.readBytes() }
        val data = ByteBuffer.allocateDirect(bytes.size).order(ByteOrder.nativeOrder()).put(bytes)
        data.position(0)
        val vertexCount = data.getInt()
        val counts = IntArray(data.getInt()) { data.getInt() }
        val ids = IntArray(3)
        glGenVertexArrays(1, ids, 0)
        glGenBuffers(2, ids, 1)
        glBindVertexArray(ids[0])
        glBindBuffer(GL_ARRAY_BUFFER, ids[1])
        glBufferData(GL_ARRAY_BUFFER, vertexCount * STRIDE, data, GL_STATIC_DRAW)
        glEnableVertexAttribArray(0)
        glVertexAttribPointer(0, 4, GL_SHORT, false, STRIDE, 0)
        glEnableVertexAttribArray(1)
        glVertexAttribPointer(1, 3, GL_BYTE, false, STRIDE, 8)
        data.position(data.position() + vertexCount * STRIDE)
        glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, ids[2])
        glBufferData(GL_ELEMENT_ARRAY_BUFFER, counts.sum() * 2, data, GL_STATIC_DRAW)
        glBindVertexArray(0)
        return Mesh(ids[0], counts, texture("${art}_face", mipmaps = true))
    }

    private fun newTexture(mipmaps: Boolean = false): Int {
        val ids = IntArray(1)
        glGenTextures(1, ids, 0)
        glBindTexture(GL_TEXTURE_2D, ids[0])
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, if (mipmaps) GL_LINEAR_MIPMAP_LINEAR else GL_LINEAR)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE)
        return ids[0]
    }

    private fun texture(name: String, mipmaps: Boolean = false): Int {
        val id = newTexture(mipmaps)
        val bitmap = context.assets.open("ui/$name.webp").use { BitmapFactory.decodeStream(it) }
        GLUtils.texImage2D(GL_TEXTURE_2D, 0, bitmap, 0)
        if (mipmaps) glGenerateMipmap(GL_TEXTURE_2D)
        bitmap.recycle()
        return id
    }

    private fun link(vertex: String, fragment: String): Int {
        val id = glCreateProgram()
        for ((type, source) in listOf(GL_VERTEX_SHADER to vertex, GL_FRAGMENT_SHADER to fragment)) {
            val shader = glCreateShader(type)
            glShaderSource(shader, source)
            glCompileShader(shader)
            val ok = IntArray(1)
            glGetShaderiv(shader, GL_COMPILE_STATUS, ok, 0)
            check(ok[0] != 0) { glGetShaderInfoLog(shader) }
            glAttachShader(id, shader)
            glDeleteShader(shader)
        }
        glLinkProgram(id)
        return id
    }

    private companion object {
        const val STRIDE = 12
        const val DISTANCE = 36f
        /** Centre of the strap loop and the front render's size, as in tools/render_ui.py. */
        const val LOOP_X = -2.42f
        const val FRONT_W = 3.9f
        const val FRONT_H = 7.4f
        const val METAL = 0
        const val RUBBER = 1
        val MAPS = arrayOf("metal", "rubber", "glass", "rubber")

        const val VERTEX = """#version 300 es
            layout(location = 0) in vec4 aPosition;
            layout(location = 1) in vec3 aNormal;
            uniform mat4 uModel;
            uniform mat4 uProjection;
            out vec3 vNormal;
            out vec3 vView;
            out vec2 vPanel;
            out float vOpen;
            void main() {
                vec3 local = aPosition.xyz / 4000.0;
                vec3 world = (uModel * vec4(local, 1.0)).xyz;
                vNormal = mat3(uModel) * aNormal / 127.0;
                vView = vec3(36.0, 0.0, 0.0) - world;
                vPanel = local.yz;
                vOpen = aPosition.w / 32767.0;
                gl_Position = uProjection * vec4(world.y, world.z, world.x - 36.0, 1.0);
            }"""

        const val FRAGMENT = """#version 300 es
            precision highp float;
            uniform sampler2D uSpecular;
            uniform sampler2D uDiffuse;
            uniform sampler2D uFace;
            uniform int uKind;
            uniform vec3 uAlbedo;
            uniform vec3 uPanel;
            in vec3 vNormal;
            in vec3 vView;
            in vec2 vPanel;
            in float vOpen;
            out vec4 color;

            // Octahedral lookup; maps store sqrt(radiance / 4).
            vec3 light(sampler2D map, vec3 d) {
                d /= abs(d.x) + abs(d.y) + abs(d.z);
                vec2 p = d.xy;
                if (d.z < 0.0) p = (1.0 - abs(p.yx)) * vec2(p.x < 0.0 ? -1.0 : 1.0, p.y < 0.0 ? -1.0 : 1.0);
                vec3 c = texture(map, p * 0.5 + 0.5).rgb;
                return c * c * 4.0;
            }

            void main() {
                vec3 n = normalize(vNormal);
                vec3 v = normalize(vView);
                float facing = max(dot(n, v), 0.0);
                float grazing = pow(1.0 - facing, 5.0);
                vec3 mirror = light(uSpecular, reflect(-v, n));
                vec3 c;
                if (uKind == 0) {
                    c = mirror * mix(uAlbedo, vec3(1.0), grazing) * mix(0.35, 1.0, vOpen);
                } else if (uKind == 2) {
                    vec2 q = abs(vPanel) - uPanel.xy * 0.5 + uPanel.z;
                    float edge = length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - uPanel.z;
                    float w = fwidth(edge);
                    vec3 face = texture(uFace, vec2(0.5 + vPanel.x / uPanel.x, 0.5 - vPanel.y / uPanel.y)).rgb;
                    c = face * face * (1.0 - smoothstep(-w, w, edge)) + mirror * (0.016 + 0.7 * grazing);
                } else {
                    c = uAlbedo * light(uDiffuse, n) * vOpen + mirror * (0.032 + 0.28 * grazing) * vOpen;
                }
                color = vec4(sqrt(min(c, 1.0)), 1.0);
            }"""

        const val SHADOW_VERTEX = """#version 300 es
            uniform vec4 uShadow;
            out vec2 vAt;
            void main() {
                vAt = vec2(gl_VertexID & 1, gl_VertexID >> 1) * 2.0 - 1.0;
                gl_Position = vec4(uShadow.xy + vAt * uShadow.zw, 0.0, 1.0);
            }"""

        const val SHADOW_FRAGMENT = """#version 300 es
            precision mediump float;
            in vec2 vAt;
            out vec4 color;
            void main() {
                float fade = max(1.0 - dot(vAt, vAt), 0.0);
                color = vec4(0.0, 0.0, 0.0, 0.24 * fade * fade);
            }"""
    }
}
