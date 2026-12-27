package dev.local.balloons

import android.graphics.*
import kotlin.math.*

/** The same markings are used on the story cards, in flight and on hit notices. */
internal class ImpactArt {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }
    private val warning = Path().apply {
        moveTo(0f,-1.1f)
        lineTo(1.05f,.8f)
        lineTo(-1.05f,.8f)
        close()
    }
    private val flash = Path().apply {
        repeat(24) { i ->
            val a = i*PI/12
            val r = if (i%2==0) .92f+.15f*sin(i*7f) else .56f
            val x = r*cos(a).toFloat()
            val y = r*sin(a).toFloat()
            if (i==0) moveTo(x,y) else lineTo(x,y)
        }
        close()
    }
    private val edge = RadialGradient(.5f,.5f,.69f,
        intArrayOf(0x00ff200c,0x0aff3000,0xeff21a28.toInt()),
        floatArrayOf(0f,.44f,1f),Shader.TileMode.CLAMP)
    private val smoke = RadialGradient(0f,0f,1f,
        intArrayOf(0xff443348.toInt(),0xea69576b.toInt(),0x00796676),
        floatArrayOf(0f,.57f,1f),Shader.TileMode.CLAMP)
    private val fire = RadialGradient(-.12f,-.18f,1.2f,
        intArrayOf(0xffffffe3.toInt(),0xffffdb33.toInt(),0xffff7511.toInt(),0x00ed2717),
        floatArrayOf(0f,.29f,.62f,1f),Shader.TileMode.CLAMP)
    private val hotCore = RadialGradient(0f,0f,.94f,
        intArrayOf(Color.WHITE,0xfffff595.toInt(),0xffffb423.toInt(),0xffec3811.toInt()),
        floatArrayOf(0f,.4f,.71f,1f),Shader.TileMode.CLAMP)

    private fun color(c:Int, stroke:Float=0f): Paint {
        paint.shader = null
        paint.color = c
        paint.style = if (stroke>0) Paint.Style.STROKE else Paint.Style.FILL
        if (stroke>0) paint.strokeWidth = stroke
        return paint
    }

    fun mark(c:Canvas,side:Side,x:Float,y:Float,r:Float) = with(c) {
        save()
        translate(x,y)
        scale(r,r)
        if (side == Side.DANGER) {
            drawPath(warning,color(Color.WHITE,.54f))
            drawPath(warning,color(0xffbd1736.toInt(),.24f))
            drawPath(warning,color(0xfff13732.toInt()))
            drawLine(0f,-.41f,0f,.14f,color(Color.WHITE,.29f))
            drawCircle(0f,.53f,.15f,color(Color.WHITE))
        } else {
            drawCircle(0f,0f,1.15f,color(Color.WHITE))
            drawCircle(0f,0f,1f,color(0xff077c61.toInt()))
            drawCircle(0f,-.075f,.92f,color(0xff0ab67d.toInt()))
            drawLine(-.49f,0f,.49f,0f,color(Color.WHITE,.32f))
            drawLine(0f,-.49f,0f,.49f,paint)
        }
        restore()
    }

    // One decaying vignette, never a flash loop. Keep playfield and hit boxes stationary.
    fun dangerEdge(c:Canvas,effect:Burst,width:Float,height:Float) = with(c) {
        val level = if (effect.b.kind==Kind.BOMB) 230 else 148
        val intensity = (1f-effect.age*1.65f).coerceAtLeast(0f)
        if (intensity<=0) return@with
        save()
        scale(width,height)
        color(Color.WHITE).shader = edge
        paint.alpha = (level*intensity).toInt()
        drawRect(0f,0f,1f,1f,paint)
        restore()
    }

    /** Air puffs from the red bird, including bombs swept off screen without detonating. */
    fun dissipate(c:Canvas,b:Balloon,p:Float) = with(c) {
        val dist = b.r*(.42f+p*.9f)
        repeat(7) { i ->
            val a = i*.898f + b.phase
            val x = b.x+cos(a)*dist
            val y = b.y+sin(a)*dist+24f*p*p
            drawCircle(x,y,b.r*.38f*(1-p),color(0xaadce0f2.toInt()))
            drawCircle(x,y,b.r*.28f*(1-p),color(0xdfffffff.toInt()))
        }
    }

    fun explosion(c:Canvas,b:Balloon,p:Float) = with(c) {
        save()
        translate(b.x,b.y)
        val size = max(37f,b.r)
        val flare = (1-p*2.25f).coerceAtLeast(0f)
        val shock = (1-p*1.9f).coerceAtLeast(0f)
        val wave = size*(1f+2.65f*(1-shock*shock))
        if (shock>0) {
            drawCircle(0f,0f,wave,color(Color.argb((240*shock).toInt(),218,42,26),11*shock))
            drawCircle(0f,0f,wave-5f,color(Color.argb((245*shock).toInt(),255,215,96),5*shock))
        }
        repeat(10) { i ->
            val a = i*2.4f
            val d = size*(.4f+(2*p-p*p)*(1.25f+i%3*.22f))
            val r = size*(1.04f+i%4*.14f)*(1-p*p)
            if (r>0) {
                save()
                translate(cos(a)*d,sin(a)*d-73*p*p)
                scale(r,r)
                color(Color.WHITE).shader = smoke
                paint.alpha = (235*(1f-p)).toInt()
                drawCircle(0f,0f,1f,paint)
                if (flare>0) {
                    color(Color.WHITE).shader = fire
                    paint.alpha = (255*min(1f,flare*2f)).toInt()
                    drawCircle(0f,0f,1f,paint)
                }
                restore()
            }
        }
        if (flare>0) {
            val r = size*(1.2f+1.55f*sin((1-flare)*PI).toFloat())*min(1f,flare*3)
            save()
            rotate(p*39)
            scale(r,r)
            color(Color.WHITE).shader = hotCore
            drawPath(flash,paint)
            restore()
        }
        repeat(20) { i ->
            val a = i*2.4f
            val dist = size*(.78f+(2*p-p*p)*(2.3f+i%4*.44f))
            val x = cos(a)*dist
            val y = sin(a)*dist+p*p*118f
            val r = (1-p)*(3+i%5)
            drawCircle(x,y,r,color(if (i%2==0) 0xff4d3546.toInt() else 0xffe64717.toInt()))
            if (i%2!=0) drawCircle(x,y,r*.6f,color(0xffffe03f.toInt()))
        }
        restore()
    }
}
