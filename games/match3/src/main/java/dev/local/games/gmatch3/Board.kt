package dev.local.games.gmatch3

import kotlin.math.abs
import kotlin.random.Random
import dev.local.gameapi.Checkpoint
import dev.local.gameapi.intIn

internal const val N = 8
internal const val CROSS = 10
internal const val PRISM = 20

/** Ones digit is colour, tens digit is the ability. */
internal class Board(val level: Int, private val rng: Random = Random.Default) {
    val gems = IntArray(N * N)
    val fall = IntArray(gems.size)
    var moves = 22
        private set
    var score = 0
        private set
    val goal = 950 + minOf(level - 1, 15) * 65
    var combo = 0
        private set
    var gain = 0
        private set
    val hits = mutableSetOf<Int>()
    private val upgrades = mutableMapOf<Int, Int>()
    private fun color() = rng.nextInt(if (level < 5) 5 else 6)

    init { refresh() }

    // Only settled boards are persisted. A cascade is one move, including all its upgrades.
    fun checkpoint(): String? {
        if (score >= goal || moves == 0 || hits.isNotEmpty()) return null
        return Checkpoint.encode("match3/1") {
            writeInt(level)
            writeInt(moves)
            writeInt(score)
            gems.forEach(::writeInt)
        }
    }

    companion object {
        fun load(level: Int, saved: String?): Board = Checkpoint.decode(saved, "match3/1") {
            require(readInt() == level)
            val board = Board(level)
            board.moves = intIn(1..22)
            board.score = intIn(0 until board.goal)
            for (i in board.gems.indices) {
                val gem = intIn(0..25)
                require(gem % 10 <= if (level < 5) 4 else 5)
                board.gems[i] = gem
            }
            require(board.runs().isEmpty() && board.hint() != null)
            board
        } ?: Board(level)
    }

    private fun refresh() {
        do {
            for (i in gems.indices) {
                do { gems[i] = color() } while (
                    i % N >= 2 && gems[i] == gems[i-1] && gems[i] == gems[i-2] ||
                    i >= 2*N && gems[i] == gems[i-N] && gems[i] == gems[i-2*N]
                )
            }
        } while (hint() == null)
    }

    private fun swap(a: Int, b: Int) {
        val value = gems[a]
        gems[a] = gems[b]
        gems[b] = value
    }

    fun adjacent(a: Int, b: Int) = a in gems.indices && b in gems.indices &&
        abs(a/N - b/N) + abs(a%N - b%N) == 1

    private fun runs(): List<List<Int>> {
        val result = mutableListOf<List<Int>>()
        for (step in listOf(1,N)) for (line in 0 until N) {
            val first = if (step == 1) line*N else line
            var start = 0
            while (start < N) {
                var end = start+1
                while (end < N && gems[first+step*end]%10 == gems[first+step*start]%10) end++
                if (end-start >= 3) result.add((start until end).map { first+step*it })
                start = end
            }
        }
        return result
    }

    fun hint(): Pair<Int, Int>? {
        for (a in gems.indices) for (b in listOf(a+1, a+N)) {
            if (!adjacent(a,b)) continue
            swap(a,b)
            val valid = runs().isNotEmpty()
            swap(a,b)
            if (valid) return a to b
        }
        return null
    }

    fun move(a: Int, b: Int): Boolean {
        if (hits.isNotEmpty() || !adjacent(a,b) || moves == 0 || score >= goal) return false
        swap(a,b)
        combo = 0
        if (!mark(b)) {
            swap(a,b)
            return false
        }
        moves--
        return true
    }

    // Powers chain once per cell even where two beams overlap.
    private fun mark(prefer: Int = -1): Boolean {
        val lines = runs()
        if (lines.isEmpty()) return false
        combo++
        for (line in lines) {
            hits.addAll(line)
            if (line.size >= 4) {
                val i = if (prefer in line) prefer else line[line.size/2]
                val ability = if (line.size >= 5) PRISM else CROSS
                if (gems[i] < CROSS) upgrades[i] = maxOf(ability + gems[i], upgrades[i] ?: 0)
            }
        }
        val queue = ArrayDeque(hits)
        while (queue.isNotEmpty()) {
            val i = queue.removeFirst()
            if (gems[i] < CROSS) continue
            for (j in gems.indices) {
                val clear = if (gems[i] >= PRISM) gems[i]%10 == gems[j]%10
                    else i/N == j/N || i%N == j%N
                if (clear && hits.add(j)) queue.addLast(j)
            }
        }
        hits.removeAll(upgrades.keys)
        gain = hits.size * 10 * minOf(combo, 5)
        score += gain
        return true
    }

    fun collapse() {
        require(hits.isNotEmpty())
        upgrades.forEach { (index, gem) -> gems[index] = gem }
        upgrades.clear()
        for (column in 0 until N) {
            var dst = (N-1)*N+column
            for (src in dst downTo column step N) if (src !in hits) {
                gems[dst] = gems[src]
                fall[dst] = (dst-src)/N
                dst -= N
            }
            val distance = dst/N+1
            while (dst >= column) {
                gems[dst] = color()
                fall[dst] = distance
                dst -= N
            }
        }
        hits.clear()
    }

    fun chain() = mark()
    fun ensureMove(): Boolean {
        if (hint() != null) return false
        refresh()
        return true
    }
}
