package ae.sayyara.app.data

import ae.sayyara.core.model.Emirate
import ae.sayyara.core.model.ExpenseCategoryKey
import ae.sayyara.core.model.FuelGrade
import ae.sayyara.core.model.Id
import ae.sayyara.core.model.PriceSource
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A half-filled entry kept for later. Holds the form as typed, so it never counts in totals or economy.
 * [id] becomes the id of the saved fill-up or expense.
 */
@Serializable
sealed interface SavedDraft {
    val id: Id
    val vehicleId: Id
    val savedAt: Instant

    @Serializable
    @SerialName("fill")
    data class Fill(
        override val id: Id,
        override val vehicleId: Id,
        override val savedAt: Instant,
        val timestamp: Instant,
        /** Null while the odometer is only an estimate. */
        val odometerText: String? = null,
        val byLitres: Boolean = false,
        val litresText: String = "",
        val totalText: String = "",
        /** Null when the price came from the monthly table; it is looked up again on resume. */
        val unitPriceText: String? = null,
        val priceSource: PriceSource = PriceSource.USER,
        val grade: FuelGrade,
        val isFull: Boolean = true,
        val missedPrevious: Boolean = false,
        val showLevels: Boolean = false,
        val levelBefore: Float = 0.25f,
        val levelAfter: Float = 1f,
        val stationBrand: String? = null,
        val fromCar: Boolean = false,
    ) : SavedDraft

    @Serializable
    @SerialName("expense")
    data class Expense(
        override val id: Id,
        override val vehicleId: Id,
        override val savedAt: Instant,
        val category: ExpenseCategoryKey,
        val amountText: String = "",
        val date: LocalDate? = null,
        val odometerText: String = "",
        val title: String = "",
        val note: String = "",
        val isIncome: Boolean = false,
        val plate: String = "",
        val emirate: Emirate = Emirate.DUBAI,
        val zone: String = "",
        val hours: Int = 1,
    ) : SavedDraft
}
