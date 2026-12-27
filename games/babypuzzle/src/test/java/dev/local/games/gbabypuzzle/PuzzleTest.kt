package dev.local.games.gbabypuzzle

import org.junit.Assert.*
import org.junit.Test

class PuzzleTest {
    @Test fun everyBookAndDifficultyRestoresTheSameTrayAndProgress() {
        for (book in 0 until 20) for (side in 2..3) {
            var puzzle = Puzzle.new(book, side)
            for (tile in puzzle.order) {
                puzzle = puzzle.drop(tile, tile)
                assertEquals(puzzle, Puzzle.restore(puzzle.save(), 20))
            }
        }
    }

    @Test fun eachCorrectPlacementTriggersOneCueIncludingTheFinalTile() {
        for (side in 2..3) {
            var game = Puzzle.new(0, side)
            val cues = mutableListOf<Puzzle>()
            val placed: (Puzzle) -> Unit = { cues.add(it) }
            game.order.forEachIndexed { index, tile ->
                game.drop(tile, -1, placed)
                game.drop(tile, (tile + 1) % game.order.size, placed)
                assertEquals(index, cues.size)
                game = game.drop(tile, tile, placed)
                assertEquals(game, cues.last())
                game.drop(tile, tile, placed)
                assertEquals(index + 1, cues.size)
            }
            assertEquals((1..side * side).toList(), cues.map { it.count })
            assertEquals(1, cues.count { it.finished })
        }
    }

    @Test fun celebrateOnlyOnTheFinalCorrectMoveEvenAfterRestoringProgress() {
        for (side in 2..3) {
            var wins = 0
            val win: (Puzzle) -> Unit = { if (it.finished) wins += 1 }
            var game = Puzzle.new(0, side)
            for (id in game.order.dropLast(1)) game = game.drop(id, id, win)
            val last = game.order.last()
            game = Puzzle.restore(game.save(), 20)
            game.drop(last, -1, win)
            game.drop(last, (last + 1) % game.order.size, win)
            assertEquals(0, wins)

            val solved = game.drop(last, last, win)
            assertEquals(1, wins)
            solved.drop(last, last, win)
            val restored = Puzzle.restore(solved.save(), 20)
            assertTrue(restored.finished)
            restored.drop(last, last, win)
            assertEquals(1, wins)
        }
    }

    @Test fun advancingStartsFreshAndWrapsAfterTheLastPicture() {
        for (side in 2..3) for (book in 0 until 20) {
            var game = Puzzle.new(book, side)
            for (id in game.order) game = game.drop(id, id)
            val next = Puzzle.new(game.nextBook(20), game.side)
            assertEquals(if (book == 19) 0 else book + 1, next.book)
            assertEquals(side, next.side)
            assertEquals(0, next.count)
            assertTrue(game.finished)
        }
    }

    @Test fun sampleSizesFitTheBoardAndGalleryBudgets() {
        for (size in listOf(320, 321, 567, 788, 1181, 1280, 1536, 1969, 2363)) {
            for (limit in listOf(320, 1536)) {
                val sample = sampleFor(size, limit)
                assertTrue(sample > 0 && sample.countOneBits() == 1)
                assertTrue(size / sample in 1..limit)
                assertTrue(sample == 1 || size / (sample / 2) > limit)
            }
        }
    }

    @Test fun everySpreadCanBeCompletedInEitherMode() {
        for (book in 0 until 20) for (side in 2..3) {
            var game = Puzzle.new(book, side)
            assertEquals((0 until side * side).toList(), game.order.sorted())
            game.order.forEachIndexed { count, tile ->
                assertEquals(count, game.count)
                assertFalse(game.finished)
                assertFalse(game.locked(tile))
                game = game.drop(tile, tile)
                assertTrue(game.locked(tile))
                assertEquals(game, Puzzle.restore(game.save(), 20))
            }
            assertTrue(game.finished)
            assertEquals(side * side, game.count)
        }
    }

    @Test fun wrongOutsideAndLockedDropsDoNotChangeProgress() {
        val game = Puzzle.new(0, 3).drop(8, 8)
        for (id in 0..7) {
            assertSame(game, game.drop(id, -1))
            assertSame(game, game.drop(id, id + 1))
            assertSame(game, game.drop(id, 8))
        }
        assertSame(game, game.drop(8, 8))
        assertSame(game, game.drop(-1, -1))
        assertEquals(1, game.count)
    }

    @Test fun invalidSaveResetsSafely() {
        for (value in listOf(null, "", "0|2|0|0,1,2,2", "20|2|0|0,1,2,3",
            "0|2|-1|0,1,2,3", "0|2|16|0,1,2,3", "0|1|0|0", "0|2|0|a,1,2,3")) {
            val game = Puzzle.restore(value, 20)
            assertEquals(0, game.book)
            assertEquals(2, game.side)
            assertEquals(0, game.count)
            assertEquals(listOf(0, 1, 2, 3), game.order.sorted())
        }
    }

    @Test fun hitTestingMatchesDrawnGridAtEveryBoundary() {
        for (side in 2..3) {
            val size = 121 * side
            for (x in 0 until size) for (y in 0 until size) {
                assertEquals(y / 121 * side + x / 121, targetAt(x.toFloat(), y.toFloat(), size, side))
            }
            for (edge in listOf(-.1f, size.toFloat(), size + 10f)) {
                assertEquals(-1, targetAt(edge, 0f, size, side))
                assertEquals(-1, targetAt(0f, edge, size, side))
            }
        }
    }
}
