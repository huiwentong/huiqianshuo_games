package dev.local.balloons.lobby

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.LightingColorFilter
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** Paper cutouts in source-pixel coordinates. Both atlases are drawable-nodpi, 1254 × 1254. */
internal class CloudPostOffice(
    private val sky: Bitmap, characters: Bitmap, toys: Bitmap
) {
    private class Cutout(val sheet: Bitmap, val bounds: Rect) {
        val aspect = bounds.height().toFloat() / bounds.width()
    }

    private val fox = Cutout(characters, Rect(49, 72, 609, 544))
    private val bunny = Cutout(characters, Rect(738, 14, 1134, 608))
    private val house = Cutout(characters, Rect(30, 660, 604, 1224))
    private val sun = Cutout(characters, Rect(659, 676, 1205, 1194))
    private val wheel = Cutout(toys, Rect(52, 59, 590, 595))
    private val letter = Cutout(toys, Rect(660, 177, 1205, 496))
    private val cloud = Cutout(toys, Rect(31, 757, 612, 1101))
    private val paperPlane = Cutout(toys, Rect(663, 742, 1211, 1129))
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val target = RectF()
    private val skyCrop = Rect()
    private val aqua = LightingColorFilter(0xff79dfef.toInt(), 0)
    private val distant = LightingColorFilter(0xff9cdaff.toInt(), 0)

    private fun Canvas.place(
        part: Cutout, x: Float, y: Float, width: Float, angle: Float = 0f,
        tint: ColorFilter? = null, opacity: Int = 255
    ) {
        val half = width * .5f
        val h = half * part.aspect
        target.set(x - half, y - h, x + half, y + h)
        if (angle != 0f) {
            save()
            rotate(angle, x, y)
        }
        paint.colorFilter = tint
        paint.alpha = opacity
        drawBitmap(part.sheet, part.bounds, target, paint)
        paint.colorFilter = null
        paint.alpha = 255
        if (angle != 0f) restore()
    }

    // Local coordinates use the plane's original art units, so the propeller stays on its axle.
    private fun Canvas.fly(x: Float, y: Float, width: Float, pitch: Float, turn: Float) {
        save()
        translate(x, y)
        val scale = width / fox.bounds.width()
        scale(scale, scale)
        rotate(pitch)
        place(fox, 0f, 0f, 560f)
        translate(-226f, 49f)
        save()
        scale(.56f, 1f)
        rotate(turn)
        paint.color = 0xffac521c.toInt()
        drawRoundRect(-14f, -113f, 14f, 113f, 14f, 14f, paint)
        paint.color = 0xffffd587.toInt()
        drawRoundRect(-12f, -111f, 12f, 111f, 12f, 12f, paint)
        restore()
        paint.color = 0xffaf5016.toInt()
        drawCircle(0f, 0f, 17f, paint)
        paint.color = 0xffffb529.toInt()
        drawCircle(-1f, -2f, 14f, paint)
        paint.color = 0xffffe79e.toInt()
        drawCircle(-4f, -5f, 6f, paint)
        restore()
    }

    private fun Canvas.postOffice(x: Float, y: Float, span: Float, turn: Float) {
        save()
        translate(x, y)
        scale(span, span)
        paint.color = 0xff91501e.toInt()
        drawRoundRect(-.35f, -.48f, -.306f, .15f, .018f, .018f, paint)
        paint.color = 0xffe69a47.toInt()
        drawRect(-.344f, -.46f, -.321f, .12f, paint)
        place(house, .035f, 0f, .93f)
        place(wheel, -.328f, -.418f, .49f, turn)
        restore()
    }

    /** One complete cycle. All periodic motions use integral multiples of the same phase.
     * Travelling objects wrap only when fully outside the viewport. */
    fun draw(
        canvas: Canvas, w: Float, h: Float, millis: Long, compact: Boolean,
        topInset: Float, margin: Float
    ) = with(canvas) {
        val phase = (millis % PERIOD_MS).toFloat() / PERIOD_MS
        val t = phase * (2 * PI).toFloat()
        val unit = min(w, h)
        val side = min(w * .19f, h * .315f)
        val phonePortrait = compact && w <= h
        val upper = if (phonePortrait) topInset + (h - topInset) * .116f else min(h * .145f, unit * .21f)
        val lower = if (compact) h * .825f else h - min(h * .15f, unit * .20f)

        // Crop just the distant sky. Foreground pieces keep their proportions when rotating.
        val crop = min(sky.width / w, sky.height / h)
        val dx = ((sky.width - w * crop) / 2).toInt()
        val dy = ((sky.height - h * crop) / 2).toInt()
        skyCrop.set(dx, dy, sky.width - dx, sky.height - dy)
        target.set(0f, 0f, w, h)
        drawBitmap(sky, skyCrop, target, paint)

        // Slow, distant clouds travel a full screen length; near clouds bob at different speeds.
        for (i in 0..2) {
            val span = unit * (.20f + i * .036f)
            val x = ((phase + i * .33f) % 1f) * (w + span) - span / 2
            place(cloud, x, h * (.24f + .236f * i), span, tint = distant, opacity = 86)
        }
        val sunSize = if (phonePortrait) w * .135f else minOf(w * .15f, unit * .25f, margin)
        place(sun, sunSize * .44f, upper, sunSize, 6f * sin(t * 2))
        place(cloud, sunSize * (.32f + .15f * sin(t)), upper + sunSize * .38f, sunSize * .94f)
        place(cloud, w - side * (.83f + .18f * cos(t)), upper - .12f * side, side * .85f)
        val balloon = minOf(w * (if (phonePortrait) .115f else .128f), unit * .19f, margin * .8f)
        val bx = w - balloon * (.66f + .075f * sin(2 * t))
        val by = maxOf(upper, .89f * balloon) + .095f * balloon * sin(3 * t)
        place(bunny, bx, by, balloon, 4f * sin(3 * t + .9f))
        place(letter, bx - .72f * balloon, by + balloon * (.37f + .078f * cos(4 * t)),
            balloon * .4f, 9f * sin(5 * t))

        // A folded plane draws a short dotted paper trail along its flight path.
        val span = unit * .093f
        val travel = (phase * 2f + .24f) % 1f
        val px = travel * (w + 4f * span) - span
        val py = upper + .032f * unit * sin(4 * t + .8f)
        paint.color = 0xffffefd0.toInt()
        for (i in 1..7) {
            paint.alpha = 208 - 23 * i
            drawCircle(px - span * (.35f + .19f * i), py + span * (.12f + .1f * sin(t * 6 + i * .62f)),
                span * .026f, paint)
        }
        place(paperPlane, px, py, span, 12f + 8f * cos(t * 4 + .8f))

        // Overlapping scalloped layers give the cloud banks depth at the lower corners.
        for (i in 0..5) {
            val edge = kotlin.math.abs(i - 2.5f) / 2.5f
            val y = h + unit * (.055f - .098f * edge + .012f * cos(t + i))
            place(cloud, w * (.2f * i + .018f * sin(t + i)), y,
                w * (.31f + .042f * sin(2.4f * i)), tint = aqua)
        }
        // Keep the propeller and windmill in the margins outside the game and score cards.
        val building = if (phonePortrait) w * .215f else minOf(w * .16f, h * .27f, margin * .96f)
        postOffice(.51f * building, lower + .012f * unit * sin(2 * t), building,
            phase * 1080f + 8f * sin(4 * t))
        val plane = if (phonePortrait) w * .203f else minOf(w * .148f, h * .26f, margin * .86f)
        val x = w - plane * (.595f + .05f * cos(2 * t))
        val y = lower - (if (compact) 0f else unit * .04f) + .02f * unit * sin(4 * t + .3f)
        place(letter, x + plane * .465f, y + plane * (.25f + .07f * sin(6 * t)),
            .2f * plane, 12f * cos(5 * t))
        fly(x, y, plane, 4f * cos(4 * t + .3f), phase * 21600f)
        for (i in 0..6) {
            val edge = kotlin.math.abs(i - 3) / 3f
            place(cloud, w * (i / 6f + .021f * sin(2 * t + i)), h + unit * (.063f - .054f * edge),
                w * (.266f + .032f * cos(2.2f * i)))
        }
    }

    companion object {
        const val PERIOD_MS = 24_000L
    }
}
