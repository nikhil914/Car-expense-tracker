package ae.sayyara.core.insights

import ae.sayyara.core.consumption.MonthlyStat
import ae.sayyara.core.model.ExpenseCategoryKey
import ae.sayyara.core.model.YearMonth

/** Spend of one category over a period. [share] is 0..1 of total spend (income excluded). */
data class CategoryShare(val category: ExpenseCategoryKey, val aed: Double, val share: Double)

data class MonthValue(val month: YearMonth, val value: Double)

data class PeriodInsights(
    /** Lowest litres (or kWh) per 100 km among months with a valid economy figure. */
    val bestEconomy: MonthValue?,
    val worstEconomy: MonthValue?,
    /** Month with the highest total spend. */
    val priciestMonth: MonthValue?,
    val averageMonthlyAed: Double?,
    /** Relative change of total spend vs the previous period of equal length, e.g. 0.12 = +12%. */
    val changeVsPrevious: Double?,
)

enum class BudgetStatus { ON_TRACK, WATCH, OVER }

data class BudgetProjection(
    val budgetAed: Double,
    val spentAed: Double,
    /** Linear projection of month-end spend from the daily rate so far. */
    val projectedAed: Double,
    /** spent / budget, may exceed 1. */
    val fraction: Double,
    val remainingAed: Double,
    val status: BudgetStatus,
)

object Insights {

    /**
     * Spend per category across [months]. Fuel spend is reported as [ExpenseCategoryKey.FUEL];
     * income is left out so shares describe what the car cost. Sorted by amount, largest first.
     */
    fun categoryBreakdown(months: List<MonthlyStat>): List<CategoryShare> {
        val totals = mutableMapOf<ExpenseCategoryKey, Double>()
        for (m in months) {
            if (m.fuelAed > 0) totals[ExpenseCategoryKey.FUEL] = (totals[ExpenseCategoryKey.FUEL] ?: 0.0) + m.fuelAed
            for ((cat, aed) in m.expensesAed) {
                totals[cat] = (totals[cat] ?: 0.0) + aed
            }
        }
        val positive = totals.filterValues { it > 0.0 }
        val sum = positive.values.sum()
        if (sum <= 0.0) return emptyList()
        return positive.map { (cat, aed) -> CategoryShare(cat, aed, aed / sum) }
            .sortedWith(compareByDescending<CategoryShare> { it.aed }.thenBy { it.category.ordinal })
    }

    /**
     * Insights over [period] (ascending months). [previous] is the equal-length period just before it;
     * pass an empty list when unknown.
     */
    fun period(period: List<MonthlyStat>, previous: List<MonthlyStat> = emptyList()): PeriodInsights {
        val economy = period.mapNotNull { m -> m.per100km?.takeIf { it > 0 }?.let { MonthValue(m.month, it) } }
        val spending = period.filter { it.totalAed > 0 }
        val total = period.sumOf { it.totalAed }
        val prevTotal = previous.sumOf { it.totalAed }
        return PeriodInsights(
            bestEconomy = economy.takeIf { it.size >= 2 }?.minByOrNull { it.value },
            worstEconomy = economy.takeIf { it.size >= 2 }?.maxByOrNull { it.value },
            priciestMonth = spending.maxByOrNull { it.totalAed }?.let { MonthValue(it.month, it.totalAed) },
            averageMonthlyAed = if (period.isNotEmpty()) total / period.size else null,
            changeVsPrevious = if (previous.isNotEmpty() && prevTotal > 0) (total - prevTotal) / prevTotal else null,
        )
    }

    /**
     * Month-to-date budget check. [dayOfMonth] is 1-based; [daysInMonth] 28..31.
     * WATCH when the projection passes the budget but spend has not yet; OVER once spend has.
     */
    fun budget(budgetAed: Double, spentAed: Double, dayOfMonth: Int, daysInMonth: Int): BudgetProjection? {
        if (budgetAed <= 0.0 || daysInMonth <= 0) return null
        val day = dayOfMonth.coerceIn(1, daysInMonth)
        val spent = spentAed.coerceAtLeast(0.0)
        val projected = spent / day * daysInMonth
        val status = when {
            spent > budgetAed -> BudgetStatus.OVER
            projected > budgetAed -> BudgetStatus.WATCH
            else -> BudgetStatus.ON_TRACK
        }
        return BudgetProjection(
            budgetAed = budgetAed,
            spentAed = spent,
            projectedAed = projected,
            fraction = spent / budgetAed,
            remainingAed = budgetAed - spent,
            status = status,
        )
    }
}
