package com.zbd.bandemu

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipFile

/**
 * Finds the factory watch-face resource inside a ROMFS image and replaces it
 * with a generated face, keeping the ROMFS inode and its checksum valid.
 * The transformation is applied as a same-length byte-range substitution
 * while the NAND image is streamed out, so large resource images never need
 * to be buffered in memory.
 */
object FaceRom {
    data class Match(val start: Long, val inode: ByteArray, val capacity: Int, val version: Int)

    private val MAGIC = byteArrayOf(0x5A, 0xA5.toByte(), 0x34, 0x12)
    private const val HEADER_LEN = 53 // 4 magic + 36 + 12 id + 1 NUL
    private const val KEEP = HEADER_LEN + 32
    private val INODE_NAME = "resource.bin".padEnd(16, '\u0000').toByteArray(Charsets.US_ASCII)

    /** Factory-selected face to replace, or null for models that keep the stock one. */
    fun faceId(model: BandModel): ByteArray? = when (model.id) {
        "o66" -> "120917353508".toByteArray(Charsets.US_ASCII)
        "n66" -> "120917343579".toByteArray(Charsets.US_ASCII)
        "p67" -> "120917390547".toByteArray(Charsets.US_ASCII)
        "q66" -> "120917426545".toByteArray(Charsets.US_ASCII)
        else -> null
    }

    /** Version stored in the factory face slot of the model's pinned firmware. */
    fun faceVersion(model: BandModel): Int? = when (model.id) {
        "o66", "n66" -> 0x10000
        "p67" -> 0x10010
        "q66" -> 0x10005
        else -> null
    }

    /** Size of the factory face file in the pinned firmware; an imported face may not exceed it. */
    fun faceCapacity(model: BandModel): Int? = when (model.id) {
        "o66" -> 957144
        "n66" -> 549182
        "p67" -> 3838034
        "q66" -> 7040311
        else -> null
    }

    /**
     * Copies [face] with its header id set to the model's slot id, so the firmware
     * recognises an imported face the same way it recognises the generated one.
     */
    fun retarget(face: ByteArray, faceId: ByteArray): ByteArray {
        require(faceId.size == 12) { "Model face id must be 12 bytes" }
        val out = face.copyOf()
        faceId.copyInto(out, 0x28)
        out[0x34] = 0
        return out
    }

    /**
     * Checks a face file against the native layout before it is imported.
     * Returns the face version stored in its header.
     */
    fun validate(face: ByteArray, faceId: ByteArray): Int {
        require(face.size >= 0x100) { "Watch face file is too small" }
        require(readU32LE(face, 0) == 0x1234A55A) { "Not a watch face file (bad signature)" }
        require(faceId.size == 12) { "Model face id must be 12 bytes" }
        require(face[0x34].toInt() == 0) { "Watch face header id is not terminated" }
        val idStart = 0x28
        val idEnd = (idStart until 0x34).firstOrNull { face[it].toInt() == 0 } ?: 0x34
        require(idEnd > idStart && (idStart until idEnd).all { face[it] in 0x21..0x7E }) {
            "Watch face header id is missing"
        }
        val version = readU32LE(face, 4)
        require(version != 0) { "Watch face has no version" }
        val preview = readU32LE(face, 0x20)
        require(preview == readU32LE(face, 0xAC)) { "Watch face preview offsets disagree" }
        require(preview in 0x100..face.size) { "Watch face preview is out of range" }
        for (kind in 0..9) {
            val count = readU32LE(face, 0xB0 + kind * 8)
            val offset = readU32LE(face, 0xB0 + kind * 8 + 4)
            if (count == 0) continue
            require(count > 0 && offset >= 0x100 &&
                offset.toLong() + count.toLong() * 16L <= face.size.toLong()
            ) { "Watch face section $kind is damaged" }
            for (index in 0 until count) {
                val at = offset + index * 16
                require(readU32LE(face, at) ushr 24 == kind) {
                    "Watch face section $kind has an unexpected item"
                }
                val dataOffset = readU32LE(face, at + 8)
                val dataLength = readU32LE(face, at + 12)
                require(dataOffset >= 0 && dataLength >= 0 &&
                    dataOffset.toLong() + dataLength.toLong() <= face.size.toLong()
                ) { "Watch face item data is out of range" }
            }
        }
        return version
    }

    fun scan(source: InputStream, faceId: ByteArray): Match? {
        val chunk = ByteArray(64 * 1024)
        var carry = ByteArray(0)
        var base = 0L
        while (true) {
            val n = source.read(chunk)
            if (n < 0) return null
            val data = ByteArray(carry.size + n)
            System.arraycopy(carry, 0, data, 0, carry.size)
            System.arraycopy(chunk, 0, data, carry.size, n)
            var i = 0
            val limit = data.size - HEADER_LEN
            while (i <= limit) {
                if (data[i] == MAGIC[0] && data[i + 1] == MAGIC[1] &&
                    data[i + 2] == MAGIC[2] && data[i + 3] == MAGIC[3] &&
                    matchesId(data, i + 4 + 36, faceId) && data[i + 4 + 36 + 12].toInt() == 0
                ) {
                    if (i >= 32) {
                        val inode = data.copyOfRange(i - 32, i)
                        val start = base + i
                        if (validInode(inode, start - 32)) {
                            val version = readU32LE(data, i + 4)
                            val capacity = readU32BE(inode, 8)
                            return Match(start, inode, capacity, version)
                        }
                    }
                }
                i++
            }
            val keepStart = maxOf(0, data.size - KEEP)
            base += keepStart
            carry = data.copyOfRange(keepStart, data.size)
        }
    }

