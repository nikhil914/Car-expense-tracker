package ae.sayyara.core.consumption

import kotlin.test.Test
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.days

class OdometerEstimateTest {
    private val events = listOf(fill("a", 1000.0, 40.0, day = 0), fill("b", 1500.0, 40.0, day = 10))

    @Test
    fun interpolatesBetweenFills() = assertNear(1200.0, OdometerEstimate.at(T0 + 4.days, events))

    @Test
    fun projectsTheDailyAverageAfterTheLastFill() = assertNear(1600.0, OdometerEstimate.at(T0 + 12.days, events))

    @Test
    fun neverFallsBelowALaterKnownReading() =
        assertNear(1700.0, OdometerEstimate.at(T0 + 12.days, events, lastKnownKm = 1700.0))

    @Test
    fun shortHistoryKeepsTheLastReading() =
        assertNear(1000.0, OdometerEstimate.at(T0 + 5.days, events.take(1)))

    @Test
    fun nothingBeforeTheFirstFill() {
        assertNull(OdometerEstimate.at(T0 - 1.days, events))
        assertNull(OdometerEstimate.at(T0, emptyList()))
    }
}
