package dev.local.games.gsmartdraw

import android.graphics.*
import kotlin.math.*
import kotlin.random.Random

enum class Tool { PENCIL, BRUSH, STAMP, ERASE, MOVE }
val sizes = listOf(7, 14, 24, 38)
val styles = listOf("毛笔", "毛刷", "喷漆", "点点")

// One retained trace per pointer. Spray samples are generated once, never on redraw.
class Trace(private val style: Int, private val width: Float, color: Int, x: Float, y: Float) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        strokeWidth = width
    }
    private val path = Path()
    private val step = max(.65f, width * when (style) {
        3 -> 1.55f
        2 -> .16f
        else -> .08f
    })
    private var next = step
    private var a = x
    private var b = y
    private var radius = width * .45f

    init {
        path.moveTo(x,y)
        when (style) {
            -1 -> paint.style = Paint.Style.STROKE
            1 -> {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = max(1f,width/9)
            }
            else -> sample(x,y,0f)
        }
    }

    private fun sample(x: Float, y: Float, distance: Float) {
        when (style) {
            0 -> {
                val target = width * (.52f - .32f * min(1f, distance / width))
                radius += (target - radius) * .23f
                path.addCircle(x,y,radius,Path.Direction.CW)
            }
            2 -> repeat(10) {
                val angle = Random.nextFloat() * 2 * PI.toFloat()
                val r = sqrt(Random.nextFloat()) * width * .85f
                path.addCircle(x+r*cos(angle),y+r*sin(angle),max(.7f,width*.042f),Path.Direction.CW)
            }
            3 -> path.addCircle(x,y,width*.45f,Path.Direction.CW)
        }
    }

    fun extend(x: Float, y: Float) {
        val length = hypot(x-a,y-b)
        if (length == 0f) return
        if (style == -1 || style == 1) path.lineTo(x,y)
        else {
            while (next <= length) {
                sample(a+(x-a)*next/length,b+(y-b)*next/length,length)
                next += step
            }
            next -= length
        }
        a = x
        b = y
    }

    fun draw(c: Canvas) {
        if (style == 1) {
            for (i in -3..3) {
                c.save()
                c.translate(i*width*.135f,i*width*.08f)
                if (path.isEmpty) c.drawPoint(a,b,paint) else c.drawPath(path,paint)
                c.restore()
            }
        } else if (style == -1 && path.isEmpty) c.drawPoint(a,b,paint)
        else c.drawPath(path,paint)
    }
}
