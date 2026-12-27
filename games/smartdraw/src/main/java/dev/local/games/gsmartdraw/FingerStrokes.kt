package dev.local.games.gsmartdraw

import kotlin.math.hypot

/** One independent stroke per Android pointer ID, even when event indices change. */
internal class FingerStrokes<T>(
    private val create: (Float, Float, Boolean) -> T,
    private val extend: (T, Float, Float) -> Unit,
    private val finish: (T, Boolean) -> Unit,
    private val smooth: (T) -> Boolean = { true },
    private val keepTip: (T) -> Boolean = { false }
) {
    private class Finger<T>(val stroke: T, val x: Float, val y: Float, val unit: Float) {
        val tip = LazyTip(x,y,6*unit)
        var lastX = x
        var lastY = y
        var moving = false
    }

    private val fingers = linkedMapOf<Int,Finger<T>>()
    private var shared = false

    fun down(id: Int, x: Float, y: Float, unit: Float) {
        shared = fingers.isNotEmpty()
        fingers[id] = Finger(create(x,y,!shared),x,y,unit)
    }

    fun sample(id: Int, x: Float, y: Float, last: Boolean = false) {
        val finger = fingers[id] ?: return
        if (last && keepTip(finger.stroke) && x == finger.lastX && y == finger.lastY) return
        finger.lastX = x
        finger.lastY = y
        if (!finger.moving && hypot(x-finger.x,y-finger.y) < 4f * finger.unit) return
        finger.moving = true
        if ((last && !keepTip(finger.stroke)) || !smooth(finger.stroke)) {
            extend(finger.stroke,x,y)
        } else {
            finger.tip.follow(x,y)
            extend(finger.stroke,finger.tip.x,finger.tip.y)
        }
    }

    fun up(id: Int) {
        val finger = fingers.remove(id) ?: return
        // Only a solitary tap can be the first half of a double-tap fill.
        finish(finger.stroke,!shared && !finger.moving)
    }

    fun preview(draw: (T) -> Unit) {
        for (finger in fingers.values) draw(finger.stroke)
    }

    fun finishAll() {
        // An interrupted gesture should not erase lines already visible on paper.
        for (finger in fingers.values) {
            if (finger.moving && !keepTip(finger.stroke)) extend(finger.stroke,finger.lastX,finger.lastY)
            finish(finger.stroke,false)
        }
        fingers.clear()
    }
}