    private fun matchesId(data: ByteArray, offset: Int, faceId: ByteArray): Boolean {
        if (offset + faceId.size > data.size) return false
        for (j in faceId.indices) if (data[offset + j] != faceId[j]) return false
        return true
    }

    private fun validInode(inode: ByteArray, inodeOffset: Long): Boolean {
        if (inodeOffset < 512 || inodeOffset % 16L != 0L) return false
        for (j in INODE_NAME.indices) if (inode[j + 16] != INODE_NAME[j]) return false
        return true
    }

    /**
     * Opens [entry] with its factory face replaced by [faceBytes] when the
     * face header is found. An entry without a matching face is returned
     * unchanged.
     */
    fun openPatched(
        zf: ZipFile,
        entry: ZipEntry,
        faceId: ByteArray,
        buildFace: (Int) -> ByteArray,
    ): InputStream {
        val match = zf.getInputStream(entry).use { scan(it, faceId) }
            ?: return zf.getInputStream(entry)
        val face = buildFace(match.version)
        require(face.size <= match.capacity) {
            "Watch face does not fit the ROMFS slot (${face.size} > ${match.capacity})"
        }
        val patch = patchFor(match, face)
        return RangePatchInputStream(zf.getInputStream(entry), match.start - 32, patch)
    }

    fun patchFor(match: Match, face: ByteArray): ByteArray {
        require(face.size <= match.capacity) { "face does not fit ROMFS slot" }
        val patch = ByteArray(32 + match.capacity)
        System.arraycopy(match.inode, 0, patch, 0, 32)
        writeU32BE(patch, 8, face.size)
        writeU32BE(patch, 12, 0)
        var sum = 0L
        for (j in 0 until 8) sum += readU32BE(patch, j * 4).toLong() and 0xFFFFFFFFL
        val checksum = (-sum) and 0xFFFFFFFFL
        writeU32BE(patch, 12, checksum.toInt())
        System.arraycopy(face, 0, patch, 32, face.size)
        return patch
    }

    private fun readU32LE(b: ByteArray, off: Int): Int =
        (b[off].toInt() and 0xFF) or
            ((b[off + 1].toInt() and 0xFF) shl 8) or
            ((b[off + 2].toInt() and 0xFF) shl 16) or
            ((b[off + 3].toInt() and 0xFF) shl 24)

    private fun readU32BE(b: ByteArray, off: Int): Int =
        ((b[off].toInt() and 0xFF) shl 24) or
            ((b[off + 1].toInt() and 0xFF) shl 16) or
            ((b[off + 2].toInt() and 0xFF) shl 8) or
            (b[off + 3].toInt() and 0xFF)

    private fun writeU32BE(b: ByteArray, off: Int, value: Int) {
        b[off] = (value ushr 24).toByte()
        b[off + 1] = (value ushr 16).toByte()
        b[off + 2] = (value ushr 8).toByte()
        b[off + 3] = value.toByte()
    }
}

/** Emits [patch] in place of the original bytes starting at [start]. */
class RangePatchInputStream(
    private val source: InputStream,
    start: Long,
    private val patch: ByteArray,
) : InputStream() {
    private var prefixRemaining = start
    private var patchPos = 0
    private var skipAfter = patch.size.toLong()

    override fun read(): Int {
        val one = ByteArray(1)
        val n = read(one, 0, 1)
        return if (n < 0) -1 else one[0].toInt() and 0xFF
    }

    override fun read(b: ByteArray, off: Int, len: Int): Int {
        if (len == 0) return 0
        if (prefixRemaining > 0) {
            val n = source.read(b, off, minOf(len.toLong(), prefixRemaining).toInt())
            if (n > 0) prefixRemaining -= n
            return n
        }
        if (patchPos < patch.size) {
            val n = minOf(len, patch.size - patchPos)
            System.arraycopy(patch, patchPos, b, off, n)
            patchPos += n
            return n
        }
        if (skipAfter > 0) {
            if (!skipSource(skipAfter)) return -1
            skipAfter = 0
        }
        return source.read(b, off, len)
    }

    private fun skipSource(count: Long): Boolean {
        var remaining = count
        while (remaining > 0) {
            val n = source.skip(remaining)
            if (n > 0) {
                remaining -= n
            } else {
                if (source.read() < 0) return false
                remaining--
            }
        }
        return true
    }
}
