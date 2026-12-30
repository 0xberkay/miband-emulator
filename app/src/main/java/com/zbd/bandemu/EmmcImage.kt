package com.zbd.bandemu

import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID
import java.util.zip.CRC32

/**
 * Sparse eMMC image with a GUID partition table, laid out like qemu-miwear's emu/mkemmc.py.
 * ROMFS partitions are copied from the OTA package; the firmware formats the empty ones itself.
 */
object EmmcImage {
    private const val SECTOR = 512
    private const val ALIGN = 1L shl 20
    private const val ENTRIES = 128
    private const val ENTRY_SIZE = 128
    private const val SIZE = 4L shl 30
    private const val TABLE_SECTORS = 32L
    private val BASIC_DATA = UUID.fromString("ebd0a0a2-b9e5-4433-87c0-68b6b72699c7")

    private val IMAGES = listOf(
        "vendor", "system", "app", "health", "misc", "i18n", "font", "watchface", "quickapp",
        "cp_image", "audio_image", "sensor", "store",
    )
    private val EMPTY_MB = listOf("nv" to 32L, "data" to 1024L, "userlog" to 64L)

    /**
     * The communication core polls five times, 100 ms apart, for the application core's PMU
     * service and asserts later if it was not up yet. Phones need longer; this is the start of
     * that function, whose "movs r7, #5" becomes "movs r7, #255".
     */
    private val PMU_WAIT = intArrayOf(
        0x00, 0x23, 0x2d, 0xe9, 0xf0, 0x41, 0x04, 0x46, 0x0d, 0x46, 0x05, 0x27, 0x92, 0xb0,
    ).map { it.toByte() }.toByteArray()
    private const val PMU_WAIT_COUNT = 10

    /** Lengthens the PMU wait in vela_cp_image.bin; false when this firmware lacks the code. */
    fun extendPmuWait(image: ByteArray): Boolean {
        val at = (0..image.size - PMU_WAIT.size).filter { i ->
            image[i + PMU_WAIT_COUNT] == PMU_WAIT[PMU_WAIT_COUNT] &&
                PMU_WAIT.indices.all { image[i + it] == PMU_WAIT[it] }
        }
        if (at.size != 1) return false
        image[at[0] + PMU_WAIT_COUNT] = 0xFF.toByte()
        return true
    }

    class Partition(val name: String, val offset: Long, val size: Long, val source: String?)

    fun layout(sizeOf: (String) -> Long): List<Partition> {
        val parts = mutableListOf<Partition>()
        var offset = ALIGN
        fun add(name: String, size: Long, source: String?) {
            parts += Partition(name, offset, size, source)
            offset += size
        }
        for (name in IMAGES) {
            val source = "vela_$name.bin"
            add(name, (sizeOf(source) + ALIGN - 1) / ALIGN * ALIGN, source)
        }
        for ((name, mb) in EMPTY_MB) add(name, mb shl 20, null)
        check(offset <= SIZE - (TABLE_SECTORS + 2) * SECTOR) { "partitions exceed the eMMC" }
        return parts
    }

    fun write(ota: OtaPackage, target: File, onProgress: (Int) -> Unit, checkCancelled: () -> Unit) {
        val tmp = File(target.parentFile, target.name + ".tmp")
        tmp.delete()
        try {
            RandomAccessFile(tmp, "rw").use { image ->
                image.setLength(SIZE)
                val parts = layout(ota::size)
                writeTables(image, parts)
                val total = parts.filter { it.source != null }.sumOf { it.size }
                var done = 0L
                val buffer = ByteArray(1 shl 20)
                for (part in parts) {
                    val source = part.source ?: continue
                    image.seek(part.offset)
                    if (part.name == "cp_image") {
                        val cp = ota.open(source).use { it.readBytes() }
                        check(extendPmuWait(cp)) { "Unexpected code in $source" }
                        image.write(cp)
                        done += cp.size
                        continue
                    }
                    ota.open(source).use { input ->
                        while (true) {
                            checkCancelled()
                            val n = input.read(buffer)
                            if (n < 0) break
                            image.write(buffer, 0, n)
                            done += n
                            onProgress((done * 100 / total).toInt())
                        }
                    }
                }
            }
            target.delete()
            check(tmp.renameTo(target)) { "Cannot store ${target.name}" }
        } catch (e: Exception) {
            tmp.delete()
            throw e
        }
    }

    private fun writeTables(image: RandomAccessFile, parts: List<Partition>) {
        val sectors = SIZE / SECTOR
        val table = little(ENTRIES * ENTRY_SIZE)
        parts.forEachIndexed { i, part ->
            table.position(i * ENTRY_SIZE)
            table.putGuid(BASIC_DATA)
            table.putGuid(guid(part.name))
            table.putLong(part.offset / SECTOR)
            table.putLong((part.offset + part.size) / SECTOR - 1)
            table.putLong(0)
            table.put(part.name.toByteArray(Charsets.UTF_16LE))
        }
        val crc = crc32(table.array())

        fun header(own: Long, other: Long, tableAt: Long): ByteArray {
            val h = little(SECTOR)
            h.put("EFI PART".toByteArray(Charsets.US_ASCII))
            h.putInt(0x00010000).putInt(92).putInt(0).putInt(0)
            h.putLong(own).putLong(other)
            h.putLong(TABLE_SECTORS + 2).putLong(sectors - TABLE_SECTORS - 2)
            h.putGuid(guid("disk"))
            h.putLong(tableAt).putInt(ENTRIES).putInt(ENTRY_SIZE).putInt(crc)
            h.putInt(16, crc32(h.array().copyOf(92)))
            return h.array()
        }

        val mbr = little(SECTOR)
        mbr.position(446)
        mbr.put(byteArrayOf(0, 0, 2, 0, 0xEE.toByte(), -1, -1, -1)).putInt(1).putInt((sectors - 1).toInt())
        mbr.put(510, 0x55).put(511, 0xAA.toByte())
        image.seek(0)
        image.write(mbr.array())
        image.write(header(1, sectors - 1, 2))
        image.write(table.array())
        image.seek((sectors - TABLE_SECTORS - 1) * SECTOR)
        image.write(table.array())
        image.write(header(sectors - 1, 1, sectors - TABLE_SECTORS - 1))
    }

    private fun little(size: Int): ByteBuffer = ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN)

    private fun guid(name: String): UUID = UUID.nameUUIDFromBytes("bandemu-emmc-$name".toByteArray())

    /** GPT stores the first three GUID fields little endian and the rest as bytes. */
    private fun ByteBuffer.putGuid(id: UUID) {
        val high = id.mostSignificantBits
        putInt((high ushr 32).toInt())
        putShort((high ushr 16).toShort())
        putShort(high.toShort())
        order(ByteOrder.BIG_ENDIAN).putLong(id.leastSignificantBits).order(ByteOrder.LITTLE_ENDIAN)
    }

    private fun crc32(data: ByteArray): Int = CRC32().apply { update(data) }.value.toInt()
}
