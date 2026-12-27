package dev.local.games.gsmartdraw

import android.content.res.Resources
import android.graphics.*

val stampNames = listOf("恐龙", "小狗", "兔子", "猫咪", "三角形", "方形", "圆形", "六边形", "五角星")

internal class ToyArt(resources: Resources) {
    private val sheet = BitmapFactory.decodeResource(resources,R.drawable.smartdraw_tools)
    val tools = List(12) { i ->
        val size = sheet.width/4
        Bitmap.createBitmap(sheet,i%4*size,i/4*size,size,size)
    }
    private val masks = BitmapFactory.decodeResource(resources,R.drawable.smartdraw_stamps)
    private val regions = List(9) { i ->
        val xs = intArrayOf(0,453,834,1254)
        val ys = intArrayOf(0,438,826,1254)
        Rect(xs[i%3],ys[i/3],xs[i%3+1],ys[i/3+1])
    }
    fun stamp(c: Canvas,index: Int,x: Float,y: Float,size: Float,paint: Paint) {
        val rect = regions[index]
        val factor = size/maxOf(rect.width(),rect.height())
        val w = rect.width()*factor/2
        val h = rect.height()*factor/2
        paint.isFilterBitmap = true
        paint.colorFilter = PorterDuffColorFilter(paint.color,PorterDuff.Mode.SRC_IN)
        c.drawBitmap(masks,rect,RectF(x-w,y-h,x+w,y+h),paint)
        paint.colorFilter = null
    }
}
