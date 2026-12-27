package dev.local.games.gbabypuzzle

internal data class Puzzle(
    val book: Int,
    val side: Int,
    val order: List<Int>,
    val placed: Int = 0
) {
    val count get() = placed.countOneBits()
    val finished get() = count == order.size
    fun locked(tile: Int) = placed and (1 shl tile) != 0

    fun nextBook(total: Int) = (book + 1) % total

    fun drop(tile: Int, target: Int, onSolved: () -> Unit = {}): Puzzle {
        if (tile !in order.indices || tile != target || locked(tile)) return this
        val result = copy(placed = placed or (1 shl tile))
        if (result.finished) onSolved()
        return result
    }

    fun save() = listOf(book, side, placed, order.joinToString(",")).joinToString("|")

    companion object {
        fun new(book: Int, side: Int) = Puzzle(book, side, (0 until side * side).shuffled())

        fun restore(value: String?, books: Int): Puzzle {
            val parts = value?.split('|') ?: return new(0, 2)
            if (parts.size == 4) {
                val book = parts[0].toIntOrNull()
                val side = parts[1].toIntOrNull()
                val mask = parts[2].toIntOrNull()
                val order = parts[3].split(',').map { it.toIntOrNull() ?: -1 }
                if (book != null && book in 0 until books && side != null && side in 2..3 &&
                    mask != null && mask in 0 until (1 shl (side * side)) &&
                    order.sorted() == (0 until side * side).toList()
                ) return Puzzle(book, side, order, mask)
            }
            return new(0, 2)
        }
    }
}

internal fun targetAt(x: Float, y: Float, size: Int, side: Int): Int {
    if (x < 0 || y < 0 || x >= size || y >= size) return -1
    return (y * side / size).toInt() * side + (x * side / size).toInt()
}
