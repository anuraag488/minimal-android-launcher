package com.anu.launcher.data

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.anu.launcher.model.IconShapeOption
import com.anu.launcher.ui.components.createIconMaskPath
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

internal fun Drawable.toShapedIconBitmap(
    sizePx: Int,
    iconShape: IconShapeOption,
    reshapeLegacy: Boolean,
    normalizeSize: Boolean = true
): ImageBitmap {
    val safeSize = sizePx.coerceAtLeast(32)

    if (this is AdaptiveIconDrawable) {
        return renderAdaptiveWithShape(
            adaptive = this,
            sizePx = safeSize,
            iconShape = iconShape,
            reshapeLegacy = reshapeLegacy,
            normalizeSize = normalizeSize
        ).asImageBitmap()
    }

    // Legacy (non-adaptive) drawable
    if (!reshapeLegacy && !normalizeSize) {
        return toImageBitmap(safeSize)
    }
    return renderLegacyNormalizedOrReshaped(
        drawable = this,
        sizePx = safeSize,
        iconShape = iconShape,
        reshapeLegacy = reshapeLegacy,
        normalizeSize = normalizeSize
    ).asImageBitmap()
}

internal fun renderAdaptiveUnmaskedSquare(
    adaptive: AdaptiveIconDrawable,
    sizePx: Int,
    drawWhiteIfNoBg: Boolean
): Bitmap {
    val output = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(output)
    // Adaptive layers are 108dp for a 72dp viewport -> 0.25x extra bleed on every side
    val inset = (sizePx * AdaptiveIconDrawable.getExtraInsetFraction()).roundToInt()
    val layerBounds = Rect(-inset, -inset, sizePx + inset, sizePx + inset)

    try {
        val bg = adaptive.background
        if (bg != null) {
            val prevBounds = Rect(bg.bounds)
            try {
                bg.bounds = layerBounds
                bg.draw(canvas)
            } finally {
                bg.bounds = prevBounds
            }
        } else if (drawWhiteIfNoBg) {
            canvas.drawColor(AndroidColor.WHITE)
        }

        val fg = adaptive.foreground
        if (fg != null) {
            val prevBounds = Rect(fg.bounds)
            try {
                fg.bounds = layerBounds
                fg.draw(canvas)
            } finally {
                fg.bounds = prevBounds
            }
        }
    } catch (t: Throwable) {
        output.recycle()
        throw t
    }
    return output
}

private fun renderAdaptiveWithShape(
    adaptive: AdaptiveIconDrawable,
    sizePx: Int,
    iconShape: IconShapeOption,
    reshapeLegacy: Boolean,
    normalizeSize: Boolean
): Bitmap {
    val unmasked = renderAdaptiveUnmaskedSquare(
        adaptive = adaptive,
        sizePx = sizePx,
        drawWhiteIfNoBg = !normalizeSize && !reshapeLegacy
    )
    try {
        val bg = adaptive.background
        val hasOpaqueSolidBg = bg is ColorDrawable &&
            AndroidColor.alpha(bg.color) == 255 &&
            bg.alpha == 255
        if ((normalizeSize || reshapeLegacy) && !hasOpaqueSolidBg) {
            val metrics = analyzeIconBitmap(unmasked)
            val isFullBleedAdaptive = metrics.opaqueSamples > 0 &&
                metrics.cornersOpaque &&
                metrics.minEdgeSolidRatio >= 0.85f &&
                metrics.minCornerBoxFill >= 0.85f &&
                metrics.contentW >= sizePx * 0.88f &&
                metrics.contentH >= sizePx * 0.88f &&
                metrics.overallOpaqueRatio >= 0.78f
            if (!isFullBleedAdaptive) {
                // Adaptive wrapper has transparent background, pre-baked OEM squircle corners, or outer padding
                return renderNormalizedFromRawBitmap(
                    rawBitmap = unmasked,
                    metrics = metrics,
                    sizePx = sizePx,
                    iconShape = iconShape,
                    reshapeLegacy = reshapeLegacy,
                    normalizeSize = normalizeSize
                )
            }
        }

        val output = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(output)
            val maskPath = createIconMaskPath(iconShape, sizePx.toFloat())
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            val save = canvas.save()
            canvas.clipPath(maskPath)
            canvas.drawBitmap(unmasked, 0f, 0f, paint)
            canvas.restoreToCount(save)
            return output
        } catch (t: Throwable) {
            output.recycle()
            throw t
        }
    } finally {
        unmasked.recycle()
    }
}

