package ae.sayyara.core.consumption

import ae.sayyara.core.model.EnergyEvent
import kotlin.time.Instant

/** Guesses the odometer at a point in time from the logged fills. Always show the result as an estimate. */
object OdometerEstimate {
    /** Shortest history that gives a usable daily average. */
    private const val MIN_HISTORY_DAYS = 7.0

    /**
     * Between two fills: linear in time. After the last fill: the daily average carried forward, and never
     * below [lastKnownKm]. Null when [at] is before the first fill or nothing is logged.
     */
    fun at(at: Instant, events: List<EnergyEvent>, lastKnownKm: Double? = null): Double? {
        val sorted = events.filter { it.deletedAt == null }
            .sortedWith(compareBy({ it.timestamp }, { it.odometerKm }))
        val prev = sorted.lastOrNull { it.timestamp <= at }
        val next = sorted.firstOrNull { it.timestamp > at }
        if (next != null) {
            if (prev == null) return null
            val part = days(prev.timestamp, at) / days(prev.timestamp, next.timestamp)
            return prev.odometerKm + (next.odometerKm - prev.odometerKm) * part
        }
        if (prev == null) return lastKnownKm
        val first = sorted.first()
        val span = days(first.timestamp, prev.timestamp)
        val km = prev.odometerKm - first.odometerKm
        val perDay = if (span >= MIN_HISTORY_DAYS && km > 0) km / span else 0.0
        return maxOf(prev.odometerKm + perDay * days(prev.timestamp, at), lastKnownKm ?: 0.0)
    }

    private fun days(from: Instant, to: Instant): Double = (to - from).inWholeMinutes / 1440.0
}
