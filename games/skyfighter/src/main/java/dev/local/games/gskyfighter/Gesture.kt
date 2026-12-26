package dev.local.games.gskyfighter

import kotlin.math.*

internal class Gesture {
    private class Sample(val time: Long, x: Float, y: Float) : Point(x,y)
    private val path = ArrayDeque<Sample>()
    fun reset() = path.clear()

    fun add(time: Long, x: Float, y: Float): Trick? {
        while (path.isNotEmpty() && time - path.first().time > 300) path.removeFirst()
        if (path.isNotEmpty() && path.last().distance(x,y) < 3) return null
        path.add(Sample(time,x,y))
        if (path.size < 5) return null
        val left = path.minOf { it.x }
        val right = path.maxOf { it.x }
        val top = path.minOf { it.y }
        val bottom = path.maxOf { it.y }
        val w = right-left
        val h = bottom-top
        val result = when {
            w > h*1.5f && zigzag { it.x } -> Trick.DODGE
            h > w*1.5f && zigzag { it.y } -> Trick.BLINK
            min(w,h) >= 24 && path.first().distance(x,y) <= max(w,h)*.38f -> {
                var area = 0f
                var prev = path.last()
                for (p in path) {
                    area += prev.x*p.y - prev.y*p.x
                    prev = p
                }
                if (abs(area) >= w*h) Trick.PARRY else null
            }
            else -> null
        }
        if (result != null) reset()
        return result
    }

    private fun zigzag(axis: (Point) -> Float): Boolean {
        var extreme = axis(path.first())
        var direction = 0
        var strokes = 0
        for (p in path) {
            val delta = axis(p) - extreme
            if (direction * delta > 0) extreme = axis(p)
            else if (abs(delta) >= 10) {
                direction = delta.sign.toInt()
                extreme = axis(p)
                if (++strokes == 4) return true
            }
        }
        return false
    }
}
