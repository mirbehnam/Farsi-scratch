package ir.behnamapps.fascratch.inappbilling

import ir.behnamapps.fascratch.inappbilling.learning.CodingIdleWindow
import ir.behnamapps.fascratch.inappbilling.learning.CodingTouchActivity
import org.junit.Assert.*
import org.junit.Test

class CodingTouchActivityTest {
    @Test fun repeatedTapsAndSmallJitterDoNotExtendTheTwoMinuteWindowOrResumeItAfterwards() {
        val gate = CodingTouchActivity(24f)
        val idle = CodingIdleWindow(0)
        assertTrue(gate.down(0, 100f, 100f)); idle.interact(0); gate.up(0)
        for (second in 1..180) {
            val valid = gate.down(0, 100f + second % 5, 100f - second % 7)
            if (valid) idle.interact(second * 1000L)
            gate.up(0)
            assertFalse("Repeated tap must not reset the deadline", valid)
        }
        assertFalse(idle.active(120_000))
        assertFalse(idle.active(180_000))
        assertTrue(gate.down(0, 180f, 100f)); idle.interact(180_000)
        assertTrue(idle.active(180_000))
        assertEquals(120_000L, idle.remainingMs(180_000))
    }

    @Test fun comparisonUsesTheLastAcceptedPointNotThePreviousJitteredTap() {
        val gate = CodingTouchActivity(24f)
        assertTrue(gate.down(0, 0f, 0f)); gate.up(0)
        for (x in 1..23) { assertFalse(gate.down(0, x.toFloat(), 0f)); gate.up(0) }
        assertTrue(gate.down(0, 24f, 0f)); gate.up(0)
        assertFalse(gate.down(0, 25f, 0f))
    }

    @Test fun aSlowRealDragAccumulatesDisplacementWithoutAcceptingEveryMove() {
        val gate = CodingTouchActivity(48f) // 24 dp at density 2.
        assertTrue(gate.down(0, 0f, 0f))
        for (x in 1..47) assertFalse(gate.move(0, x.toFloat(), 0f))
        assertTrue(gate.move(0, 48f, 0f))
        assertFalse(gate.move(0, 49f, 0f))
        assertTrue(gate.move(0, 96f, 0f))
        gate.up(0)
        assertFalse(gate.down(0, 96f, 0f))
    }

    @Test fun stationaryMultipleFingersCannotRefreshByAlternatingPointersButPinchMovementCan() {
        val gate = CodingTouchActivity(24f)
        assertTrue(gate.down(0, 0f, 0f))
        assertTrue(gate.down(1, 200f, 0f))
        repeat(100) {
            assertFalse(gate.move(0, 1f, 1f))
            assertFalse(gate.move(1, 201f, 1f))
        }
        assertTrue(gate.move(1, 230f, 0f))
        assertFalse(gate.move(0, 0f, 0f))
    }

    @Test fun cancelAndPointerReuseDoNotTurnAnIdenticalTapIntoNewActivity() {
        val gate = CodingTouchActivity(24f)
        assertTrue(gate.down(0, 10f, 10f))
        gate.cancel()
        assertFalse(gate.move(0, 100f, 100f))
        assertFalse(gate.down(7, 10f, 10f))
        gate.up(7)
        assertFalse(gate.move(7, 100f, 100f))
    }

    @Test fun thresholdUsesRadialDistanceAndRejectsNonFiniteCoordinates() {
        val gate = CodingTouchActivity(24f)
        assertFalse(gate.down(0, Float.NaN, 1f))
        assertTrue(gate.down(0, 0f, 0f)); gate.up(0)
        assertFalse(gate.down(0, 16f, 16f)); gate.up(0)
        assertTrue(gate.down(0, 18f, 18f))
        assertFalse(gate.move(0, Float.POSITIVE_INFINITY, 0f))
    }
}
