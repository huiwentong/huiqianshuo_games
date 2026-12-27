package dev.local.balloons

import android.graphics.*
import kotlin.math.abs
import kotlin.math.sin

/** A sprite's anchor is the centre of its tappable body, excluding the knot or fuse. */
private enum class Toy(l:Int, t:Int, r:Int, b:Int, val cx:Float, val cy:Float, val radius:Float) {
    RED(68,12,328,332,198f,158f,127f),
    YELLOW(444,12,708,332,576f,158f,127f),
    BLUE(826,12,1088,332,957f,158f,127f),
    GREEN(1206,12,1470,332,1338f,158f,127f),
    PURPLE(64,350,330,674,197f,498f,128f),
    PINK(444,350,708,674,576f,498f,128f),
    HEART(790,362,1122,674,956f,503f,162f),
    RAINBOW(1206,350,1470,674,1338f,498f,127f),
    BOMB(56,682,322,1018,190f,886f,128f),
    STAR(416,704,732,1004,574f,854f,151f),
    BOLT(836,696,1070,1012,952f,854f,149f),
    WATCH(1190,686,1474,1022,1332f,884f,138f);

    val source = Rect(l,t,r,b)
    val half = Rect(l/2,t/2,r/2,b/2)
    val quarter = Rect(l/4,t/4,r/4,b/4)
}

