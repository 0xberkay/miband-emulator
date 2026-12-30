package com.zbd.bandemu

import android.content.Context
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URL
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.DigestInputStream
import java.security.MessageDigest
import java.util.zip.GZIPInputStream

/**
 * Downloads a model's stock OTA package from the public firmware archive and
 * builds the runtime images (AP firmware, NOR identity, NAND prefix) on the
 * device. No firmware is bundled in the APK.
 */
object RuntimePack {
    const val FORMAT = 4

    private const val PAGE = 2048
    private const val OOB = 64
    private const val PPB = 64
    private const val PAGE_BYTES = PAGE + OOB
    private const val FLASH_SIZE = 0x1000000
    private const val EMMC_NOR_SIZE = 0x2000000
    private const val SENSOR_NOR_SIZE = 0x800000

    private const val YAFFS_TAGS = 16
    private const val YAFFS_DATA = PAGE - YAFFS_TAGS
    private const val YAFFS_FIRST_SEQ = 0x1001
    private const val YAFFS_FIRST_OBJ = 257
    private const val YAFFS_ROOT = 1
    private const val YAFFS_TYPE_FILE = 1
    private const val YAFFS_TYPE_DIRECTORY = 3
    private const val YAFFS_EXTRA_HEADER = 0x80000000.toInt()
    private const val YAFFS_TYPE_SHIFT = 28
    private const val YAFFS_FILE_MODE = 420 // 0644
    private const val YAFFS_DIRECTORY_MODE = 16877 // directory, 0755
    private const val YAFFS_TIME = 946684800

    private const val UNQLITE_PAGE = 4096
    private const val PERSIST_DB_SIZE = UNQLITE_PAGE * 3
    private const val FACTORY_KEY = "0123456789ABCDEF"
    private const val PREBOUND_KEY = "0123456789abcdef0123456789abcdef"
    private const val PREBOUND_MAC = "010000eeffc0" // reversed C0:FF:EE:00:00:01
    private const val PREBOUND_USER = "31303030303030303031" // hex("1000000001")

    fun stamp(model: BandModel, faceKey: String = "zbd"): String {
        val face = if (faceKey == "zbd") "" else "-face-$faceKey"
        return "${model.id}-${model.firmware}-f$FORMAT" + (if (model.nand == "emmc") "-cp2" else "") + face
    }

    fun isReady(context: Context, model: BandModel, bluetooth: Boolean): Boolean =
        isReady(context, model, bluetooth, WatchFace.key(context, model))

    fun isReady(context: Context, model: BandModel, bluetooth: Boolean, faceKey: String): Boolean {
        val folder = model.runtimeDir(context, bluetooth)
        val stampFile = File(folder, "pack.version")
        if (!stampFile.exists() || stampFile.readText().trim() != stamp(model, faceKey)) return false
        return (model.coreImages + model.storageImages + "vela_ap.bin").all { File(folder, it).exists() }
    }

    fun ensure(
        context: Context,
        model: BandModel,
        bluetooth: Boolean,
        folder: File,
        onDownload: (Long, Long) -> Unit,
        onPack: (Int) -> Unit,
        isCancelled: () -> Boolean,
    ) {
        folder.mkdirs()
        if (isReady(context, model, bluetooth)) {
            onPack(100)
            return
        }
        check(folder.usableSpace > model.storageMb * (1L shl 20)) {
            context.getString(R.string.storage_needed, model.storageMb)
        }
        val zip = ensureFirmware(context, model, onDownload, isCancelled)
        checkCancelled(isCancelled)
        onPack(5)
        buildFromZip(model, bluetooth, zip, folder, onPack, isCancelled,
            customFace = WatchFace.bytes(context, model), faceKey = WatchFace.key(context, model))
    }

