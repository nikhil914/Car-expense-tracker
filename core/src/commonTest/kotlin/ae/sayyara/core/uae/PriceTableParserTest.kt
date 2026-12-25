package ae.sayyara.core.uae

import ae.sayyara.core.model.FuelGrade
import ae.sayyara.core.model.PriceStatus
import ae.sayyara.core.model.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PriceTableParserTest {
    private val url = "https://example.com/fuel"

    private fun table(vararg rows: String) = """
        <table id="priceTable"><thead><tr>
          <th scope="col">Month</th><th scope="col">Special 95</th><th scope="col">Super 98</th>
          <th scope="col">E-Plus 91</th><th scope="col">Diesel</th>
        </tr></thead><tbody>${rows.joinToString("")}</tbody></table>
    """

    private fun row(month: String, vararg cells: String) =
        "<tr>\n<td class=\"month\">$month</td>${cells.joinToString("") { "\n<td class=\"num\">$it</td>" }}\n</tr>"

    @Test
    fun readsRowsByColumnHeader() {
        val p = PriceTableParser.parse(
            table(
                row("December 2026", "3.16", "3.28", "3.09", "4.24"),
                row("October 2026", "4.28<span class=\"peak\">highest</span>", "4.40", "4.21", "4.80"),
            ),
            url,
        )
        assertEquals(8, p.size)
        val dec = p.filter { it.month == YearMonth(2026, 12) }.associate { it.grade to it.aedPerLitre }
        assertEquals(
            mapOf(FuelGrade.SPECIAL_95 to 3.16, FuelGrade.SUPER_98 to 3.28, FuelGrade.E_PLUS_91 to 3.09, FuelGrade.DIESEL to 4.24),
            dec,
        )
        assertTrue(p.all { it.status == PriceStatus.PROVISIONAL && it.sourceUrl == url })
    }

    @Test
    fun skipsMonthsWithAWrongOrMissingPrice() {
        val p = PriceTableParser.parse(
            table(
                row("August 2026", "3.49", "3.69", "3.41", "3.80"), // Super 98 was 3.60
                row("July 2026", "3.29", "3.40", "", "3.60"),
                row("June 2026", "3.83", "3.95", "3.76", "4.33"),
            ),
            url,
        )
        assertEquals(setOf(YearMonth(2026, 6)), p.map { it.month }.toSet())
    }

    @Test
    fun acceptsEveryBundledMonth() {
        val names = listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")
        fun two(v: Double) = "${v.toString().substringBefore('.')}.${v.toString().substringAfter('.').padEnd(2, '0')}"
        val rows = UaeFuelPrices.seed.groupBy { it.month }.map { (m, prices) ->
            val by = prices.associate { it.grade to two(it.aedPerLitre) }
            row("${names[m.month - 1]} ${m.year}", by.getValue(FuelGrade.SPECIAL_95), by.getValue(FuelGrade.SUPER_98), by.getValue(FuelGrade.E_PLUS_91), by.getValue(FuelGrade.DIESEL))
        }
        assertEquals(UaeFuelPrices.seed.size, PriceTableParser.parse(table(*rows.toTypedArray()), url).size)
    }

    @Test
    fun otherPagesGiveNothing() {
        assertTrue(PriceTableParser.parse("<html><title>Just a moment...</title></html>", url).isEmpty())
    }
}
