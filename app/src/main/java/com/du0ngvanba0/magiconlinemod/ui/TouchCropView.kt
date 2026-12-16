package com.du0ngvanba0.magiconlinemod.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

class TouchCropView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    companion object {
        const val CARD_PLAQUE_Y = 647f
        private const val DRAG_NONE = 0
        private const val DRAG_PAN = 1
        private const val DRAG_BOTTOM = 2
        private const val DRAG_TOP = 3
        private const val DRAG_LEFT = 4
        private const val DRAG_RIGHT = 5
    }

    private var sourceBitmap: Bitmap? = null
    private var targetW = 540
    private var targetH = 750

    // Transform of sourceBitmap inside target output space [0..targetW] x [0..targetH]
    private var imgX = 0f
    private var imgY = 0f
    private var imgScale = 1f

    // Crop bounds inside target output space [0..targetW] x [0..targetH]
    private var cropLeft = 0f
    private var cropTop = 0f
    private var cropRight = 540f
    private var cropBottom = 750f

    private var showGrid = true
    private var guideDragLabel = "↕ Kéo vạch này để cắt"
    private var guideClipLabel = "↕ Cắt đáy"

    private var dragMode = DRAG_NONE
    private var lastTouchX = 0f
    private var lastTouchY = 0f
    private var activePointerId = MotionEvent.INVALID_POINTER_ID

    private var frameOriginX = 0f
    private var frameOriginY = 0f
    private var frameScale = 1f

    var onScaleChanged: ((Float) -> Unit)? = null
    var onCropChanged: ((left: Float, top: Float, right: Float, bottom: Float) -> Unit)? = null

    private val bgFillPaint = Paint().apply {
        color = Color.rgb(22, 22, 29)
        style = Paint.Style.FILL
    }
    private val checkerDark = Paint().apply { color = Color.rgb(30, 34, 48) }
    private val checkerLight = Paint().apply { color = Color.rgb(42, 47, 66) }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(205, 141, 226)
        style = Paint.Style.STROKE
        strokeWidth = 3f
    }
    private val dimPaint = Paint().apply { color = Color.argb(170, 12, 14, 22) }
    private val cutMaskPaint = Paint().apply { color = Color.argb(105, 220, 38, 38) }
    private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val ghostPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { alpha = 64 }
    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(45, 255, 255, 255)
        strokeWidth = 1.5f
    }
    private val amberDashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(245, 158, 11)
        style = Paint.Style.STROKE
        strokeWidth = 3.5f
        pathEffect = DashPathEffect(floatArrayOf(14f, 10f), 0f)
    }
    private val refGuidePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(210, 251, 191, 36)
        style = Paint.Style.STROKE
        strokeWidth = 3f
        pathEffect = DashPathEffect(floatArrayOf(12f, 8f), 0f)
    }
    private val handleBarPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(251, 191, 36)
        style = Paint.Style.FILL
    }
    private val pillBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(230, 217, 119, 6)
        style = Paint.Style.FILL
    }
    private val pillStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(220, 254, 243, 199)
        style = Paint.Style.STROKE
        strokeWidth = 2f
    }
    private val pillTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 26f
        isFakeBoldText = true
        textAlign = Paint.Align.CENTER
    }
    private val drawMatrix = Matrix()
    private val tmpRect = RectF()

    private val scaleDetector = ScaleGestureDetector(context, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScale(detector: ScaleGestureDetector): Boolean {
            if (sourceBitmap == null) return false
            val factor = detector.scaleFactor
            val newScale = (imgScale * factor).coerceIn(0.08f, 6f)
            val actualFactor = newScale / imgScale
            val fx = (detector.focusX - frameOriginX) / frameScale
            val fy = (detector.focusY - frameOriginY) / frameScale
            imgX = fx - (fx - imgX) * actualFactor
            imgY = fy - (fy - imgY) * actualFactor
            imgScale = newScale
            onScaleChanged?.invoke(imgScale)
            invalidate()
            return true
        }
    })

    private val isHeroCard: Boolean
        get() = targetW == 540 && targetH == 750

    fun setThemePalette(bg: Int, checkerA: Int, checkerB: Int, accent: Int, dim: Int) {
        bgFillPaint.color = bg
        checkerDark.color = checkerA
        checkerLight.color = checkerB
        borderPaint.color = accent
        dimPaint.color = dim
        invalidate()
    }

    fun setGuideLabels(dragLabel: String, clipPrefix: String) {
        guideDragLabel = dragLabel
        guideClipLabel = clipPrefix
        invalidate()
    }

    fun setShowGrid(show: Boolean) {
        showGrid = show
        invalidate()
    }

    fun setTargetSize(w: Int, h: Int) {
        targetW = w.coerceAtLeast(16)
        targetH = h.coerceAtLeast(16)
        resetCropBounds()
        invalidate()
    }

    fun setBitmap(bmp: Bitmap?, fillCrop: Boolean = false, keepExactIfSameSize: Boolean = true) {
        sourceBitmap = bmp
        if (bmp != null && keepExactIfSameSize && bmp.width == targetW && bmp.height == targetH) {
            resetCropBounds()
            resetExact1To1()
            return
        }
        if (bmp != null && isHeroCard && !keepExactIfSameSize) {
            cropBottom = CARD_PLAQUE_Y
            notifyCrop()
        }
        if (fillCrop) fillCropCenter() else fitCenter()
    }

    fun setScaleManual(scale: Float) {
        val targetScale = scale.coerceIn(0.08f, 6f)
        val factor = targetScale / imgScale
        val cx = targetW * 0.5f
        val cy = (if (isHeroCard && cropBottom <= CARD_PLAQUE_Y + 5f) CARD_PLAQUE_Y else targetH.toFloat()) * 0.5f
        imgX = cx - (cx - imgX) * factor
        imgY = cy - (cy - imgY) * factor
        imgScale = targetScale
        invalidate()
    }

    fun autoFit(fillCrop: Boolean = false) {
        if (fillCrop) fillCropCenter() else fitCenter()
    }

    fun fitCenter() {
        val bmp = sourceBitmap ?: run { invalidate(); return }
        val effH = (cropBottom - cropTop).coerceAtLeast(32f)
        val effW = (cropRight - cropLeft).coerceAtLeast(32f)
        imgScale = min(effW / bmp.width, effH / bmp.height).coerceIn(0.08f, 6f)
        imgX = cropLeft + (effW - bmp.width * imgScale) * 0.5f
        imgY = cropTop + (effH - bmp.height * imgScale) * 0.5f
        onScaleChanged?.invoke(imgScale)
        invalidate()
    }

    fun fillCropCenter() {
        val bmp = sourceBitmap ?: run { invalidate(); return }
        val effH = (cropBottom - cropTop).coerceAtLeast(32f)
        val effW = (cropRight - cropLeft).coerceAtLeast(32f)
        imgScale = max(effW / bmp.width, effH / bmp.height).coerceIn(0.08f, 6f)
        imgX = cropLeft + (effW - bmp.width * imgScale) * 0.5f
        imgY = cropTop + (effH - bmp.height * imgScale) * 0.5f
        onScaleChanged?.invoke(imgScale)
        invalidate()
    }

    fun resetExact1To1() {
        val bmp = sourceBitmap ?: run { invalidate(); return }
        val effW = cropRight - cropLeft
        val effH = cropBottom - cropTop
        imgScale = 1f
        if (bmp.width == targetW && bmp.height == targetH) {
            imgX = 0f
            imgY = 0f
        } else {
            imgX = cropLeft + (effW - bmp.width) * 0.5f
            imgY = cropTop + (effH - bmp.height) * 0.5f
        }
        onScaleChanged?.invoke(imgScale)
        invalidate()
    }

    fun setBottomClip(enabled: Boolean) {
        cropBottom = if (enabled && isHeroCard) CARD_PLAQUE_Y else targetH.toFloat()
        notifyCrop()
        invalidate()
    }

    fun resetCropBounds() {
        cropLeft = 0f
        cropTop = 0f
        cropRight = targetW.toFloat()
        cropBottom = targetH.toFloat()
        notifyCrop()
        invalidate()
    }

    fun isClipped(): Boolean =
        cropLeft > 1f || cropTop > 1f || cropRight < targetW - 1f || cropBottom < targetH - 1f

    fun isBottomPlaqueClipped(): Boolean =
        isHeroCard && abs(cropBottom - CARD_PLAQUE_Y) <= 3f

    private fun notifyCrop() {
        onCropChanged?.invoke(cropLeft, cropTop, cropRight, cropBottom)
    }

    fun renderOutputBitmap(): Bitmap? {
        val bmp = sourceBitmap ?: return null
        val out = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val cl = cropLeft.coerceIn(0f, targetW.toFloat())
        val ct = cropTop.coerceIn(0f, targetH.toFloat())
        val cr = cropRight.coerceIn(cl + 1f, targetW.toFloat())
        val cb = cropBottom.coerceIn(ct + 1f, targetH.toFloat())
        canvas.save()
        canvas.clipRect(cl, ct, cr, cb)
        val m = Matrix().apply {
            postScale(imgScale, imgScale)
            postTranslate(imgX, imgY)
        }
        canvas.drawBitmap(bmp, m, bitmapPaint)
        canvas.restore()
        return out
    }

    private fun updateMetrics() {
        val pad = 32f
        val availW = (width - pad * 2f).coerceAtLeast(64f)
        val availH = (height - pad * 2f).coerceAtLeast(64f)
        frameScale = min(availW / targetW, availH / targetH).coerceAtLeast(0.05f)
        val drawW = targetW * frameScale
        val drawH = targetH * frameScale
        frameOriginX = (width - drawW) / 2f
        frameOriginY = (height - drawH) / 2f
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (width <= 0 || height <= 0) return
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgFillPaint)

        updateMetrics()
        val drawW = targetW * frameScale
        val drawH = targetH * frameScale
        val fx = frameOriginX
        val fy = frameOriginY
        val fRight = fx + drawW
        val fBottom = fy + drawH

        // 1. Checkerboard background inside target frame
        if (showGrid) {
            canvas.save()
            canvas.clipRect(fx, fy, fRight, fBottom)
            val cell = 26f
            var y = fy
            var row = 0
            while (y < fBottom) {
                var x = fx
                var col = row % 2
                while (x < fRight) {
                    canvas.drawRect(x, y, min(x + cell, fRight), min(y + cell, fBottom), if (col % 2 == 0) checkerDark else checkerLight)
                    x += cell
                    col++
                }
                y += cell
                row++
            }
            // Subtle thirds guide lines inside target
            val thirdW = drawW / 3f
            val thirdH = drawH / 3f
            canvas.drawLine(fx + thirdW, fy, fx + thirdW, fBottom, gridPaint)
            canvas.drawLine(fx + thirdW * 2f, fy, fx + thirdW * 2f, fBottom, gridPaint)
            canvas.drawLine(fx, fy + thirdH, fRight, fy + thirdH, gridPaint)
            canvas.drawLine(fx, fy + thirdH * 2f, fRight, fy + thirdH * 2f, gridPaint)
            canvas.restore()
        } else {
            canvas.drawRect(fx, fy, fRight, fBottom, checkerDark)
        }

        // Crop edges in view coordinates
        val cL = fx + cropLeft * frameScale
        val cT = fy + cropTop * frameScale
        val cR = fx + cropRight * frameScale
        val cB = fy + cropBottom * frameScale

        // 2. Ghost overflow image (25% opacity) inside target bounds + full opaque inside crop bounds
        val bmp = sourceBitmap
        if (bmp != null) {
            drawMatrix.reset()
            drawMatrix.postScale(imgScale * frameScale, imgScale * frameScale)
            drawMatrix.postTranslate(fx + imgX * frameScale, fy + imgY * frameScale)

            canvas.save()
            canvas.clipRect(fx, fy, fRight, fBottom)
            canvas.drawBitmap(bmp, drawMatrix, ghostPaint)
            canvas.restore()

            canvas.save()
            canvas.clipRect(cL, cT, cR, cB)
            canvas.drawBitmap(bmp, drawMatrix, bitmapPaint)
            canvas.restore()
        }

        // 3. Dim outer margins outside target frame
        canvas.drawRect(0f, 0f, width.toFloat(), fy, dimPaint)
        canvas.drawRect(0f, fBottom, width.toFloat(), height.toFloat(), dimPaint)
        canvas.drawRect(0f, fy, fx, fBottom, dimPaint)
        canvas.drawRect(fRight, fy, width.toFloat(), fBottom, dimPaint)

        // 4. Red semi-transparent cut mask over cropped-out areas within target frame
        if (cT > fy + 1f) canvas.drawRect(fx, fy, fRight, cT, cutMaskPaint)
        if (cB < fBottom - 1f) canvas.drawRect(fx, cB, fRight, fBottom, cutMaskPaint)
        if (cL > fx + 1f) canvas.drawRect(fx, cT, cL, cB, cutMaskPaint)
        if (cR < fRight - 1f) canvas.drawRect(cR, cT, fRight, cB, cutMaskPaint)

        // 5. Outer target border
        canvas.drawRect(fx, fy, fRight, fBottom, borderPaint)

        // 6. Crop handles & Hero Plaque Guide Line (y=647) matching PC ImageEditorControl.cs
        val customCrop = isClipped()
        if (customCrop) {
            canvas.drawRect(cL, cT, cR, cB, amberDashPaint)
            // Corner & edge grip bars
            val gripW = 46f
            val gripT = 7f
            // Top grip
            tmpRect.set((cL + cR) * 0.5f - gripW * 0.5f, cT - gripT * 0.5f, (cL + cR) * 0.5f + gripW * 0.5f, cT + gripT * 0.5f)
            canvas.drawRoundRect(tmpRect, 4f, 4f, handleBarPaint)
            // Left & Right grips
            tmpRect.set(cL - gripT * 0.5f, (cT + cB) * 0.5f - gripW * 0.5f, cL + gripT * 0.5f, (cT + cB) * 0.5f + gripW * 0.5f)
            canvas.drawRoundRect(tmpRect, 4f, 4f, handleBarPaint)
            tmpRect.set(cR - gripT * 0.5f, (cT + cB) * 0.5f - gripW * 0.5f, cR + gripT * 0.5f, (cT + cB) * 0.5f + gripW * 0.5f)
            canvas.drawRoundRect(tmpRect, 4f, 4f, handleBarPaint)
        }

        if (isHeroCard) {
            val plaqueVy = fy + CARD_PLAQUE_Y * frameScale
            if (cropBottom > CARD_PLAQUE_Y + 4f) {
                canvas.drawLine(fx, plaqueVy, fRight, plaqueVy, refGuidePaint)
                drawCenterPill(canvas, fx + drawW * 0.5f, plaqueVy, guideDragLabel)
            } else {
                // Active cut line at cB (and faint reference dot line at 647 if moved away)
                if (abs(cropBottom - CARD_PLAQUE_Y) > 4f) {
                    canvas.drawLine(fx, plaqueVy, fRight, plaqueVy, refGuidePaint)
                }
                drawCenterPill(canvas, fx + drawW * 0.5f, cB, "$guideClipLabel (${cropBottom.toInt()})")
            }
        } else if (customCrop) {
            drawCenterPill(canvas, (cL + cR) * 0.5f, cB, "$guideClipLabel (${cropBottom.toInt()})")
        }
    }

    private fun drawCenterPill(canvas: Canvas, cx: Float, cy: Float, label: String) {
        val textW = pillTextPaint.measureText(label)
        val pillW = textW + 34f
        val pillH = 42f
        val left = cx - pillW * 0.5f
        val top = cy - pillH * 0.5f
        tmpRect.set(left, top, left + pillW, top + pillH)
        canvas.drawRoundRect(tmpRect, pillH * 0.5f, pillH * 0.5f, pillBgPaint)
        canvas.drawRoundRect(tmpRect, pillH * 0.5f, pillH * 0.5f, pillStrokePaint)
        val fm = pillTextPaint.fontMetrics
        val baseline = cy - (fm.ascent + fm.descent) * 0.5f
        canvas.drawText(label, cx, baseline, pillTextPaint)
    }

    private fun hitTestEdge(vx: Float, vy: Float): Int {
        updateMetrics()
        val fx = frameOriginX
        val fy = frameOriginY
        val cL = fx + cropLeft * frameScale
        val cT = fy + cropTop * frameScale
        val cR = fx + cropRight * frameScale
        val cB = fy + cropBottom * frameScale
        val tol = 38f * (resources.displayMetrics.density / 2f).coerceAtLeast(1f)

        // Hero plaque drag shortcut at y=647
        if (isHeroCard) {
            val plaqueVy = fy + CARD_PLAQUE_Y * frameScale
            if (cropBottom > CARD_PLAQUE_Y + 4f && abs(vy - plaqueVy) <= tol && vx in (fx - tol)..(fx + targetW * frameScale + tol)) {
                return DRAG_BOTTOM
            }
        }
        if (abs(vy - cB) <= tol && vx in (cL - tol)..(cR + tol)) return DRAG_BOTTOM
        if (abs(vy - cT) <= tol && vx in (cL - tol)..(cR + tol)) return DRAG_TOP
        if (abs(vx - cL) <= tol && vy in (cT - tol)..(cB + tol)) return DRAG_LEFT
        if (abs(vx - cR) <= tol && vy in (cT - tol)..(cB + tol)) return DRAG_RIGHT
        return DRAG_PAN
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        scaleDetector.onTouchEvent(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                lastTouchX = event.x
                lastTouchY = event.y
                activePointerId = event.getPointerId(0)
                dragMode = hitTestEdge(event.x, event.y)
            }
            MotionEvent.ACTION_MOVE -> {
                if (scaleDetector.isInProgress) {
                    dragMode = DRAG_NONE
                    val idx = event.findPointerIndex(activePointerId)
                    if (idx >= 0) {
                        lastTouchX = event.getX(idx)
                        lastTouchY = event.getY(idx)
                    }
                    return true
                }
                val idx = event.findPointerIndex(activePointerId)
                if (idx >= 0) {
                    val x = event.getX(idx)
                    val y = event.getY(idx)
                    val dx = (x - lastTouchX) / frameScale
                    val dy = (y - lastTouchY) / frameScale
                    val ty = ((y - frameOriginY) / frameScale).coerceIn(0f, targetH.toFloat())
                    val tx = ((x - frameOriginX) / frameScale).coerceIn(0f, targetW.toFloat())

                    when (dragMode) {
                        DRAG_PAN -> {
                            imgX += dx
                            imgY += dy
                        }
                        DRAG_BOTTOM -> {
                            var nb = ty.coerceIn(cropTop + 40f, targetH.toFloat())
                            if (isHeroCard && abs(nb - CARD_PLAQUE_Y) <= 12f) nb = CARD_PLAQUE_Y
                            cropBottom = nb
                            notifyCrop()
                        }
                        DRAG_TOP -> {
                            cropTop = ty.coerceIn(0f, cropBottom - 40f)
                            notifyCrop()
                        }
                        DRAG_LEFT -> {
                            cropLeft = tx.coerceIn(0f, cropRight - 40f)
                            notifyCrop()
                        }
                        DRAG_RIGHT -> {
                            cropRight = tx.coerceIn(cropLeft + 40f, targetW.toFloat())
                            notifyCrop()
                        }
                    }
                    lastTouchX = x
                    lastTouchY = y
                    invalidate()
                }
            }
            MotionEvent.ACTION_POINTER_UP -> {
                val pi = event.actionIndex
                if (event.getPointerId(pi) == activePointerId) {
                    val ni = if (pi == 0) 1 else 0
                    if (ni < event.pointerCount) {
                        lastTouchX = event.getX(ni)
                        lastTouchY = event.getY(ni)
                        activePointerId = event.getPointerId(ni)
                    }
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                parent?.requestDisallowInterceptTouchEvent(false)
                activePointerId = MotionEvent.INVALID_POINTER_ID
                dragMode = DRAG_NONE
            }
        }
        return true
    }
}
