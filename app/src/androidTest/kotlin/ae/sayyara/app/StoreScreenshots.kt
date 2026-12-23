package ae.sayyara.app

import ae.sayyara.app.ui.settings.UiSettingsStore
import ae.sayyara.core.model.*
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StoreScreenshots {
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val device = UiDevice.getInstance(inst)
    private val ctx = inst.targetContext
    private val zone = TimeZone.of("Asia/Dubai")

    private fun sh(cmd: String) = device.executeShellCommand(cmd)
    private fun shot(name: String) { device.waitForIdle(); Thread.sleep(1500); sh("screencap -p /data/local/tmp/shots/$name.png") }
    private fun open(link: String?) {
        sh(if (link == null) "am start -W -n ae.sayyara.app/.MainActivity" else "am start -W -n ae.sayyara.app/.MainActivity -a android.intent.action.VIEW -d $link")
        Thread.sleep(2500)
    }
    private fun clearDialog() { device.findObject(By.text("Close app"))?.let { it.click(); Thread.sleep(2000) } }
    private fun tap(text: String) {
        clearDialog()
        val o = device.wait(Until.findObject(By.text(text)), 4000) ?: device.findObject(By.desc(text)) ?: error("not found: $text")
        o.click(); Thread.sleep(1200)
    }
    private fun attempt(name: String, block: () -> Unit) {
        clearDialog()
        try { block() } catch (t: Throwable) {
            android.util.Log.e("SHOTS", name, t)
            sh("screencap -p /data/local/tmp/shots/fail-$name.png")
            sh("am start -W --activity-clear-task -n ae.sayyara.app/.MainActivity"); Thread.sleep(3000)
        }
    }

    private fun seed() = runBlocking {
        val c = ctx.appContainer
        val now = Clock.System.now()
        val v = Vehicle(id = "v1", name = "Family SUV", year = 2023, plate = "A 12345", emirate = Emirate.DUBAI, updatedAt = now)
        c.vehicles.upsertVehicle(v, listOf(EnergyStore("s1", "v1", EnergyStoreKind.TANK, EnergyUnit.LITRE, 60.0, null, FuelGrade.SPECIAL_95)))
        c.vehicles.selectVehicle("v1")
        val places = listOf("Al Barsha", "Business Bay", "Al Quoz", "Dubai Marina")
        var odo = 41_230.0
        val n = 21
        for (i in 0 until n) {
            val at = now - ((n - 1 - i) * 8 + 2).days - (i % 5).hours
            val km = 430.0 + (i * 37 % 90)
            if (i > 0) odo += km
            val l = Math.round(km / (11.4 + (i * 13 % 11) / 10.0) * 100) / 100.0
            val d = at.toLocalDateTime(zone).date
            val p = c.fuelPrices.priceFor(YearMonth.of(d), FuelGrade.SPECIAL_95)!!.aedPerLitre
            c.events.upsert(EnergyEvent("e$i", "v1", "s1", at, odo, l, p, Math.round(l * p * 100) / 100.0,
                grade = FuelGrade.SPECIAL_95, stationName = places[i % 4], priceSource = PriceSource.OFFICIAL_MONTH, updatedAt = now))
        }
        suspend fun cost(id: String, ago: Int, cat: ExpenseCategoryKey, aed: Double, title: String? = null) =
            c.expenses.upsert(Expense(id, "v1", now - ago.days, category = cat, amountAed = aed, title = title, updatedAt = now))
        for (m in 0 until 6) {
            cost("sa$m", m * 30 + 5, ExpenseCategoryKey.SALIK, 100.0, "Salik top-up")
            cost("pa$m", m * 30 + 3, ExpenseCategoryKey.PARKING, 16.0 + m * 4, "Parking")
            cost("wa$m", m * 30 + 11, ExpenseCategoryKey.WASH, 45.0, "Car wash")
        }
        cost("ser", 47, ExpenseCategoryKey.SERVICE, 780.0, "40,000 km service")
        cost("ins", 160, ExpenseCategoryKey.INSURANCE, 1650.0, "Insurance renewal")
        cost("tyr", 98, ExpenseCategoryKey.TYRES, 1240.0, "Front tyres")
        val today = now.toLocalDateTime(zone).date
        suspend fun rem(id: String, k: ReminderKind, t: String, days: Int?, km: Double? = null, months: Int? = null) =
            c.reminders.upsert(Reminder(id, "v1", k, t, days?.let { today.plus(it, DateTimeUnit.DAY) }, km, repeatMonths = months))
        rem("r1", ReminderKind.INSURANCE, "Renew insurance", 24, months = 12)
        rem("r2", ReminderKind.MULKIYA, "Renew Mulkiya", 45, months = 12)
        rem("r3", ReminderKind.OIL, "Oil change", 60, odo + 3200)
        rem("r4", ReminderKind.TYRES, "Rotate tyres", 90)
    }

    private fun type(index: Int, text: String) { clearDialog(); device.findObjects(By.clazz("android.widget.EditText"))[index].text = text; Thread.sleep(700); hideKeyboard() }
    private fun hideKeyboard() { if (sh("dumpsys input_method").contains("mInputShown=true")) { device.pressBack(); Thread.sleep(800) } }
    private fun scrollTo(text: String) { hideKeyboard(); for (k in 0 until 8) { if (device.hasObject(By.textStartsWith(text))) return; device.swipe(540, 1500, 540, 800, 40); Thread.sleep(500) } }
    private fun tapStart(text: String) { scrollTo(text); (device.findObject(By.textStartsWith(text)) ?: error("not found: $text")).click() }

    @Test fun capture() {
        sh("mkdir -p /data/local/tmp/shots")
        open(null); Thread.sleep(3000)
        attempt("setup") {
            tap("English"); shot("10-consent"); tapStart("I agree"); Thread.sleep(500); tap("Continue")
            shot("11-setup"); type(0, "Family SUV"); shot("12-setup-named"); tapStart("Save"); Thread.sleep(2500); shot("13-home-empty")
        }
        attempt("firstfill") {
            tap("Add fill-up"); type(0, "180"); type(1, "41000"); shot("14-first-fill")
            tapStart("Save fill-up"); Thread.sleep(700); sh("screencap -p /data/local/tmp/shots/15-first-saved.png"); Thread.sleep(5000)
        }
        seed()
        inst.runOnMainSync { UiSettingsStore(ctx).update { it.copy(monthlyBudgetAed = 1200.0) } }
        Thread.sleep(2500)
        attempt("home") { shot("16-home") }
        attempt("cost") {
            tap("Salik"); Thread.sleep(800); type(0, "6.30"); shot("17-cost"); tapStart("Save expense"); Thread.sleep(700)
            sh("screencap -p /data/local/tmp/shots/18-cost-saved.png"); Thread.sleep(5000)
        }
        attempt("fill") {
            tap("Add fill-up"); type(0, "137"); shot("19-fill")
            tapStart("Save fill-up"); Thread.sleep(700); sh("screencap -p /data/local/tmp/shots/20-fill-saved.png"); Thread.sleep(5000)
        }
        attempt("backdate") {
            tap("Add fill-up"); type(0, "100"); scrollTo("Date"); 
            device.findObject(By.desc("Pick date")).click(); Thread.sleep(1500); shot("21-picker")
            device.findObject(By.descContains("Previous month"))?.click() ?: device.findObject(By.descContains("previous month"))?.click(); Thread.sleep(1200)
            (device.findObject(By.textContains("November 10")) ?: device.findObject(By.descContains("November 10")) ?: device.findObject(By.text("10")))?.click()
            Thread.sleep(700); tap("OK"); shot("22-backdated"); device.swipe(540, 700, 540, 1500, 40); shot("23-backdated-top")
            device.pressBack(); Thread.sleep(1200)
        }
        attempt("reminders") {
            tap("More"); tap("Reminders"); shot("24-reminders-off")
            tap("Add reminder"); type(0, "Car wash plan"); type(2, "60000")
            tapStart("Save"); Thread.sleep(2500); shot("25-permission")
            device.findObject(By.text("Allow"))?.click(); Thread.sleep(2500); shot("26-reminders-on"); device.pressBack(); Thread.sleep(800)
        }
        attempt("january") {
            sh("settings put global auto_time 0"); sh("su 0 date 010510002027.00"); Thread.sleep(1500)
            android.util.Log.i("SHOTS", "date " + sh("date"))
            sh("am start -W -n ae.sayyara.app/.MainActivity -a android.intent.action.VIEW -d sayyara://add-fill"); Thread.sleep(3000)
            type(0, "100"); shot("27-january-fill"); device.pressBack(); Thread.sleep(1200); shot("28-january-home")
        }
        attempt("arabic") {
            sh("cmd locale set-app-locales ae.sayyara.app --user 0 --locales ar"); Thread.sleep(3000)
            open("sayyara://dashboard"); Thread.sleep(3000); shot("29-home-ar"); open("sayyara://add-fill"); shot("30-fill-ar")
        }
    }
}
