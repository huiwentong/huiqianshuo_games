package dev.local.games.gsmartdraw

import org.junit.Assert.*
import org.junit.Test

import java.io.File

import kotlin.math.*

class PaintStrokeTest {
    private val red = 0xffff475d.toInt()
    private val blue = 0xff3275ff.toInt()

    private class Raster(val width: Int,val height: Int) {
        val data = IntArray(width*height)
        fun getRGB(x: Int,y: Int) = data[y*width+x]
        fun setRGB(x: Int,y: Int,color: Int) { data[y*width+x] = color }
    }

    private fun paint(image: Raster, stroke: PaintStroke) {
        for (p in stroke.patches) {
            for (j in 0 until TILE) for (i in 0 until TILE) {
                val color = p.ink[j*TILE+i]
                val alpha = color ushr 24
                if (alpha == 0) continue
                val base = image.getRGB(p.x+i,p.y+j)
                fun mix(k: Int) = (((color ushr k and 255)*alpha+(base ushr k and 255)*(255-alpha))/255) shl k
                image.setRGB(p.x+i,p.y+j,-0x1000000 or mix(16) or mix(8) or mix(0))
            }
        }
    }

    private fun smear(image: Raster, x: Float,y: Float,strength: Float,size: Float) =
        PaintStroke(SMUDGE,size,0,image.width,image.height,x,y,strength) { p,buf ->
            for (j in 0 until min(TILE,image.height-p.y))
                for (i in 0 until min(TILE,image.width-p.x)) buf[j*TILE+i] = image.getRGB(p.x+i,p.y+j)
        }

    private fun split(w: Int,h: Int,left: Int = red,right: Int = blue): Raster {
        val img = Raster(w,h)
        for (y in 0 until h) for (x in 0 until w) img.setRGB(x,y,if (x<w/2) left else right)
        return img
    }

    @Test fun wetTipCarriesPaintAcrossBoundaryAndStrengthMatters() {
        fun pull(strength: Float): Int {
            val image = split(256,96)
            val tip = smear(image,70f,48f,strength,54f)
            tip.extend(208f,48f,50f,1f)
            tip.finish()
            paint(image,tip)
            assertEquals(blue,image.getRGB(144,6))
            assertEquals(red,image.getRGB(76,48))
            return image.getRGB(150,48) ushr 16 and 255
        }
        assertTrue(pull(.93f) > pull(.28f))
    }

    @Test fun uniformWhiteRemainsWhiteEvenNearEdges() {
        val img = split(99,81,-1,-1)
        val tip = smear(img,0f,0f,.93f,40f)
        tip.extend(108f,92f,300f,1f)
        tip.finish()
        assertFalse(tip.marked)
    }

    @Test fun brushRespondsToSpeedAndPressure() {
        fun coverage(speed: Float,p: Float): Int {
            val stroke = PaintStroke(0,30f,red,350,60,10f,30f)
            for (i in 1..32) stroke.extend(10f+10*i,30f,speed,p)
            stroke.finish()
            return stroke.patches.sumOf { patch -> patch.ink.count { it ushr 24 > 128 } }
        }
        assertTrue(coverage(50f,1f) > coverage(1400f,1f))
        assertTrue(coverage(300f,1f) > coverage(300f,.25f))
    }

    @Test fun softLiftNarrowsEvenWhenTheLastSamplesAreClose() {
        val stroke = PaintStroke(0,40f,red,300,100,10f,50f)
        for (x in 11..280) stroke.extend(x.toFloat(),50f,120f,1f)
        stroke.finish()
        val img = split(300,100,-1,-1)
        paint(img,stroke)
        fun thickness(x: Int) = (0 until 100).count { img.getRGB(x,it) != -1 }
        assertTrue(thickness(145) > 28)
        assertTrue(thickness(269) in 2..14)
    }

    @Test fun renderBrushAndSmearSamples() {
        val img = split(900,780,-1,-1)
        val colors = listOf(blue,0xff0abb87.toInt(),0xff9258ed.toInt(),red)
        for (style in 0..3) {
            val top = 80f+style*140f
            val stroke = PaintStroke(style,if (style==3) 28f else 58f,colors[style],900,780,60f,top)
            for (i in 1..78) {
                val t = i/78f
                stroke.extend(60f+i*10,top-32*sin(10f*t),100f+950*t*t,1f)
            }
            stroke.finish()
            assertTrue(stroke.marked)
            paint(img,stroke)
        }
        for (x in 50..849) for (y in 580..739) img.setRGB(x,y,if(x<450) red else blue)
        val smear = smear(img,300f,654f,.88f,104f)
        for (i in 1..38) smear.extend(300f+i*10,654f+23*sin(.22f*i),250f,1f)
        smear.finish()
        paint(img,smear)
        val file = File("build/brush-samples.ppm")
        file.parentFile?.mkdirs()
        file.outputStream().buffered().use { out ->
            out.write("P6\n900 780\n255\n".toByteArray())
            for (pixel in img.data) {
                out.write(pixel ushr 16)
                out.write(pixel ushr 8)
                out.write(pixel)
            }
        }
    }
}
