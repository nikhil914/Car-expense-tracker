package ae.sayyara.app.data

import ae.sayyara.app.data.db.FuelPriceDao
import ae.sayyara.app.data.db.toEntity
import ae.sayyara.app.data.db.toModel
import ae.sayyara.app.platform.WorkScheduler
import ae.sayyara.core.model.FuelGrade
import ae.sayyara.core.model.FuelPrice
import ae.sayyara.core.model.YearMonth
import ae.sayyara.core.uae.PriceTableParser
import ae.sayyara.core.uae.UaeFuelPrices
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Remote configuration for the published UAE price feed. */
object PriceFeedConfig {
    /**
     * JSON feed in the format of [UaeFuelPrices.toJson], served from `data/fuel-prices.json` on the
     * main branch. When empty, prices come only from the bundled table and nothing is scheduled.
     */
    const val PRICE_FEED_URL = "https://raw.githubusercontent.com/nikhil914/Car-expense-tracker/main/data/fuel-prices.json"

    /** Public page with a monthly price table, read only while a wanted month is missing from the feed. */
    const val PRICE_TABLE_URL = "https://fares.net/prkn/fuel/?lang=en"

    val enabled: Boolean get() = PRICE_FEED_URL.isNotEmpty()

    const val CONNECT_TIMEOUT_MS = 10_000
    const val READ_TIMEOUT_MS = 15_000
    const val MAX_BYTES = 1_000_000
}

/** Result of one feed pull. [newMonth] is set when the feed brought a month later than any we had. */
data class PriceRefreshOutcome(val received: Int, val written: Int, val newMonth: YearMonth?)

