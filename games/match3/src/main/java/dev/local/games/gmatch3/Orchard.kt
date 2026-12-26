package dev.local.games.gmatch3

import android.content.res.Resources
import android.graphics.*
import kotlin.math.*

/** Coordinates use the game's 360 × 602 logical canvas. */
internal class Orchard(resources: Resources) {
    private val scene = BitmapFactory.decodeResource(resources, R.drawable.match3_orchard)
    private val sheet = BitmapFactory.decodeResource(resources, R.drawable.match3_sprites)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val dst = RectF()
    private val leaf = Path().apply {
        moveTo(0f, -9f)
        quadTo(9f, 0f, 0f, 8f)
        quadTo(-9f, 0f, 0f, -9f)
        close()
    }
    // Tight bounds on the 792px nodpi atlas, in Board colour order.
    private val frames = arrayOf(
        Rect(36, 6, 246, 266), Rect(281, 33, 510, 259), Rect(553, 6, 750, 266),
        Rect(15, 280, 259, 508), Rect(278, 267, 501, 526), Rect(524, 293, 778, 504),
        Rect(23, 516, 248, 784), Rect(282, 517, 501, 784), Rect(525, 524, 779, 772)
    )

    fun sprite(c: Canvas, id: Int, x: Float, y: Float, size: Float) {
        val src = frames[id]
        val unit = size * .5f / max(src.width(), src.height())
        val w = src.width() * unit
        val h = src.height() * unit
        dst.set(x-w, y-h, x+w, y+h)
        c.drawBitmap(sheet, src, dst, paint)
    }

    fun background(c: Canvas) {
        val s = max(c.width.toFloat()/scene.width, c.height.toFloat()/scene.height)
        val dx = (c.width-scene.width*s)/2
        val dy = (c.height-scene.height*s)/2
        dst.set(dx, dy, c.width-dx, c.height-dy)
        c.drawBitmap(scene, null, dst, paint)
    }

    fun breeze(c: Canvas, seconds: Float, top: Float, bottom: Float) {
        // Draw behind the panels, so drifting petals never cover a move.
        repeat(5) { i ->
            val phase = seconds * (1.35f + i*.08f) + i
            val x = when (i) { 0 -> 18f; 1 -> 42f; 2 -> 309f; 3 -> 338f; else -> 66f }
            val height = 24f + (i%3)*10f
            c.save()
            c.translate(x, bottom+3)
            c.rotate(8f*sin(phase))
            paint.color = 0xff57821b.toInt()
            paint.strokeWidth = 2.5f
            c.drawLine(0f, 0f, 0f, -height, paint)
            c.drawOval(-11f, -height*.6f, 1f, -height*.35f, paint)
            sprite(c, 8, 0f, -height, 17f + i%3*4)
            c.restore()
        }
        repeat(4) { i ->
            val phase = (seconds + 5*i) % 20f
            if (phase >= 9f) return@repeat
            val p = phase/9f
            val x = 30f + i*88 + 27*sin(phase*1.6f+i) + 24*p
            c.save()
            c.translate(x, top-10 + (bottom-top+20)*p)
            c.rotate(phase*75 + 40*i)
            c.scale(.45f + .55f*abs(cos(phase*2)), 1f)
            paint.color = if (i%2 == 0) 0xffffcbce.toInt() else 0xff93bf35.toInt()
            if (i%2 == 0) c.drawOval(-4f,-6f,4f,6f,paint) else c.drawPath(leaf,paint)
            paint.color = 0xaaffffdc.toInt()
            paint.strokeWidth = 1f
            c.drawLine(0f, -4f, 0f, 6f, paint)
            c.restore()
        }
    }
}
