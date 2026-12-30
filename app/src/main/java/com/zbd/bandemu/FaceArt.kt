package com.zbd.bandemu

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import java.io.ByteArrayOutputStream

/**
 * Builds the native ZBD watch face (same binary layout as tools/zbd_face.py)
 * with Android's Canvas so the on-device pack builder can embed it.
 */
object FaceArt {
    private const val MINT = 0xFF54FFBD.toInt()
    private const val WHITE = 0xFFF3F8FF.toInt()

    private data class Spec(val previewWidth: Int, val previewHeight: Int)

    private fun spec(model: BandModel): Spec = when (model.id) {
        "o66" -> Spec(134, 328)
        "n66" -> Spec(110, 280)
        "p67" -> Spec(336, 480)
        "q66" -> Spec(212, 520)
        else -> error("${model.id}: no watch face spec")
    }

    fun buildFace(model: BandModel, version: Int): ByteArray {
        val width = model.width
        val height = model.height
        val preview = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        preview.eraseColor(Color.BLACK)
        val previewCanvas = Canvas(preview)
        val sections = Array(10) { mutableListOf<ByteArray>() }

        fun place(kind: Int, index: Int, x: Int, y: Int) {
            val out = ByteArrayOutputStream(16)
            out.le32((kind shl 24) or index)
            out.le16(x and 0xFFFF)
            out.le16(y and 0xFFFF)
            repeat(8) { out.write(0) }
            sections[0] += out.toByteArray()
        }

        fun graphic(image: Bitmap, y: Int) {
            val x = (width - image.width) / 2
            place(2, sections[2].size, x, y)
            sections[2] += imageBlock(listOf(image))
            previewCanvas.drawBitmap(image, x.toFloat(), y.toFloat(), null)
        }

        fun digits(w: Int, h: Int, color: Int): Pair<Int, List<Bitmap>> {
            val cells = (0..9).map { lettering(it.toString(), w, h, color) }
            sections[3] += imageBlock(cells)
            return (sections[3].size - 1) to cells
        }

        fun number(source: Int, glyphs: Pair<Int, List<Bitmap>>, x0: Int, y: Int, sample: String) {
            val (index, cells) = glyphs
            place(7, sections[7].size, x0, y)
            val out = ByteArrayOutputStream(20)
            out.le16(source)
            out.write(2)
            out.write(0x15)
            repeat(4) { out.write(0) }
            out.le32((3 shl 24) or index)
            repeat(8) { out.write(0) }
            sections[7] += out.toByteArray()
            var x = x0
            for (ch in sample) {
                val cell = cells[ch - '0']
                previewCanvas.drawBitmap(cell, x.toFloat(), y.toFloat(), null)
                x += cell.width
            }
        }

        val compact = model.id == "n66"
        val pro = !compact && width > 212
        val w = when {
            compact -> 56
            pro -> 104
            else -> 79
        }
        val h = when {
            compact -> 78
            pro -> 116
            else -> 110
        }
        val top = if (pro) 105 else 126
        graphic(lettering("ZBD", 108, 34, MINT), top - 66)
        number(0x1108, digits(w, h, WHITE), width / 2 - w, top, "10")
        number(0x1110, digits(w, h, MINT), width / 2 - w, top + h + 16, "08")
        val dateY = top + 2 * h + 52
        val small = digits(21, 28, WHITE)
        number(0x1218, small, width / 2 - 52, dateY, "24")
        val dot = Bitmap.createBitmap(6, 6, Bitmap.Config.ARGB_8888).apply { eraseColor(MINT) }
        graphic(dot, dateY + 21)
        number(0x1210, small, width / 2 + 10, dateY, "12")

        val headerSize = 0xA8 + 0x58
        val header = ByteArray(headerSize)
        putLE32(header, 0, 0x1234A55A)
        putLE32(header, 4, version)
        putLE32(header, 0x10, 0x800)
        putLE16(header, 0x1C, 1)
        checkNotNull(FaceRom.faceId(model)).copyInto(header, 0x28)
        "ZBD".toByteArray(Charsets.US_ASCII).copyInto(header, 0x68)

        val totalItems = sections.sumOf { it.size }
        val defs = ByteArrayOutputStream()
        var defOffsetBase = headerSize
        var dataOffset = headerSize + 16 * totalItems
        for (kind in 0..9) {
            putLE32(header, 0xB0 + kind * 8, sections[kind].size)
            putLE32(header, 0xB0 + kind * 8 + 4, defOffsetBase)
            for ((index, item) in sections[kind].withIndex()) {
                defs.le32((kind shl 24) or index)
                repeat(4) { defs.write(0) }
                defs.le32(dataOffset)
                defs.le32(item.size)
                dataOffset += item.size
            }
            defOffsetBase += 16 * sections[kind].size
        }
        val body = ByteArrayOutputStream()
        for (kind in 0..9) for (item in sections[kind]) body.write(item)
        val prePreview = headerSize + defs.size() + body.size()
        putLE32(header, 0x20, prePreview)
        putLE32(header, 0xAC, prePreview)

        val out = ByteArrayOutputStream(prePreview + 1024)
        out.write(header)
        out.write(defs.toByteArray())
        out.write(body.toByteArray())
        val size = spec(model)
        val scaled = if (preview.width == size.previewWidth && preview.height == size.previewHeight) {
            preview
        } else {
            Bitmap.createScaledBitmap(preview, size.previewWidth, size.previewHeight, true)
        }
        out.write(imageBlock(listOf(scaled)))
        return out.toByteArray()
    }

