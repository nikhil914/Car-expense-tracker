package ae.sayyara.core.uae

import ae.sayyara.core.model.FuelGrade
import ae.sayyara.core.model.FuelPrice
import ae.sayyara.core.model.PriceStatus
import ae.sayyara.core.model.YearMonth

/**
 * Reads a public HTML table with one row per month ("January 2027") and one column per grade.
 *
 * Such pages are typed by hand, so a month is kept only when all four prices are there and the petrol
 * grades sit as far apart as they always do. That catches a wrong digit in one petrol price.
 * A wrong diesel price is caught only when it is outside the plausible range.
 */
object PriceTableParser {
    private val ROW = Regex("""<tr\b[^>]*>([\s\S]*?)</tr>""", RegexOption.IGNORE_CASE)
    private val CELL = Regex("""<t[hd]\b[^>]*>([\s\S]*?)</t[hd]>""", RegexOption.IGNORE_CASE)
    private val TAG = Regex("<[^>]*>")
    private val PRICE = Regex("""^\d{1,2}\.\d{2}(?!\d)""")
    private val MONTH = Regex("""^([A-Za-z]+) (\d{4})$""")
    private val MONTH_NAMES = listOf(
        "january", "february", "march", "april", "may", "june",
        "july", "august", "september", "october", "november", "december",
    )
    private val COLUMNS = mapOf(
        "super 98" to FuelGrade.SUPER_98,
        "special 95" to FuelGrade.SPECIAL_95,
        "e-plus 91" to FuelGrade.E_PLUS_91,
        "diesel" to FuelGrade.DIESEL,
    )

    fun parse(html: String, sourceUrl: String): List<FuelPrice> {
        var columns = emptyMap<FuelGrade, Int>()
        val out = LinkedHashMap<YearMonth, List<FuelPrice>>()
        for (row in ROW.findAll(html)) {
            val cells = CELL.findAll(row.groupValues[1]).map { it.groupValues[1].replace(TAG, "").trim() }.toList()
            val header = cells.withIndex().mapNotNull { (i, c) -> COLUMNS[c.lowercase()]?.let { it to i } }.toMap()
            if (header.isNotEmpty()) {
                columns = header
                continue
            }
            if (columns.size < COLUMNS.size) continue
            val month = cells.firstOrNull()?.let(::month) ?: continue
            val prices = columns.mapValues { (_, i) -> cells.getOrNull(i)?.let { PRICE.find(it)?.value?.toDouble() } }
            if (month !in out && looksRight(prices)) {
                out[month] = prices.map { (g, v) -> FuelPrice(month, g, v!!, PriceStatus.PROVISIONAL, sourceUrl) }
            }
        }
        return out.values.flatten()
    }

    private fun month(text: String): YearMonth? {
        val m = MONTH.find(text) ?: return null
        val index = MONTH_NAMES.indexOf(m.groupValues[1].lowercase())
        return if (index < 0) null else YearMonth(m.groupValues[2].toInt(), index + 1)
    }

    /** Every month since November 2025: Super 98 is 11-12 fils over Special 95, which is 7-8 fils over E-Plus 91. */
    private fun looksRight(p: Map<FuelGrade, Double?>): Boolean {
        if (p.values.any { it == null || !UaeFuelPrices.isPlausible(it) }) return false
        val s98 = p.getValue(FuelGrade.SUPER_98)!!
        val sp95 = p.getValue(FuelGrade.SPECIAL_95)!!
        val ep91 = p.getValue(FuelGrade.E_PLUS_91)!!
        return s98 - sp95 in 0.095..0.145 && sp95 - ep91 in 0.055..0.105
    }
}