private data class IconVisualMetrics(
    val minX: Int,
    val minY: Int,
    val maxX: Int,
    val maxY: Int,
    val contentW: Int,
    val contentH: Int,
    val opaqueSamples: Int,
    val overallOpaqueRatio: Float,
    val bboxFillRatio: Float,
    val solidBboxFillRatio: Float,
    val aspectRatio: Float,
    val cornersOpaque: Boolean,
    val minEdgeSolidRatio: Float,
    val minCornerBoxFill: Float,
    val cornerFillSpread: Float,
    val hasThinOpaqueFrame: Boolean,
    val solidAvgLuminance: Double,
    val whitePixelRatio: Float,
    val brightPixelRatio: Float,
    val perimeterColor: Int?
)

private fun analyzeIconBitmap(rawBitmap: Bitmap): IconVisualMetrics {
    val sizePx = rawBitmap.width
    val heightPx = rawBitmap.height
    if (sizePx <= 0 || heightPx <= 0) {
        return IconVisualMetrics(
            minX = 0,
            minY = 0,
            maxX = 0,
            maxY = 0,
            contentW = 0,
            contentH = 0,
            opaqueSamples = 0,
            overallOpaqueRatio = 0f,
            bboxFillRatio = 0f,
            solidBboxFillRatio = 0f,
            aspectRatio = 1f,
            cornersOpaque = false,
            minEdgeSolidRatio = 0f,
            minCornerBoxFill = 0f,
            cornerFillSpread = 0f,
            hasThinOpaqueFrame = false,
            solidAvgLuminance = 0.5,
            whitePixelRatio = 0f,
            brightPixelRatio = 0f,
            perimeterColor = null
        )
    }
    val pixels = IntArray(sizePx * heightPx)
    rawBitmap.getPixels(pixels, 0, sizePx, 0, 0, sizePx, heightPx)
    var minX = sizePx
    var minY = heightPx
    var maxX = -1
    var maxY = -1
    var opaqueSamples = 0
    var totalSamples = 0
    var sumR = 0L
    var sumG = 0L
    var sumB = 0L
    var solidSamples = 0
    var solidSumR = 0L
    var solidSumG = 0L
    var solidSumB = 0L
    var solidWhiteSamples = 0
    var solidBrightSamples = 0
    var opaqueWhiteSamples = 0
    var opaqueBrightSamples = 0

    val step = (maxOf(sizePx, heightPx) / 48).coerceAtLeast(1)
    var y = 0
    while (y < heightPx) {
        val rowOffset = y * sizePx
        var x = 0
        while (x < sizePx) {
            totalSamples++
            val pixel = pixels[rowOffset + x]
            val alpha = AndroidColor.alpha(pixel)
            if (alpha >= 64) {
                opaqueSamples++
                if (x < minX) minX = x
                if (y < minY) minY = y
                if (x > maxX) maxX = x
                if (y > maxY) maxY = y
                val r = AndroidColor.red(pixel)
                val g = AndroidColor.green(pixel)
                val b = AndroidColor.blue(pixel)
                sumR += r
                sumG += g
                sumB += b
                val lum = (0.299 * r + 0.587 * g + 0.114 * b) / 255.0
                val chroma = maxOf(r, g, b) - minOf(r, g, b)
                val isBright = lum >= 0.82
                val isNearWhite = lum >= 0.85 && chroma <= 45
                if (isBright) opaqueBrightSamples++
                if (isNearWhite) opaqueWhiteSamples++
                if (alpha >= 180) {
                    solidSamples++
                    solidSumR += r
                    solidSumG += g
                    solidSumB += b
                    if (isBright) solidBrightSamples++
                    if (isNearWhite) solidWhiteSamples++
                }
            }
            x += step
        }
        y += step
    }

    if (opaqueSamples == 0 || maxX < minX || maxY < minY) {
        return IconVisualMetrics(
            minX = 0,
            minY = 0,
            maxX = sizePx - 1,
            maxY = heightPx - 1,
            contentW = 0,
            contentH = 0,
            opaqueSamples = 0,
            overallOpaqueRatio = 0f,
            bboxFillRatio = 0f,
            solidBboxFillRatio = 0f,
            aspectRatio = 1f,
            cornersOpaque = false,
            minEdgeSolidRatio = 0f,
            minCornerBoxFill = 0f,
            cornerFillSpread = 0f,
            hasThinOpaqueFrame = false,
            solidAvgLuminance = 0.5,
            whitePixelRatio = 0f,
            brightPixelRatio = 0f,
            perimeterColor = null
        )
    }

    if (step > 1) {
        val searchMinX = (minX - (step - 1)).coerceAtLeast(0)
        val searchMaxX = (maxX + (step - 1)).coerceAtMost(sizePx - 1)
        val searchMinY = (minY - (step - 1)).coerceAtLeast(0)
        val searchMaxY = (maxY + (step - 1)).coerceAtMost(heightPx - 1)
        for (ry in searchMinY..searchMaxY) {
            val rowOff = ry * sizePx
            for (rx in searchMinX until minX) {
                if (AndroidColor.alpha(pixels[rowOff + rx]) >= 64) {
                    if (rx < minX) minX = rx
                    break
                }
            }
            for (rx in searchMaxX downTo (maxX + 1)) {
                if (AndroidColor.alpha(pixels[rowOff + rx]) >= 64) {
                    if (rx > maxX) maxX = rx
                    break
                }
            }
        }
        for (rx in minX..maxX) {
            for (ry in searchMinY until minY) {
                if (AndroidColor.alpha(pixels[ry * sizePx + rx]) >= 64) {
                    if (ry < minY) minY = ry
                    break
                }
            }
            for (ry in searchMaxY downTo (maxY + 1)) {
                if (AndroidColor.alpha(pixels[ry * sizePx + rx]) >= 64) {
                    if (ry > maxY) maxY = ry
                    break
                }
            }
        }
    }

    val contentW = (maxX - minX + 1).coerceAtLeast(1)
    val contentH = (maxY - minY + 1).coerceAtLeast(1)
    val maxDim = maxOf(contentW, contentH).coerceAtLeast(1)
    val aspectRatio = minOf(contentW, contentH).toFloat() / maxDim.toFloat()

    // Second fast pass inside the tight bounding box to measure visible fill, true solid opacity & perimeter uniformity
    val bboxStep = (maxDim / 36).coerceAtLeast(1)
    var bboxTotal = 0
    var bboxOpaque = 0
    var bboxSolidOpaque = 0
    val perimeterPixels = ArrayList<Int>(128)

    var by = minY
    while (by <= maxY) {
        val rowOffset = by * sizePx
        var firstOpaqueInRow = -1
        var lastOpaqueInRow = -1
        var bx = minX
        while (bx <= maxX) {
            bboxTotal++
            val px = pixels[rowOffset + bx]
            val alpha = AndroidColor.alpha(px)
            if (alpha >= 40) {
                bboxOpaque++
                if (alpha >= 200) {
                    bboxSolidOpaque++
                }
                if (firstOpaqueInRow == -1) firstOpaqueInRow = px
                lastOpaqueInRow = px
            }
            bx += bboxStep
        }
        if (firstOpaqueInRow != -1 && AndroidColor.alpha(firstOpaqueInRow) >= 210) {
            perimeterPixels.add(firstOpaqueInRow)
        }
        if (lastOpaqueInRow != -1 && AndroidColor.alpha(lastOpaqueInRow) >= 210) {
            perimeterPixels.add(lastOpaqueInRow)
        }
        by += bboxStep
    }

    val perimeterColor = if (perimeterPixels.size >= 14) {
        var pR = 0L
        var pG = 0L
        var pB = 0L
        perimeterPixels.forEach { px ->
            pR += AndroidColor.red(px)
            pG += AndroidColor.green(px)
            pB += AndroidColor.blue(px)
        }
        val mR = (pR / perimeterPixels.size).toInt()
        val mG = (pG / perimeterPixels.size).toInt()
        val mB = (pB / perimeterPixels.size).toInt()
        var totalDev = 0L
        perimeterPixels.forEach { px ->
            totalDev += abs(AndroidColor.red(px) - mR) +
                abs(AndroidColor.green(px) - mG) +
                abs(AndroidColor.blue(px) - mB)
        }
        val avgDev = totalDev.toFloat() / (perimeterPixels.size * 3f)
        if (avgDev <= 26f) AndroidColor.rgb(mR, mG, mB) else null
    } else {
        null
    }

    val cornerInsetX = (contentW * 0.05f).roundToInt().coerceIn(1, (contentW / 4).coerceAtLeast(1))
    val cornerInsetY = (contentH * 0.05f).roundToInt().coerceIn(1, (contentH / 4).coerceAtLeast(1))
    val cLeft = (minX + cornerInsetX).coerceIn(0, sizePx - 1)
    val cRight = (maxX - cornerInsetX).coerceIn(0, sizePx - 1)
    val cTop = (minY + cornerInsetY).coerceIn(0, heightPx - 1)
    val cBottom = (maxY - cornerInsetY).coerceIn(0, heightPx - 1)
    val cornersOpaque =
        AndroidColor.alpha(pixels[cTop * sizePx + cLeft]) >= 210 &&
            AndroidColor.alpha(pixels[cTop * sizePx + cRight]) >= 210 &&
            AndroidColor.alpha(pixels[cBottom * sizePx + cLeft]) >= 210 &&
            AndroidColor.alpha(pixels[cBottom * sizePx + cRight]) >= 210

    // Measure 4-edge solid coverage (inset 4% from each side of tight bbox) to reject asymmetric icons
    // such as bags with handles, folders with tabs, cameras, or tapered shields
    val bandX = (contentW * 0.04f).roundToInt().coerceIn(1, (contentW / 6).coerceAtLeast(1))
    val bandY = (contentH * 0.04f).roundToInt().coerceIn(1, (contentH / 6).coerceAtLeast(1))
    val edgeSamples = 24
    var topSolid = 0
    var bottomSolid = 0
    var leftSolid = 0
    var rightSolid = 0
    val topY = (minY + bandY).coerceIn(0, heightPx - 1)
    val botY = (maxY - bandY).coerceIn(0, heightPx - 1)
    val leftX = (minX + bandX).coerceIn(0, sizePx - 1)
    val rightX = (maxX - bandX).coerceIn(0, sizePx - 1)
    for (i in 0 until edgeSamples) {
        val frac = i.toFloat() / (edgeSamples - 1).toFloat()
        val sx = (minX + (contentW - 1) * frac).roundToInt().coerceIn(0, sizePx - 1)
        val sy = (minY + (contentH - 1) * frac).roundToInt().coerceIn(0, heightPx - 1)
        if (AndroidColor.alpha(pixels[topY * sizePx + sx]) >= 200) topSolid++
        if (AndroidColor.alpha(pixels[botY * sizePx + sx]) >= 200) bottomSolid++
        if (AndroidColor.alpha(pixels[sy * sizePx + leftX]) >= 200) leftSolid++
        if (AndroidColor.alpha(pixels[sy * sizePx + rightX]) >= 200) rightSolid++
    }
    val minEdgeSolidRatio = minOf(topSolid, bottomSolid, leftSolid, rightSolid).toFloat() / edgeSamples.toFloat()

    // Measure symmetric 22% x 22% corner-box solid fill across all 4 corners
    val cbW = (contentW * 0.22f).roundToInt().coerceAtLeast(2)
    val cbH = (contentH * 0.22f).roundToInt().coerceAtLeast(2)
    fun cornerBoxSolid(fromLeft: Boolean, fromTop: Boolean): Float {
        val steps = 6
        var tot = 0
        var sol = 0
        for (iy in 0..steps) {
            val dy = (cbH * iy / steps.toFloat()).roundToInt()
            val py = (if (fromTop) minY + dy else maxY - dy).coerceIn(0, heightPx - 1)
            for (ix in 0..steps) {
                val dx = (cbW * ix / steps.toFloat()).roundToInt()
                val px = (if (fromLeft) minX + dx else maxX - dx).coerceIn(0, sizePx - 1)
                tot++
                if (AndroidColor.alpha(pixels[py * sizePx + px]) >= 200) sol++
            }
        }
        return sol.toFloat() / tot.coerceAtLeast(1)
    }
    val tlCornerFill = cornerBoxSolid(fromLeft = true, fromTop = true)
    val trCornerFill = cornerBoxSolid(fromLeft = false, fromTop = true)
    val blCornerFill = cornerBoxSolid(fromLeft = true, fromTop = false)
    val brCornerFill = cornerBoxSolid(fromLeft = false, fromTop = false)
    val minCornerBoxFill = minOf(tlCornerFill, trCornerFill, blCornerFill, brCornerFill)
    val maxCornerBoxFill = maxOf(tlCornerFill, trCornerFill, blCornerFill, brCornerFill)
    val cornerFillSpread = maxCornerBoxFill - minCornerBoxFill

    val solidBboxFillRatio = bboxSolidOpaque.toFloat() / bboxTotal.coerceAtLeast(1)

    // Detect legacy framed icons (e.g. AOSP QuickContactBadge): solid 1-2px outer border around a translucent interior
    val hasThinOpaqueFrame = if (solidBboxFillRatio < 0.55f && contentW >= 24 && contentH >= 24) {
        val edgeStepX = (contentW / 16).coerceAtLeast(1)
        val edgeStepY = (contentH / 16).coerceAtLeast(1)
        var edgeTotal = 0
        var edgeSolid = 0
        val minYOffset = minY * sizePx
        val maxYOffset = maxY * sizePx
        var ex = minX
        while (ex <= maxX) {
            edgeTotal += 2
            if (AndroidColor.alpha(pixels[minYOffset + ex]) >= 200) edgeSolid++
            if (AndroidColor.alpha(pixels[maxYOffset + ex]) >= 200) edgeSolid++
            ex += edgeStepX
        }
        var ey = minY
        while (ey <= maxY) {
            val eyOffset = ey * sizePx
            edgeTotal += 2
            if (AndroidColor.alpha(pixels[eyOffset + minX]) >= 200) edgeSolid++
            if (AndroidColor.alpha(pixels[eyOffset + maxX]) >= 200) edgeSolid++
            ey += edgeStepY
        }
        edgeTotal > 0 && (edgeSolid.toFloat() / edgeTotal.toFloat()) >= 0.80f
    } else {
        false
    }

    val avgR = sumR / opaqueSamples
    val avgG = sumG / opaqueSamples
    val avgB = sumB / opaqueSamples
    val avgLum = (0.299 * avgR + 0.587 * avgG + 0.114 * avgB) / 255.0
    val solidAvgLum = if (solidSamples > 0) {
        (0.299 * (solidSumR.toDouble() / solidSamples) +
            0.587 * (solidSumG.toDouble() / solidSamples) +
            0.114 * (solidSumB.toDouble() / solidSamples)) / 255.0
    } else {
        avgLum
    }
    val whitePixelRatio = if (solidSamples > 0) {
        solidWhiteSamples.toFloat() / solidSamples.toFloat()
    } else {
        opaqueWhiteSamples.toFloat() / opaqueSamples.coerceAtLeast(1).toFloat()
    }
    val brightPixelRatio = if (solidSamples > 0) {
        solidBrightSamples.toFloat() / solidSamples.toFloat()
    } else {
        opaqueBrightSamples.toFloat() / opaqueSamples.coerceAtLeast(1).toFloat()
    }

    return IconVisualMetrics(
        minX = minX,
        minY = minY,
        maxX = maxX,
        maxY = maxY,
        contentW = contentW,
        contentH = contentH,
        opaqueSamples = opaqueSamples,
        overallOpaqueRatio = opaqueSamples.toFloat() / totalSamples.coerceAtLeast(1),
        bboxFillRatio = bboxOpaque.toFloat() / bboxTotal.coerceAtLeast(1),
        solidBboxFillRatio = solidBboxFillRatio,
        aspectRatio = aspectRatio,
        cornersOpaque = cornersOpaque,
        minEdgeSolidRatio = minEdgeSolidRatio,
        minCornerBoxFill = minCornerBoxFill,
        cornerFillSpread = cornerFillSpread,
        hasThinOpaqueFrame = hasThinOpaqueFrame,
        solidAvgLuminance = solidAvgLum,
        whitePixelRatio = whitePixelRatio,
        brightPixelRatio = brightPixelRatio,
        perimeterColor = perimeterColor
    )
}

