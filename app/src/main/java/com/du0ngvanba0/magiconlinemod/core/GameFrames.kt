package com.du0ngvanba0.magiconlinemod.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt

/**
 * Loads and composites the REAL in-game star frames (quality0X.png & squadRect_X.png)
 * directly from the game assets, matching PC MagicOnline Asset Studio & MagicDB Web 1:1.
 *
 * Official in-game star color palette:
 *   1★ Gray   | 2★ Green  | 3★ Blue   | 4★ Purple
 *   5★ Gold   | 6★ Red    | 7★ Pink   | 8★ Cosmic Violet
 */
object GameFrames {
    private val qualityCache = ConcurrentHashMap<Int, Bitmap>()
    private val squadCache = ConcurrentHashMap<Int, Bitmap>()
    private val paintHq = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    fun starColor(star: Int): Int = when (star) {
        8 -> Color.rgb(167, 139, 250) // 8★ Cosmic Sparkle Violet (squadRect_8)
        7 -> Color.rgb(244, 63, 148)  // 7★ Hot Pink / Magenta (squadRect_7)
        6 -> Color.rgb(239, 68, 68)   // 6★ Red (squadRect_6)
        5 -> Color.rgb(245, 158, 11)  // 5★ Gold / Amber (squadRect_5)
        4 -> Color.rgb(192, 132, 252) // 4★ Purple (squadRect_4)
        3 -> Color.rgb(56, 189, 248)  // 3★ Blue (squadRect_3)
        2 -> Color.rgb(34, 197, 94)   // 2★ Green (squadRect_2)
        1 -> Color.rgb(156, 163, 175) // 1★ Gray (squadRect_1)
        else -> Color.rgb(148, 163, 184)
    }

    fun makeStarPillDrawable(star: Int, dp: Float): GradientDrawable {
        val c = starColor(star)
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 6f * dp
            setColor(Color.argb(46, Color.red(c), Color.green(c), Color.blue(c)))
            setStroke((1f * dp).toInt().coerceAtLeast(1), c)
        }
    }

    fun getQualityCardFrame(context: Context, star: Int): Bitmap? {
        val s = star.coerceIn(1, 8)
        qualityCache[s]?.let { return it }
        val rel = if (s <= 1) "images/quality00.png" else "images/quality0$s.png"
        val hash = TamgCrypto.md5Hex(rel)
        val bmp = AppHolder.catalog(context).loadCurrentBitmap(hash) ?: return null
        qualityCache[s] = bmp
        return bmp
    }

    fun getSquadRectFrame(context: Context, star: Int): Bitmap? {
        val s = star.coerceIn(1, 8)
        squadCache[s]?.let { return it }
        val rel = "images/squadRect_$s.png"
        val hash = TamgCrypto.md5Hex(rel)
        val bmp = AppHolder.catalog(context).loadCurrentBitmap(hash) ?: return null
        squadCache[s] = bmp
        return bmp
    }

    fun invalidateCaches() {
        qualityCache.clear()
        squadCache.clear()
    }

    /**
     * Composites an icon inside the real in-game squadRect_{star}.png frame
     * using the exact PC ratio (138/159 for hero avatars, 0.88 for equipment/items).
     */
    fun composeFramedSquare(
        context: Context,
        star: Int,
        iconBmp: Bitmap?,
        outSizePx: Int = 159,
        isAvatarFace: Boolean = true
    ): Bitmap {
        val out = Bitmap.createBitmap(outSizePx, outSizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val dstFull = Rect(0, 0, outSizePx, outSizePx)

        val frame = if (star in 1..8) getSquadRectFrame(context, star) else null
        if (frame != null) {
            canvas.drawBitmap(frame, null, dstFull, paintHq)
        } else {
            canvas.drawColor(Color.rgb(24, 28, 42))
        }

        if (iconBmp != null) {
            val ratio = if (isAvatarFace) (138f / 159f) else 0.86f
            val iw = (outSizePx * ratio).roundToInt()
            val ih = (outSizePx * ratio).roundToInt()
            val ix = (outSizePx - iw) / 2
            val iy = (outSizePx - ih) / 2
            val dstIcon = Rect(ix, iy, ix + iw, iy + ih)
            canvas.save()
            canvas.clipRect(dstIcon)
            canvas.drawBitmap(iconBmp, null, dstIcon, paintHq)
            canvas.restore()
        }
        return out
    }

    /**
     * Exact PC MainForm.RenderCompositePreview replica:
     * Top: real quality0{star}.png (540x750) + hero bigFace portrait composited 1:1
     * Bottom: real squadRect_{star}.png (159x159) + hero 100x100 face avatar (138/159 ratio)
     */
    fun composePcHeroPreview(
        context: Context,
        star: Int,
        portraitBmp: Bitmap?,
        avatarBmp: Bitmap?
    ): Bitmap {
        val w = 360
        val h = 640
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(Color.rgb(18, 22, 36))

        // 1. Real 540x750 in-game Hero Card Frame (quality0X.png) + Portrait
        val cardW = 316f
        val cardH = cardW * (750f / 540f) // ~438.9px
        val cardLeft = (w - cardW) / 2f
        val cardTop = 12f
        val cardRect = RectF(cardLeft, cardTop, cardLeft + cardW, cardTop + cardH)

        val qFrame = getQualityCardFrame(context, star)
        if (qFrame != null) {
            canvas.drawBitmap(qFrame, null, cardRect, paintHq)
        }
        if (portraitBmp != null) {
            canvas.save()
            canvas.clipRect(cardRect)
            canvas.drawBitmap(portraitBmp, null, cardRect, paintHq)
            canvas.restore()
        }

        // 2. Real 159x159 in-game Squad Avatar Frame (squadRect_X.png) + Avatar Face
        val sqSize = 156
        val framedSq = composeFramedSquare(context, star, avatarBmp, sqSize, true)
        val sqLeft = (w - sqSize) / 2f
        val sqTop = cardRect.bottom + 18f
        canvas.drawBitmap(framedSq, sqLeft, sqTop, paintHq)

        return out
    }
}
