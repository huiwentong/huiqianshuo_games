package dev.local.games.gsmartdraw

import kotlin.math.*

internal data class Touch(val x: Float, val y: Float)
internal data class Pose(val center: Touch, val zoom: Float = 1f, val degrees: Float = 0f)

// All calculations use paper coordinates. Rebase on every finger change so the
// original cutout is sampled only once when the whole gesture finishes.
internal class MoveTransform(
    center: Touch, private val w: Int, private val h: Int,
    private val pageW: Int, private val pageH: Int, start: Touch
) {
    private val original = Pose(center)
    var pose = original
        private set
    private var base = original
    private var anchor = start
    private var span = 0f
    private var direction = 0f

    val changed get() = abs(pose.zoom-1f) > .0001f || abs(pose.degrees % 360f) > .001f ||
        hypot(pose.center.x-original.center.x, pose.center.y-original.center.y) >= .5f

    fun grab(a: Touch, b: Touch? = null) {
        base = pose
        anchor = if (b == null) a else Touch((a.x+b.x)/2, (a.y+b.y)/2)
        span = if (b == null) 0f else hypot(b.x-a.x,b.y-a.y)
        direction = if (b == null) 0f else atan2(b.y-a.y,b.x-a.x)
    }

    fun update(a: Touch, b: Touch? = null) {
        val focus = if (b == null) a else Touch((a.x+b.x)/2,(a.y+b.y)/2)
        val distance = if (b == null) 0f else hypot(b.x-a.x,b.y-a.y)
        if (b != null && span < 1f) {
            grab(a,b)
            return
        }
        if (b != null && distance < 1f) return
        val turn = if (b == null) 0f else atan2(b.y-a.y,b.x-a.x)-direction
        val angle = base.degrees + Math.toDegrees(turn.toDouble()).toFloat()
        val radians = Math.toRadians(angle.toDouble())
        val c = abs(cos(radians)).toFloat()
        val s = abs(sin(radians)).toFloat()
        val width = w*c + h*s
        val height = w*s + h*c
        val fit = min(pageW/width,pageH/height)
        val requested = if (b == null) base.zoom else base.zoom * distance/span
        val zoom = min(fit, requested.coerceAtLeast(.1f))
        val factor = zoom/base.zoom
        val dx = base.center.x-anchor.x
        val dy = base.center.y-anchor.y
        val x = focus.x + factor*(dx*cos(turn)-dy*sin(turn))
        val y = focus.y + factor*(dx*sin(turn)+dy*cos(turn))
        val halfW = min(pageW/2f,zoom*width/2)
        val halfH = min(pageH/2f,zoom*height/2)
        pose = Pose(Touch(x.coerceIn(halfW,pageW-halfW),y.coerceIn(halfH,pageH-halfH)),zoom,angle)
    }
}
