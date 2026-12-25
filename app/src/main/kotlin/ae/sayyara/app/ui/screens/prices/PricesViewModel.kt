package ae.sayyara.app.ui.screens.prices

import ae.sayyara.app.data.FuelPriceRepository
import ae.sayyara.app.data.PriceRefresh
import ae.sayyara.app.platform.WorkScheduler
import ae.sayyara.app.ui.format.parseDecimal
import ae.sayyara.app.ui.format.toInputText
import ae.sayyara.core.model.FuelGrade
import ae.sayyara.core.model.FuelPrice
import ae.sayyara.core.model.YearMonth
import ae.sayyara.core.uae.UaeFuelPrices
import ae.sayyara.core.uae.isManual
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

val PRICED_GRADES = listOf(FuelGrade.SUPER_98, FuelGrade.SPECIAL_95, FuelGrade.E_PLUS_91, FuelGrade.DIESEL)

data class GradePriceRow(
    val grade: FuelGrade,
    val text: String,
    /** Price stored for the chosen month, official or typed. */
    val stored: FuelPrice? = null,
    /** Latest earlier price, shown while [stored] is missing. */
    val lastKnown: FuelPrice? = null,
) {
    val value: Double? get() = parseDecimal(text)
    val invalid: Boolean get() = text.isNotBlank() && value?.let(UaeFuelPrices::isPlausible) != true
    val changed: Boolean get() = text.isNotBlank() && value != stored?.aedPerLitre
}

data class PricesUiState(
    val months: List<YearMonth>,
    val month: YearMonth,
    val rows: List<GradePriceRow> = emptyList(),
    val checking: Boolean = false,
    /** Result of the last check; null before the first one. */
    val lastCheck: PriceRefresh? = null,
) {
    val hasManual: Boolean get() = rows.any { it.stored?.isManual == true }
    val missing: Boolean get() = rows.any { it.stored == null }
    val canSave: Boolean get() = rows.any { it.changed } && rows.none { it.invalid }
}

interface PricesActions {
    fun check()
    fun selectMonth(month: YearMonth)
    fun onPrice(grade: FuelGrade, text: String)
    fun save()
    fun useOfficial()
}

class PricesViewModel(private val prices: FuelPriceRepository) : ViewModel(), PricesActions {

    private data class Form(
        val month: YearMonth,
        val edits: Map<Pair<YearMonth, FuelGrade>, String> = emptyMap(),
        val checking: Boolean = false,
        val lastCheck: PriceRefresh? = null,
    )

    private val thisMonth = YearMonth.of(WorkScheduler.todayInUae())
    private val months = listOf(thisMonth, thisMonth.next())
    private val form = MutableStateFlow(Form(thisMonth))

    val state: StateFlow<PricesUiState> = combine(prices.observeAll(), form, ::build)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PricesUiState(months, thisMonth))

    init {
        check()
    }

    override fun check() {
        if (form.value.checking) return
        form.update { it.copy(checking = true) }
        viewModelScope.launch {
            val result = prices.refresh()
            form.update { it.copy(checking = false, lastCheck = result) }
        }
    }

    override fun selectMonth(month: YearMonth) = form.update { it.copy(month = month) }

    override fun onPrice(grade: FuelGrade, text: String) =
        form.update { it.copy(edits = it.edits + ((it.month to grade) to text)) }

    override fun save() {
        val s = state.value
        if (!s.canSave) return
        val typed = s.rows.filter { it.changed }.mapNotNull { r -> r.value?.let { r.grade to it } }.toMap()
        viewModelScope.launch {
            prices.saveManual(s.month, typed)
            dropEdits(s.month)
        }
    }

    override fun useOfficial() {
        val month = state.value.month
        viewModelScope.launch {
            prices.clearManual(month, PRICED_GRADES.toSet())
            dropEdits(month)
            check()
        }
    }

    private fun dropEdits(month: YearMonth) =
        form.update { f -> f.copy(edits = f.edits.filterKeys { it.first != month }) }

    private fun build(all: List<FuelPrice>, form: Form): PricesUiState {
        val rows = PRICED_GRADES.map { grade ->
            val known = all.filter { it.grade == grade && it.month <= form.month }
            val stored = known.firstOrNull { it.month == form.month }
            GradePriceRow(
                grade = grade,
                text = form.edits[form.month to grade] ?: stored?.aedPerLitre?.toInputText(2).orEmpty(),
                stored = stored,
                lastKnown = known.filter { it.month < form.month }.maxByOrNull { it.month },
            )
        }
        return PricesUiState(months, form.month, rows, form.checking, form.lastCheck)
    }
}
