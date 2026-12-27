package dev.local.games.gsmartdraw

import kotlin.math.*
import kotlin.random.Random

internal const val TILE = 64
internal const val SMUDGE = 4
internal class Patch(val x: Int, val y: Int) {
    val ink = IntArray(TILE*TILE)
    var source: IntArray? = null
    var dirty = false
    var hasInk = false
    var dry: IntArray? = null
}

// Sparse transparent tiles keep the preview and the final mark identical.
// Each finger owns its path, bristles, pigment and sampling distance.
internal class PaintStroke(
    private val style: Int, private val width: Float, color: Int,
    private val w: Int, private val h: Int, x: Float, y: Float,
    private val strength: Float = .72f,
    private val read: ((Patch,IntArray) -> Unit)? = null
) {
    private val rgb = color and 0xffffff
    private val columns = (w+TILE-1)/TILE
    private val grid = arrayOfNulls<Patch>(columns*((h+TILE-1)/TILE))
    private val tiles = mutableListOf<Patch>()
    val patches: List<Patch>
        get() {
            renderTip()
            return tiles
        }
    var marked = false
        private set
    private val random = Random(x.toBits() xor y.toBits() xor color)
    private var lastX = x
    private var lastY = y
    private var px = x
    private var py = y
    private var flow = .55f
    private data class Mark(val x: Float,val y: Float,val pressure: Float,val distance: Float)
    private val live = style == 0 || style == 1
    private val tail = ArrayDeque<Mark>()
    private val tailLength = width * if (style == 0) 2.6f else 1.15f
    private val wet = mutableListOf<Patch>()
    private val buffers = ArrayDeque<IntArray>()
    private var previewing = false
    private var tipDirty = false
    private var tangentX = 0f
    private var tangentY = 0f
    private var travel = 0f
    private var next = 0f
    private var ended = false
    private val radius = ceil(width/2).toInt().coerceAtLeast(1)
    private val diameter = 2*radius+1
    private val pigment = if (style==SMUDGE) IntArray(diameter*diameter) else IntArray(0)
    // Increase overlap at low strength; scale pickup and deposition together
    // so denser sampling does not turn the gentle preset into a strong pull.
    private val wetStep = (width*.095f).coerceIn(1f,when {
        strength <= .3f -> 1f
        strength <= .55f -> 2f
        else -> 4f
    })
    private val rate = sqrt(wetStep/max(1f,width*.095f))
    private fun fraction(t: Float) = (t*256).roundToInt().coerceIn(0,256)
    private val reload = fraction((.035f+.42f*(1-strength))*rate)
    private val mask = IntArray(pigment.size) { i ->
        val u = i%diameter-radius
        val v = i/diameter-radius
        val t = max(0f,1f-(u*u+v*v).toFloat()/(radius*radius))
        fraction(t*t*(3-2*t)*strength*rate)
    }
    // The mask is symmetric. Skip the transparent fringe on both sides of each row.
    private val inset = IntArray(if (style == SMUDGE) diameter else 0) { row ->
        var left = 0
        while (left <= radius && mask[row*diameter+left] == 0) left++
        left
    }
    private var wetX = x.roundToInt()
    private var wetY = y.roundToInt()
    private val fibers = FloatArray(17) { .45f + random.nextFloat()*.55f }

    init {
        if (style == SMUDGE) smear(wetX,wetY,true)
        else {
            dab(x,y,flow * when(style) { 0 -> .44f; 1 -> .68f; else -> 1f })
            next = spacing()
        }
    }

    private fun patch(x: Int,y: Int): Patch {
        val i = (y/TILE)*columns+x/TILE
        val tile = grid[i] ?: Patch(x/TILE*TILE,y/TILE*TILE).also {
            grid[i] = it
            if (style != SMUDGE) tiles.add(it)
            if (read != null) it.source = IntArray(TILE*TILE).also { buf -> read.invoke(it,buf) }
        }
        if (previewing && tile.dry == null) {
            tile.dry = tile.ink.copyInto(buffers.removeLastOrNull() ?: IntArray(TILE*TILE))
            wet.add(tile)
        }
        return tile
    }

    // Only the last few brush widths are still forming. Restore that small
    // overlay before extending, leaving all earlier samples permanently inked.
    private fun resumeTip() {
        for (tile in wet) {
            val dry = checkNotNull(tile.dry)
            dry.copyInto(tile.ink)
            buffers.addLast(dry)
            tile.dry = null
            tile.dirty = true
        }
        wet.clear()
        tipDirty = true
    }

    private fun renderTip() {
        if (!tipDirty) return
        previewing = true
        val end = travel
        val length = min(end*.43f,tailLength)
        for (mark in tail) {
            travel = mark.distance
            val t = ((end-travel)/length).coerceIn(0f,1f)
            val taper = if (style == 0) .05f+.95f*t else .26f+.74f*t
            dab(mark.x,mark.y,mark.pressure*taper)
        }
        travel = end
        previewing = false
        tipDirty = false
    }

    private fun sample(x: Float,y: Float,p: Float) {
        if (!live) return dab(x,y,p)
        val head = sqrt(min(1f,travel/(width*.92f)))
        val onset = if (style == 0) .44f+.56f*head else .68f+.32f*head
        tail.addLast(Mark(x,y,p*onset,travel))
        val end = travel
        while (end-tail.first().distance >= tailLength) {
            val mark = tail.removeFirst()
            travel = mark.distance
            dab(mark.x,mark.y,mark.pressure)
        }
        travel = end
    }

    private fun spot(cx: Float,cy: Float,r: Float,opacity: Float,soft: Float) {
        val extent = r+.6f
        val inv = 1f/max(1f, r*soft)
        for (y in max(0,(cy-extent).toInt())..min(h-1,(cy+extent).toInt())) {
            val dy = y+.5f-cy
            for (x in max(0,(cx-extent).toInt())..min(w-1,(cx+extent).toInt())) {
                val dx = x+.5f-cx
                val d2 = dx*dx+dy*dy
                if (d2 >= extent*extent) continue
                val amount = ((extent-sqrt(d2))*inv).coerceAtMost(1f)*opacity
                val tile = patch(x,y)
                val i = (y-tile.y)*TILE+x-tile.x
                val old = tile.ink[i] ushr 24
                val alpha = old + ((255-old)*amount).roundToInt()
                if (alpha > old) {
                    tile.ink[i] = (alpha shl 24) or rgb
                    tile.dirty = true
                    marked = true
                }
            }
        }
    }

    private fun mix(a: Int,b: Int,u: Int): Int {
        val rb = (((a and 0xff00ff)*(256-u)+(b and 0xff00ff)*u+0x800080) ushr 8) and 0xff00ff
        val g = (((a and 0xff00)*(256-u)+(b and 0xff00)*u+0x8000) ushr 8) and 0xff00
        return -0x1000000 or rb or g
    }

    // A soft circular tip carries a neighbourhood, not a single averaged color.
    // Deposit first, then gradually reload from the paint underneath the tip.
    private fun smear(cx: Int,cy: Int,pickup: Boolean) {
        if (!pickup && cx==wetX && cy==wetY) return
        wetX = cx
        wetY = cy
        val left = cx-radius
        val top = cy-radius
        for (y in max(0,top) until min(h,top+diameter)) {
            val row = y-top
            val edge = inset[row]
            var x = max(0,left+edge)
            val right = min(w,left+diameter-edge)
            var j = row*diameter+x-left
            // Resolve each tile once per scanline, keeping the pixel loop contiguous.
            while (x < right) {
                val tile = patch(x,y)
                val ink = tile.ink
                val source = tile.source!!
                val stop = min(right,tile.x+TILE)
                var i = (y-tile.y)*TILE+x-tile.x
                val end = i+(stop-x)
                var changed = false
                while (i < end) {
                    val under = if (ink[i]!=0) ink[i] else source[i]
                    val carried = pigment[j]
                    if (carried == 0) {
                        pigment[j] = under
                    } else if (under != carried) {
                        val result = mix(under,carried,mask[j])
                        if (result != under) {
                            ink[i] = result
                            changed = true
                        }
                        pigment[j] = mix(carried,under,reload)
                    }
                    i++
                    j++
                }
                if (changed) {
                    // Source-only tiles stay in the lookup grid without allocating preview bitmaps.
                    if (!tile.hasInk) {
                        tiles.add(tile)
                        tile.hasInk = true
                    }
                    tile.dirty = true
                    marked = true
                }
                x = stop
            }
        }
    }

    private fun spacing() = if (style == SMUDGE) wetStep else max(.65f,width*when(style) {
        1 -> .038f
        2 -> .11f
        3 -> 1.28f
        else -> .068f
    })

    private fun dab(x: Float,y: Float,p: Float) {
        val r = width*.5f*p
        when (style) {
            0 -> spot(x,y,r,.84f,.25f)
            1 -> {
                // A supple slanted tuft, with stable individual hairs and dry edges.
                spot(x,y,r*.55f,.115f,.8f)
                for (i in fibers.indices) {
                    val f = fibers[i]
                    val offset = (i-8)/8f+(f-.7f)*.125f
                    val drift = sin(travel/width*2.3f+i*.51f)*.065f
                    spot(x+r*(offset*.48f+drift+(f-.7f)*.5f),y+r*(offset+drift),
                        max(.48f,r*(.028f+.068f*f)),f*(.8f-.37f*abs(offset)),.6f)
                }
            }
            2 -> {
                spot(x,y,r,.055f,1f)
                repeat((width*.55f).roundToInt().coerceIn(6,70)) {
                    val angle = random.nextFloat()*6.283185f
                    val d = random.nextFloat()*width*(.6f+.35f*p)
                    spot(x+d*cos(angle),y+d*sin(angle),max(.45f,width*(.01f+.024f*random.nextFloat())),
                        .18f+random.nextFloat()*.58f,.85f)
                }
            }
            3 -> spot(x,y,width*(.29f+.18f*p),1f,.04f)
            SMUDGE -> smear(x.roundToInt(),y.roundToInt(),false)
        }
    }

    // Quadratic midpoint interpolation followed by distance-based resampling.
    fun extend(x: Float,y: Float,speed: Float,pressure: Float) {
        if (ended || (x == lastX && y == lastY)) return
        val target = ((1.17f-.68f*speed/(speed+470f))*sqrt(pressure.coerceIn(.2f,1.4f))).coerceIn(.24f,1.22f)
        val ease = 1f-exp(-hypot(x-lastX,y-lastY)/width)
        val pressureNow = flow+(target-flow)*ease
        if (live) {
            resumeTip()
            // A causal quadratic reaches this frame's tip, without holding
            // the last half-segment back until the pointer-up event.
            val dx = x-lastX
            val dy = y-lastY
            val length = hypot(dx,dy)
            val blend = if (dx*tangentX+dy*tangentY > 0f) .36f*length else 0f
            curve(x,y,pressureNow,lastX+tangentX*blend,lastY+tangentY*blend)
            tangentX = dx/length
            tangentY = dy/length
        } else curve((lastX+x)/2,(lastY+y)/2,pressureNow)
        lastX = x
        lastY = y
    }

    fun finish() {
        if (ended) return
        ended = true
        if (live) return // The last displayed tip is already the final mark.
        curve(lastX,lastY,flow)
        if (style==SMUDGE) smear(lastX.roundToInt(),lastY.roundToInt(),false)
    }

    private fun curve(x: Float,y: Float,target: Float,cx: Float = lastX,cy: Float = lastY) {
        val sx = px
        val sy = py
        val count = ceil((hypot(cx-sx,cy-sy)+hypot(x-cx,y-cy))/max(1.5f,width*.15f)).toInt().coerceAtLeast(1)
        for (i in 1..count) {
            val t = i.toFloat()/count
            val q = 1f-t
            val a = sx*q*q+2*cx*t*q+x*t*t
            val b = sy*q*q+2*cy*t*q+y*t*t
            val length = hypot(a-px,b-py)
            while (length > 0f && next <= length) {
                val f = next/length
                travel += next
                sample(px+(a-px)*f,py+(b-py)*f,flow+(target-flow)*(i-1+f)/count)
                travel -= next
                next += spacing()
            }
            next -= length
            travel += length
            px = a
            py = b
        }
        flow = target
    }
}
