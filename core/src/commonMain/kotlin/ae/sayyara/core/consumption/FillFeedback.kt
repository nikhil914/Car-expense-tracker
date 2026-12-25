package ae.sayyara.core.consumption

import ae.sayyara.core.model.EnergyEvent
import ae.sayyara.core.model.EnergyStore
import ae.sayyara.core.model.Id
import kotlin.math.abs

/** What a just-saved fill-up tells the driver. */
sealed interface FillFeedback {
    /** This tank closed a valid segment. [usualPer100km] is the average of the other tanks, null when there are none. */
    data class Economy(val per100km: Double, val usualPer100km: Double?, val trend: Trend?) : FillFeedback

    /** First full tank: the next one gives an economy figure. */
    data object NeedsNextFullTank : FillFeedback

    /** Partial fill, counted when the tank is next filled. */
    data object Partial : FillFeedback

    /** Saved, with nothing reliable to say about economy. */
    data object Saved : FillFeedback

    enum class Trend { BETTER, SAME, WORSE }

    companion object {
        /** Differences up to this fraction count as "about the same". */
        const val SAME_FRACTION = 0.02

        /** [events] must already contain the saved event. */
        fun of(eventId: Id, events: List<EnergyEvent>, store: EnergyStore?): FillFeedback {
            val event = events.firstOrNull { it.id == eventId } ?: return Saved
            val segments = ConsumptionEngine.compute(events, store).averageSegments()
            val own = segments.firstOrNull { it.endEventId == eventId }
            if (own != null) {
                val others = segments.filter { it !== own }
                val km = others.sumOf { it.km }
                val usual = if (km > 0) 100.0 * others.sumOf { it.amount } / km else null
                return Economy(own.per100km, usual, usual?.let { trend(own.per100km, it) })
            }
            if (!event.isFull) return Partial
            val fulls = ConsumptionEngine.prepare(events, store).count { it.isFull }
            return if (fulls == 1) NeedsNextFullTank else Saved
        }

        private fun trend(per100km: Double, usual: Double): Trend = when {
            abs(per100km - usual) <= SAME_FRACTION * usual -> Trend.SAME
            per100km < usual -> Trend.BETTER
            else -> Trend.WORSE
        }
    }
}
