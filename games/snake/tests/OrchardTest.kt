package dev.local.games.gsnake

import kotlin.random.Random

fun main() {
    val classic = Orchard(false, Random(31))
    classic.start()
    classic.turn(Direction.LEFT)
    classic.advance(4L * classic.interval)
    check(classic.score == 10 && classic.apple !in classic.body)
    classic.pause()
    val old = classic.body.toList()
    classic.advance(8000)
    check(classic.body == old)
    classic.start()
    classic.advance(2000)
    check(classic.state == State.OVER && classic.reason == "撞到围栏啦")

    val turns = Orchard(false)
    turns.start()
    turns.turn(Direction.DOWN)
    turns.turn(Direction.LEFT)
    turns.advance(2L * turns.interval)
    check(turns.body.first() == Cell(6,8))
    turns.turn(Direction.UP)
    turns.advance(turns.interval.toLong())
    check(turns.state == State.RUNNING) // old tail can move
    turns.body.add(Cell(5,7))
    turns.turn(Direction.RIGHT)
    turns.advance(turns.interval.toLong())
    check(turns.state == State.OVER)

    val timed = Orchard(true, Random(7))
    timed.start()
    timed.advance(8L * timed.interval)
    check(timed.body.first() == Cell(0,7))
    timed.pause()
    val time = timed.remaining
    timed.advance(90000)
    check(timed.remaining == time)
    timed.start()
    timed.advance(time)
    check(timed.remaining == 0L && timed.reason == "时间到啦")
    println("PASS snake")
}
