package dev.local.games.gsmartdraw

import kotlin.math.hypot

// Keep the tip inside a short leash, independent of motion event frequency.
class LazyTip(var x: Float, var y: Float, private val leash: Float) {
    fun follow(tx: Float, ty: Float) {
        val d = hypot(tx - x, ty - y)
        if (d <= leash) return
        x = tx - (tx - x) * leash / d
        y = ty - (ty - y) * leash / d
    }
}

// Mark on enqueue. Only recolor after proving the component misses all four edges.
fun fillClosed(pixels: IntArray, width: Int, x: Int, y: Int, color: Int): Boolean {
    val height = pixels.size / width
    if (x !in 0 until width || y !in 0 until height) return false
    val first = y * width + x
    val old = pixels[first]
    if (old == color) return false
    val queue = IntArray(pixels.size)
    val seen = BooleanArray(pixels.size)
    var head = 0
    var tail = 0
    fun visit(i: Int) {
        if (!seen[i] && pixels[i] == old) {
            queue[tail++] = i
            seen[i] = true
        }
    }
    visit(first)
    while (head < tail) {
        val i = queue[head++]
        if (i < width || i >= pixels.size - width || i % width == 0 || i % width == width - 1) return false
        visit(i - width)
        visit(i + width)
        visit(i - 1)
        visit(i + 1)
    }
    for (i in 0 until tail) pixels[queue[i]] = color
    return true
}
