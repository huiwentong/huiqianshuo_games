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

    @Test fun fillsFiveFringePixelsAndNoMore() {
        val p = IntArray(17*17) { 42 }
        p[8*17+8] = -1
        assertTrue(fillClosed(p,17,8,8,9,listOf(9,10)))
        for (distance in 0..5) assertEquals(9,p[8*17+8+distance])
        assertEquals(42,p[8*17+14])
        assertEquals(42,p.last())
    }

    @Test fun fringeStopsAtThinSolidOutline() {
        val p = box()
        p[2*7+3] = 12
        assertTrue(fillClosed(p,7,3,3,2,listOf(1,2)))
        assertEquals(2,p[2*7+3])
        assertEquals(16,p.count { it == 1 })
        assertEquals(24,p.count { it == 0 })
    }

    @Test fun islandIncludesTouchingColorsAndLeavesHolesTransparent() {
        val p = IntArray(36) { -1 }
        p[7] = 12
        p[14] = 13
        p[15] = 14
        p[35] = 15
        val before = p.copyOf()
        val region = checkNotNull(island(p,6,2,2))
        assertEquals(1,region.left)
        assertEquals(1,region.top)
        assertEquals(3,region.w)
        assertEquals(2,region.h)
        assertArrayEquals(intArrayOf(12,0,0,0,13,14),region.pixels)
        assertArrayEquals(before,p)
        assertNull(island(p,6,0,0))
        assertNull(island(p,6,-1,0))
    }

    @Test fun islandsDoNotWrapAtRowBoundaries() {
        val p = intArrayOf(-1,-1,-1,4,5,-1,-1,-1)
        assertArrayEquals(intArrayOf(4),island(p,4,3,0)!!.pixels)
    }

    @Test fun stampFollowsScreenDirection() {
        assertEquals(0f,stampAngle(20f,0f),.001f)
        assertEquals(90f,stampAngle(0f,30f),.001f)
        assertEquals(-135f,stampAngle(-20f,-20f),.001f)
    }

    @Test fun undoReturnsCompleteSnapshotsInReverseCompletionOrder() {
        val history = UndoHistory<String>(2)
        history.push("blank")
        history.push("child 2")
        history.push("child 2 + child 1")
        assertEquals("child 2 + child 1",history.pop())
        assertEquals("child 2",history.pop())
        assertNull(history.pop())
    }

    @Test fun twoHandsDoNotShareSmoothingState() {
        val left = LazyTip(0f,0f,4f)
        val right = LazyTip(90f,90f,4f)
        left.follow(44f,0f)
        right.follow(90f,14f)
        left.follow(42f,2f)
        assertEquals(40f,left.x,.001f)
        assertEquals(0f,left.y,.001f)
        assertEquals(90f,right.x,.001f)
        assertEquals(18f,right.y,.001f)
    }
}