private fun renderLegacyNormalizedOrReshaped(
    drawable: Drawable,
    sizePx: Int,
    iconShape: IconShapeOption,
    reshapeLegacy: Boolean,
    normalizeSize: Boolean
): Bitmap {
    val rawBitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    try {
        val rawCanvas = Canvas(rawBitmap)
        val intrW = drawable.intrinsicWidth.takeIf { it > 0 } ?: sizePx
        val intrH = drawable.intrinsicHeight.takeIf { it > 0 } ?: sizePx
        val fitScale = minOf(sizePx.toFloat() / intrW.toFloat(), sizePx.toFloat() / intrH.toFloat())
        val drawW = (intrW * fitScale).roundToInt().coerceIn(1, sizePx)
        val drawH = (intrH * fitScale).roundToInt().coerceIn(1, sizePx)
        val left = (sizePx - drawW) / 2
        val top = (sizePx - drawH) / 2
        val prevBounds = Rect(drawable.bounds)
        try {
            drawable.setBounds(left, top, left + drawW, top + drawH)
            drawable.draw(rawCanvas)
        } finally {
            drawable.bounds = prevBounds
        }

        val metrics = analyzeIconBitmap(rawBitmap)
        return renderNormalizedFromRawBitmap(
            rawBitmap = rawBitmap,
            metrics = metrics,
            sizePx = sizePx,
            iconShape = iconShape,
            reshapeLegacy = reshapeLegacy,
            normalizeSize = normalizeSize
        )
    } finally {
        rawBitmap.recycle()
    }
}