class RoomFuelPriceRepository(
    private val dao: FuelPriceDao,
    private val feedUrl: String = PriceFeedConfig.PRICE_FEED_URL,
    private val tableUrl: String = PriceFeedConfig.PRICE_TABLE_URL,
    private val clock: NowProvider = SystemNow,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : FuelPriceRepository {

    private val seedLock = Mutex()
    @Volatile private var seeded = false

    /**
     * Writes the bundled seed. Runs once per process: on first run it fills the table, and after an app
     * update it adds new months and confirms prices that an older seed only had as provisional.
     */
    suspend fun ensureSeeded() {
        if (seeded) return
        seedLock.withLock {
            if (seeded) return
            writeSeed(UaeFuelPrices.seed)
            seeded = true
        }
    }

    private suspend fun writeSeed(seed: List<FuelPrice>) {
        val stored = dao.dumpAll().filter { it.deletedAt == null }.map { it.toModel() }.associateBy { it.month to it.grade }
        val toWrite = seed.filter { UaeFuelPrices.seedReplaces(stored[it.month to it.grade], it) }
        if (toWrite.isEmpty()) return
        val now = clock.now().toEpochMilliseconds()
        dao.upsertAll(toWrite.map { it.toEntity(now) })
    }

    override suspend fun saveManual(month: YearMonth, prices: Map<FuelGrade, Double>) {
        ensureSeeded()
        val now = clock.now().toEpochMilliseconds()
        dao.upsertAll(prices.map { (grade, aed) -> UaeFuelPrices.manual(month, grade, aed).toEntity(now) })
    }

    override suspend fun clearManual(month: YearMonth, grades: Set<FuelGrade>) {
        dao.deleteFromSource(month.toString(), grades.map { it.name }, UaeFuelPrices.MANUAL_SOURCE)
        writeSeed(UaeFuelPrices.seed.filter { it.month == month })
    }

    override fun observeAll(): Flow<List<FuelPrice>> =
        dao.observeActive().onStart { ensureSeeded() }.map { list -> list.map { it.toModel() } }

    override suspend fun priceFor(month: YearMonth, grade: FuelGrade): FuelPrice? {
        ensureSeeded()
        return dao.get(month.toString(), grade.name)?.toModel()
    }

    override suspend fun latest(grade: FuelGrade): FuelPrice? {
        ensureSeeded()
        return dao.latest(grade.name)?.toModel()
    }

    suspend fun latestMonth(): YearMonth? {
        ensureSeeded()
        return dao.maxMonth()?.let(YearMonth::parse)
    }

    override suspend fun refresh(): PriceRefresh =
        try {
            if (refreshDetailed().written > 0) PriceRefresh.UPDATED else PriceRefresh.UP_TO_DATE
        } catch (e: IOException) {
            PriceRefresh.FAILED
        } catch (e: IllegalArgumentException) { // malformed JSON from the feed
            PriceRefresh.FAILED
        }

    /**
     * Reads the feed, then the public price table if this month (or next month, around the
     * announcement) is still missing. Throws [IOException] when nothing new came in and a source
     * could not be read, so workers can retry.
     */
    suspend fun refreshDetailed(): PriceRefreshOutcome = withContext(io) {
        ensureSeeded()
        if (feedUrl.isEmpty()) return@withContext PriceRefreshOutcome(received = 0, written = 0, newMonth = null)
        val before = dao.maxMonth()?.let(YearMonth::parse)
        var failure: Exception? = null
        suspend fun read(source: suspend () -> List<FuelPrice>): List<FuelPrice> = try {
            source()
        } catch (e: IOException) {
            failure = e
            emptyList()
        } catch (e: IllegalArgumentException) { // malformed JSON from the feed
            failure = e
            emptyList()
        }

        val feed = read { UaeFuelPrices.fromJson(fetch(feedUrl)) }
        val inFeed = feed.map { it.month }.toSet()
        val missing = wantedMonths().filter { m -> m !in inFeed && TABLE_GRADES.any { dao.get(m.toString(), it.name) == null } }
        val table = if (missing.isEmpty()) emptyList()
        else read { PriceTableParser.parse(fetch(tableUrl), tableUrl).filter { it.month in missing } }
        val remote = feed + table
        val now = clock.now().toEpochMilliseconds()
        val toWrite = remote.filter { p -> UaeFuelPrices.feedReplaces(dao.get(p.month.toString(), p.grade.name)?.toModel(), p) }
        if (toWrite.isNotEmpty()) dao.upsertAll(toWrite.map { it.toEntity(now) })
        failure?.let { if (toWrite.isEmpty()) throw IOException("Price refresh failed", it) }
        val after = dao.maxMonth()?.let(YearMonth::parse)
        PriceRefreshOutcome(
            received = remote.size,
            written = toWrite.size,
            newMonth = after?.takeIf { before == null || it > before },
        )
    }

    /** This month, plus next month while its announcement is due. */
    private fun wantedMonths(): List<YearMonth> {
        val today = WorkScheduler.todayInUae()
        val current = YearMonth.of(today)
        return if (WorkScheduler.inPriceWindow(today)) listOf(current, WorkScheduler.targetMonth(today)).distinct() else listOf(current)
    }

    private fun fetch(url: String): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "GET"
            conn.connectTimeout = PriceFeedConfig.CONNECT_TIMEOUT_MS
            conn.readTimeout = PriceFeedConfig.READ_TIMEOUT_MS
            conn.setRequestProperty("Accept", "application/json, text/html")
            conn.setRequestProperty("User-Agent", "Sayyara-Android")
            conn.useCaches = false
            val code = conn.responseCode
            if (code != HttpURLConnection.HTTP_OK) throw IOException("Price feed HTTP $code")
            return conn.inputStream.use { input ->
                val bytes = input.readNBytesCompat(PriceFeedConfig.MAX_BYTES)
                String(bytes, Charsets.UTF_8)
            }
        } finally {
            conn.disconnect()
        }
    }
}

private val TABLE_GRADES = listOf(FuelGrade.SUPER_98, FuelGrade.SPECIAL_95, FuelGrade.E_PLUS_91, FuelGrade.DIESEL)

/** Reads at most [limit] bytes; throws if the stream is larger (InputStream.readNBytes is API 33+). */
internal fun java.io.InputStream.readNBytesCompat(limit: Int): ByteArray {
    val out = java.io.ByteArrayOutputStream()
    val buf = ByteArray(8192)
    var total = 0
    while (true) {
        val n = read(buf)
        if (n < 0) break
        total += n
        if (total > limit) throw IOException("Response larger than $limit bytes")
        out.write(buf, 0, n)
    }
    return out.toByteArray()
}
