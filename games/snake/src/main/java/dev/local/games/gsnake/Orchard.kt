package dev.local.games.gsnake

import kotlin.random.Random

internal const val SIZE = 15
internal enum class Direction(val dx: Int, val dy: Int) {
    LEFT(-1, 0), UP(0, -1), DOWN(0, 1), RIGHT(1, 0)
}
internal enum class State { READY, RUNNING, PAUSED, OVER }
internal data class Cell(val x: Int, val y: Int)

internal class Orchard(val rush: Boolean, private val random: Random = Random.Default) {
    val body = mutableListOf(Cell(7, 7), Cell(6, 7), Cell(5, 7), Cell(4, 7))
    var apple = Cell(11, 7)
    var state = State.READY
        private set
    var heading = Direction.RIGHT
        private set
    private val turns = ArrayDeque<Direction>()
    var remaining = 60000L
        private set
    var reason = ""
        private set
    private var elapsed = 0L
    val score get() = (body.size - 4) * 10
    val interval get() = ((if (rush) 195 else 245) - score / 30 * 10).coerceAtLeast(95)

    fun start() {
        if (state == State.READY || state == State.PAUSED) state = State.RUNNING
    }

    fun pause() {
        if (state == State.RUNNING) state = State.PAUSED
    }

    fun turn(next: Direction) {
        val last = turns.lastOrNull() ?: heading
        if (state == State.RUNNING && turns.size < 2 && next.dx != last.dx && next.dy != last.dy)
            turns.addLast(next)
    }

    private fun finish(message: String) {
        state = State.OVER
        reason = message
    }

    fun advance(ms: Long) {
        if (state != State.RUNNING) return
        val budget = if (rush) minOf(ms, remaining) else ms
        elapsed += budget
        if (rush) remaining -= budget
        while (elapsed >= interval && state == State.RUNNING) {
            elapsed -= interval
            step()
        }
        if (remaining == 0L && state == State.RUNNING) finish("时间到啦")
    }

    private fun step() {
        if (turns.isNotEmpty()) heading = turns.removeFirst()
        val x = body.first().x + heading.dx
        val y = body.first().y + heading.dy
        if (!rush && (x !in 0 until SIZE || y !in 0 until SIZE)) return finish("撞到围栏啦")
        val head = Cell((x + SIZE) % SIZE, (y + SIZE) % SIZE)
        val eat = head == apple
        if (head in body && (eat || head != body.last())) return finish("咬到自己啦")
        if (!eat) body.removeAt(body.lastIndex)
        body.add(0, head)
        if (eat) {
            if (body.size == SIZE * SIZE) return finish("果园大满贯")
            val occupied = body.toHashSet()
            val free = (0 until SIZE * SIZE).map { Cell(it % SIZE, it / SIZE) } - occupied
            apple = free.random(random)
        }
    }
}
