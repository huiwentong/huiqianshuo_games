package dev.local.balloons.lobby

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader

/** Small paper decorations in local dp coordinates. Text and hit targets belong to Compose. */
internal class LobbyArt {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()

    private fun fill(color: Long): Paint {
        paint.color = color.toInt()
        return paint
    }

    private fun Canvas.spark(x: Float, y: Float, r: Float, color: Long) {
        path.rewind()
        path.moveTo(x, y - r)
        path.quadTo(x + .16f * r, y - .16f * r, x + r * .78f, y)
        path.quadTo(x + .16f * r, y + .16f * r, x, y + r)
        path.quadTo(x - .16f * r, y + .16f * r, x - .78f * r, y)
        path.quadTo(x - .16f * r, y - .16f * r, x, y - r)
        drawPath(path, fill(color))
    }

    fun postcard(canvas: Canvas, w: Float, h: Float, art: Float) = with(canvas) {
        val radius = minOf(w * .09f, 28f)
        // Symmetric diagonal airmail bands end before the rounded corners.
        val count = ((w - 2 * radius) / 25f).toInt().coerceAtLeast(3)
        val step = (w - 2 * radius) / count
        for (i in 0 until count) {
            val x = radius + step * i
            val color = if (i % 2 == 0) 0xFFF16B55 else 0xFF48AED7
            for (y in listOf(0f, h - 6)) {
                path.rewind()
                path.moveTo(x + 5, y)
                path.rLineTo(step * .58f, 0f)
                path.rLineTo(-5f, 6f)
                path.rLineTo(-step * .58f, 0f)
                drawPath(path, fill(color))
            }
        }
        val x = w / 2
        val y = 14 + art / 2
        val r = minOf(w * .43f, art * .63f)
        paint.shader = RadialGradient(x, y, r, 0xFFFFDF84.toInt(), 0x00FFEB97, Shader.TileMode.CLAMP)
        drawCircle(x, y, r, paint)
        paint.shader = null
        spark(x - r, y - .34f * r, r * .11f, 0xFFFFB520)
        spark(x + .88f * r, y - .55f * r, r * .075f, 0xFF60C4D5)
        spark(x + .98f * r, y + .29f * r, r * .115f, 0xFFFFB520)
        drawCircle(x - .92f * r, y + .38f * r, r * .036f, fill(0xFF71D5BF))
        drawCircle(x + .78f * r, y - .68f * r, r * .029f, fill(0xFFFF8971))
    }

    fun flourish(canvas: Canvas, w: Float, h: Float) = with(canvas) {
        for (side in listOf(-1, 1)) {
            val x = w / 2 + side * (w / 2 - 10)
            spark(x, h / 2, 9f, 0xFFFFDB6D)
            drawCircle(x - side * 11f, h / 2, 2f, fill(0xFFFFF2C5))
        }
    }

    fun seal(canvas: Canvas) = with(canvas) {
        drawCircle(10f, 10f, 10f, fill(0xFFFFFCED))
        drawCircle(10f, 10f, 8.5f, fill(0xFFE94D39))
        paint.strokeWidth = 2.1f
        paint.strokeCap = Paint.Cap.ROUND
        drawLine(6f, 10f, 9f, 13f, fill(0xFFFFFFFF))
        drawLine(9f, 13f, 14f, 7.5f, paint)
    }

    fun cup(canvas: Canvas) = with(canvas) {
        paint.strokeWidth = 2f
        paint.style = Paint.Style.STROKE
        drawRoundRect(1f, 4f, 19f, 10f, 3f, 3f, fill(0xFFE38A1B))
        paint.style = Paint.Style.FILL
        drawRect(9f, 10f, 11f, 17f, paint)
        drawRoundRect(5f, 16f, 15f, 19f, 1.5f, 1.5f, paint)
        paint.shader = LinearGradient(4f, 4f, 16f, 10f, 0xFFFFE876.toInt(),
            0xFFFFA317.toInt(), Shader.TileMode.CLAMP)
        drawOval(4f, 1f, 16f, 14f, paint)
        drawRect(4f, 2f, 16f, 7f, paint)
        paint.shader = null
        drawRoundRect(3f, 1f, 17f, 3.5f, 1f, 1f, fill(0xFFFFBB20))
        spark(10f, 8f, 3.6f, 0xFFFFFEF2)
    }

    fun play(canvas: Canvas, skip: Boolean) = with(canvas) {
        path.rewind()
        path.moveTo(4f, 3f)
        path.lineTo(15f, 10f)
        path.lineTo(4f, 17f)
        path.close()
        paint.strokeJoin = Paint.Join.ROUND
        paint.strokeWidth = 2f
        paint.style = Paint.Style.FILL_AND_STROKE
        drawPath(path, fill(0xFFFFFFFF))
        paint.style = Paint.Style.FILL
        if (skip) drawRoundRect(16f, 2f, 19f, 18f, 1.5f, 1.5f, paint)
    }
}
