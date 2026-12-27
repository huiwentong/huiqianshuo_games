package dev.local.games.gsmartdraw

import android.graphics.*
import kotlin.math.*

enum class Tool { PENCIL, BRUSH, STAMP, ERASE, MOVE, SMEAR }
val sizes = listOf(7, 14, 24, 38)
val styles = listOf("毛笔", "毛刷", "喷漆", "点点")

internal class Line(private val x: Float, private val y: Float, width: Float, color: Int) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        strokeWidth = width
        style = Paint.Style.STROKE
    }
    private val path = Path().apply { moveTo(x,y) }
    private var a = x
    private var b = y
    fun extend(u: Float,v: Float) {
        path.quadTo(a,b,(a+u)/2,(b+v)/2)
        a = u
        b = v
    }
    fun finish() { if (!path.isEmpty) path.lineTo(a,b) }
    fun draw(c: Canvas) {
        if (path.isEmpty) c.drawPoint(x,y,paint) else c.drawPath(path,paint)
    }
}

// Android adapter for the same raster engine used by the preview and JVM tests.
internal class BrushLayer(
    style: Int, width: Float, color: Int, w: Int, h: Int, x: Float, y: Float,
    private val unit: Float = 1f, private var time: Long = 0L,
    source: Bitmap? = null, strength: Float = .72f
) {
    val stroke = PaintStroke(style,width,color,w,h,x,y,strength,source?.let { bitmap ->
        { tile, pixels ->
            bitmap.getPixels(pixels,0,TILE,tile.x,tile.y,min(TILE,w-tile.x),min(TILE,h-tile.y))
        }
    })
    private var prevX = x
    private var prevY = y
    private var speed = 0f
    private val images = mutableListOf<Bitmap>()

    fun extend(x: Float,y: Float,now: Long,pressure: Float) {
        val d = hypot(x-prevX,y-prevY)
        val dt = max(1L,now-time)
        speed += (d*1000f/(unit*dt)-speed)*(1-exp(-dt/32f))
        stroke.extend(x,y,speed,pressure)
        prevX = x
        prevY = y
        time = now
    }

    fun draw(c: Canvas) {
        for ((i,tile) in stroke.patches.withIndex()) {
            if (i == images.size) images.add(Bitmap.createBitmap(TILE,TILE,Bitmap.Config.ARGB_8888))
            val bitmap = images[i]
            if (tile.dirty) {
                bitmap.setPixels(tile.ink,0,TILE,0,0,TILE,TILE)
                tile.dirty = false
            }
            c.drawBitmap(bitmap,tile.x.toFloat(),tile.y.toFloat(),null)
        }
    }
}
