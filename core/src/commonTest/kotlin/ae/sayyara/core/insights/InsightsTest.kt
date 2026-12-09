package ae.sayyara.core.insights

import ae.sayyara.core.consumption.MonthlyStat
import ae.sayyara.core.consumption.assertNear
import ae.sayyara.core.model.ExpenseCategoryKey
import ae.sayyara.core.model.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class InsightsTest {
    private fun month(
        m: Int,
        fuelAed: Double = 0.0,
        expenses: Map<ExpenseCategoryKey, Double> = emptyMap(),
        per100km: Double? = null,
    ) = MonthlyStat(
        month = YearMonth(2026, m),
        km = 1000.0,
        fuelAmount = 0.0,
        fuelAed = fuelAed,
        expensesAed = expenses,
        totalAed = fuelAed + expenses.values.sum(),
        per100km = per100km,
        costPerKmAed = null,
    )

    @Test
    fun breakdownMergesFuelAndCategoriesAndDropsIncome() {
        val months = listOf(
            month(1, fuelAed = 300.0, expenses = mapOf(ExpenseCategoryKey.SALIK to 40.0)),
            month(2, fuelAed = 200.0, expenses = mapOf(ExpenseCategoryKey.SALIK to 60.0, ExpenseCategoryKey.OTHER to -50.0)),
        )
        val shares = Insights.categoryBreakdown(months)
        assertEquals(listOf(ExpenseCategoryKey.FUEL, ExpenseCategoryKey.SALIK), shares.map { it.category })
        assertNear(500.0, shares[0].aed)
        assertNear(500.0 / 600.0, shares[0].share)
        assertNear(1.0, shares.sumOf { it.share })
    }

    @Test
    fun breakdownEmptyWhenNoSpend() {
        assertTrue(Insights.categoryBreakdown(listOf(month(1))).isEmpty())
    }

    @Test
    fun periodInsightsPickExtremesAndChange() {
        val period = listOf(
            month(4, fuelAed = 400.0, per100km = 8.0),
            month(5, fuelAed = 600.0, per100km = 9.5),
            month(6, fuelAed = 500.0, per100km = 7.2),
        )
        val previous = listOf(month(1, fuelAed = 400.0), month(2, fuelAed = 400.0), month(3, fuelAed = 400.0))
        val i = Insights.period(period, previous)
        assertEquals(YearMonth(2026, 6), i.bestEconomy?.month)
        assertEquals(YearMonth(2026, 5), i.worstEconomy?.month)
        assertEquals(YearMonth(2026, 5), i.priciestMonth?.month)
        assertNear(500.0, i.averageMonthlyAed)
        assertNear(0.25, i.changeVsPrevious)
    }

    @Test
    fun periodInsightsNeedTwoEconomyMonthsAndPreviousSpend() {
        val i = Insights.period(listOf(month(1, fuelAed = 100.0, per100km = 8.0)))
        assertNull(i.bestEconomy)
        assertNull(i.changeVsPrevious)
    }

    @Test
    fun budgetStatuses() {
        val onTrack = Insights.budget(1000.0, 300.0, dayOfMonth = 15, daysInMonth = 30)!!
        assertEquals(BudgetStatus.ON_TRACK, onTrack.status)
        assertNear(600.0, onTrack.projectedAed)
        assertNear(700.0, onTrack.remainingAed)

        assertEquals(BudgetStatus.WATCH, Insights.budget(1000.0, 600.0, 15, 30)!!.status)
        val over = Insights.budget(1000.0, 1200.0, 20, 30)!!
        assertEquals(BudgetStatus.OVER, over.status)
        assertNear(-200.0, over.remainingAed)
        assertNear(1.2, over.fraction)
    }

    @Test
    fun budgetNullWithoutBudget() {
        assertNull(Insights.budget(0.0, 100.0, 1, 31))
    }
}
