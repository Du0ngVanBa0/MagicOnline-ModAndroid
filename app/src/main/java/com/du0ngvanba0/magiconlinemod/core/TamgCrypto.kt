package com.du0ngvanba0.magiconlinemod.core

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import java.io.ByteArrayOutputStream
import java.security.MessageDigest

object TamgCrypto {
    private val HEADER = "tamgtaihai".toByteArray(Charsets.US_ASCII)
    private val XOR_KEY = "emagv5 play ol i".toByteArray(Charsets.US_ASCII)

    fun isTamgEncrypted(data: ByteArray?): Boolean {
        if (data == null || data.size <= HEADER.size) return false
        for (i in HEADER.indices) {
            if (data[i] != HEADER[i]) return false
        }
        return true
    }

    fun decodeAssetBytes(raw: ByteArray): ByteArray {
        if (!isTamgEncrypted(raw)) return raw
        val len = raw.size - HEADER.size
        val out = ByteArray(len)
        val klen = XOR_KEY.size
        for (i in 0 until len) {
            out[i] = (raw[HEADER.size + i].toInt() xor XOR_KEY[i % klen].toInt()).toByte()
        }
        return out
    }

    fun decodeBitmap(raw: ByteArray?, maxSampleDim: Int = 0): Bitmap? {
        if (raw == null || raw.size < 8) return null
        val decoded = decodeAssetBytes(raw)
        return try {
            if (maxSampleDim > 0) {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(decoded, 0, decoded.size, bounds)
                var sample = 1
                while (bounds.outWidth / sample > maxSampleDim * 2 || bounds.outHeight / sample > maxSampleDim * 2) {
                    sample *= 2
                }
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                BitmapFactory.decodeByteArray(decoded, 0, decoded.size, opts)
            } else {
                val opts = BitmapFactory.Options().apply {
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                BitmapFactory.decodeByteArray(decoded, 0, decoded.size, opts)
            }
        } catch (_: Throwable) {
            null
        }
    }

    fun md5Hex(text: String): String {
        val md = MessageDigest.getInstance("MD5")
        val digest = md.digest(text.toByteArray(Charsets.UTF_8))
        val sb = StringBuilder(32)
        for (b in digest) {
            sb.append(String.format("%02x", b.toInt() and 0xff))
        }
        return sb.toString()
    }

    fun removeOuterBlackBackground(source: Bitmap, threshold: Int = 20): Bitmap {
        val w = source.width
        val h = source.height
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        Canvas(bmp).drawBitmap(source, 0f, 0f, null)

        val pixels = IntArray(w * h)
        bmp.getPixels(pixels, 0, w, 0, 0, w, h)

        val visited = BooleanArray(w * h)
        val queue = IntArray(w * h)
        var head = 0
        var tail = 0

        fun tryEnqueue(px: Int, py: Int) {
            val idx = py * w + px
            if (visited[idx]) return
            val c = pixels[idx]
            val a = (c ushr 24) and 0xff
            val r = (c ushr 16) and 0xff
            val g = (c ushr 8) and 0xff
            val b = c and 0xff
            if (a == 0 || (r <= threshold && g <= threshold && b <= threshold)) {
                visited[idx] = true
                queue[tail++] = idx
            }
        }

        for (x in 0 until w) {
            tryEnqueue(x, 0)
            if (h > 1) tryEnqueue(x, h - 1)
        }
        for (y in 0 until h) {
            tryEnqueue(0, y)
            if (w > 1) tryEnqueue(w - 1, y)
        }

        while (head < tail) {
            val cur = queue[head++]
            pixels[cur] = Color.TRANSPARENT
            val cx = cur % w
            val cy = cur / w
            if (cx > 0) tryEnqueue(cx - 1, cy)
            if (cx + 1 < w) tryEnqueue(cx + 1, cy)
            if (cy > 0) tryEnqueue(cx, cy - 1)
            if (cy + 1 < h) tryEnqueue(cx, cy + 1)
        }

        bmp.setPixels(pixels, 0, w, 0, 0, w, h)
        return bmp
    }

    fun encodePng(bitmap: Bitmap): ByteArray {
        val baos = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, baos)
        return baos.toByteArray()
    }
}
