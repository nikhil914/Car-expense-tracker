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
        sh(if (link == null) "am start -W -n ae.redbrickdev.sayyara/ae.sayyara.app.MainActivity" else "am start -W -n ae.redbrickdev.sayyara/ae.sayyara.app.MainActivity -a android.intent.action.VIEW -d $link")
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
            sh("am start -W --activity-clear-task -n ae.redbrickdev.sayyara/ae.sayyara.app.MainActivity"); Thread.sleep(3000)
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

    private fun demo() {
        val demo = "am broadcast -a com.android.systemui.demo -e command"
        listOf("enter", "clock -e hhmm 0930", "battery -e level 100 -e plugged false", "network -e wifi show -e level 4 -e fully true",
            "network -e mobile hide", "notifications -e visible false").forEach { sh("$demo $it"); Thread.sleep(400) }
    }
    private fun swipeUp() { val w = device.displayWidth; val h = device.displayHeight; device.swipe(w / 2, h * 3 / 4, w / 2, h * 3 / 10, 40); Thread.sleep(700) }
    private fun back() { hideKeyboard(); device.pressBack(); Thread.sleep(1200) }
    private fun note(s: String) { android.util.Log.i("SHOTS", s) }
    private fun edits() = device.findObjects(By.clazz("android.widget.EditText"))
    private fun fields() = edits().map { it.text }
    private fun trip(shot: String, wait: Long) {
        open("sayyara://route"); Thread.sleep(5000); swipeUp()
        listOf("25.19720", "55.27440", "24.48700", "54.35600").forEachIndexed { i, t -> edits()[i].text = t; Thread.sleep(400) }
        hideKeyboard()
        for (k in 0 until 8) { if (device.hasObject(By.text("Estimate cost"))) break; swipeUp() }
        tap("Estimate cost"); Thread.sleep(wait); shot(shot); back()
    }

    @Test fun store() {
        sh("mkdir -p /data/local/tmp/shots")
        seed()
        inst.runOnMainSync { UiSettingsStore(ctx).update { it.copy(onboardingDone = true, consentAccepted = true, monthlyBudgetAed = 1200.0) } }
        open(null); Thread.sleep(3000); demo()
        attempt("home") { device.wait(Until.hasObject(By.text("Stats")), 20000); Thread.sleep(3000); shot("s-home"); swipeUp(); shot("s-home-b") }
        attempt("history") { tap("History"); shot("s-history") }
        attempt("stats") { tap("Stats"); shot("s-stats"); swipeUp(); shot("s-stats-b") }
        attempt("reminders") { sh("pm grant ae.redbrickdev.sayyara android.permission.POST_NOTIFICATIONS"); tap("More"); shot("s-more"); tap("Reminders"); shot("s-reminders"); back() }
        attempt("about") { swipeUp(); tap("About"); shot("s-about"); back() }
        attempt("fill") { open("sayyara://add-fill"); type(0, "180"); type(1, "51420"); shot("s-fill"); back() }
        attempt("expense") { open("sayyara://expenses/add?category=PARKING"); type(0, "15"); shot("s-expense"); back() }
        attempt("arabic") {
            sh("cmd locale set-app-locales ae.redbrickdev.sayyara --user 0 --locales ar"); Thread.sleep(3000)
            open("sayyara://dashboard"); Thread.sleep(3000); shot("s-home-ar"); open("sayyara://add-fill"); type(0, "150"); shot("s-fill-ar"); back()
        }
        sh("cmd locale set-app-locales ae.redbrickdev.sayyara --user 0 --locales en"); Thread.sleep(3000)
        attempt("saved") {
            device.executeShellCommand("cmd uimode night no")
            open("sayyara://dashboard"); open("sayyara://add-fill"); type(0, "180"); type(1, "51440"); tapStart("Save fill-up"); Thread.sleep(700)
            sh("screencap -p /data/local/tmp/shots/s-saved.png"); Thread.sleep(6000)
        }
    }

    @Test fun checks() {
        sh("mkdir -p /data/local/tmp/shots")
        attempt("rotation") {
            open("sayyara://dashboard"); open("sayyara://add-fill"); type(0, "123")
            note("rotate before " + fields())
            device.setOrientationLeft(); Thread.sleep(3000); note("rotate landscape " + fields()); shot("c-fill-landscape")
            device.setOrientationNatural(); Thread.sleep(3000); note("rotate back " + fields()); shot("c-fill-rotated-back"); back()
            device.setOrientationLeft(); Thread.sleep(2500); shot("c-home-landscape"); device.setOrientationNatural(); Thread.sleep(2500)
        }
        device.setOrientationNatural()
        attempt("back") {
            sh("am start -W --activity-clear-task -n ae.redbrickdev.sayyara/ae.sayyara.app.MainActivity"); Thread.sleep(3000); tap("Stats"); device.pressBack(); Thread.sleep(1500)
            note("back from Stats: home=" + (device.hasObject(By.text("Add fill-up")) || device.hasObject(By.desc("Add fill-up")) || device.hasObject(By.text("ADD A COST"))) + " pkg=" + device.currentPackageName)
            tap("More"); tap("Reminders"); device.pressBack(); Thread.sleep(1200); note("back from Reminders: more=" + device.hasObject(By.text("Backup and restore")))
            device.pressBack(); Thread.sleep(1200); note("back from More: home=" + (device.hasObject(By.text("Add fill-up")) || device.hasObject(By.desc("Add fill-up")) || device.hasObject(By.text("ADD A COST"))))
            open("sayyara://add-fill"); hideKeyboard(); device.pressBack(); Thread.sleep(1500); note("back from fill sheet pkg=" + device.currentPackageName + " fields=" + fields().size)
            device.pressBack(); Thread.sleep(1500); note("back from home pkg=" + device.currentPackageName); open("sayyara://add-fill"); open("sayyara://expenses/add?category=PARKING"); note("two links " + fields()); back(); note("after back " + fields()); note("instances " + sh("dumpsys activity activities").lines().count { it.contains("Hist ") && it.contains("ae.redbrickdev.sayyara/") })
        }
        attempt("shortcut") {
            sh("am start -W -n com.google.android.apps.nexuslauncher/.NexusLauncherActivity"); Thread.sleep(1500)
            note("shortcuts " + sh("dumpsys shortcut").lines().filter { it.contains("ae.redbrickdev.sayyara/") }.take(3))
            sh("am start -a android.settings.APPLICATION_DETAILS_SETTINGS -d package:ae.redbrickdev.sayyara"); Thread.sleep(3000); shot("c-appinfo"); device.pressBack()
        }
        attempt("backdate") {
            open("sayyara://dashboard"); open("sayyara://add-fill"); type(0, "100"); hideKeyboard(); swipeUp(); shot("c-date-row")
            (device.findObject(By.descContains("Pick date")) ?: device.findObject(By.descContains("ate")) ?: error("no calendar button")).click(); Thread.sleep(1500); shot("c-picker")
            (device.findObject(By.descContains("previous month")) ?: device.findObject(By.descContains("Previous month")))?.click(); Thread.sleep(1200)
            (device.findObject(By.textContains("November 10")) ?: device.findObject(By.descContains("November 10")) ?: device.findObject(By.text("10")))?.click()
            Thread.sleep(700); tap("OK"); shot("c-backdated"); note("backdated " + fields()); back()
        }
        attempt("offline") {
            sh("cmd connectivity airplane-mode enable"); Thread.sleep(4000); open("sayyara://dashboard"); shot("c-offline-home")
            open("sayyara://add-fill"); type(0, "90"); tapStart("Save fill-up"); Thread.sleep(1500); sh("screencap -p /data/local/tmp/shots/c-offline-saved.png"); Thread.sleep(4000)
            trip("c-offline-trip", 8000)
        }
        sh("cmd connectivity airplane-mode disable"); Thread.sleep(3000)
    }

    @Test fun layouts() {
        val p = InstrumentationRegistry.getArguments().getString("tag") ?: "x"
        fun two(n: String) { shot("$p-$n"); swipeUp(); shot("$p-$n-b") }
        attempt("$p-home") { open("sayyara://dashboard"); Thread.sleep(2000); two("home") }
        attempt("$p-stats") { tap("Stats"); two("stats") }
        attempt("$p-history") { tap("History"); shot("$p-history") }
        attempt("$p-more") { tap("More"); shot("$p-more"); tap("Reminders"); shot("$p-reminders"); back() }
        attempt("$p-fill") { open("sayyara://add-fill"); type(0, "150"); two("fill"); swipeUp(); shot("$p-fill-c"); back() }
        attempt("$p-expense") { open("sayyara://expenses/add?category=PARKING"); type(0, "15"); two("expense"); back() }
        attempt("$p-route") { open("sayyara://route"); Thread.sleep(2000); shot("$p-route"); back() }
    }
}
