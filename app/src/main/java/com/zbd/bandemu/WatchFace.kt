package com.zbd.bandemu

import android.content.Context
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.security.MessageDigest

/**
 * Imported watch face files kept per model. A face is validated here and
 * embedded into the runtime image the next time that model's pack is built.
 */
object WatchFace {
    data class Info(val name: String, val sha256: String, val size: Int, val version: Int)

    private const val PREFS = "watch_faces"
    private const val MAX_BYTES = 16 * 1024 * 1024

    fun supported(model: BandModel): Boolean =
        FaceRom.faceId(model) != null && FaceRom.faceVersion(model) != null

    private fun folder(context: Context): File =
        File(context.applicationContext.filesDir, "watchfaces")

    private fun file(context: Context, model: BandModel): File =
        File(folder(context), "${model.id}.bin")

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun prefKey(model: BandModel, field: String) = "${model.id}.$field"

    fun info(context: Context, model: BandModel): Info? {
        if (!supported(model)) return null
        val p = prefs(context)
        val name = p.getString(prefKey(model, "name"), null) ?: return null
        val hash = p.getString(prefKey(model, "sha256"), null) ?: return null
        val size = p.getInt(prefKey(model, "size"), -1)
        val version = p.getInt(prefKey(model, "version"), 0)
        val f = file(context, model)
        if (!f.isFile || f.length() != size.toLong()) return null
        return Info(name, hash, size, version)
    }

    /** Stable pack stamp component: the imported file hash, or "zbd" for the built-in face. */
    fun key(context: Context, model: BandModel): String = info(context, model)?.sha256 ?: "zbd"

    fun bytes(context: Context, model: BandModel): ByteArray? {
        if (info(context, model) == null) return null
        return file(context, model).readBytes()
    }

    /** Validates and stores [input] as the model's face; returns the stored description. */
    fun import(context: Context, model: BandModel, name: String, input: InputStream): Info {
        val faceId = FaceRom.faceId(model)
            ?: error("This model keeps its stock watch face")
        val expected = FaceRom.faceVersion(model)
            ?: error("This model keeps its stock watch face")
        val bytes = readLimited(input)
        val version = FaceRom.validate(bytes, faceId)
        require(version == expected) {
            "Watch face version ${versionName(version)} does not match this model (${versionName(expected)})"
        }
        val capacity = FaceRom.faceCapacity(model)
        if (capacity != null) {
            require(bytes.size <= capacity) {
                "Watch face is too large for this model (${bytes.size} > $capacity bytes)"
            }
        }
        val hash = MessageDigest.getInstance("SHA-256").digest(bytes)
            .joinToString("") { "%02x".format(it) }
        val dir = folder(context).apply { mkdirs() }
        val target = file(context, model)
        val tmp = File(dir, target.name + ".tmp")
        tmp.delete()
        try {
            tmp.writeBytes(bytes)
            if (target.exists()) target.delete()
            check(tmp.renameTo(target)) { "Cannot store the watch face" }
        } catch (e: Exception) {
            tmp.delete()
            throw e
        }
        val displayName = name.trim().ifEmpty { "${model.id}.bin" }.take(80)
        prefs(context).edit()
            .putString(prefKey(model, "name"), displayName)
            .putString(prefKey(model, "sha256"), hash)
            .putInt(prefKey(model, "size"), bytes.size)
            .putInt(prefKey(model, "version"), version)
            .apply()
        return Info(displayName, hash, bytes.size, version)
    }

    fun clear(context: Context, model: BandModel) {
        file(context, model).delete()
        prefs(context).edit()
            .remove(prefKey(model, "name"))
            .remove(prefKey(model, "sha256"))
            .remove(prefKey(model, "size"))
            .remove(prefKey(model, "version"))
            .apply()
    }

    private fun readLimited(input: InputStream): ByteArray {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(64 * 1024)
        var total = 0
        while (true) {
            val n = input.read(buf)
            if (n < 0) break
            total += n
            require(total <= MAX_BYTES) { "Watch face file is too large" }
            out.write(buf, 0, n)
        }
        return out.toByteArray()
    }

    private fun versionName(version: Int): String = "0x" + version.toUInt().toString(16)
}
