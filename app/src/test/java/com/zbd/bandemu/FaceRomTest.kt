package com.zbd.bandemu

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class FaceRomTest {
    private val faceId = "120917353508".toByteArray(Charsets.US_ASCII)
    private val capacity = 4096
    private val slotStart = 544 // 512-byte header + 32-byte inode

    private fun syntheticRom(): ByteArray {
        val rom = ByteArray(0x4000) { 0x11 }
        "-rom1fs-".toByteArray().copyInto(rom, 0)
        val inode = 512
        val inodeBytes = rom.copyOfRange(inode, inode + 32)
        // next (4), spec (4), size/capacity big-endian (4), checksum (4), name (16)
        inodeBytes[8] = (capacity ushr 24).toByte()
        inodeBytes[9] = (capacity ushr 16).toByte()
        inodeBytes[10] = (capacity ushr 8).toByte()
        inodeBytes[11] = capacity.toByte()
        "resource.bin".padEnd(16, '\u0000').toByteArray().copyInto(inodeBytes, 16)
        inodeBytes.copyInto(rom, inode)
        // old face payload
        for (i in 0 until capacity) rom[slotStart + i] = 0x55
        // factory face header at slotStart
        rom[slotStart] = 0x5A; rom[slotStart + 1] = 0xA5.toByte()
        rom[slotStart + 2] = 0x34; rom[slotStart + 3] = 0x12
        val version = 0x10010
        rom[slotStart + 4] = (version and 0xFF).toByte()
        rom[slotStart + 5] = ((version ushr 8) and 0xFF).toByte()
        rom[slotStart + 6] = ((version ushr 16) and 0xFF).toByte()
        rom[slotStart + 7] = ((version ushr 24) and 0xFF).toByte()
        faceId.copyInto(rom, slotStart + 40)
        rom[slotStart + 52] = 0
        return rom
    }

    @Test
    fun scansAndReplacesFactoryFace() {
        val rom = syntheticRom()
        val match = FaceRom.scan(ByteArrayInputStream(rom), faceId)
        assertNotNull(match)
        assertEquals(slotStart.toLong(), match.start)
        assertEquals(capacity, match.capacity)
        assertEquals(0x10010, match.version)

        val face = ByteArray(100) { it.toByte() }
        val patch = FaceRom.patchFor(match, face)
        assertEquals(32 + capacity, patch.size)
        // checksum covers 8 big-endian words of the inode
        var sum = 0L
        for (j in 0 until 8) {
            val word = ((patch[j * 4].toInt() and 0xFF) shl 24) or
                ((patch[j * 4 + 1].toInt() and 0xFF) shl 16) or
                ((patch[j * 4 + 2].toInt() and 0xFF) shl 8) or
                (patch[j * 4 + 3].toInt() and 0xFF)
            sum += word.toLong() and 0xFFFFFFFFL
        }
        assertEquals(0L, sum and 0xFFFFFFFFL)
        assertEquals(100, ((patch[8].toInt() and 0xFF) shl 24) or ((patch[9].toInt() and 0xFF) shl 16) or
            ((patch[10].toInt() and 0xFF) shl 8) or (patch[11].toInt() and 0xFF))
        assertContentEquals(face, patch.copyOfRange(32, 132))
        assertEquals(0, patch[132].toInt())
        assertEquals(0, patch.last().toInt())
    }

    @Test
    fun streamPatchesSameLengthAndKeepsRest() {
        val rom = syntheticRom()
        val zipFile = File.createTempFile("facetest", ".zip").apply { deleteOnExit() }
        ZipOutputStream(zipFile.outputStream()).use { zos ->
            zos.putNextEntry(ZipEntry("watchface.bin"))
            zos.write(rom)
            zos.closeEntry()
        }
        val face = ByteArray(64) { 0x33 }
        var requestedVersion = -1
        val output = ByteArrayOutputStream()
        ZipFile(zipFile).use { zf ->
            val entry = zf.getEntry("watchface.bin")
            FaceRom.openPatched(zf, entry, faceId) { version ->
                requestedVersion = version
                face
            }.use { input ->
                val buf = ByteArray(777)
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    output.write(buf, 0, n)
                }
            }
        }
        val patched = output.toByteArray()
        assertEquals(0x10010, requestedVersion)
        assertEquals(rom.size, patched.size)
        assertContentEquals(rom.copyOfRange(0, slotStart - 32), patched.copyOfRange(0, slotStart - 32))
        assertContentEquals(face, patched.copyOfRange(slotStart, slotStart + face.size))
        assertContentEquals(rom.copyOfRange(slotStart + capacity, rom.size),
            patched.copyOfRange(slotStart + capacity, patched.size))
        // width of patch: bytes between inode and face start should be nothing (face starts at slotStart)
        // padding is zero after face
        assertEquals(0, patched[slotStart + face.size].toInt())
        zipFile.delete()
    }

    @Test
    fun unknownFaceLeavesBytesAlone() {
        val rom = syntheticRom()
        assertNull(FaceRom.scan(ByteArrayInputStream(rom), "000000000000".toByteArray()))
    }

    private fun faceFile(version: Int = 0x10010, id: ByteArray = faceId): ByteArray {
        val face = ByteArray(0x400)
        face[0] = 0x5A; face[1] = 0xA5.toByte(); face[2] = 0x34; face[3] = 0x12
        face[4] = (version and 0xFF).toByte()
        face[5] = ((version ushr 8) and 0xFF).toByte()
        face[6] = ((version ushr 16) and 0xFF).toByte()
        face[7] = ((version ushr 24) and 0xFF).toByte()
        id.copyInto(face, 0x28)
        val preview = 0x200
        for (off in listOf(0x20, 0xAC)) {
            face[off] = (preview and 0xFF).toByte()
            face[off + 1] = ((preview ushr 8) and 0xFF).toByte()
            face[off + 2] = ((preview ushr 16) and 0xFF).toByte()
            face[off + 3] = ((preview ushr 24) and 0xFF).toByte()
        }
        return face
    }

    @Test
    fun validatesImportedFaceFile() {
        val face = faceFile()
        assertEquals(0x10010, FaceRom.validate(face, faceId))

        val badMagic = face.copyOf().also { it[0] = 0 }
        assertFails { FaceRom.validate(badMagic, faceId) }

        val otherFaceId = "120917355542".toByteArray()
        val other = faceFile(id = otherFaceId)
        assertEquals(0x10010, FaceRom.validate(other, faceId))
        val retargeted = FaceRom.retarget(other, faceId)
        assertContentEquals(faceId, retargeted.copyOfRange(0x28, 0x34))
        assertEquals(0, retargeted[0x34].toInt())

        val noId = face.copyOf().also { for (i in 0x28..0x34) it[i] = 0 }
        assertFails { FaceRom.validate(noId, faceId) }

        val tiny = ByteArray(16)
        assertFails { FaceRom.validate(tiny, faceId) }

        // A section whose data range runs past the file must be rejected.
        val broken = face.copyOf()
        broken[0xB0] = 1 // section 0 has one item
        broken[0xB4] = 0x00; broken[0xB5] = 0x01 // definitions at 0x100
        broken[0x100] = 0
        for (i in 0 until 4) {
            broken[0x108 + i] = 0xFF.toByte() // data offset 0x7FFFFFFF
            broken[0x10C + i] = 0xFF.toByte() // data length 0x7FFFFFFF
        }
        broken[0x10B] = 0x7F; broken[0x10F] = 0x7F
        assertFails { FaceRom.validate(broken, faceId) }
    }

    private fun assertFails(block: () -> Unit) {
        var failed = false
        try { block() } catch (_: IllegalArgumentException) { failed = true }
        kotlin.test.assertTrue(failed, "expected IllegalArgumentException")
    }
}
