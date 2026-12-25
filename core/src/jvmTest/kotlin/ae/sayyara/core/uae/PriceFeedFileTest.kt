package ae.sayyara.core.uae

import ae.sayyara.core.model.FuelGrade
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Checks the feed that installed apps download, so a typo in a monthly update fails the build. */
class PriceFeedFileTest {
    private val feed = UaeFuelPrices.fromJson(File("../data/fuel-prices.json").readText())

    @Test
    fun everyMonthHasFourOrderedPrices() {
        val months = feed.groupBy { it.month }.toSortedMap()
        months.forEach { (month, prices) ->
            assertEquals(4, prices.size, "$month")
            val byGrade = prices.associate { it.grade to it.aedPerLitre }
            assertTrue(byGrade.getValue(FuelGrade.SUPER_98) > byGrade.getValue(FuelGrade.SPECIAL_95), "$month")
            assertTrue(byGrade.getValue(FuelGrade.SPECIAL_95) > byGrade.getValue(FuelGrade.E_PLUS_91), "$month")
            assertTrue(FuelGrade.DIESEL in byGrade, "$month")
        }
        months.keys.zipWithNext().forEach { (a, b) -> assertEquals(a.next(), b, "gap after $a") }
    }

    @Test
    fun feedAgreesWithTheBundledPrices() {
        val published = feed.associate { (it.month to it.grade) to it.aedPerLitre }
        UaeFuelPrices.seed.forEach { assertEquals(it.aedPerLitre, published[it.month to it.grade], "${it.month} ${it.grade}") }
    }
}