    private fun lettering(text: String, width: Int, height: Int, color: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.BLACK)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            textSize = 100f
        }
        val bounds = Rect()
        paint.getTextBounds(text, 0, text.length, bounds)
        val textW = maxOf(1, bounds.width()).toFloat()
        val textH = maxOf(1, bounds.height()).toFloat()
        val scale = minOf(width * 0.94f / textW, height * 0.86f / textH)
        paint.textSize = 100f * scale
        val fm = paint.fontMetrics
        val baseline = height / 2f - (fm.ascent + fm.descent) / 2f
        canvas.drawText(text, width / 2f, baseline, paint)
        return bitmap
    }

    private fun imageBlock(frames: List<Bitmap>): ByteArray {
        val w = frames[0].width
        val h = frames[0].height
        val pixelBytes = frames.size * w * h * 4
        val out = ByteArrayOutputStream(12 + pixelBytes)
        out.write(0)
        out.write(frames.size)
        out.write(0)
        out.write(0)
        out.le16(w)
        out.le16(h)
        out.le32(pixelBytes)
        val pixels = IntArray(w * h)
        val row = ByteArray(w * h * 4)
        for (frame in frames) {
            frame.getPixels(pixels, 0, w, 0, 0, w, h)
            var pos = 0
            for (p in pixels) {
                row[pos++] = (p and 0xFF).toByte()
                row[pos++] = ((p ushr 8) and 0xFF).toByte()
                row[pos++] = ((p ushr 16) and 0xFF).toByte()
                row[pos++] = ((p ushr 24) and 0xFF).toByte()
            }
            out.write(row)
        }
        return out.toByteArray()
    }

    private fun ByteArrayOutputStream.le16(v: Int) {
        write(v and 0xFF)
        write((v ushr 8) and 0xFF)
    }

    private fun ByteArrayOutputStream.le32(v: Int) {
        write(v and 0xFF)
        write((v ushr 8) and 0xFF)
        write((v ushr 16) and 0xFF)
        write((v ushr 24) and 0xFF)
    }

    private fun putLE16(b: ByteArray, off: Int, v: Int) {
        b[off] = (v and 0xFF).toByte()
        b[off + 1] = ((v ushr 8) and 0xFF).toByte()
    }

    private fun putLE32(b: ByteArray, off: Int, v: Int) {
        b[off] = (v and 0xFF).toByte()
        b[off + 1] = ((v ushr 8) and 0xFF).toByte()
        b[off + 2] = ((v ushr 16) and 0xFF).toByte()
        b[off + 3] = ((v ushr 24) and 0xFF).toByte()
    }
}
