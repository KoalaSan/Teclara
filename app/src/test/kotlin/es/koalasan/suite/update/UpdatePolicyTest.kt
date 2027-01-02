package es.koalasan.suite.update
import org.junit.Assert.*
import org.junit.Test
class UpdatePolicyTest {
    @Test fun startupThrottleAndSnooze() {
        assertTrue(UpdatePolicy.shouldCheck(false, 100000L, 0L))
        assertFalse(UpdatePolicy.shouldCheck(false, 100000L, 99999L))
        assertTrue(UpdatePolicy.shouldCheck(true, 100000L, 99999L))
        assertTrue(UpdatePolicy.shouldCheck(false, 1L, 100L))
        assertFalse(UpdatePolicy.shouldPrompt(false, 100000L, 5L, 5L, 99999L))
        assertTrue(UpdatePolicy.shouldPrompt(true, 100000L, 5L, 5L, 99999L))
        assertTrue(UpdatePolicy.shouldPrompt(false, 100000L, 6L, 5L, 99999L))
        assertTrue(UpdatePolicy.shouldPrompt(false, 21600100L, 5L, 5L, 100L))
        assertTrue(UpdatePolicy.shouldPrompt(false, 100L, 5L, 5L, 0L))
    }
    @Test fun progressIsBounded() {
        assertEquals(50, UpdatePolicy.percent(50L,100L))
        assertEquals(100, UpdatePolicy.percent(101L,100L))
        assertEquals(0, UpdatePolicy.percent(-2L,100L))
        assertEquals(0, UpdatePolicy.percent(1L,0L))
    }
}
