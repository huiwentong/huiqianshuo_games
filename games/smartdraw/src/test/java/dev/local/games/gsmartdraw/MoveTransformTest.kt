package dev.local.games.gsmartdraw

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class MoveTransformTest {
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
}
