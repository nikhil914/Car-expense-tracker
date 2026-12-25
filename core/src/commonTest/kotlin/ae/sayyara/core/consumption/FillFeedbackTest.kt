package ae.sayyara.core.consumption

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

class FillFeedbackTest {
    private val history = listOf(fill("a", 1000.0, 40.0), fill("b", 1500.0, 50.0), fill("c", 2000.0, 50.0))

    private fun after(amount: Double) = FillFeedback.of("d", history + fill("d", 2500.0, amount), TANK_60)

    @Test
    fun comparesWithTheOtherTanksOnly() {
        val r = assertIs<FillFeedback.Economy>(after(40.0))
        assertNear(8.0, r.per100km)
        assertNear(10.0, r.usualPer100km)
        assertEquals(FillFeedback.Trend.BETTER, r.trend)
    }

    @Test
    fun smallDifferencesCountAsTheSame() {
        assertEquals(FillFeedback.Trend.SAME, assertIs<FillFeedback.Economy>(after(50.5)).trend)
        assertEquals(FillFeedback.Trend.WORSE, assertIs<FillFeedback.Economy>(after(55.0)).trend)
    }

    @Test
    fun secondFullTankHasNothingToCompareWith() {
        val r = assertIs<FillFeedback.Economy>(FillFeedback.of("b", history.take(2), TANK_60))
        assertNear(10.0, r.per100km)
        assertNull(r.usualPer100km)
        assertNull(r.trend)
    }

    @Test
    fun firstFullAndPartialFills() {
        assertEquals(FillFeedback.NeedsNextFullTank, FillFeedback.of("a", history.take(1), TANK_60))
        val partial = fill("d", 2300.0, 20.0, isFull = false)
        assertEquals(FillFeedback.Partial, FillFeedback.of("d", history + partial, TANK_60))
    }

    @Test
    fun implausibleOrBrokenChainIsNotCompared() {
        assertEquals(FillFeedback.Saved, FillFeedback.of("d", history + fill("d", 2010.0, 50.0), TANK_60))
        assertEquals(FillFeedback.Saved, FillFeedback.of("d", history + fill("d", 2500.0, 50.0, missed = true), TANK_60))
    }
}
