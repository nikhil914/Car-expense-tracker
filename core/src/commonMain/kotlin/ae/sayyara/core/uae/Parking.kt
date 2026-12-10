package ae.sayyara.core.uae

import ae.sayyara.core.model.Emirate
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

data class SmsDraft(val number: String, val body: String)

/** Local-time window, ISO days (1 = Mon .. 7 = Sun), minutes [from, to). */
@Serializable
data class TimeWindow(val days: List<Int>, val fromMinute: Int, val toMinute: Int) {
    fun contains(isoDay: Int, minute: Int) = isoDay in days && minute >= fromMinute && minute < toMinute
}

/**
 * Public parking tariff for one zone class. Outside [chargeable] parking is free (0.0). Inside it,
 * [peakAed] applies during [peak], otherwise [offPeakAed].
 */
@Serializable
data class ParkingTariff(
    val emirate: Emirate,
    val zone: String,
    val peakAed: Double,
    val offPeakAed: Double,
    val chargeable: List<TimeWindow>,
    val peak: List<TimeWindow> = emptyList(),
    val maxHours: Int? = null,
    val smsSurchargeAed: Double = 0.0,
    val note: String? = null,
    /** Fixed ticket prices by whole hours (Sharjah sells 1/2/3/5 h tickets). Empty = hourly billing. */
    val tickets: Map<Int, Double> = emptyMap(),
)

@Serializable
data class ParkingTariffs(val version: Int = 1, val tariffs: List<ParkingTariff>) {
    fun toJson(): String = json.encodeToString(serializer(), this)
    companion object {
        private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        fun fromJson(s: String): ParkingTariffs = json.decodeFromString(serializer(), s)
    }
}

/**
 * UAE public parking: Dubai (Parkin/RTA), Abu Dhabi (Mawaqif), Sharjah. Figures checked 2026-12-10
 * against two or more published guides each; operator sites were not readable. Remote-configurable.
 * Public holidays, Ramadan hours and multistorey/Parkonic sites are not modelled.
 */
private val SHJ_TICKETS = mapOf(1 to 2.0, 2 to 5.0, 3 to 8.0, 5 to 12.0)

object Parking {
    private val MON_SAT = listOf(1, 2, 3, 4, 5, 6)
    private fun h(x: Int) = x * 60

    private val ALL_DAYS = listOf(1, 2, 3, 4, 5, 6, 7)
    private val SAT_THU = listOf(1, 2, 3, 4, 6, 7)

    // Dubai (Parkin variable tariff since 4 Apr 2025): paid 08-22 Mon-Sat, Sunday free; peak 08-10 and
    // 16-20. Rates include 5% VAT, applied from 1 Jun 2026. SMS to 7275 costs 30 fils.
    // Source: uaeinform.com Salik/Parkin guide (Nov 2026), citing Parkin and RTA.
    private val dxbHours = listOf(TimeWindow(MON_SAT, h(8), h(22)))
    private val dxbPeak = listOf(TimeWindow(MON_SAT, h(8), h(10)), TimeWindow(MON_SAT, h(16), h(20)))
    private const val DXB_SMS = 0.30

