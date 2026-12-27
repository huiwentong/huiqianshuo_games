package dev.local.games.gsmartdraw

import kotlin.math.*
import kotlin.random.Random

internal const val TILE = 64
internal const val SMUDGE = 4
internal class Patch(val x: Int, val y: Int) {
    val ink = IntArray(TILE*TILE)
    var source: IntArray? = null
    var dirty = false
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
    val patches = mutableListOf<Patch>()
    var marked = false
        private set
    private val random = Random(x.toBits() xor y.toBits() xor color)
    private var lastX = x
    private var lastY = y
    private var px = x
    private var py = y
    private var flow = .55f
    private data class Mark(val x: Float,val y: Float,val pressure: Float,val distance: Float)
    private val marks = if (style == 0 || style == 1) mutableListOf<Mark>() else null
    private var travel = 0f
    private var next = 0f
    private var ended = false
    private val radius = ceil(width/2).toInt().coerceAtLeast(1)
    private val diameter = 2*radius+1
    private val pigment = if (style==SMUDGE) IntArray(diameter*diameter) else IntArray(0)
    private var wetX = x.roundToInt()
    private var wetY = y.roundToInt()
    private val fibers = FloatArray(17) { .45f + random.nextFloat()*.55f }

    init {
        if (style == SMUDGE) smear(wetX,wetY,true)
        else {
            dab(x,y,flow)
            next = spacing()
        }
    }

    private fun patch(x: Int,y: Int): Patch {
        val i = (y/TILE)*columns+x/TILE
        return grid[i] ?: Patch(x/TILE*TILE,y/TILE*TILE).also {
            grid[i] = it
            patches.add(it)
            if (read != null) it.source = IntArray(TILE*TILE).also { buf -> read.invoke(it,buf) }
        }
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

    private fun mix(a: Int,b: Int,t: Float): Int {
        val u = (t*256).roundToInt().coerceIn(0,256)
        val rb = (((a and 0xff00ff)*(256-u)+(b and 0xff00ff)*u) ushr 8) and 0xff00ff
        val g = (((a and 0xff00)*(256-u)+(b and 0xff00)*u) ushr 8) and 0xff00
        return -0x1000000 or rb or g
    }

    // A soft circular tip carries a neighbourhood, not a single averaged color.
    // Deposit first, then gradually reload from the paint underneath the tip.
    private fun smear(cx: Int,cy: Int,pickup: Boolean) {
        if (!pickup && cx==wetX && cy==wetY) return
        wetX = cx
        wetY = cy
        for (v in -radius..radius) {
            val y = cy+v
            if (y !in 0 until h) continue
            for (u in -radius..radius) {
                val x = cx+u
                if (x !in 0 until w) continue
                val falloff = 1f-(u*u+v*v).toFloat()/(radius*radius)
                if (falloff <= 0f) continue
                val tile = patch(x,y)
                val i = (y-tile.y)*TILE+x-tile.x
                val under = if (tile.ink[i]!=0) tile.ink[i] else tile.source!![i]
                val j = (v+radius)*diameter+u+radius
                val carried = pigment[j]
                if (pickup || carried == 0) {
                    pigment[j] = under
                    continue
                }
                val weight = falloff*falloff*(3-2*falloff)
                val result = mix(under,carried,strength*weight)
                if (result != under) {
                    tile.ink[i] = result
                    tile.dirty = true
                    marked = true
                }
                pigment[j] = mix(carried,under,.035f+.42f*(1-strength))
            }
        }
    }

    private fun spacing() = max(.65f,width*when(style) {
        1 -> .038f
        2 -> .11f
        3 -> 1.28f
        SMUDGE -> .095f
        else -> .068f
    })

    private fun dab(x: Float,y: Float,p: Float) {
        marks?.takeUnless { ended }?.add(Mark(x,y,p,travel))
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
        curve((lastX+x)/2,(lastY+y)/2,flow+(target-flow)*ease)
        lastX = x
        lastY = y
    }

    fun finish() {
        if (ended) return
        ended = true
        curve(lastX,lastY,flow)
        if (style==SMUDGE) smear(lastX.roundToInt(),lastY.roundToInt(),false)
        val path = marks ?: return
        val total = travel
        if (total < width*.55f || path.size < 4) return
        // Touch screens usually release without tapering pressure. Shape the
        // envelope by travelled length so even a slow lift gets a fine tip.
        for (patch in patches) {
            patch.ink.fill(0)
            patch.dirty = true
        }
        val tail = min(total*.43f,width*if (style==0) 2.6f else 1.15f)
        val head = min(total*.3f,width*.92f)
        for (mark in path) {
            travel = mark.distance
            val start = (travel/head).coerceIn(0f,1f)
            val end = ((total-travel)/tail).coerceIn(0f,1f)
            val envelope = if (style == 0) (.32f+.68f*sqrt(start))*(.04f+.96f*end)
                else (.68f+.32f*start)*(.26f+.74f*end)
            dab(mark.x,mark.y,mark.pressure*envelope)
        }
        path.clear()
    }

    private fun curve(x: Float,y: Float,target: Float) {
        val sx = px
        val sy = py
        val count = ceil((hypot(lastX-sx,lastY-sy)+hypot(x-lastX,y-lastY))/max(1.5f,width*.15f)).toInt().coerceAtLeast(1)
        for (i in 1..count) {
            val t = i.toFloat()/count
            val q = 1f-t
            val a = sx*q*q+2*lastX*t*q+x*t*t
            val b = sy*q*q+2*lastY*t*q+y*t*t
            val length = hypot(a-px,b-py)
            while (length > 0f && next <= length) {
                val f = next/length
                travel += next
                dab(px+(a-px)*f,py+(b-py)*f,flow+(target-flow)*(i-1+f)/count)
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
