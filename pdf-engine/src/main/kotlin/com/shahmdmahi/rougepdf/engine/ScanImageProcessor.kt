package com.shahmdmahi.rougepdf.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt

/** Manual four-corner perspective warp and ColorMatrix filter processor for document scans. */
object ScanImageProcessor {

    fun warpAndFilter(source: Bitmap, corners: FourCorners, filter: ScanFilter): Bitmap {
        val warped = perspectiveWarp(source, corners)
        if (filter == ScanFilter.ORIGINAL) return warped
        val filtered = applyFilter(warped, filter)
        if (filtered !== warped) warped.recycle()
        return filtered
    }

    fun perspectiveWarp(source: Bitmap, corners: FourCorners): Bitmap {
        val w = source.width.toFloat()
        val h = source.height.toFloat()
        val tlx = corners.topLeft.x.coerceIn(0f, 1f) * w
        val tly = corners.topLeft.y.coerceIn(0f, 1f) * h
        val trx = corners.topRight.x.coerceIn(0f, 1f) * w
        val tryY = corners.topRight.y.coerceIn(0f, 1f) * h
        val brx = corners.bottomRight.x.coerceIn(0f, 1f) * w
        val bry = corners.bottomRight.y.coerceIn(0f, 1f) * h
        val blx = corners.bottomLeft.x.coerceIn(0f, 1f) * w
        val bly = corners.bottomLeft.y.coerceIn(0f, 1f) * h

        val topW = hypot((trx - tlx).toDouble(), (tryY - tly).toDouble())
        val botW = hypot((brx - blx).toDouble(), (bry - bly).toDouble())
        val leftH = hypot((blx - tlx).toDouble(), (bly - tly).toDouble())
        val rightH = hypot((brx - trx).toDouble(), (bry - tryY).toDouble())

        val outW = max(64, max(topW, botW).roundToInt()).coerceAtMost(2400)
        val outH = max(64, max(leftH, rightH).roundToInt()).coerceAtMost(3200)

        val src = floatArrayOf(tlx, tly, trx, tryY, brx, bry, blx, bly)
        val dst = floatArrayOf(0f, 0f, outW.toFloat(), 0f, outW.toFloat(), outH.toFloat(), 0f, outH.toFloat())
        val matrix = Matrix()
        val mapped = matrix.setPolyToPoly(src, 0, dst, 0, 4)
        if (!mapped) {
            return source.copy(Bitmap.Config.ARGB_8888, false)
        }
        val output = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(source, matrix, paint)
        return output
    }

    fun applyFilter(source: Bitmap, filter: ScanFilter): Bitmap {
        if (filter == ScanFilter.ORIGINAL) return source
        val colorMatrix = when (filter) {
            ScanFilter.ORIGINAL -> ColorMatrix()

            ScanFilter.GRAYSCALE -> ColorMatrix().apply { setSaturation(0f) }

            ScanFilter.DOCUMENT -> ColorMatrix(
                floatArrayOf(
                    1.2f, 0f, 0f, 0f, 10f,
                    0f, 1.2f, 0f, 0f, 10f,
                    0f, 0f, 1.2f, 0f, 10f,
                    0f, 0f, 0f, 1f, 0f,
                ),
            )

            ScanFilter.BLACK_AND_WHITE -> {
                val gray = ColorMatrix().apply { setSaturation(0f) }
                val contrast = ColorMatrix(
                    floatArrayOf(
                        3.0f, 0f, 0f, 0f, -255f,
                        0f, 3.0f, 0f, 0f, -255f,
                        0f, 0f, 3.0f, 0f, -255f,
                        0f, 0f, 0f, 1f, 0f,
                    ),
                )
                gray.postConcat(contrast)
                gray
            }
        }
        val output = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint().apply {
            colorFilter = ColorMatrixColorFilter(colorMatrix)
        }
        canvas.drawBitmap(source, 0f, 0f, paint)
        return output
    }
}
