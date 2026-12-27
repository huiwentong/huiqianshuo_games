package dev.local.games.gsmartdraw

import org.junit.Assert.*
import org.junit.Test

class FingerStrokesTest {
    private class Line(val ink: Int, start: Touch) {
        val points = mutableListOf(start)
    }

    private val done = mutableListOf<Line>()
    private val taps = mutableListOf<Boolean>()
    private var ink = 1
    private val input = FingerStrokes<Line>(
        create = { x,y,_ -> Line(ink,Touch(x,y)) },
        extend = { line,x,y -> line.points.add(Touch(x,y)) },
        finish = { line,canTap -> done.add(line); taps.add(canTap) }
    )

    private fun live() = mutableListOf<Line>().also { lines -> input.preview { lines.add(it) } }

    @Test fun tenParallelStrokesHaveIndependentStartsSamplesAndEnds() {
        val ids = listOf(21,4,17,0,31,9,24,13,19,1)
        for (id in ids) {
            ink = id
            input.down(id,0f,id*10f,1f)
        }
        assertEquals(10,live().size)
        assertTrue(live().all { it.points.size == 1 })
        for (frame in 1..25) {
            val order = if (frame % 2 == 0) ids else ids.reversed()
            for (id in order) input.sample(id,frame*10f,id*10f)
        }
        for (id in ids.sorted()) {
            input.sample(id,260f,id*10f,true)
            input.up(id)
            assertEquals(10-done.size,live().size)
        }
        assertEquals(ids.sorted(),done.map { it.ink })
        for (line in done) {
            assertEquals(27,line.points.size)
            assertTrue(line.points.all { it.y == line.ink*10f })
            assertEquals(244f,line.points[25].x,.001f)
            assertEquals(260f,line.points.last().x,.001f)
        }
        assertFalse(taps.any { it })
    }

    @Test fun crossingAndReusedPointerIdNeverJoinLines() {
        input.down(3,0f,0f,1f)
        input.down(8,100f,0f,1f)
        input.down(12,50f,100f,1f)
        for (id in listOf(8,12,3)) input.sample(id,50f,50f)
        input.sample(8,0f,100f,true)
        input.up(8)
        input.down(8,200f,200f,1f)
        input.sample(3,100f,100f,true)
        input.up(3)
        input.sample(12,50f,0f,true)
        input.up(12)
        input.sample(8,300f,300f,true)
        input.up(8)
        assertEquals(listOf(Touch(100f,0f),Touch(0f,0f),Touch(50f,100f),Touch(200f,200f)),
            done.map { it.points.first() })
        assertEquals(listOf(Touch(0f,100f),Touch(100f,100f),Touch(50f,0f),Touch(300f,300f)),
            done.map { it.points.last() })
        assertEquals(2,done.last().points.size)
    }

    @Test fun nearbyFingersMakeSeparateDotsWithoutTriggeringFill() {
        for (id in 1..5) input.down(id,10f+id,20f,1f)
        for (id in 1..5) input.up(id)
        assertEquals(List(5) { false },taps)
        assertEquals(5,done.map { it.points.single() }.distinct().size)
        input.down(1,10f,20f,1f)
        input.up(1)
        assertTrue(taps.last())
    }

    @Test fun cancellationKeepsEachVisibleStrokeAndResetsInput() {
        for (id in 0..3) {
            input.down(id,id*20f,5f,1f)
            input.sample(id,id*20f,75f)
        }
        input.finishAll()
        input.finishAll()
        assertTrue(live().isEmpty())
        assertEquals(4,done.size)
        assertTrue(done.all { it.points.last().y == 75f })
        input.down(0,1f,1f,1f)
        assertEquals(listOf(Touch(1f,1f)),live().single().points)
    }
}
