package dev.local.games.gsmartdraw

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class MoveTransformTest {
    private fun MoveTransform.grab(vararg p: Touch) = grab(p.indices.associateWith { p[it] })
    private fun MoveTransform.update(vararg p: Touch) = update(p.indices.associateWith { p[it] })
    private val mid = Touch(100f,100f)
    private val a = Touch(80f,100f)
    private val b = Touch(120f,100f)
    private fun selection() = MoveTransform(mid,40,20,200,200,a)
    private fun near(expected: Float, actual: Float) = assertEquals(expected,actual,.001f)

    @Test fun pinchRotateAndPanTogether() {
        val move = selection()
        move.grab(a,b)
        move.update(Touch(110f,40f),Touch(110f,120f))
        near(2f,move.pose.zoom)
        near(90f,move.pose.degrees)
        near(110f,move.pose.center.x)
        near(80f,move.pose.center.y)
        assertTrue(move.changed)
    }

    @Test fun offCenterPinchKeepsGrabPointUnderFingers() {
        val move = selection()
        move.grab(a,mid)
        move.update(Touch(90f,105f),Touch(90f,95f))
        near(.5f,move.pose.zoom)
        near(-90f,move.pose.degrees)
        near(90f,move.pose.center.x)
        near(95f,move.pose.center.y)
    }

    @Test fun eitherFingerCanContinueDraggingAndPinchAgain() {
        val upper = Touch(100f,70f)
        val lower = Touch(100f,130f)
        for (remaining in listOf(upper,lower)) {
            val move = selection()
            move.update(Touch(90f,100f))
            move.grab(Touch(90f,100f),Touch(130f,100f))
            move.update(upper,lower)
            val before = move.pose
            move.grab(remaining)
            move.update(remaining)
            assertEquals(before,move.pose)
            move.update(Touch(remaining.x+15,remaining.y+8))
            near(115f,move.pose.center.x)
            near(108f,move.pose.center.y)
            move.grab(a,b)
            move.update(a,b)
            near(1.5f,move.pose.zoom)
            near(90f,move.pose.degrees)
            near(115f,move.pose.center.x)
        }
    }

    @Test fun rotatedBoundsStayInsidePage() {
        val move = selection()
        move.grab(a,b)
        move.update(Touch(-300f,-300f),Touch(100f,100f))
        val half = 30f*sqrt(.5f)*move.pose.zoom
        near(100f,half)
        near(half,move.pose.center.x)
        near(half,move.pose.center.y)
    }

    @Test fun coincidentTouchesDoNotJumpOrCollapse() {
        val move = selection()
        move.grab(mid,mid)
        move.update(a,b)
        assertFalse(move.changed)
        move.update(mid,mid)
        assertFalse(move.changed)
        move.update(mid,Touch(101f,100f))
        near(.1f,move.pose.zoom)
    }

    @Test fun plainDragAndReturnDoNotCreateExtraUndoSteps() {
        val move = selection()
        move.update(Touch(500f,-200f))
        near(180f,move.pose.center.x)
        near(10f,move.pose.center.y)
        move.update(a)
        assertFalse(move.changed)
    }
    @Test fun tenFingersRotateScaleAndTranslateDespiteIndexReordering() {
        val move = selection()
        val start = (0 until 10).associate { i -> 3*i to Touch(70f+6*i,80f+i*i/2f) }
        move.grab(start)
        val end = start.keys.reversed().associateWith { id ->
            val p = start.getValue(id)
            Touch(110f-1.5f*(p.y-100),90f+1.5f*(p.x-100))
        }
        move.update(end)
        near(110f,move.pose.center.x)
        near(90f,move.pose.center.y)
        near(1.5f,move.pose.zoom)
        near(90f,move.pose.degrees)
        val local = move.local(Touch(110f,105f))
        near(30f,local.x)
        near(10f,local.y)
    }

    @Test fun thirdFingerContributesEvenWhenOthersAreStill() {
        val move = selection()
        val points = mapOf(2 to a, 7 to b, 11 to mid)
        move.grab(points)
        move.update(points + (11 to Touch(100f,130f)))
        near(110f,move.pose.center.y)
        near(1f,move.pose.zoom)
    }

    @Test fun independentGroupsCanDropAndAddFingersWithoutJumping() {
        val left = selection()
        val right = selection()
        val initial = mapOf(1 to a, 4 to b, 7 to mid)
        val other = mapOf(2 to a, 5 to b)
        left.grab(initial)
        right.grab(other)
        left.update(initial.mapValues { Touch(it.value.x-20,it.value.y) })
        right.update(other.mapValues { Touch(it.value.x+30,it.value.y) })
        val remaining = mapOf(7 to a)
        left.grab(remaining)
        left.update(remaining)
        near(80f,left.pose.center.x)
        left.update(mapOf(7 to Touch(85f,100f)))
        near(85f,left.pose.center.x)
        left.grab(initial)
        left.update(initial)
        near(85f,left.pose.center.x)
        near(130f,right.pose.center.x)
    }
}
