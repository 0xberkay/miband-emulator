package com.zbd.bandemu

import java.io.ByteArrayInputStream
import java.io.Closeable
import java.io.File
import java.io.InputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream

/** Read access to the files of a stock OTA package, whichever container it uses. */
interface OtaPackage : Closeable {
    val names: List<String>
    fun open(name: String): InputStream
    fun size(name: String): Long

    companion object {
        fun open(file: File): OtaPackage {
            val magic = ByteArray(4)
            RandomAccessFile(file, "r").use { it.readFully(magic) }
            return if (magic.contentEquals(LongcheerPackage.MAGIC)) LongcheerPackage(file) else ZipPackage(file)
        }
    }
}

class ZipPackage(file: File) : OtaPackage {
    val zip = ZipFile(file)
    override val names = zip.entries().asSequence().map { it.name }.toList()
    override fun open(name: String): InputStream = zip.getInputStream(entry(name))
    override fun size(name: String): Long = entry(name).size
    override fun close() = zip.close()
    fun entry(name: String) = zip.getEntry(name) ?: error("firmware package has no $name")
}

/**
 * Smart Band 9 Pro package: an updater image, then a table of 128-byte records and one
 * single-file zip per record. Little endian throughout.
 *
 * Offset 0x54 of the file holds the position of the body. Records start 0x50 bytes into the body
 * and run up to the first zip: u16 type, u16 path length, u32 offset in the body, u32 zip size,
 * then the NUL-padded target path on the watch.
 */
class LongcheerPackage(file: File) : OtaPackage {
    private class Record(val offset: Long, val size: Int)

    private val raf = RandomAccessFile(file, "r")
    private val records = LinkedHashMap<String, Record>()
    /** Last file read; callers ask for its size and then its contents. */
    private var cached: Pair<String, ByteArray>? = null

    init {
        val body = u32(BODY_POINTER)
        var position = body + TABLE_OFFSET
        var end = Long.MAX_VALUE
        while (position + RECORD_SIZE <= end) {
            val record = ByteArray(RECORD_SIZE)
            raf.seek(position)
            raf.readFully(record)
            val bb = ByteBuffer.wrap(record).order(ByteOrder.LITTLE_ENDIAN)
            val offset = body + (bb.getInt(4).toLong() and 0xFFFFFFFFL)
            val size = bb.getInt(8)
            check(size > 0 && offset + size <= raf.length()) { "firmware package table is damaged" }
            var length = PATH_OFFSET
            while (length < RECORD_SIZE && record[length] != 0.toByte()) length++
            records[String(record, PATH_OFFSET, length - PATH_OFFSET, Charsets.US_ASCII)] = Record(offset, size)
            end = minOf(end, offset)
            position += RECORD_SIZE
        }
    }

    override val names: List<String> get() = records.keys.toList()
    override fun open(name: String): InputStream = ByteArrayInputStream(read(name))
    override fun size(name: String): Long = read(name).size.toLong()
    override fun close() = raf.close()

    private fun read(name: String): ByteArray {
        cached?.let { if (it.first == name) return it.second }
        val record = records[name] ?: error("firmware package has no $name")
        val packed = ByteArray(record.size)
        raf.seek(record.offset)
        raf.readFully(packed)
        val data = ZipInputStream(ByteArrayInputStream(packed)).use { zip ->
            checkNotNull(zip.nextEntry) { "$name is not a zip" }
            zip.readBytes()
        }
        cached = name to data
        return data
    }

    private fun u32(offset: Long): Long {
        val b = ByteArray(4)
        raf.seek(offset)
        raf.readFully(b)
        return ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN).getInt().toLong() and 0xFFFFFFFFL
    }

    companion object {
        val MAGIC = byteArrayOf(0x60, 0x5A, 0x5A, 0x7E)
        private const val BODY_POINTER = 0x54L
        private const val TABLE_OFFSET = 0x50L
        private const val RECORD_SIZE = 128
        private const val PATH_OFFSET = 12
    }
}