private fun renderNormalizedFromRawBitmap(
    rawBitmap: Bitmap,
    metrics: IconVisualMetrics,
    sizePx: Int,
    iconShape: IconShapeOption,
    reshapeLegacy: Boolean,
    normalizeSize: Boolean
): Bitmap {
    val output = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val outCanvas = Canvas(output)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    if (metrics.opaqueSamples == 0 || metrics.contentW <= 0 || metrics.contentH <= 0) {
        if (reshapeLegacy) {
            val maskPath = createIconMaskPath(iconShape, sizePx.toFloat())
            val save = outCanvas.save()
            outCanvas.clipPath(maskPath)
            outCanvas.drawColor(0xFFF3F4F6.toInt())
            outCanvas.drawBitmap(rawBitmap, 0f, 0f, paint)
            outCanvas.restoreToCount(save)
        } else {
            outCanvas.drawBitmap(rawBitmap, 0f, 0f, paint)
        }
        return output
    }

    val srcRect = Rect(
        metrics.minX,
        metrics.minY,
        (metrics.maxX + 1).coerceAtMost(rawBitmap.width),
        (metrics.maxY + 1).coerceAtMost(rawBitmap.height)
    )

    if (reshapeLegacy) {
        val maskPath = createIconMaskPath(iconShape, sizePx.toFloat())
        val save = outCanvas.save()
        outCanvas.clipPath(maskPath)
        // Use a contrasting dark slate plate for white / very bright icons, and a light plate otherwise
        val needsDarkPlate = metrics.solidAvgLuminance >= 0.78 ||
            metrics.whitePixelRatio >= 0.45f ||
            metrics.brightPixelRatio >= 0.65f
        val plateColor = if (needsDarkPlate) 0xFF222936.toInt() else 0xFFF5F7FB.toInt()

        val isSquareFullBleed = metrics.aspectRatio >= 0.88f &&
            metrics.solidBboxFillRatio >= 0.88f &&
            metrics.cornersOpaque &&
            metrics.minEdgeSolidRatio >= 0.85f &&
            metrics.minCornerBoxFill >= 0.85f
        val isSymmetricRoundedBadge = metrics.aspectRatio >= 0.90f &&
            metrics.cornerFillSpread <= 0.18f &&
            metrics.minEdgeSolidRatio >= 0.45f &&
            metrics.minCornerBoxFill >= 0.35f &&
            metrics.solidBboxFillRatio >= 0.80f
        val isUniformSolidCircle = metrics.aspectRatio >= 0.92f &&
            metrics.cornerFillSpread <= 0.14f &&
            metrics.minEdgeSolidRatio >= 0.35f &&
            metrics.minCornerBoxFill >= 0.16f &&
            metrics.solidBboxFillRatio >= 0.72f &&
            metrics.perimeterColor != null
        val isPreRoundedSolidBadge = isSymmetricRoundedBadge || isUniformSolidCircle
        val isTranslucentFullCanvas = metrics.aspectRatio >= 0.88f &&
            metrics.bboxFillRatio >= 0.68f &&
            metrics.solidBboxFillRatio < 0.70f &&
            metrics.minEdgeSolidRatio >= 0.60f

        when {
            isSquareFullBleed -> {
                // True full-bleed square artwork (all 4 corners & edges opaque): trim padding & clip into mask
                outCanvas.drawBitmap(rawBitmap, srcRect, Rect(0, 0, sizePx, sizePx), paint)
            }
            isPreRoundedSolidBadge -> {
                // Symmetrically pre-rounded OEM squircle / rounded-square / uniform-rim circle:
                // seamlessly extend each corner's inner edge color outward before clipping to target mask
                val filled = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
                try {
                    val fillCanvas = Canvas(filled)
                    fillCanvas.drawBitmap(rawBitmap, srcRect, Rect(0, 0, sizePx, sizePx), paint)
                    fillTransparentCornersFromInnerEdge(
                        bitmap = filled,
                        fallbackColor = metrics.perimeterColor ?: plateColor
                    )
                    outCanvas.drawBitmap(filled, 0f, 0f, paint)
                } finally {
                    filled.recycle()
                }
            }
            isTranslucentFullCanvas -> {
                // Translucent / framed legacy shortcut (e.g. QuickContact avatar with semi-transparent tint & thin border):
                // composite cleanly over a contrasting adaptive plate and strip any thin outer square border frame
                outCanvas.drawColor(plateColor)
                val effectiveSrc = if (metrics.hasThinOpaqueFrame) {
                    val trimX = (metrics.contentW * 0.035f).roundToInt().coerceIn(1, (metrics.contentW / 8).coerceAtLeast(1))
                    val trimY = (metrics.contentH * 0.035f).roundToInt().coerceIn(1, (metrics.contentH / 8).coerceAtLeast(1))
                    Rect(
                        (srcRect.left + trimX).coerceAtMost(srcRect.right - 1),
                        (srcRect.top + trimY).coerceAtMost(srcRect.bottom - 1),
                        (srcRect.right - trimX).coerceAtLeast(srcRect.left + 1),
                        (srcRect.bottom - trimY).coerceAtLeast(srcRect.top + 1)
                    )
                } else {
                    srcRect
                }
                outCanvas.drawBitmap(rawBitmap, effectiveSrc, Rect(0, 0, sizePx, sizePx), paint)
            }
            else -> {
                // Irregular / asymmetric silhouette (e.g. bag with handle, shield, folder tab, freeform glyph):
                // contrasting adaptive plate + visual-weight normalized glyph scale
                outCanvas.drawColor(plateColor)
                val weightFraction = if (normalizeSize) {
                    (0.77f - 0.15f * metrics.bboxFillRatio.coerceIn(0.20f, 0.90f))
                } else {
                    0.68f
                }
                val targetBox = sizePx * weightFraction
                val scale = minOf(targetBox / metrics.contentW.toFloat(), targetBox / metrics.contentH.toFloat())
                val dstW = (metrics.contentW * scale).roundToInt().coerceAtLeast(1)
                val dstH = (metrics.contentH * scale).roundToInt().coerceAtLeast(1)
                val dstLeft = (sizePx - dstW) / 2
                val dstTop = (sizePx - dstH) / 2
                outCanvas.drawBitmap(rawBitmap, srcRect, Rect(dstLeft, dstTop, dstLeft + dstW, dstTop + dstH), paint)
            }
        }

        outCanvas.restoreToCount(save)
        return output
    }

    // Optical visual-size normalization without forcing a background plate (Launcher3-style area balancing)
    val shapeTargetArea = when (iconShape) {
        IconShapeOption.CIRCLE -> 0.785f
        IconShapeOption.TEARDROP -> 0.83f
        IconShapeOption.SQUIRCLE, IconShapeOption.ROUNDED_SQUARE, IconShapeOption.SYSTEM -> 0.86f
        IconShapeOption.SQUARE -> 0.96f
        IconShapeOption.SOFT_SQUARE -> 0.94f
        IconShapeOption.COOKIE, IconShapeOption.SUNNY, IconShapeOption.SOFT_BURST -> 0.76f
        IconShapeOption.CLOVER, IconShapeOption.PENTAGON -> 0.74f
        IconShapeOption.ARCH -> 0.82f
    }
    val maxDim = maxOf(metrics.contentW, metrics.contentH).coerceAtLeast(1).toFloat()
    val actualAreaRatio = (metrics.bboxFillRatio * (metrics.contentW.toFloat() * metrics.contentH.toFloat()) / (maxDim * maxDim))
        .coerceIn(0.28f, 1.0f)
    val opticalFraction = sqrt(shapeTargetArea / actualAreaRatio).coerceIn(0.84f, 0.98f)
    val targetBox = sizePx * opticalFraction
    val scale = minOf(targetBox / metrics.contentW.toFloat(), targetBox / metrics.contentH.toFloat())
    val dstW = (metrics.contentW * scale).roundToInt().coerceIn(1, sizePx)
    val dstH = (metrics.contentH * scale).roundToInt().coerceIn(1, sizePx)
    val dstLeft = (sizePx - dstW) / 2
    val dstTop = (sizePx - dstH) / 2
    outCanvas.drawBitmap(rawBitmap, srcRect, Rect(dstLeft, dstTop, dstLeft + dstW, dstTop + dstH), paint)
    return output
}

