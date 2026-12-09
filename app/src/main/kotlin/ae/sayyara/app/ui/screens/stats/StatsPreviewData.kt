package ae.sayyara.app.ui.screens.stats

import ae.sayyara.app.ui.settings.UiSettings
import ae.sayyara.core.consumption.EconomyUnit
import ae.sayyara.core.consumption.MonthlyStat
import ae.sayyara.core.insights.Insights
import ae.sayyara.core.model.EnergyStoreKind
import ae.sayyara.core.model.ExpenseCategoryKey
import ae.sayyara.core.model.FuelGrade
import ae.sayyara.core.model.YearMonth
import kotlinx.datetime.LocalDate

/** Realistic UAE sample data for Stats previews (Special 95, Jun to Nov 2026). */
object StatsPreviewData {
    private val months = (6..11).map { YearMonth(2026, it) }
    private val officialSp95 = listOf(3.28, 3.28, 3.49, 3.69, 4.28, 4.04)

    fun state(): StatsState {
        val monthly = months.mapIndexed { i, m ->
            val km = listOf(1420.0, 1310.0, 1580.0, 1490.0, 1365.0, 1230.0)[i]
            val fuel = km / 11.0 * officialSp95[i]
            val exp = mapOf(
                ExpenseCategoryKey.SALIK to listOf(84.0, 96.0, 112.0, 104.0, 120.0, 126.0)[i],
                ExpenseCategoryKey.PARKING to listOf(60.0, 48.0, 72.0, 84.0, 90.0, 96.0)[i],
                ExpenseCategoryKey.SERVICE to if (i == 2) 450.0 else 0.0,
                ExpenseCategoryKey.DARB to 32.0,
            )
            val total = fuel + exp.values.sum()
            MonthlyStat(m, km, km / 11.0, fuel, exp, total, 100 / 11.0, total / km)
        }
        val consumption = listOf(10.4, 11.1, 10.8, 11.6, 10.9, 11.4, 11.2, 10.7).mapIndexed { i, kmPerL ->
            XY(LocalDate(2026, 6, 5).toEpochDays().toDouble() + i * 21, 100 / kmPerL)
        }
        val totalAed = monthly.sumOf { it.totalAed }
        val totalKm = monthly.sumOf { it.km }
        return StatsState(
            loading = false,
            hasVehicle = true,
            period = StatsPeriod.M6,
            settings = UiSettings(economyUnit = EconomyUnit.KM_PER_L),
            storeKind = EnergyStoreKind.TANK,
            grade = FuelGrade.SPECIAL_95,
            consumption = consumption,
            months = monthly,
            costPerKm = monthly.map { XY(monthIndex(it.month), it.costPerKmAed ?: 0.0) },
            officialPrices = months.mapIndexed { i, m -> XY(monthIndex(m), officialSp95[i]) },
            userPrices = months.mapIndexed { i, m -> XY(monthIndex(m) + 0.4, officialSp95[i]) },
            totalAed = totalAed,
            totalKm = totalKm,
            averagePer100km = 100 / 11.1,
            costPerKmAed = totalAed / totalKm,
            breakdown = Insights.categoryBreakdown(monthly),
            insights = Insights.period(monthly.map { it.copy(per100km = 100 / (10.5 + it.month.month % 3)) }, monthly.map { it.copy(totalAed = it.totalAed * 0.9) }),
            vehicleName = "Patrol",
            plate = "D 48213",
        )
    }
}
