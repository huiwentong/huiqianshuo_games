package dev.local.games.gsmartdraw

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.view.*
import kotlin.math.*

class Paper(context: Context) : View(context) {
    var tool = Tool.BRUSH
    var brush = 0
    var thickness = 1
    var shape = 0
    var ink = palette[0]
    private var unit = resources.displayMetrics.density
    private var scale = 1f
    private var insetX = 0f
    private var insetY = 0f
    private var paperInUse = false
    private lateinit var page: Bitmap
    private val draft = Draft(context.filesDir)
    private val autoSave = Runnable { draft.submit(page) }

    fun flushDraft(): Boolean {
        finishGesture()
        removeCallbacks(autoSave)
        return !paperInUse || draft.flush(page)
    }

    fun closeDraft() {
        removeCallbacks(autoSave)
        draft.close()
    }

    private val active = mutableMapOf<Int, Gesture>()
    private var pending: Gesture? = null
    private var tapTime = 0L
    private val timeout = ViewConfiguration.getDoubleTapTimeout().toLong()
    private val commitTap = Runnable { flushTap() }
    private var history = UndoHistory<Bitmap>(1)
    private val fade = Paint()
    private var previous: Bitmap? = null
    private var reveal: PointF? = null
    private val circle = Path()
    private val transition = ValueAnimator.ofFloat(0f,1f).apply {
        duration = 260
        addUpdateListener {
            if (it.animatedFraction >= 1f) previous = null
            invalidate()
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        if (w <= 0 || h <= 0) return
        finishGesture()
        if (!::page.isInitialized) draft.load()?.let {
            page = it
            paperInUse = true
            history = UndoHistory((24*1024*1024 / page.byteCount).coerceIn(1,24))
        }
        // Keep the bitmap and undo stack in one coordinate space across rotations.
        if (paperInUse) {
            scale = max(page.width.toFloat()/w, page.height.toFloat()/h)
            insetX = (w-page.width/scale)/2
            insetY = (h-page.height/scale)/2
            unit = resources.displayMetrics.density * scale
            return
        }
        scale = min(1f,sqrt(1_600_000f / w / h))
        unit = resources.displayMetrics.density * scale
        val next = Bitmap.createBitmap(max(1,(w*scale).roundToInt()),max(1,(h*scale).roundToInt()),Bitmap.Config.ARGB_8888)
        next.eraseColor(Color.WHITE)
        page = next
        history = UndoHistory((24*1024*1024 / page.byteCount).coerceIn(1,24))
    }

    override fun onDraw(canvas: Canvas) {
        if (!::page.isInitialized) return
        canvas.save()
        if (insetX > 1 || insetY > 1) canvas.drawColor(0xffcde5e0.toInt())
        canvas.translate(insetX,insetY)
        canvas.scale(1/scale,1/scale)
        canvas.clipRect(0,0,page.width,page.height)
        canvas.drawBitmap(page,0f,0f,null)
        previous?.let { old ->
            val fraction = transition.animatedFraction
            canvas.save()
            reveal?.let {
                circle.rewind()
                circle.addCircle(it.x,it.y,hypot(page.width.toFloat(),page.height.toFloat())*fraction,Path.Direction.CW)
                canvas.clipOutPath(circle)
            }
            fade.alpha = if (reveal == null) ((1-fraction)*255).toInt() else 255
            canvas.drawBitmap(old,0f,0f,fade)
            canvas.restore()
        }
        pending?.takeIf { it.kind == Tool.STAMP }?.draw(canvas)
        for (g in active.values) if (g.moving || g.kind == Tool.STAMP) g.draw(canvas)
        canvas.restore()
    }

    private fun change(next: Bitmap, animate: Boolean = false, center: PointF? = null) {
        paperInUse = true
        transition.cancel()
        previous = if (animate) page else null
        reveal = center
        page = next
        if (animate) transition.start()
        removeCallbacks(autoSave)
        postDelayed(autoSave, 500L)
        invalidate()
    }

    fun undo(): Boolean {
        flushTap()
        if (active.values.any { it.kind == Tool.MOVE }) return false
        val last = history.pop() ?: return false
        change(last,true)
        return true
    }

    fun clearPage() {
        finishGesture()
        history.push(page)
        val blank = Bitmap.createBitmap(page.width,page.height,Bitmap.Config.ARGB_8888)
        blank.eraseColor(Color.WHITE)
        change(blank,true)
    }

    fun snapshot(): Bitmap {
        finishGesture()
        return page.copy(Bitmap.Config.ARGB_8888,false)
    }

    fun flushTap() {
        removeCallbacks(commitTap)
        pending?.let { commit(it) }
        pending = null
    }

    fun finishGesture() {
        flushTap()
        for (g in active.values) if (g.moving) commit(g)
        active.clear()
        transition.end()
        previous = null
        invalidate()
    }

    private fun pixels() = IntArray(page.width*page.height).also {
        page.getPixels(it,0,page.width,0,0,page.width,page.height)
    }

    private fun fill(g: Gesture) {
        val data = pixels()
        if (fillClosed(data,page.width,g.x.toInt(),g.y.toInt(),g.color,palette)) {
            history.push(page)
            change(Bitmap.createBitmap(data,page.width,page.height,Bitmap.Config.ARGB_8888),true,PointF(g.x,g.y))
        }
    }

    private fun commit(g: Gesture) {
        if (g.kind == Tool.MOVE && (g.cut == null || !g.moving)) return
        val next = page.copy(Bitmap.Config.ARGB_8888,true)
        g.draw(Canvas(next))
        history.push(page)
        change(next)
    }

    private inner class Gesture(val x: Float, val y: Float, var first: Gesture?) {
        val kind = tool
        val color = ink
        private val index = shape
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ink }
        private val tip = LazyTip(x,y,6*unit)
        private var dx = 0f
        private var dy = 0f
        var moving = false
        private val trace = when (kind) {
            Tool.PENCIL -> Trace(-1,4*unit,color,x,y)
            Tool.ERASE -> Trace(-1,38*unit,Color.WHITE,x,y)
            Tool.BRUSH -> Trace(brush,sizes[thickness]*unit,color,x,y)
            else -> null
        }
        private var left = 0
        private var top = 0
        val cut = if (kind == Tool.MOVE) {
            island(pixels(),page.width,x.toInt(),y.toInt())?.let {
                left = it.left
                top = it.top
                Bitmap.createBitmap(it.pixels,it.w,it.h,Bitmap.Config.ARGB_8888)
            }
        } else null

        fun advance(a: Float,b: Float,last: Boolean = false) {
            dx = a-x
            dy = b-y
            if (!moving && hypot(dx,dy) < 4*unit) return
            if (!moving) {
                first?.let { commit(it) }
                first = null
                moving = true
            }
            if (trace != null) {
                if (last) trace.extend(a,b)
                else {
                    tip.follow(a,b)
                    trace.extend(tip.x,tip.y)
                }
            }
        }

        fun draw(c: Canvas) {
            trace?.draw(c)
            if (kind == Tool.STAMP) {
                val size = if (moving) max(16*unit,2*hypot(dx,dy)) else 80*unit
                c.save()
                if (moving) c.rotate(stampAngle(dx,dy),x,y)
                stamp(c,index,x,y,size,paint)
                c.restore()
            }
            cut?.let {
                paint.colorFilter = PorterDuffColorFilter(Color.WHITE,PorterDuff.Mode.SRC_IN)
                c.drawBitmap(it,left.toFloat(),top.toFloat(),paint)
                paint.colorFilter = null
                val a = (left+dx).roundToInt().coerceIn(0,page.width-it.width)
                val b = (top+dy).roundToInt().coerceIn(0,page.height-it.height)
                c.drawBitmap(it,a.toFloat(),b.toFloat(),paint)
            }
        }
    }