    val DEFAULT = ParkingTariffs(
        tariffs = listOf(
            // Premium spaces: 6.30 at peak; off-peak depends on the zone letter.
            ParkingTariff(Emirate.DUBAI, "AP", 6.30, 4.20, dxbHours, dxbPeak, smsSurchargeAed = DXB_SMS),
            ParkingTariff(Emirate.DUBAI, "BP", 6.30, 3.15, dxbHours, dxbPeak, smsSurchargeAed = DXB_SMS),
            ParkingTariff(Emirate.DUBAI, "CP", 6.30, 2.10, dxbHours, dxbPeak, smsSurchargeAed = DXB_SMS),
            ParkingTariff(Emirate.DUBAI, "DP", 6.30, 2.10, dxbHours, dxbPeak, smsSurchargeAed = DXB_SMS),
            // Zone unknown but premium: assume the dearest premium rates.
            ParkingTariff(Emirate.DUBAI, "PREMIUM", 6.30, 4.20, dxbHours, dxbPeak, smsSurchargeAed = DXB_SMS),
            ParkingTariff(Emirate.DUBAI, "A", 4.20, 4.20, dxbHours, dxbPeak, smsSurchargeAed = DXB_SMS),
            ParkingTariff(Emirate.DUBAI, "B", 4.20, 3.15, dxbHours, dxbPeak, smsSurchargeAed = DXB_SMS),
            ParkingTariff(Emirate.DUBAI, "C", 4.20, 2.10, dxbHours, dxbPeak, smsSurchargeAed = DXB_SMS),
            ParkingTariff(Emirate.DUBAI, "D", 4.20, 2.10, dxbHours, dxbPeak, smsSurchargeAed = DXB_SMS),
            // Event pricing near venues: AED 25/h before VAT; not reconfirmed for 2026.
            ParkingTariff(Emirate.DUBAI, "EVENT", 26.25, 26.25, dxbHours, smsSurchargeAed = DXB_SMS, note = "unverified"),
            // Abu Dhabi Mawaqif: standard AED 2/h (AED 15 per 24 h), premium AED 3/h (max 4 h);
            // paid 08-24, free Sundays and public holidays.
            ParkingTariff(Emirate.ABU_DHABI, "STANDARD", 2.0, 2.0, listOf(TimeWindow(MON_SAT, h(8), h(24))), note = "AED 15 per 24h"),
            ParkingTariff(Emirate.ABU_DHABI, "PREMIUM", 3.0, 3.0, listOf(TimeWindow(MON_SAT, h(8), h(24))), maxHours = 4),
            // Sharjah: tickets 1 h AED 2, 2 h 5, 3 h 8, 5 h 12, plus 38 fils per SMS. Paid 08-24 since
            // Jul 2026; standard (yellow sign) zones free on Fridays, 7-day (blue sign) zones paid daily.
            ParkingTariff(
                Emirate.SHARJAH, "STANDARD", 2.0, 2.0, listOf(TimeWindow(SAT_THU, h(8), h(24))),
                smsSurchargeAed = 0.38, tickets = SHJ_TICKETS,
            ),
            ParkingTariff(
                Emirate.SHARJAH, "BLUE", 2.0, 2.0, listOf(TimeWindow(ALL_DAYS, h(8), h(24))),
                smsSurchargeAed = 0.38, tickets = SHJ_TICKETS,
            ),
        ),
    )

    var tariffs: ParkingTariffs = DEFAULT

    private fun zoneKey(emirate: Emirate, zone: String): String {
        val z = zone.trim().uppercase()
        return when (emirate) {
            Emirate.DUBAI -> when {
                z == "P" || z == "PREMIUM" -> "PREMIUM"
                // Premium codes end in "P" after the zone letter, e.g. "365AP".
                z == "EVENT" || z == "E" -> "EVENT"
                // Parkin zone codes look like "365C": numeric area + zone letter.
                else -> z.trimStart { it.isDigit() }.ifEmpty { z }
            }
            else -> when (z) { "P" -> "PREMIUM"; "S", "" -> "STANDARD"; "7DAY", "7-DAY" -> "BLUE"; else -> z }
        }
    }

    fun tariff(emirate: Emirate, zone: String, table: ParkingTariffs = tariffs): ParkingTariff? {
        val key = zoneKey(emirate, zone)
        return table.tariffs.firstOrNull { it.emirate == emirate && it.zone.equals(key, ignoreCase = true) }
    }

    /** AED per hour at [at] (Asia/Dubai local time); 0.0 when free at that time; null for unknown emirate/zone. */
    fun hourlyRate(emirate: Emirate, zone: String, at: Instant): Double? = hourlyRate(emirate, zone, at, tariffs)

