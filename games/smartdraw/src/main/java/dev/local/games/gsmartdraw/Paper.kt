package dev.local.games.gsmartdraw

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.view.*
import kotlin.math.*

class Paper(context: Context) : View(context) {
    internal val art = ToyArt(resources)
    var smearSize = 2
    var smearStrength = .72f
    private var sampleTime = 0L
    private var pressure = 1f
    var tool = Tool.BRUSH
        set(value) {
            if (field != value && (field == Tool.MOVE || value == Tool.MOVE)) finishGesture()
            field = value
        }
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

    private val active = mutableMapOf<Int, Gesture>() // Only MOVE can share a gesture.
    private val drawing = FingerStrokes<Gesture>(
        create = { x,y,solo -> Gesture(x,y,takeTap(x,y,solo)) },
        extend = { stroke,x,y -> stroke.advance(x,y) },
        finish = { stroke,canTap -> complete(stroke,canTap) },
        smooth = { it.kind != Tool.STAMP },
        keepTip = { it.liveTip }
    )
    private var eventTime = 0L
    // Remove all held islands before drawing any previews. This lets two
    // children exchange positions without erasing one another's artwork.
    private var moveBase: Bitmap? = null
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
        canvas.drawBitmap(moveBase ?: page,0f,0f,null)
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
        pending?.takeIf { it.kind != Tool.MOVE }?.draw(canvas)
        drawing.preview { it.draw(canvas) }
        for (g in active.values.distinct()) if (g.transform != null) g.draw(canvas)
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
        drawing.finishAll()
        for (g in active.values.distinct()) {
            active.values.removeAll { it === g }
            if (g.transform != null) land(g) else if (g.moving) commit(g)
        }
        moveBase = null
        transition.end()
        previous = null
        invalidate()
    }

    private fun pixels(source: Bitmap = page) = IntArray(page.width*page.height).also {
        source.getPixels(it,0,page.width,0,0,page.width,page.height)
    }

    private fun fill(g: Gesture) {
        val data = pixels()
        if (fillClosed(data,page.width,g.x.toInt(),g.y.toInt(),g.color,palette)) {
            history.push(page)
            change(Bitmap.createBitmap(data,page.width,page.height,Bitmap.Config.ARGB_8888),true,PointF(g.x,g.y))
        }
    }

    private fun commit(g: Gesture) {
        if (g.kind == Tool.MOVE) return
        g.finish()
        if (g.kind == Tool.SMEAR && g.layer?.stroke?.marked != true) return
        val next = page.copy(Bitmap.Config.ARGB_8888,true)
        g.draw(Canvas(next))
        history.push(page)
        change(next)
    }

    private fun land(g: Gesture) {
        val background = checkNotNull(moveBase)
        val changed = g.transform?.changed == true
        if (changed) g.draw(Canvas(background)) else g.original(Canvas(background))
        val held = active.values.distinct().filter { it.transform != null }
        if (held.isEmpty()) moveBase = null
        if (!changed) return
        val next = if (held.isEmpty()) background else {
            val snapshot = background.copy(Bitmap.Config.ARGB_8888,true)
            val c = Canvas(snapshot)
            held.forEach { it.original(c) }
            snapshot
        }
        history.push(page)
        change(next)
    }

    private inner class Gesture(val x: Float, val y: Float, var first: Gesture?) {
        val kind = tool
        val liveTip = kind == Tool.BRUSH && brush in 0..1
        val color = ink
        private val index = shape
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ink }
        private var dx = 0f
        private var dy = 0f
        var moving = false
        private val trace = when (kind) {
            Tool.PENCIL -> Line(x,y,4*unit,color)
            Tool.ERASE -> Line(x,y,38*unit,Color.WHITE)
            else -> null
        }
        val layer = when(kind) {
            Tool.BRUSH -> BrushLayer(brush,sizes[thickness]*unit,color,page.width,page.height,x,y,unit,eventTime)
            Tool.SMEAR -> BrushLayer(SMUDGE,sizes[smearSize]*unit*1.8f,color,page.width,page.height,x,y,
                unit,eventTime,page,smearStrength)
            else -> null
        }

        fun finish() {
            trace?.finish()
            layer?.stroke?.finish()
        }
        private var left = 0
        private var top = 0
        private var cut: Bitmap? = null
        var transform: MoveTransform? = null
            private set

        fun select(point: Touch): Boolean {
            val base = moveBase ?: page
            val a = floor(point.x).toInt()
            val b = floor(point.y).toInt()
            if (a !in 0 until base.width || b !in 0 until base.height || base.getPixel(a,b) == Color.WHITE) return false
            val part = island(pixels(base),base.width,a,b) ?: return false
            left = part.left
            top = part.top
            cut = Bitmap.createBitmap(part.pixels,part.w,part.h,Bitmap.Config.ARGB_8888)
            transform = MoveTransform(Touch(left+part.w/2f,top+part.h/2f),part.w,part.h,
                page.width,page.height,point)
            val background = moveBase ?: page.copy(Bitmap.Config.ARGB_8888,true)
            moveBase = background
            paint.colorFilter = PorterDuffColorFilter(Color.WHITE,PorterDuff.Mode.SRC_IN)
            original(Canvas(background))
            paint.colorFilter = null
            return true
        }

        fun original(c: Canvas) {
            cut?.let { c.drawBitmap(it,left.toFloat(),top.toFloat(),paint) }
        }

        fun contains(point: Touch): Boolean {
            val bitmap = cut ?: return false
            val local = checkNotNull(transform).local(point)
            val a = floor(local.x).toInt()
            val b = floor(local.y).toInt()
            return a in 0 until bitmap.width && b in 0 until bitmap.height && bitmap.getPixel(a,b) != Color.TRANSPARENT
        }

        fun advance(a: Float,b: Float) {
            dx = a-x
            dy = b-y
            if (!moving) {
                first?.let { commit(it) }
                first = null
                moving = true
            }
            trace?.extend(a,b)
            layer?.extend(a,b,sampleTime,pressure)
        }

        fun draw(c: Canvas) {
            trace?.draw(c)
            layer?.draw(c)
            if (kind == Tool.STAMP) {
                val size = if (moving) max(16*unit,2*hypot(dx,dy)) else 80*unit
                c.save()
                if (moving) c.rotate(stampAngle(dx,dy),x,y)
                art.stamp(c,index,x,y,size,paint)
                c.restore()
            }
            cut?.let {
                val pose = checkNotNull(transform).pose
                c.save()
                c.translate(pose.center.x,pose.center.y)
                c.rotate(pose.degrees)
                c.scale(pose.zoom,pose.zoom)
                paint.isFilterBitmap = true
                c.drawBitmap(it,-it.width/2f,-it.height/2f,paint)
                c.restore()
            }
        }
    }

    private fun paperX(x: Float) = (x-insetX)*scale
    private fun paperY(y: Float) = (y-insetY)*scale

    private fun insidePage(x: Float, y: Float) = x >= 0 && y >= 0 && x < page.width && y < page.height

    private fun MotionEvent.contacts(g: Gesture): Map<Int,Touch> {
        val points = linkedMapOf<Int,Touch>()
        for (i in 0 until pointerCount) {
            val id = getPointerId(i)
            if (active[id] === g) points[id] = Touch(paperX(getX(i)),paperY(getY(i)))
        }
        return points
    }

    private fun updateMoves(e: MotionEvent) {
        for (g in active.values.distinct()) {
            val transform = g.transform ?: continue
            val points = e.contacts(g)
            if (!g.moving && points.size == 1) {
                val p = points.values.first()
                if (hypot(p.x-g.x,p.y-g.y) < 4*unit) continue
            }
            g.moving = true
            g.first = null
            transform.update(points)
        }
    }

    private fun startMove(e: MotionEvent, id: Int, point: Touch, fresh: Gesture) {
        val near = active.keys.minByOrNull {
            val i = e.findPointerIndex(it)
            hypot(paperX(e.getX(i))-point.x,paperY(e.getY(i))-point.y)
        }
        val nearest = active[near]
        val hit = active.values.distinct().lastOrNull { it.contains(point) }
        val group = when {
            hit != null -> hit
            fresh.select(point) -> fresh
            nearest?.transform != null -> nearest
            near != null && nearest != null -> {
                val i = e.findPointerIndex(near)
                val middle = Touch((paperX(e.getX(i))+point.x)/2,(paperY(e.getY(i))+point.y)/2)
                if (fresh.select(middle)) active[near] = fresh
                fresh
            }
            else -> fresh
        }
        if (near != null && nearest?.transform == null && group.transform != null) {
            active[near] = group
        }
        active[id] = group
        val points = e.contacts(group)
        if (points.size > 1) {
            group.first = null
            group.moving = true
        }
        group.transform?.grab(points)
    }

    private fun takeTap(x: Float, y: Float, solo: Boolean): Gesture? {
        val first = pending?.takeIf {
            tool != Tool.SMEAR &&
            solo && eventTime-tapTime <= timeout && hypot(x-it.x,y-it.y) < 24*unit
        }
        if (first != null) {
            removeCallbacks(commitTap)
            pending = null
        } else flushTap()
        return first
    }

    private fun complete(g: Gesture, canTap: Boolean) {
        flushTap()
        when {
            !canTap -> {
                g.first?.let { commit(it) }
                commit(g)
            }
            g.kind == Tool.SMEAR -> commit(g)
            g.first != null -> fill(g.first!!)
            else -> {
                pending = g
                tapTime = eventTime
                postDelayed(commitTap,timeout)
            }
        }
    }

    private fun moveEvent(e: MotionEvent) {
        if (e.actionMasked != MotionEvent.ACTION_CANCEL) updateMoves(e)
        val i = e.actionIndex
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val x = paperX(e.getX(i))
                val y = paperY(e.getY(i))
                if (!insidePage(x,y)) return
                val g = Gesture(x,y,takeTap(x,y,active.isEmpty()))
                startMove(e,e.getPointerId(i),Touch(x,y),g)
            }
            MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_UP -> {
                val g = active.remove(e.getPointerId(i)) ?: return
                val remaining = e.contacts(g)
                if (remaining.isNotEmpty()) {
                    g.transform?.grab(remaining)
                    return
                }
                if (g.transform != null) land(g)
                complete(g,!g.moving && active.isEmpty())
            }
            MotionEvent.ACTION_CANCEL -> {
                active.clear()
                moveBase = null
            }
        }
    }

    private fun drawEvent(e: MotionEvent) {
        if (e.actionMasked == MotionEvent.ACTION_CANCEL) {
            drawing.finishAll()
            return
        }
        val down = e.actionMasked == MotionEvent.ACTION_DOWN || e.actionMasked == MotionEvent.ACTION_POINTER_DOWN
        val up = e.actionMasked == MotionEvent.ACTION_UP || e.actionMasked == MotionEvent.ACTION_POINTER_UP
        // Pointer changes carry coordinates for the other children too. Consume
        // each batch in chronological order before starting or ending a stroke.
        for (j in 0 until e.historySize) {
            for (i in 0 until e.pointerCount) {
                sampleTime = e.getHistoricalEventTime(j)
                pressure = if (e.getToolType(i) == MotionEvent.TOOL_TYPE_STYLUS) e.getHistoricalPressure(i,j) else 1f
                drawing.sample(e.getPointerId(i),paperX(e.getHistoricalX(i,j)),paperY(e.getHistoricalY(i,j)))
            }
        }
        for (i in 0 until e.pointerCount) {
            sampleTime = eventTime
            pressure = if (e.getToolType(i) == MotionEvent.TOOL_TYPE_STYLUS) e.getPressure(i) else 1f
            drawing.sample(e.getPointerId(i),paperX(e.getX(i)),paperY(e.getY(i)),up && i == e.actionIndex)
        }
        val i = e.actionIndex
        if (up) drawing.up(e.getPointerId(i))
        if (down) {
            val x = paperX(e.getX(i))
            val y = paperY(e.getY(i))
            if (insidePage(x,y)) drawing.down(e.getPointerId(i),x,y,unit)
        }
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        eventTime = e.eventTime
        if (e.actionMasked == MotionEvent.ACTION_DOWN) parent?.requestDisallowInterceptTouchEvent(true)
        if (tool == Tool.MOVE) moveEvent(e) else drawEvent(e)
        if (e.actionMasked == MotionEvent.ACTION_UP || e.actionMasked == MotionEvent.ACTION_CANCEL)
            parent?.requestDisallowInterceptTouchEvent(false)
        invalidate()
        return true
    }
}
