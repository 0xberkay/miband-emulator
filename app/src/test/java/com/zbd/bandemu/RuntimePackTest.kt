package com.zbd.bandemu

import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RuntimePackTest {
    @Test
    fun parsesMainResSections() {
        val json = """
            {"sections":[
              {"section_type":"main_res","location_path":"font.bin"},
              {"section_type":"main_app","location_path":"vela_ap.bin"},
              {"section_type":"main_res","location_path":"watchface.bin"}
            ]}
        """.trimIndent()
        assertEquals(listOf("font.bin", "watchface.bin"), RuntimePack.mainResPaths(json))
    }

    @Test
    fun factorySeedsDecode() {
        for (model in listOf("p67", "q66")) {
            for (variant in listOf("factory", "nv")) {
                val seed = FactorySeeds.get(model, variant)
                assertNotNull(seed, "$model-$variant")
                assertEquals(131072, seed.size)
            }
        }
        for (variant in listOf("factory")) {
            assertEquals(262144, assertNotNull(FactorySeeds.get("q63", variant)).size)
        }
        assertNull(FactorySeeds.get("o66", "factory"))
    }

    @Test
    fun readsLongcheerContainer() {
        fun zip(name: String, data: ByteArray) = ByteArrayOutputStream().also { out ->
            ZipOutputStream(out).use { it.putNextEntry(ZipEntry(name)); it.write(data); it.closeEntry() }
        }.toByteArray()
        val files = listOf("/data/ota/app/vela_ap.bin" to ByteArray(5000) { it.toByte() }, "/system/a/b.res" to byteArrayOf(1, 2, 3))
        val zips = files.map { (path, data) -> zip(path.substringAfterLast('/'), data) }
        val body = 0x60
        var offset = 0x50 + 128 * files.size + 4
        val image = ByteBuffer.allocate(body + offset + zips.sumOf { it.size + 4 }).order(ByteOrder.LITTLE_ENDIAN)
        image.put(LongcheerPackage.MAGIC).putInt(0x54, body)
        files.forEachIndexed { i, (path, _) ->
            val record = body + 0x50 + 128 * i
            image.putInt(record + 4, offset).putInt(record + 8, zips[i].size)
            image.position(record + 12)
            image.put(path.toByteArray())
            image.position(body + offset)
            image.put(zips[i])
            offset += zips[i].size + 4
        }
        val file = File.createTempFile("ota", ".bin").apply { writeBytes(image.array()); deleteOnExit() }
        OtaPackage.open(file).use { ota ->
            assertEquals(files.map { it.first }, ota.names)
            for ((path, data) in files) {
                assertEquals(data.size.toLong(), ota.size(path))
                assertContentEquals(data, ota.open(path).use { it.readBytes() })
            }
        }
    }

    @Test
    fun emmcPartitionsAreAlignedAndDisjoint() {
        val parts = EmmcImage.layout { 1_500_000 }
        parts.zipWithNext { a, b -> assertEquals(a.offset + a.size, b.offset) }
        assertTrue(parts.all { it.offset % (1 shl 20) == 0L })
        assertEquals(listOf("nv", "data", "userlog"), parts.filter { it.source == null }.map { it.name })
    }

    /**
     * Builds real packs from build/firmware, for booting them in a desktop QEMU:
     * BAND_PACKS=/output/dir ./gradlew :app:testDebugUnitTest --tests '*buildsRealPacks*'
     */
    @Test
    fun buildsRealPacks() {
        val output = System.getenv("BAND_PACKS") ?: return
        // The other models draw a watch face with Android's Canvas, which a JVM test lacks.
        for (model in BandModel.entries.filter { FaceRom.faceId(it) == null }) {
            val firmware = File("../build/firmware/${model.id}.bin")
            if (!firmware.exists()) continue
            for (bluetooth in listOf(false, true)) {
                val folder = File(output, model.id + if (bluetooth) "-bt" else "")
                RuntimePack.buildFromZip(model, bluetooth, firmware, folder, {}, { false })
                for (name in model.coreImages + model.storageImages) assertTrue(File(folder, name).exists(), name)
            }
        }
    }

    /**
     * Builds a pack with an imported face file:
     * BAND_PACKS=/out BAND_FACE_MODEL=o66 BAND_FACE_FILE=face.bin ./gradlew :app:testDebugUnitTest --tests '*buildsPackWithImportedFace*'
     */
    @Test
    fun buildsPackWithImportedFace() {
        val output = System.getenv("BAND_PACKS") ?: return
        val model = BandModel.fromId(System.getenv("BAND_FACE_MODEL")) ?: return
        val facePath = System.getenv("BAND_FACE_FILE") ?: return
        val firmware = File("../build/firmware/${model.id}.bin")
        if (!firmware.exists()) return
        val faceId = assertNotNull(FaceRom.faceId(model))
        val face = File(facePath).readBytes()
        assertEquals(FaceRom.faceVersion(model), FaceRom.validate(face, faceId))
        val folder = File(output, model.id + "-imported")
        RuntimePack.buildFromZip(model, false, firmware, folder, {}, { false },
            customFace = face, faceKey = "test")
        assertTrue(File(folder, "nand.img").exists())
        assertTrue(File(folder, "pack.version").readText().trim().endsWith("-face-test"))
    }

    @Test
    fun extendsThePmuWaitOnce() {
        val code = byteArrayOf(0x00, 0x23, 0x2d, 0xe9.toByte(), 0xf0.toByte(), 0x41, 0x04, 0x46, 0x0d, 0x46, 0x05, 0x27, 0x92.toByte(), 0xb0.toByte())
        val image = ByteArray(40).also { code.copyInto(it, 8) }
        assertTrue(EmmcImage.extendPmuWait(image))
        assertEquals(0xFF.toByte(), image[18])
        assertTrue(!EmmcImage.extendPmuWait(image))
    }
}