    fun hourlyRate(emirate: Emirate, zone: String, at: Instant, table: ParkingTariffs, tz: TimeZone = UAE_ZONE): Double? {
        val t = tariff(emirate, zone, table) ?: return null
        val local = at.toLocalDateTime(tz)
        val day = local.dayOfWeek.isoDayNumber
        val minute = local.hour * 60 + local.minute
        if (t.chargeable.none { it.contains(day, minute) }) return 0.0
        return if (t.peak.any { it.contains(day, minute) }) t.peakAed else t.offPeakAed
    }

    /**
     * Estimated cost of parking [hours] from [start], billed hour by hour at each hour's rate
     * (a trailing fraction is billed as a full hour, as SMS parking is sold in whole hours).
     * Includes the per-SMS surcharge once. Null when the zone is unknown.
     */
    fun cost(emirate: Emirate, zone: String, start: Instant, hours: Double, table: ParkingTariffs = tariffs): Double? {
        val t = tariff(emirate, zone, table) ?: return null
        if (hours <= 0.0) return 0.0
        val whole = kotlin.math.ceil(hours - 1e-9).toInt()
        if (t.tickets.isNotEmpty()) {
            if (hourlyRate(emirate, zone, start, table) == 0.0) return 0.0
            val ticket = t.tickets.entries.filter { it.key >= whole }.minByOrNull { it.key }?.value
                ?: return null
            return kotlin.math.round((ticket + t.smsSurchargeAed) * 100) / 100.0
        }
        var sum = 0.0
        for (i in 0 until whole) {
            sum += hourlyRate(emirate, zone, start + i.hours, table) ?: 0.0
        }
        if (sum > 0.0) sum += t.smsSurchargeAed
        return kotlin.math.round(sum * 100) / 100.0
    }

    /**
     * SMS parking draft. [plateEmirate] is where the car is registered; it defaults to [emirate].
     * - Dubai, 7275: "<plate> <zone> <hours>", e.g. "A12345 365C 2".
     * - Abu Dhabi, 3009: "<emirate+category> <number> <S|P> <hours>", e.g. "AUH5 12345 S 2".
     * - Sharjah, 5566: "<emirate> <number> <hours>", e.g. "SHJ 12345 2". No zone code.
     * Formats per uaeinform.com, propertywiki.ai, bayut.com and travelblogdubai.com (2026).
     */
    fun smsDraft(emirate: Emirate, plate: String, zone: String, hours: Int, plateEmirate: Emirate = emirate): SmsDraft {
        require(hours >= 1) { "hours must be >= 1" }
        val tokens = plate.trim().uppercase().split(Regex("""\s+""")).filter { it.isNotEmpty() }
        require(tokens.isNotEmpty()) { "plate required" }
        val z = zone.trim().uppercase()
        return when (emirate) {
            Emirate.DUBAI -> {
                require(z.isNotEmpty()) { "zone required" }
                SmsDraft("7275", "${tokens.joinToString("")} $z $hours")
            }
            Emirate.ABU_DHABI -> {
                val category = if (tokens.size > 1) tokens.dropLast(1).joinToString("") else ""
                val type = if (zoneKey(emirate, z) == "PREMIUM") "P" else "S"
                SmsDraft("3009", "${plateEmirate.smsCode()}$category ${tokens.last()} $type $hours")
            }
            Emirate.SHARJAH -> SmsDraft("5566", "${plateEmirate.smsCode()} ${tokens.last()} $hours")
            else -> throw IllegalArgumentException("SMS parking not supported for $emirate")
        }
    }

    private fun Emirate.smsCode(): String = when (this) {
        Emirate.DUBAI -> "DXB"
        Emirate.ABU_DHABI -> "AUH"
        Emirate.SHARJAH -> "SHJ"
        Emirate.AJMAN -> "AJM"
        Emirate.UMM_AL_QUWAIN -> "UAQ"
        Emirate.RAS_AL_KHAIMAH -> "RAK"
        Emirate.FUJAIRAH -> "FUJ"
    }

    /** `sms:` URI for an intent, e.g. "sms:7275?body=A12345%20365C%202". */
    fun smsUri(draft: SmsDraft): String = "sms:${draft.number}?body=" + draft.body.replace(" ", "%20")
}
