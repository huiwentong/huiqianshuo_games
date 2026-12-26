package dev.local.games.gsmartdraw

import android.content.Context
import android.graphics.*
import android.view.*
import kotlin.math.*

enum class Tool { LINE, BRUSH, STAMP, ERASE }

class Paper(context: Context) : View(context) {
    var tool = Tool.BRUSH
    var brush = 0
    var shape = 0
    var ink = palette[0]
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
    private val density = resources.displayMetrics.density
    private var unit = density
    private var scale = 1f
    private lateinit var page: Bitmap
    private lateinit var surface: Canvas
    private var savedGeneration = 0
    val generation get() = page.generationId
    val dirty get() = ::page.isInitialized && savedGeneration != generation
    fun saved(id: Int) { savedGeneration = id }

    private var active = -1
    private var moving = false
    private var startX = 0f
    private var startY = 0f
    private var endX = 0f
    private var endY = 0f
    private lateinit var tip: LazyTip
    private var spacing = 0f
    private var pending: Runnable? = null
    private var tapX = 0f
    private var tapY = 0f
    private var second = false
    private var tapTime = 0L

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        if (w <= 0 || h <= 0) return
        finishGesture()
        scale = min(1f, sqrt(1_600_000f / w / h))
        unit = density * scale
        val next = Bitmap.createBitmap(max(1,(w * scale).roundToInt()), max(1,(h * scale).roundToInt()), Bitmap.Config.ARGB_8888)
        next.eraseColor(Color.WHITE)
        surface = Canvas(next)
        if (::page.isInitialized) surface.drawBitmap(page, null, Rect(0,0,next.width,next.height), null)
        val preserveDirty = dirty
        page = next
        if (!preserveDirty) savedGeneration = generation
    }

    override fun onDraw(canvas: Canvas) {
        canvas.save()
        canvas.scale(1 / scale, 1 / scale)
        canvas.drawBitmap(page, 0f, 0f, null)
        if (active >= 0 && moving && tool == Tool.LINE) line(canvas)
        canvas.restore()
    }

    fun clearPage() {
        finishGesture()
        page.eraseColor(Color.WHITE)
        savedGeneration = generation
        invalidate()
    }

    fun snapshot(): Bitmap {
        finishGesture()
        return page.copy(Bitmap.Config.ARGB_8888, false)
    }

    fun finishGesture() {
        pending?.run()
        active = -1
        moving = false
        invalidate()
    }

    private fun line(c: Canvas) {
        paint.color = ink
        paint.strokeWidth = 4 * unit
        c.drawLine(startX, startY, endX, endY, paint)
    }

    private fun dab(x: Float, y: Float) {
        paint.color = ink
        when (tool) {
            Tool.LINE -> surface.drawCircle(x, y, 2 * unit, paint)
            Tool.STAMP -> stamp(surface, shape, x, y, 80 * unit, paint)
            Tool.ERASE -> surface.drawCircle(x, y, 19 * unit, paint.apply { color = Color.WHITE })
            Tool.BRUSH -> when (brush) {
                2 -> stamp(surface, 8, x, y, 24 * unit, paint)
                else -> surface.drawCircle(x, y, (if (brush == 0) 7 else 15) * unit, paint)
            }
        }
        invalidate()
    }

    private fun advance(x: Float, y: Float, last: Boolean = false) {
        endX = x
        endY = y
        if (!moving && hypot(x - startX, y - startY) < 4 * unit) return
        if (!moving) {
            pending?.run()
            moving = true
            if (tool != Tool.LINE) dab(startX, startY)
        }
        if (tool == Tool.LINE) { invalidate(); return }
        if (tool == Tool.STAMP) return
        val a = tip.x
        val b = tip.y
        if (last) { tip.x = x; tip.y = y } else tip.follow(x, y)
        if (tool == Tool.BRUSH && brush == 2) {
            val length = hypot(tip.x - a, tip.y - b)
            val interval = 26 * unit
            var distance = interval - spacing
            while (distance <= length && length > 0) {
                dab(a + (tip.x - a) * distance / length, b + (tip.y - b) * distance / length)
                distance += interval
            }
            spacing = (spacing + length) % interval
        } else {
            paint.color = if (tool == Tool.ERASE) Color.WHITE else ink
            paint.strokeWidth = unit * when {
                tool == Tool.ERASE -> 38
                brush == 0 -> 14
                else -> 30
            }
            surface.drawLine(a, b, tip.x, tip.y, paint)
        }
        invalidate()
    }

    private fun tap(x: Float, y: Float, time: Long) {
        if (second && pending != null) {
            removeCallbacks(pending)
            pending = null
            val w = page.width
            val h = page.height
            val pixels = IntArray(w * h)
            page.getPixels(pixels, 0, w, 0, 0, w, h)
            if (fillClosed(pixels, w, tapX.toInt(), tapY.toInt(), ink)) {
                page.setPixels(pixels, 0, w, 0, 0, w, h)
                invalidate()
            }
            return
        }
        tapX = x
        tapY = y
        tapTime = time
        pending = Runnable {
            removeCallbacks(pending)
            pending = null
            dab(x, y)
        }
        postDelayed(pending, ViewConfiguration.getDoubleTapTimeout().toLong())
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.actionMasked == MotionEvent.ACTION_DOWN) {
            active = e.getPointerId(0)
            moving = false
            startX = e.x * scale
            startY = e.y * scale
            tip = LazyTip(startX, startY, 8 * unit)
            spacing = 0f
            second = pending != null && e.eventTime - tapTime <= ViewConfiguration.getDoubleTapTimeout() &&
                hypot(startX - tapX, startY - tapY) < 24 * unit
            if (second) removeCallbacks(pending) else pending?.run()
            return true
        }
        val i = e.findPointerIndex(active)
        if (e.actionMasked == MotionEvent.ACTION_CANCEL) finishGesture()
        else if (i >= 0) {
            val x = e.getX(i) * scale
            val y = e.getY(i) * scale
            when (e.actionMasked) {
                MotionEvent.ACTION_MOVE -> {
                    for (j in 0 until e.historySize) advance(e.getHistoricalX(i,j) * scale, e.getHistoricalY(i,j) * scale)
                    advance(x, y)
                }
                MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_UP -> if (i == e.actionIndex) {
                    advance(x, y, true)
                    if (!moving) tap(startX, startY, e.eventTime)
                    else if (tool == Tool.LINE) line(surface)
                    active = -1
                    invalidate()
                }
            }
        }
        return true
    }
}
