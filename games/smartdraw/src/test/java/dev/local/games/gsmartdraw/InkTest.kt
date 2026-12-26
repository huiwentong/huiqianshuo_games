package dev.local.games.gsmartdraw

import org.junit.Assert.*
import org.junit.Test

class InkTest {
    private fun box() = IntArray(49) { i ->
        val x = i % 7
        val y = i / 7
        if (x in 1..5 && y in 1..5 && (x == 1 || x == 5 || y == 1 || y == 5)) 1 else 0
    }

    @Test fun enclosedRegionCanBeRepainted() {
        val p = box()
        assertTrue(fillClosed(p,7,3,3,2))
        assertEquals(9,p.count { it == 2 })
        assertTrue(fillClosed(p,7,2,2,3))
        assertEquals(9,p.count { it == 3 })
        assertEquals(16,p.count { it == 1 })
        assertEquals(0,p[0])
    }

    @Test fun openingInAnyDirectionLeavesPageUntouched() {
        for (gap in listOf(10,22,26,38)) {
            val p = box()
            p[gap] = 0
            val before = p.copyOf()
            assertFalse(fillClosed(p,7,3,3,2))
            assertArrayEquals(before,p)
        }
    }

    @Test fun diagonalContactDoesNotLeak() {
        val p = box()
        p[8] = 0
        assertTrue(fillClosed(p,7,2,2,2))
        assertEquals(9,p.count { it == 2 })
    }

    @Test fun rejectsOutsideAndUnchangedColor() {
        val p = box()
        for (x in listOf(-1,0,6,7)) assertFalse(fillClosed(p,7,x,2,2))
        assertFalse(fillClosed(p,7,3,3,0))
        assertArrayEquals(box(),p)
    }

    @Test fun fullPageDoesNotOverflowStack() {
        val p = IntArray(1600000)
        assertFalse(fillClosed(p,1000,500,800,1))
        assertTrue(p.all { it == 0 })
    }

    @Test fun absorbsTremorAndFollowsLongerMoves() {
        val tip = LazyTip(0f,0f,5f)
        repeat(8) { tip.follow(2f,-3f) }
        assertEquals(0f,tip.x,0f)
        assertEquals(0f,tip.y,0f)
        tip.follow(9f,12f)
        assertEquals(6f,tip.x,.001f)
        assertEquals(8f,tip.y,.001f)
    }
}