private fun fillTransparentCornersFromInnerEdge(
    bitmap: Bitmap,
    fallbackColor: Int
) {
    val w = bitmap.width
    val h = bitmap.height
    if (w < 8 || h < 8) return
    val src = IntArray(w * h)
    bitmap.getPixels(src, 0, w, 0, 0, w, h)
    val dst = src.copyOf()
    val cx = (w - 1) * 0.5f
    val cy = (h - 1) * 0.5f
    val maxSteps = (minOf(w, h) * 0.36f).roundToInt().coerceAtLeast(4)
    val opaqueFallback = (0xFF shl 24) or (fallbackColor and 0x00FFFFFF)

    for (y in 0 until h) {
        val rowOff = y * w
        for (x in 0 until w) {
            val px = src[rowOff + x]
            val a = (px ushr 24) and 0xFF
            if (a >= 248) continue
            val dx = cx - x
            val dy = cy - y
            val dist = sqrt(dx * dx + dy * dy)
            var found = 0
            if (dist >= 0.001f) {
                val ux = dx / dist
                val uy = dy / dist
                for (step in 1..maxSteps) {
                    val sx = (x + ux * step).roundToInt().coerceIn(0, w - 1)
                    val sy = (y + uy * step).roundToInt().coerceIn(0, h - 1)
                    val sp = src[sy * w + sx]
                    if (((sp ushr 24) and 0xFF) >= 235) {
                        val ix = (x + ux * (step + 2)).roundToInt().coerceIn(0, w - 1)
                        val iy = (y + uy * (step + 2)).roundToInt().coerceIn(0, h - 1)
                        val ip = src[iy * w + ix]
                        found = if (((ip ushr 24) and 0xFF) >= 235) ip else sp
                        break
                    }
                }
            }
            val fillRgb = if (found != 0) found else opaqueFallback
            dst[rowOff + x] = if (a < 180) {
                (0xFF shl 24) or (fillRgb and 0x00FFFFFF)
            } else {
                val fa = a / 255f
                val ba = 1f - fa
                val r = (((px ushr 16) and 0xFF) * fa + ((fillRgb ushr 16) and 0xFF) * ba).roundToInt().coerceIn(0, 255)
                val g = (((px ushr 8) and 0xFF) * fa + ((fillRgb ushr 8) and 0xFF) * ba).roundToInt().coerceIn(0, 255)
                val b = ((px and 0xFF) * fa + (fillRgb and 0xFF) * ba).roundToInt().coerceIn(0, 255)
                (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
    }
    bitmap.setPixels(dst, 0, w, 0, 0, w, h)
}

internal fun Drawable.toImageBitmap(maxSizePx: Int): ImageBitmap {
    val rawWidth = intrinsicWidth.takeIf { it > 0 } ?: maxSizePx
    val rawHeight = intrinsicHeight.takeIf { it > 0 } ?: maxSizePx
    val scale = minOf(1f, maxSizePx.toFloat() / maxOf(rawWidth, rawHeight).toFloat())
    val width = (rawWidth * scale).toInt().coerceAtLeast(1)
    val height = (rawHeight * scale).toInt().coerceAtLeast(1)
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val prevBounds = Rect(bounds)
    try {
        setBounds(0, 0, canvas.width, canvas.height)
        draw(canvas)
    } catch (t: Throwable) {
        bitmap.recycle()
        throw t
    } finally {
        bounds = prevBounds
    }
    return bitmap.asImageBitmap()
}
