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
    private var initial = mapOf(0 to start)

    val changed get() = abs(pose.zoom-1f) > .0001f || abs(pose.degrees % 360f) > .001f ||
        hypot(pose.center.x-original.center.x, pose.center.y-original.center.y) >= .5f

    private fun center(points: Collection<Touch>): Touch {
        var x = 0f
        var y = 0f
        for (point in points) {
            x += point.x
            y += point.y
        }
        return Touch(x/points.size, y/points.size)
    }

    fun grab(points: Map<Int, Touch>) {
        require(points.isNotEmpty())
        base = pose
        initial = points.toMap()
        anchor = center(points.values)
    }

    // Fit one translation, rotation and uniform scale to all fingers. Android
    // reorders pointer indices as fingers lift, so correspondences use IDs.
    fun update(points: Map<Int, Touch>) {
        if (points.isEmpty()) return
        if (initial.keys != points.keys) {
            grab(points)
            return
        }
        val focus = center(points.values)
        var turn = 0f
        var ratio = 1f
        if (points.size > 1) {
            var dot = 0f
            var cross = 0f
            var spread = 0f
            for ((id, p) in points) {
                val q = initial.getValue(id)
                val u = q.x-anchor.x
                val v = q.y-anchor.y
                val x = p.x-focus.x
                val y = p.y-focus.y
                dot += u*x + v*y
                cross += u*y - v*x
                spread += u*u + v*v
            }
            if (spread < .5f) {
                grab(points)
                return
            }
            val magnitude = hypot(dot,cross)
            if (magnitude < .0001f) return
            turn = atan2(cross,dot)
            ratio = magnitude/spread
        }
        val angle = base.degrees + Math.toDegrees(turn.toDouble()).toFloat()
        val radians = Math.toRadians(angle.toDouble())
        val c = abs(cos(radians)).toFloat()
        val s = abs(sin(radians)).toFloat()
        val width = w*c + h*s
        val height = w*s + h*c
        val fit = min(pageW/width,pageH/height)
        val requested = base.zoom * ratio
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

    fun local(point: Touch): Touch {
        val angle = Math.toRadians(pose.degrees.toDouble())
        val x = (point.x-pose.center.x)/pose.zoom
        val y = (point.y-pose.center.y)/pose.zoom
        return Touch(w/2f+(x*cos(angle)+y*sin(angle)).toFloat(),
            h/2f+(y*cos(angle)-x*sin(angle)).toFloat())
    }
}
