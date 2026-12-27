package dev.local.balloons

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import kotlin.math.cos
import kotlin.math.sin

/** The 3 × 2 atlas follows the story cards. Each tile contains three detached parts. */
internal class BirdArt(atlas: Bitmap) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val tile = RectF(0f, 0f, 512f, 512f)
    private class Sheet(val bitmap: Bitmap) {
        private val size = bitmap.width / 3
        val tiles = Array(cards.size) { i ->
            val x = i % 3 * size
            val y = i / 3 * size
            Rect(x, y, x + size, y + size)
        }
        fun half() = Sheet(Bitmap.createScaledBitmap(bitmap, bitmap.width / 2, bitmap.height / 2, true))
    }

    // Filter in 2x steps to keep eyes and fine feathers from flickering at card size.
    private val full = Sheet(atlas)
    private val medium = full.half()
    private val small = medium.half()

    // Follow the transparent channel between cheek and wing, mirrored on the right.
    private class Parts(val index: Int, val speed: Float) {
        val left = Path().apply {
            moveTo(0f, 184f)
            if (index < 3) {
                lineTo(85f, 184f)
                lineTo(118f, 250f)
                lineTo(136f, 295f)
                lineTo(103f, 347f)
            } else {
                lineTo(80f, 198f)
                lineTo(106f, 250f)
                lineTo(127f, 300f)
                lineTo(90f, 356f)
            }
            lineTo(0f, 356f)
            close()
        }
        val right = Path().also { left.transform(Matrix().apply { setScale(-1f, 1f, 256f, 0f) }, it) }
    }

    private val parts = cards.mapIndexed { index, card ->
        val speed = when (card.kind) {
            Kind.BAD -> 9f
            Kind.CLOCK -> 12f
            Kind.BURST -> 15f
            Kind.FLASH -> 25f
            else -> 18f
        }
        card.kind to Parts(index, speed)
    }.toMap()

    fun draw(canvas: Canvas, kind: Kind, x: Float, y: Float, radius: Float, time: Float, pixelRadius: Float) = with(canvas) {
        val part = parts.getValue(kind)
        val sheet = when {
            pixelRadius <= 50f -> small
            pixelRadius <= 100f -> medium
            else -> full
        }
        val src = sheet.tiles[part.index]
        val phase = time * part.speed + kind.ordinal
        // A short downstroke followed by a slower recovery. Lift lags the wings.
        val stroke = 19f + 37f * sin(phase) + 6f * sin(2f * phase)
        val lift = 0.065f * cos(phase) + 0.045f * sin(phase * .5f)
        save()
        translate(x, y + radius * lift)
        rotate(4f * sin(phase * .25f))
        scale(radius / 200f, radius / 200f)
        translate(-256f, -256f)

        for (side in -1..1 step 2) {
            save()
            val shoulder = 256f + side * 104f
            translate(shoulder, 283f)
            rotate(side * stroke)
            translate(-256f - side * 155f, -284f)
            clipPath(if (side < 0) part.left else part.right)
            drawBitmap(sheet.bitmap, src, tile, paint)
            restore()
        }
        clipOutPath(part.left)
        clipOutPath(part.right)
        drawBitmap(sheet.bitmap, src, tile, paint)
        restore()
    }
}