    /** Builds the pack images from an already verified OTA package. */
    fun buildFromZip(
        model: BandModel,
        bluetooth: Boolean,
        zip: File,
        folder: File,
        onPack: (Int) -> Unit,
        isCancelled: () -> Boolean,
        customFace: ByteArray? = null,
        faceKey: String = if (customFace == null) "zbd" else "custom",
    ) {
        folder.mkdirs()
        File(folder, "pack.version").delete()
        OtaPackage.open(zip).use { ota ->
            for (name in listOf("vela_ap.bin") + model.coreImages) {
                val source = ota.names.firstOrNull { it.substringAfterLast('/') == name }
                    ?: error("${model.id}: firmware package has no $name")
                writeAtomically(File(folder, name)) { _, out ->
                    ota.open(source).use { input -> copyStream(input, out, isCancelled) }
                }
            }
            onPack(20)
            writeAtomically(File(folder, "nor.img")) { tmp, out ->
                writeNor(model, out, tmp)
            }
            onPack(35)
            if (model.nand == "emmc") {
                writeAtomically(File(folder, "sensor-nor.img")) { tmp, out ->
                    writeSensorNor(model, out, tmp)
                }
                EmmcImage.write(ota, File(folder, "emmc.img"), { onPack(35 + it * 60 / 100) }) {
                    checkCancelled(isCancelled)
                }
            } else {
                writeAtomically(File(folder, "nand.img")) { _, out ->
                    val nand = NandWriter(out)
                    when (model.nand) {
                        "resource" -> writeResourceNand((ota as ZipPackage), model, nand, isCancelled, customFace)
                        "system" -> writeSystemNand((ota as ZipPackage), model, nand, isCancelled, onPack, customFace)
                        "tree" -> writeTreeNand(ota, nand, isCancelled, onPack)
                        else -> error("${model.id}: unknown storage layout ${model.nand}")
                    }
                    // Every profile ships prebound so the band boots straight to its watch face.
                    val dataPage = model.dataFirstPage
                    if (dataPage != null) {
                        nand.startPartition(dataPage.toLong()) { checkCancelled(isCancelled) }
                        nand.file(YAFFS_ROOT, "persist.db", PERSIST_DB_SIZE.toLong(),
                            preboundPersistDb(model).inputStream())
                    }
                }
            }
            onPack(100)
        }
        File(folder, "pack.version").writeText(stamp(model, faceKey) + "\n")
    }

    private fun checkCancelled(isCancelled: () -> Boolean) {
        if (isCancelled()) throw IllegalStateException("closed")
    }

    // ---- download ---------------------------------------------------------

