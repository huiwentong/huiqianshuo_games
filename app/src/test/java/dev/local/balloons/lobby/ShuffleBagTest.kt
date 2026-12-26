package dev.local.balloons.lobby

import kotlin.random.Random

fun main() {
    for (size in 1..5) {
        val tracks = (1..size).toList()
        val bag = ShuffleBag(tracks, Random(42))
        var last = 0
        repeat(1000) {
            val round = List(size) { bag.next() }
            check(round.sorted() == tracks)
            check(size == 1 || round.first() != last)
            last = round.last()
        }
    }
    println("Lobby shuffle: 5000 rounds passed")
}
