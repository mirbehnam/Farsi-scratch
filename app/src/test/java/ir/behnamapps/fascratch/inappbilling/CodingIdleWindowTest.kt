package ir.behnamapps.fascratch.inappbilling

import ir.behnamapps.fascratch.inappbilling.learning.CodingIdleWindow
import org.junit.Assert.*
import org.junit.Test

class CodingIdleWindowTest {
    @Test fun stopsExactlyAfterTwoMinutes() {
        val idle = CodingIdleWindow(1_000L)
        assertTrue(idle.active(120_999L))
        assertEquals(1L, idle.remainingMs(120_999L))
        assertFalse(idle.active(121_000L))
        assertFalse(idle.active(900_000L))
    }

    @Test fun touchingAfterIdleStartsANewWindowWithoutCreditingTheIdleGap() {
        val idle = CodingIdleWindow(0L)
        assertFalse(idle.active(600_000L))
        idle.interact(600_000L)
        assertTrue(idle.active(600_000L))
        assertEquals(120_000L, idle.remainingMs(600_000L))
        assertFalse(idle.active(720_000L))
    }

    @Test fun ongoingDragKeepsTheWindowActiveWithoutRestartingWork() {
        val idle = CodingIdleWindow(0L)
        for (now in 1_000L..600_000L step 1_000L) {
            idle.interact(now)
            assertTrue(idle.active(now))
        }
        assertTrue(idle.active(719_999L))
        assertFalse(idle.active(720_000L))
    }

    @Test fun touchBeforeDeadlineMovesTheDeadline() {
        val idle = CodingIdleWindow(0L)
        idle.interact(60_000L)
        assertEquals(60_000L, idle.remainingMs(120_000L))
        assertFalse(idle.active(180_000L))
    }

    @Test fun staleTimestampsDoNotMoveTheLastTouchBackwards() {
        val idle = CodingIdleWindow(100_000L)
        idle.interact(50_000L)
        assertEquals(120_000L, idle.remainingMs(100_000L))
        assertFalse(idle.active(220_000L))
    }
}