    private fun paperX(x: Float) = (x-insetX)*scale
    private fun paperY(y: Float) = (y-insetY)*scale

    private fun down(e: MotionEvent) {
        val i = e.actionIndex
        val x = paperX(e.getX(i))
        val y = paperY(e.getY(i))
        if (x < 0 || y < 0 || x >= page.width || y >= page.height) return
        // A second simultaneous finger is never the second tap of a double tap.
        val first = pending?.takeIf {
            e.eventTime-tapTime <= timeout && hypot(x-it.x,y-it.y) < 24*unit
        }
        if (first != null) {
            removeCallbacks(commitTap)
            pending = null
        } else flushTap()
        if (tool == Tool.MOVE && active.values.any { it.kind == Tool.MOVE }) return
        active[e.getPointerId(i)] = Gesture(x,y,first)
    }

    private fun up(e: MotionEvent) {
        val i = e.actionIndex
        val g = active.remove(e.getPointerId(i)) ?: return
        g.advance(paperX(e.getX(i)),paperY(e.getY(i)),true)
        flushTap()
        when {
            g.moving -> commit(g)
            g.first != null -> fill(g.first!!)
            else -> {
                pending = g
                tapTime = e.eventTime
                postDelayed(commitTap,timeout)
            }
        }
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> down(e)
            MotionEvent.ACTION_MOVE -> for (i in 0 until e.pointerCount) {
                val g = active[e.getPointerId(i)] ?: continue
                for (j in 0 until e.historySize)
                    g.advance(paperX(e.getHistoricalX(i,j)),paperY(e.getHistoricalY(i,j)))
                g.advance(paperX(e.getX(i)),paperY(e.getY(i)))
            }
            MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_UP -> up(e)
            MotionEvent.ACTION_CANCEL -> active.clear()
        }
        invalidate()
        return true
    }
}
