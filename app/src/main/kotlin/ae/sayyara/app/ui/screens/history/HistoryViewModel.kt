package ae.sayyara.app.ui.screens.history

import ae.sayyara.app.data.AppContainer
import ae.sayyara.app.ui.common.selectedVehicleData
import ae.sayyara.core.model.EnergyEvent
import ae.sayyara.core.model.Expense
import ae.sayyara.core.model.ExpenseCategoryKey
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** One row of the unified fills + expenses timeline. */
sealed interface TimelineItem {
    val key: String
    val timestamp: Instant

    data class Fill(val event: EnergyEvent, val kmSincePrevious: Double?) : TimelineItem {
        override val key get() = "f-${event.id}"
        override val timestamp get() = event.timestamp
    }

    data class Cost(val expense: Expense) : TimelineItem {
        override val key get() = "e-${expense.id}"
        override val timestamp get() = expense.timestamp
    }
}

sealed interface HistoryFilter {
    data object All : HistoryFilter
    data object Fuel : HistoryFilter
    data object Costs : HistoryFilter
    data object Income : HistoryFilter
    data class Category(val key: ExpenseCategoryKey) : HistoryFilter
}

data class HistoryState(
    val loading: Boolean = true,
    val hasVehicle: Boolean = false,
    /** Items after filter and search. */
    val items: List<TimelineItem> = emptyList(),
    /** True when the vehicle has any entry at all, before filtering. */
    val hasAnyItems: Boolean = false,
    val filter: HistoryFilter = HistoryFilter.All,
    val query: String = "",
    /** Expense categories that appear in the log, for the filter chips. */
    val categories: List<ExpenseCategoryKey> = emptyList(),
    val hasIncome: Boolean = false,
)

/** AED that an item adds to spend; income counts negative. */
val TimelineItem.signedAed: Double
    get() = when (this) {
        is TimelineItem.Fill -> event.totalAed ?: event.unitPriceAed?.let { it * event.amount } ?: 0.0
        is TimelineItem.Cost -> if (expense.isIncome) -expense.amountAed else expense.amountAed
    }

internal fun TimelineItem.matches(filter: HistoryFilter): Boolean = when (filter) {
    HistoryFilter.All -> true
    HistoryFilter.Fuel -> this is TimelineItem.Fill
    HistoryFilter.Costs -> this is TimelineItem.Cost && !expense.isIncome
    HistoryFilter.Income -> this is TimelineItem.Cost && expense.isIncome
    is HistoryFilter.Category -> this is TimelineItem.Cost && expense.category == filter.key
}

internal fun TimelineItem.matches(query: String): Boolean {
    val q = query.trim()
    if (q.isEmpty()) return true
    val fields = when (this) {
        is TimelineItem.Fill -> listOfNotNull(event.stationName, event.note, event.grade.name)
        is TimelineItem.Cost -> listOfNotNull(expense.title, expense.customCategory, expense.note, expense.category.name)
    }
    return fields.any { it.contains(q, ignoreCase = true) }
}

class HistoryViewModel(private val container: AppContainer) : ViewModel() {
    private val filter = MutableStateFlow<HistoryFilter>(HistoryFilter.All)
    private val query = MutableStateFlow("")

    fun setFilter(f: HistoryFilter) {
        filter.value = f
    }

    fun setQuery(q: String) {
        query.value = q
    }

    val state: StateFlow<HistoryState> = combine(container.selectedVehicleData(), filter, query) { data, f, q ->
        if (data == null) {
            HistoryState(loading = false)
        } else {
            val fills = data.events.sortedBy { it.odometerKm }
            val fillItems = fills.mapIndexed { i, e ->
                val prev = fills.getOrNull(i - 1)?.takeIf { it.storeId == e.storeId }
                TimelineItem.Fill(e, prev?.let { e.odometerKm - it.odometerKm })
            }
            val all = (fillItems + data.expenses.map { TimelineItem.Cost(it) })
                .sortedByDescending { it.timestamp }
            HistoryState(
                loading = false,
                hasVehicle = true,
                items = all.filter { it.matches(f) && it.matches(q) },
                hasAnyItems = all.isNotEmpty(),
                filter = f,
                query = q,
                categories = data.expenses.filter { !it.isIncome }.map { it.category }.distinct().sortedBy { it.ordinal },
                hasIncome = data.expenses.any { it.isIncome },
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HistoryState())

    /** Soft-deletes the item; [undoDelete] restores it. */
    fun delete(item: TimelineItem) {
        viewModelScope.launch {
            when (item) {
                is TimelineItem.Fill -> container.events.delete(item.event.id)
                is TimelineItem.Cost -> container.expenses.delete(item.expense.id)
            }
        }
    }

    fun undoDelete(item: TimelineItem) {
        val now = Clock.System.now()
        viewModelScope.launch {
            when (item) {
                is TimelineItem.Fill -> container.events.upsert(item.event.copy(deletedAt = null, updatedAt = now))
                is TimelineItem.Cost -> container.expenses.upsert(item.expense.copy(deletedAt = null, updatedAt = now))
            }
        }
    }
}
