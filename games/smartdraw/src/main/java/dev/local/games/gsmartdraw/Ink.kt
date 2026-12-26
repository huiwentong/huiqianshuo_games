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
fun fillClosed(pixels: IntArray, width: Int, x: Int, y: Int, color: Int, outlines: List<Int> = emptyList()): Boolean {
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
    // Expand through up to five pixels of antialiasing, stopping at solid ink.
    // Never jump back into the original background outside a thin stroke.
    var from = 0
    fun fringe(i: Int) {
        if (seen[i]) return
        seen[i] = true
        val p = pixels[i]
        if (p != old && p !in outlines && p != -1) queue[tail++] = i
    }
    if (outlines.isNotEmpty()) repeat(5) {
        val end = tail
        for (n in from until end) {
            val i = queue[n]
            if (i >= width) fringe(i - width)
            if (i < pixels.size - width) fringe(i + width)
            if (i % width != 0) fringe(i - 1)
            if (i % width != width - 1) fringe(i + 1)
        }
        from = end
    }
    for (i in 0 until tail) pixels[queue[i]] = color
    return true
}

data class Island(val left: Int, val top: Int, val w: Int, val h: Int, val pixels: IntArray)

// Eight neighbours keep diagonally touching parts of one drawing together.
fun island(p: IntArray, w: Int, x: Int, y: Int): Island? {
    val h = p.size / w
    if (x !in 0 until w || y !in 0 until h || p[y*w+x] == -1) return null
    val queue = IntArray(p.size)
    var head = 0
    var tail = 0
    val seen = BooleanArray(p.size)
    var left = x
    var right = x
    var top = y
    var bottom = y
    fun add(a: Int, b: Int) {
        val i = b*w+a
        if (p[i] == -1 || seen[i]) return
        queue[tail++] = i
        seen[i] = true
    }

    add(x,y)
    while (head < tail) {
        val i = queue[head++]
        val a = i % w
        val b = i / w
        left = minOf(left,a)
        top = minOf(top,b)
        right = maxOf(right,a)
        bottom = maxOf(bottom,b)
        for (v in maxOf(0,b-1)..minOf(h-1,b+1))
            for (u in maxOf(0,a-1)..minOf(w-1,a+1)) add(u,v)
    }
    val width = right-left+1
    val height = bottom-top+1
    val cut = IntArray(width*height)
    for (n in 0 until tail) {
        val i = queue[n]
        cut[(i/w-top)*width+i%w-left] = p[i]
    }
    return Island(left,top,width,height,cut)
}

fun stampAngle(dx: Float, dy: Float) =
    Math.toDegrees(kotlin.math.atan2(dy,dx).toDouble()).toFloat()

class UndoHistory<T>(private val limit: Int) {
    private val items = ArrayDeque<T>()
    fun push(value: T) {
        if (items.size == limit) items.removeFirst()
        items.addLast(value)
    }
    fun pop(): T? = items.removeLastOrNull()

}