internal class ToyArt(private val atlas: Bitmap) {
    private val small = Bitmap.createScaledBitmap(atlas,atlas.width/2,atlas.height/2,true)
    private val icons = Bitmap.createScaledBitmap(small,small.width/2,small.height/2,true)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        strokeCap = Paint.Cap.ROUND
    }
    private val plain = listOf(Toy.RED,Toy.YELLOW,Toy.BLUE,Toy.GREEN,Toy.PURPLE,Toy.PINK)
    private val inactive = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0f) })
    // Map the gold star's highlights and shadows to lavender for the penalty.
    private val violet = ColorMatrixColorFilter(floatArrayOf(
        0f,.72f,.28f,0f,0f,
        0f,.38f,.52f,0f,0f,
        1f,0f,0f,0f,0f,
        0f,0f,0f,1f,0f))
    private val dst = RectF()
    private val thread = Path()
    private val eye = RadialGradient(-.15f,-.25f,1.28f,0xff24112e.toInt(),0xff884023.toInt(),Shader.TileMode.CLAMP)
    private val blush = RadialGradient(0f,0f,1f,0xd3ff6a82.toInt(),0x00ff4171,Shader.TileMode.CLAMP)

    private fun draw(canvas:Canvas, toy:Toy, x:Float, y:Float, r:Float, pixels:Float,
                     filter:ColorFilter?=null) {
        val q = r/toy.radius
        val a = toy.source
        dst.set(x+(a.left-toy.cx)*q, y+(a.top-toy.cy)*q, x+(a.right-toy.cx)*q, y+(a.bottom-toy.cy)*q)
        paint.colorFilter = filter
        paint.color = Color.WHITE
        paint.shader = null
        paint.style = Paint.Style.FILL
        when {
            pixels < toy.radius*.28f -> canvas.drawBitmap(icons,toy.quarter,dst,paint)
            pixels < toy.radius*.6f -> canvas.drawBitmap(small,toy.half,dst,paint)
            else -> canvas.drawBitmap(atlas,a,dst,paint)
        }
        paint.colorFilter = null
    }

    fun star(c:Canvas,x:Float,y:Float,r:Float,scale:Float,earned:Boolean=true) =
        draw(c,Toy.STAR,x,y,r,r*scale,if (earned) null else inactive)
    fun bomb(c:Canvas,x:Float,y:Float,r:Float,scale:Float,time:Float) {
        draw(c,Toy.BOMB,x,y,r,r*scale)
        c.save()
        c.translate(x,y)
        c.scale(r,r)
        c.fuse(time)
        c.restore()
    }
    fun watch(c:Canvas,x:Float,y:Float,r:Float,scale:Float) = draw(c,Toy.WATCH,x,y,r,r*scale)

    fun particle(c:Canvas,kind:Kind,r:Float,scale:Float) {
        val toy = when (kind) {
            Kind.LUCK -> Toy.HEART
            Kind.FLASH -> Toy.BOLT
            else -> Toy.STAR
        }
        draw(c,toy,0f,0f,r,r*scale,if (kind==Kind.BAD) violet else null)
    }

    fun balloon(canvas:Canvas,b:Balloon,time:Float,scale:Float,bonus:Boolean) = with(canvas) {
        val toy = when(b.kind) {
            Kind.BOMB -> Toy.BOMB
            Kind.STAR -> Toy.YELLOW
            Kind.HEART -> Toy.HEART
            Kind.RAINBOW -> Toy.RAINBOW
            else -> plain[b.color]
        }
        save()
        translate(b.x,b.y)
        rotate(sin(time*1.55f+b.phase)*5f)
        scale(b.r,b.r)
        if (!bonus) {
            val sway = sin(time*3+b.phase)*.32f
            val neck = when (toy) {
                Toy.HEART -> .94f
                Toy.BOMB -> .98f
                else -> 1.28f
            }
            thread.rewind()
            thread.moveTo(0f,neck)
            thread.cubicTo(sway-.3f,neck+.33f,.35f,neck+.65f,sway,neck+1.15f)
            paint.color = 0xe8ffffff.toInt()
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = .036f
            drawPath(thread,paint)
        }
        draw(this,toy,0f,0f,1f,b.r*scale)
        if (toy==Toy.BOMB) {
            fuse(time+b.phase)
        } else if (b.kind==Kind.STAR) {
            paint.color=0xfffff6ce.toInt()
            drawCircle(0f,-.035f,.68f,paint)
            paint.color=0xffd76226.toInt()
            drawCircle(0f,-.035f,.615f,paint)
            draw(this,Toy.STAR,0f,-.05f,.54f,b.r*scale*.54f)
        } else if (b.smile || b.kind!=Kind.BASIC) {
            if (toy==Toy.HEART) translate(0f,-.08f)
            face(time,b.phase)
        }
        restore()
    }

    private val flame = Path()
    private val firelight = RadialGradient(0f,-.18f,.85f,
        intArrayOf(0xffffed7c.toInt(),0xbaff8618.toInt(),0x00ff5923),null,Shader.TileMode.CLAMP)
    private val heat = LinearGradient(0f,.08f,0f,-.85f,
        intArrayOf(0xffffdb25.toInt(),0xffff8000.toInt(),0xffef3223.toInt()),null,Shader.TileMode.CLAMP)

    // Coordinates relative to the bomb's radius. The fuse rotates with the shell.
    private fun Canvas.fuse(time:Float) {
        save()
        translate(.625f,-1.25f)
        val lean = .13f*sin(13*time)+.08f*sin(22*time)
        val height = .78f+.11f*sin(18*time)+.055f*sin(31*time)
        paint.shader = firelight
        drawCircle(0f,-.18f,.85f,paint)
        paint.shader = null
        repeat(8) { i ->
            val f = (time*(1.42f+i*.075f)+i*.37f)%1f
            val x = (if(i%2==0) -1 else 1)*(.15f+f*(.24f+.12f*(i%3)))+lean*f
            val y = -.12f-f*(.62f+i%3*.24f)
            paint.color = Color.argb((255*(1-f)).toInt(),255,if(i%2==0) 97 else 194,15)
            drawCircle(x,y,.052f*(1-f)+.014f,paint)
        }
        flame.rewind()
        flame.moveTo(0f,.13f)
        flame.cubicTo(-.37f,.11f,-.38f,-.25f,-.23f,-.48f)
        flame.quadTo(-.23f,-.3f,-.13f,-.28f)
        flame.cubicTo(-.19f,-.52f,lean+.1f,-.61f,lean,-height)
        flame.quadTo(.3f,-.57f,.2f,-.28f)
        flame.quadTo(.32f,-.33f,.32f,-.43f)
        flame.cubicTo(.45f,-.12f,.27f,.16f,0f,.13f)
        paint.color = Color.WHITE
        paint.shader = heat
        drawPath(flame,paint)
        paint.shader = null
        scale(.68f,.7f)
        paint.color = 0xffffeb36.toInt()
        drawPath(flame,paint)
        scale(.58f,.61f)
        paint.color = 0xfffffff0.toInt()
        drawPath(flame,paint)
        restore()
    }

    // Separate eyelids from the printed balloon so faces blink at different times.
    private fun Canvas.face(time:Float,phase:Float) {
        val open = (.09f + abs((time+phase)%4.6f-2.3f)*10f).coerceAtMost(1f)
        for (side in -1..1 step 2) {
            save()
            translate(side*.48f,.205f)
            scale(.23f,.118f)
            paint.shader = blush
            drawCircle(0f,0f,1f,paint)
            restore()
            save()
            translate(side*.325f,-.035f)
            scale(.124f,.157f*open)
            paint.shader = eye
            drawCircle(0f,0f,1f,paint)
            paint.shader = null
            paint.color = 0xff28142a.toInt()
            drawCircle(-.025f,-.11f,.78f,paint)
            paint.color = Color.WHITE
            drawCircle(-.29f,-.41f,.29f,paint)
            drawCircle(.34f,.26f,.129f,paint)
            restore()
        }
        paint.color = 0xff552138.toInt()
        drawArc(-.16f,.019f,.16f,.335f,0f,180f,true,paint)
        paint.color = 0xffff93a2.toInt()
        drawOval(-.088f,.235f,.088f,.30f,paint)
    }
}
