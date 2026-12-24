package ae.sayyara.core.update

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class UpdatePolicyTest {
    private val at = 1_000_000L

    private fun postponed(version: Int, elapsed: Long) = UpdatePolicy.isPostponed(version, 10, at, at + elapsed)

    @Test
    fun laterHidesTheVersionForThreeDays() {
        assertTrue(postponed(10, 0))
        assertTrue(postponed(10, UpdatePolicy.LATER_MS - 1))
        assertFalse(postponed(10, UpdatePolicy.LATER_MS))
    }

    @Test
    fun newerVersionIsOfferedDuringThePause() {
        assertFalse(postponed(11, 0))
        assertTrue(postponed(9, 0))
    }

    @Test
    fun clockMovedBackDoesNotExtendThePause() {
        assertFalse(postponed(10, -1))
    }

    @Test
    fun lowPriorityIsFlexible() {
        for (p in 0..3) assertEquals(UpdateMode.FLEXIBLE, UpdatePolicy.mode(p, immediateAllowed = true, flexibleAllowed = true))
    }

    @Test
    fun highPriorityIsImmediateWhenAllowed() {
        for (p in 4..5) {
            assertEquals(UpdateMode.IMMEDIATE, UpdatePolicy.mode(p, immediateAllowed = true, flexibleAllowed = true))
            assertEquals(UpdateMode.FLEXIBLE, UpdatePolicy.mode(p, immediateAllowed = false, flexibleAllowed = true))
        }
    }

    @Test
    fun nothingWhenNoTypeFits() {
        assertNull(UpdatePolicy.mode(0, immediateAllowed = true, flexibleAllowed = false))
        assertNull(UpdatePolicy.mode(5, immediateAllowed = false, flexibleAllowed = false))
    }
}
