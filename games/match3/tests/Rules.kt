package dev.local.games.gmatch3

import kotlin.random.Random

fun main() {
    fun setup() = Board(1, Random(3)).apply {
        for (i in gems.indices) gems[i] = (i/N*2 + i%N)%5
    }
    val stable = setup()
    check(!stable.adjacent(7,8))
    val before = stable.gems.copyOf()
    check(!stable.move(0,1))
    check(stable.moves == 22 && stable.gems.contentEquals(before))
    check(stable.ensureMove() && stable.hint() != null)
    for (length in 4..5) {
        val game = setup().apply { gems[5] = 3 }
        repeat(length) { game.gems[it] = if (it == 2) 1 else 0 }
        game.gems[10] = 0
        check(game.move(10,2))
        check(game.hits.size == length - 1)
        game.collapse()
        check(game.gems[2] == if (length == 4) CROSS else PRISM)
    }
    val special = setup()
    special.gems[0] = CROSS
    special.gems[1] = 0
    special.gems[10] = 0
    special.gems[7] = PRISM + 2
    check(special.move(10,2))
    check(special.hits.containsAll(listOf(7,56,13)))
    var cascades = 0
    var wins = 0
    repeat(120) { seed ->
        val board = Board(1+seed%12, Random(seed))
        while (board.moves > 0 && board.score < board.goal) {
            check(!board.chain())
            val (a,b) = board.hint()!!
            val moves = board.moves
            check(board.move(a,b))
            check(board.moves == moves-1)
            do {
                check(board.hits.isNotEmpty() && board.gain > 0)
                check(board.combo < 100)
                if (board.combo > 1) cascades++
                board.collapse()
            } while (board.chain())
            board.ensureMove()
        }
        if (board.score >= board.goal) wins++
    }
    check(cascades > 0 && wins in 1..119)
    println("Match3 PASS: 120 runs, $cascades cascades, $wins wins")
}
