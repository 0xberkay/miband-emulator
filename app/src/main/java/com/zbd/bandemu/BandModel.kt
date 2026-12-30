package com.zbd.bandemu

import android.content.Context
import java.io.File

/** One emulated Xiaomi Smart Band model. Board profiles mirror qemu-miwear. */
enum class BandModel(
    val id: String,
    val board: String,
    val width: Int,
    val height: Int,
    /** Corner radius as a fraction of the rendered screen width. */
    val cornerFraction: Float,
    val accent: Int,
    val nameRes: Int,
    val descriptionRes: Int,
    val firmware: String,
    /** Identity written into the factory record of the runtime NOR image. */
    val mac: String,
    val did: String,
    val psn: String,
) {
    BAND10(
        id = "o66",
        board = "o66",
        width = 212,
        height = 520,
        cornerFraction = 0.5f,
        accent = 0xFFFF9F0A.toInt(),
        nameRes = R.string.model_band10,
        descriptionRes = R.string.model_band10_desc,
        firmware = "3.1.33",
        mac = "02:00:00:10:00:00",
        did = "150300010",
        psn = "QEMU10BAND000001",
    ),
    BAND10PRO(
        id = "p67",
        board = "p67",
        width = 336,
        height = 480,
        cornerFraction = 48f / 336f,
        accent = 0xFF7B8CFF.toInt(),
        nameRes = R.string.model_band10pro,
        descriptionRes = R.string.model_band10pro_desc,
        firmware = "3.101.043",
        mac = "02:00:00:10:00:01",
        did = "1000000010",
        psn = "QEMU10P00000001",
    ),
    BAND11(
        id = "q66",
        board = "q66",
        width = 212,
        height = 520,
        cornerFraction = 0.5f,
        accent = 0xFF5AC8FA.toInt(),
        nameRes = R.string.model_band11,
        descriptionRes = R.string.model_band11_desc,
        firmware = "4.100.139",
        mac = "02:00:00:11:00:01",
        did = "1000000011",
        psn = "QEMU11NFC000001",
    );

    val assetDir: String get() = "band/$id"

    fun runtimeDir(context: Context): File = File(context.noBackupFilesDir, "band-$id")

    /** True when both the QEMU core and this model's staged runtime pack exist. */
    fun available(context: Context): Boolean {
        if (!File(context.applicationInfo.nativeLibraryDir, "libbandqemu.so").canExecute()) return false
        return try {
            context.assets.open("$assetDir/vela_ap.bin").close()
            context.assets.open("$assetDir/nor.img").close()
            context.assets.open("$assetDir/nand_prefix.img").close()
            true
        } catch (_: Exception) {
            false
        }
    }

    companion object {
        fun fromId(id: String?): BandModel? = entries.firstOrNull { it.id == id }
    }
}