    private fun ensureFirmware(
        context: Context,
        model: BandModel,
        onProgress: (Long, Long) -> Unit,
        isCancelled: () -> Boolean,
    ): File {
        val dir = File(context.cacheDir, "firmware").apply { mkdirs() }
        val target = File(dir, "${model.id}.bin")
        if (target.exists() && sha256(target) == model.firmwareSha256.lowercase()) {
            onProgress(target.length(), target.length())
            return target
        }
        target.delete()
        val part = File(dir, "${model.id}.part")
        part.delete()
        var digest = MessageDigest.getInstance("SHA-256")
        try {
            val conn = (URL(model.firmwareUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 30_000
                readTimeout = 60_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "miband-emulator")
                setRequestProperty("Accept-Encoding", "identity")
            }
            try {
                val code = conn.responseCode
                if (code !in 200..299) error("Firmware download failed: HTTP $code")
                val total = conn.contentLengthLong.coerceAtLeast(0)
                var done = 0L
                var lastPercent = -1
                var lastReport = 0L
                conn.inputStream.use { input ->
                    FileOutputStream(part).use { out ->
                        val buf = ByteArray(256 * 1024)
                        while (true) {
                            checkCancelled(isCancelled)
                            val n = input.read(buf)
                            if (n < 0) break
                            out.write(buf, 0, n)
                            digest.update(buf, 0, n)
                            done += n
                            val now = System.currentTimeMillis()
                            val pct = if (total > 0) (done * 100 / total).toInt() else -1
                            if (pct != lastPercent || now - lastReport > 500) {
                                lastPercent = pct
                                lastReport = now
                                onProgress(done, total)
                            }
                        }
                    }
                }
                onProgress(done, total)
            } finally {
                conn.disconnect()
            }
            val got = digest.digest().joinToString("") { "%02x".format(it) }
            if (got != model.firmwareSha256.lowercase()) {
                part.delete()
                error("${model.id}: firmware SHA-256 mismatch")
            }
            if (target.exists()) target.delete()
            check(part.renameTo(target)) { "Cannot store ${model.id} firmware" }
            return target
        } catch (e: Exception) {
            part.delete()
            throw e
        }
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buf = ByteArray(256 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                digest.update(buf, 0, n)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    // ---- helpers ----------------------------------------------------------

    private fun writeAtomically(target: File, write: (File, BufferedOutputStream) -> Unit) {
        val tmp = File(target.parentFile, target.name + ".tmp")
        tmp.delete()
        try {
            BufferedOutputStream(FileOutputStream(tmp), 1 shl 20).use { out ->
                write(tmp, out)
                out.flush()
            }
            if (target.exists()) target.delete()
            check(tmp.renameTo(target)) { "Cannot store ${target.name}" }
        } catch (e: Exception) {
            tmp.delete()
            throw e
        }
    }

    private fun copyStream(input: InputStream, out: java.io.OutputStream, isCancelled: () -> Boolean) {
        val buf = ByteArray(1 shl 20)
        while (true) {
            checkCancelled(isCancelled)
            val n = input.read(buf)
            if (n < 0) break
            out.write(buf, 0, n)
        }
    }

    // ---- NOR --------------------------------------------------------------

    private fun writeNor(model: BandModel, out: BufferedOutputStream, target: File) {
        writeErased(out, if (model.nand == "emmc") EMMC_NOR_SIZE else FLASH_SIZE)
        RandomAccessFile(target, "rw").use { raf ->
            when (model.factory) {
                "sensor" -> Unit // the identity lives in the sensor hub's own NOR
                "flash1k" -> {
                    raf.seek(model.norOffset.toLong())
                    raf.write(flash1kRecord(model))
                }
                "record256" -> {
                    raf.seek(model.norOffset.toLong())
                    raf.write(record256(model))
                }
                "raw" -> {
                    raf.seek(model.norOffset.toLong())
                    raf.write(rawFactoryRecord(model))
                }
                "littlefs" -> {
                    val factory = FactorySeeds.get(model.id, "factory")
                        ?: error("${model.id}: missing factory seed")
                    raf.seek(model.norOffset.toLong())
                    raf.write(factory)
                    model.appNvOffset?.let { offset ->
                        val nv = FactorySeeds.get(model.id, "nv")
                            ?: error("${model.id}: missing nv seed")
                        raf.seek(offset.toLong())
                        raf.write(nv)
                    }
                }
                else -> error("${model.id}: unknown factory layout ${model.factory}")
            }
        }
    }

    private fun writeErased(out: BufferedOutputStream, size: Int) {
        val ff = ByteArray(1 shl 20) { 0xFF.toByte() }
        repeat(size / ff.size) { out.write(ff) }
        out.flush()
    }

    private fun writeSensorNor(model: BandModel, out: BufferedOutputStream, target: File) {
        writeErased(out, SENSOR_NOR_SIZE)
        val misc = FactorySeeds.get(model.id, "factory")
            ?: error("${model.id}: missing factory seed")
        RandomAccessFile(target, "rw").use { raf ->
            raf.seek(model.norOffset.toLong())
            raf.write(misc)
        }
    }

    /** Band 9 Pro: 1 KiB record with a valid flag, NUL-padded strings and a CRC-16 low byte. */
    private fun flash1kRecord(model: BandModel): ByteArray {
        val record = ByteArray(1024)
        record[0] = 0xA5.toByte()
        fun put(offset: Int, value: String) = value.toByteArray(Charsets.US_ASCII).copyInto(record, offset)
        put(0x09, "QEMU09PRO00001") // FSN
        put(0x39, model.mac.replace(":", ""))
        put(0x69, model.psn)
        put(0xC1, model.did)
        put(0xD2, FACTORY_KEY)
        var crc = 0
        for (i in 0 until 0x3FE) {
            crc = crc xor ((record[i].toInt() and 0xFF) shl 8)
            repeat(8) { crc = (if (crc and 0x8000 != 0) (crc shl 1) xor 0x1021 else crc shl 1) and 0xFFFF }
        }
        record[0x3FE] = crc.toByte()
        return record
    }

    /** REDMI Watch: 256-byte record, layout from qemu-miwear's emu/mknor.py. */
    private fun record256(model: BandModel): ByteArray {
        val record = ByteArray(256)
        fun put(offset: Int, value: String) = value.toByteArray(Charsets.US_ASCII).copyInto(record, offset)
        model.mac.split(':').forEachIndexed { i, byte -> record[8 + i] = byte.toInt(16).toByte() }
        ByteBuffer.wrap(record).putLong(14, model.did.toLong())
        put(22, FACTORY_KEY)
        put(39, model.psn)
        put(63, "QEMU1502P00001") // FSN
        put(77, if (model == BandModel.WATCH7) "M2611W1" else "M2509W1")
        return record
    }

    private fun rawFactoryRecord(model: BandModel): ByteArray {
        val record = ByteArray(8192) { 0xFF.toByte() }
        val raw = ByteArray(1292) { 0xFF.toByte() }
        fun put(offset: Int, length: Int, value: ByteArray) {
            System.arraycopy(value, 0, raw, offset, minOf(length, value.size))
            for (i in value.size until length) raw[offset + i] = 0
        }
        put(0x8A, 6, model.mac.split(':').map { it.toInt(16).toByte() }.toByteArray())
        put(0x92, 9, model.did.toByteArray(Charsets.US_ASCII))
        put(0x14F, 24, model.psn.toByteArray(Charsets.US_ASCII))
        raw[0] = 0x55
        raw[1] = 0x9A.toByte()
        val crc = crcZeroInit(raw.copyOfRange(12, 1291))
        ByteBuffer.wrap(raw, 4, 4).order(ByteOrder.LITTLE_ENDIAN).putInt(crc)
        System.arraycopy(raw, 0, record, 0, raw.size)
        return record
    }

    private fun crcZeroInit(data: ByteArray): Int {
        var crc = 0
        for (b in data) {
            crc = crc xor (b.toInt() and 0xFF)
            repeat(8) {
                crc = if (crc and 1 != 0) (crc ushr 1) xor 0xEDB88320.toInt() else crc ushr 1
            }
        }
        return crc
    }

    // ---- NAND: resource partition (p67/q66/p65/q65) ----------------------

    private fun writeResourceNand(
        ota: ZipPackage,
        model: BandModel,
        nand: NandWriter,
        isCancelled: () -> Boolean,
        customFace: ByteArray?,
    ) {
        val name = model.resourceName ?: error("${model.id}: resource name missing")
        val entry = ota.entry(name)
        val faceId = FaceRom.faceId(model)
        val source = if (faceId == null) {
            ota.open(name)
        } else {
            FaceRom.openPatched(ota.zip, entry, faceId) { version ->
                faceBytes(model, faceId, customFace, version)
            }
        }
        source.use { nand.raw(it) { checkCancelled(isCancelled) } }
    }

    private fun faceBytes(model: BandModel, faceId: ByteArray, customFace: ByteArray?, version: Int): ByteArray {
        if (customFace != null) {
            val faceVersion = FaceRom.validate(customFace, faceId)
            require(faceVersion == version) {
                "Watch face version 0x${faceVersion.toUInt().toString(16)} does not match the firmware " +
                    "(0x${version.toUInt().toString(16)})"
            }
            return FaceRom.retarget(customFace, faceId)
        }
        return FaceArt.buildFace(model, version)
    }

    /** Extracts main_res location_path values from an OTA ota.json document. */
    internal fun mainResPaths(json: String): List<String> {
        val result = mutableListOf<String>()
        val sectionRe = Regex("\\{[^{}]*\\}")
        val typeRe = Regex("\"section_type\"\\s*:\\s*\"([^\"]+)\"")
        val pathRe = Regex("\"location_path\"\\s*:\\s*\"([^\"]+)\"")
        for (m in sectionRe.findAll(json)) {
            val block = m.value
            if (typeRe.find(block)?.groupValues?.get(1) != "main_res") continue
            pathRe.find(block)?.groupValues?.get(1)?.let { result += it }
        }
        return result
    }

    // ---- NAND: YAFFS2 /system (o66/n66 from a zip, n67 from its container) ----

    private fun writeSystemNand(
        ota: ZipPackage,
        model: BandModel,
        nand: NandWriter,
        isCancelled: () -> Boolean,
        onPack: (Int) -> Unit,
        customFace: ByteArray?,
    ) {
        val json = ota.open("ota.json").bufferedReader().use { it.readText() }
        val names = mainResPaths(json).filter { it in ota.names }
        if (names.isEmpty()) error("${model.id}: ota.json has no main_res files")
        for ((i, name) in names.withIndex()) {
            checkCancelled(isCancelled)
            val faceId = FaceRom.faceId(model)
            val stream = if (name == "watchface.bin" && faceId != null) {
                FaceRom.openPatched(ota.zip, ota.entry(name), faceId) { version ->
                    faceBytes(model, faceId, customFace, version)
                }
            } else {
                ota.open(name)
            }
            stream.use { nand.file(YAFFS_ROOT, name, ota.size(name), it) { checkCancelled(isCancelled) } }
            onPack(35 + (i + 1) * 60 / names.size)
        }
    }

    private fun writeTreeNand(
        ota: OtaPackage,
        nand: NandWriter,
        isCancelled: () -> Boolean,
        onPack: (Int) -> Unit,
    ) {
        val prefix = "/system/"
        val names = ota.names.filter { it.startsWith(prefix) }
        val directories = hashMapOf("" to YAFFS_ROOT)
        fun directory(path: String): Int = directories[path] ?: run {
            val parent = directory(path.substringBeforeLast('/', ""))
            nand.directory(parent, path.substringAfterLast('/')).also { directories[path] = it }
        }
        for ((i, name) in names.withIndex()) {
            checkCancelled(isCancelled)
            val path = name.removePrefix(prefix)
            val parent = directory(path.substringBeforeLast('/', ""))
            ota.open(name).use { nand.file(parent, path.substringAfterLast('/'), ota.size(name), it) }
            onPack(35 + (i + 1) * 60 / names.size)
        }
    }

    /** Appends partitions to a page-major NAND image: 2048 data bytes, then 64 erased spare bytes. */
    private class NandWriter(private val out: java.io.OutputStream) {
        private var page = 0L
        private var partitionStart = 0L
        private var nextObject = YAFFS_FIRST_OBJ

        /** Fills up to [first] with erased pages and starts a new file system there. */
        fun startPartition(first: Long, onProgress: () -> Unit) {
            check(page <= first) { "partition at page $first is already in use" }
            val erased = ByteArray(PAGE_BYTES * 512) { 0xFF.toByte() }
            while (page < first) {
                onProgress()
                val n = minOf(512L, first - page).toInt()
                out.write(erased, 0, n * PAGE_BYTES)
                page += n
            }
            partitionStart = first
            nextObject = YAFFS_FIRST_OBJ
        }

        fun raw(input: InputStream, onProgress: () -> Unit) {
            val data = ByteArray(PAGE_BYTES)
            while (true) {
                onProgress()
                java.util.Arrays.fill(data, 0xFF.toByte())
                val n = fill(input, data, PAGE)
                if (n == 0) break
                out.write(data)
                page++
                if (n < PAGE) break
            }
        }

        fun directory(parent: Int, name: String): Int {
            val oid = nextObject++
            header(oid, YAFFS_TYPE_DIRECTORY, parent, name, 0)
            return oid
        }

        fun file(parent: Int, name: String, size: Long, input: InputStream, onProgress: () -> Unit = {}): Int {
            val oid = nextObject++
            header(oid, YAFFS_TYPE_FILE, parent, name, size)
            val chunk = ByteArray(YAFFS_DATA)
            var cid = 1
            while (true) {
                onProgress()
                val n = fill(input, chunk, YAFFS_DATA)
                if (n == 0) break
                emit(oid, cid++, n, chunk, n)
                if (n < YAFFS_DATA) break
            }
            return oid
        }

        private fun fill(input: InputStream, buffer: ByteArray, length: Int): Int {
            var filled = 0
            while (filled < length) {
                val n = input.read(buffer, filled, length - filled)
                if (n < 0) break
                filled += n
            }
            return filled
        }

        private fun header(oid: Int, type: Int, parent: Int, name: String, size: Long) =
            emit(oid or (type shl YAFFS_TYPE_SHIFT), YAFFS_EXTRA_HEADER or parent, size.toInt(),
                yaffsHeader(type, parent, name, size), YAFFS_DATA)

        private fun emit(oid: Int, cid: Int, bytes: Int, data: ByteArray, length: Int) {
            val image = ByteArray(PAGE_BYTES) { 0xFF.toByte() }
            System.arraycopy(data, 0, image, 0, length)
            ByteBuffer.wrap(image, YAFFS_DATA, YAFFS_TAGS).order(ByteOrder.LITTLE_ENDIAN)
                .putInt(YAFFS_FIRST_SEQ + ((page - partitionStart) / PPB).toInt())
                .putInt(oid).putInt(cid).putInt(bytes)
            out.write(image)
            page++
        }
    }

    private fun yaffsHeader(type: Int, parent: Int, name: String, size: Long): ByteArray {
        val h = ByteArray(YAFFS_DATA) { 0xFF.toByte() }
        val raw = name.toByteArray(Charsets.UTF_8)
        require(raw.size <= 255) { "file name too long: $name" }
        val directory = type == YAFFS_TYPE_DIRECTORY
        val bb = ByteBuffer.wrap(h).order(ByteOrder.LITTLE_ENDIAN)
        bb.putInt(0, type)
        bb.putInt(4, parent)
        System.arraycopy(raw, 0, h, 10, raw.size)
        java.util.Arrays.fill(h, 10 + raw.size, 266, 0)
        var pos = 268
        val mode = if (directory) YAFFS_DIRECTORY_MODE else YAFFS_FILE_MODE
        for (v in intArrayOf(mode, 0, 0, YAFFS_TIME, YAFFS_TIME, YAFFS_TIME)) {
            bb.putInt(pos, v); pos += 4
        }
        // Directories have no size; those fields stay erased.
        if (!directory) {
            bb.putInt(292, size.toInt())
            bb.putInt(496, (size ushr 32).toInt())
        }
        bb.putInt(296, -1)
        pos = 460
        for (v in intArrayOf(0, YAFFS_TIME, 0, YAFFS_TIME, 0, YAFFS_TIME, 0)) {
            bb.putInt(pos, v); pos += 4
        }
        bb.putInt(488, 0)
        bb.putInt(504, 0)
        bb.putInt(508, 0)
        return h
    }

    // ---- prebound /data (UnQLite persist.db) -----------------------------

    private val TUTORIAL_DONE = listOf(
        "persist.system_novice_guidance" to "0",
        "persist.launcher.guide" to "true",
    )

    private fun preboundProps(): List<Pair<String, String>> = listOf(
        "persist.setup_wizard" to "1",
        "persist.miwear_companion_device_type" to "0",
        "persist.miwear_companion_device_mac" to PREBOUND_MAC,
        "persist.miwear_token_key" to PREBOUND_KEY,
        "persist.miwear_beacon_key" to PREBOUND_KEY,
        "persist.miwear_ir_key" to PREBOUND_KEY,
        "persist.miwear_user_id" to PREBOUND_USER,
        "persist.locale" to "en_US",
        "persist.selected_local" to "en_US",
    )

    private fun preboundPersistDb(model: BandModel): ByteArray {
        val db = ByteArray(PERSIST_DB_SIZE)
        val bb = ByteBuffer.wrap(db).order(ByteOrder.BIG_ENDIAN)
        fun putBytes(offset: Int, bytes: ByteArray) {
            for (i in bytes.indices) db[offset + i] = bytes[i]
        }
        // Page 0: UnQLite database header.
        putBytes(0, "unqlite".toByteArray(Charsets.US_ASCII))
        bb.putInt(7, 0xDB7C2712.toInt())
        bb.putInt(11, 0x277F0004)
        bb.putInt(15, 512)
        bb.putInt(19, UNQLITE_PAGE)
        bb.putShort(23, 4)
        putBytes(25, "hash".toByteArray(Charsets.US_ASCII))
        // Page 1: linear-hash header, bucket 0 -> page 2.
        val p1 = UNQLITE_PAGE
        bb.putInt(p1, 0xFA782DCB.toInt())
        bb.putInt(p1 + 4, unqliteDjb2("chm@symisc".toByteArray(Charsets.US_ASCII)))
        bb.putLong(p1 + 24, 1)
        bb.putInt(p1 + 40, 1)
        bb.putLong(p1 + 44, 0)
        bb.putLong(p1 + 52, 2)
        // Page 2: prebound records (defaults of a fresh boot plus bind state).
        val records = listOf(
            "persist.bluetooth.log.changed" to "0",
            "persist.dnd_rule.timer_rule.id" to "1",
            "persist.dnd_rule.fast_rule.id" to "2",
            "persist.dnd_rule.sleep_rule.id" to "3",
            "persist.dnd_rule.snap_rule.id" to "4",
            "persist.reply_sms" to "true",
            "persist.replace_widget" to "true",
            "persist.vibration_disable" to "false",
            "persist.downkey.pkgname" to "com.xiaomi.miwear.sports",
            "persist.screen.touch_double_click" to "1",
        ) + preboundProps() + if (model.skipTutorial) TUTORIAL_DONE else emptyList()
        val p2 = 2 * UNQLITE_PAGE
        var pos = 12
        var head = 0
        for ((key, value) in records) {
            val kb = key.toByteArray(Charsets.UTF_8) + 0
            val vb = value.toByteArray(Charsets.UTF_8) + 0
            val cellOff = pos
            bb.putInt(p2 + pos, unqliteDjb2(kb))
            bb.putInt(p2 + pos + 4, kb.size)
            bb.putLong(p2 + pos + 8, vb.size.toLong())
            bb.putShort(p2 + pos + 16, head.toShort())
            bb.putLong(p2 + pos + 18, 0L)
            pos += 26
            putBytes(p2 + pos, kb); pos += kb.size
            putBytes(p2 + pos, vb); pos += vb.size
            head = cellOff
        }
        bb.putShort(p2 + pos, 0)
        bb.putShort(p2 + pos + 2, (UNQLITE_PAGE - pos).toShort())
        bb.putShort(p2, head.toShort())
        bb.putShort(p2 + 2, pos.toShort())
        return db
    }

    private fun unqliteDjb2(data: ByteArray): Int {
        var h = 5381
        for (b in data) h = (h * 33) + (b.toInt() and 0xFF)
        return h
    }
}
