package ae.sayyara.app.ui

import ae.sayyara.app.data.DefaultAppContainer
import ae.sayyara.app.data.SavedDraft
import ae.sayyara.app.ui.screens.expense.ExpenseViewModel
import ae.sayyara.app.ui.screens.fill.AmountMode
import ae.sayyara.app.ui.screens.fill.FillViewModel
import ae.sayyara.core.model.EnergyStore
import ae.sayyara.core.model.EnergyStoreKind
import ae.sayyara.core.model.EnergyUnit
import ae.sayyara.core.model.ExpenseCategoryKey
import ae.sayyara.core.model.FuelGrade
import ae.sayyara.core.model.PriceSource
import ae.sayyara.core.model.Vehicle
import android.app.Application
import android.os.Looper
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class EntryDraftTest {
    private lateinit var container: DefaultAppContainer

    // The preferences file outlives a single test, so every test gets its own car.
    private val carId = UUID.randomUUID().toString()

    @Before
    fun setUp() = runBlocking {
        container = DefaultAppContainer(RuntimeEnvironment.getApplication())
        container.vehicles.upsertVehicle(
            Vehicle(id = carId, name = "Altima", updatedAt = Clock.System.now()),
            listOf(EnergyStore("$carId-tank", carId, EnergyStoreKind.TANK, EnergyUnit.LITRE, 60.0, defaultGrade = FuelGrade.SPECIAL_95)),
        )
        container.vehicles.selectVehicle(carId)
    }

    @After
    fun tearDown() = container.database.close()

    private fun waitFor(what: String, condition: () -> Boolean) {
        val deadline = System.nanoTime() + 10_000_000_000
        while (!condition()) {
            check(System.nanoTime() < deadline) { "Timed out waiting for $what" }
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }
    }

    private fun drafts() = runBlocking { container.drafts.observeDrafts(carId).first() }
    private fun fills() = runBlocking { container.events.observeEvents(carId).first() }
    private fun costs() = runBlocking { container.expenses.observeExpenses(carId).first() }

    private fun fillSheet(draftId: String? = null) =
        FillViewModel(container, null, null, draftId).also { vm -> waitFor("fill sheet") { !vm.state.value.loading } }

    private fun expenseSheet(draftId: String? = null) =
        ExpenseViewModel(container, null, null, draftId).also { vm -> waitFor("expense sheet") { !vm.state.value.loading } }

    @Test
    fun `half filled fill-up is kept, resumed and finished`() {
        val first = fillSheet()
        first.onAmountMode(AmountMode.LITRES)
        first.onLitres("32.5")
        first.onUnitPrice("3.10")
        first.onStation("ENOC")
        first.onFull(false)
        assertFalse(first.state.value.canSave)
        first.saveDraft()
        waitFor("draft") { first.state.value.done }

        assertTrue(first.state.value.draftSaved)
        assertTrue(fills().isEmpty())
        val draft = drafts().single() as SavedDraft.Fill
        assertNull(draft.odometerText)

        val second = fillSheet(draft.id)
        with(second.state.value) {
            assertTrue(isDraft)
            assertEquals(AmountMode.LITRES, amountMode)
            assertEquals("32.5", litresText)
            assertEquals("3.10", unitPriceText)
            assertEquals(PriceSource.USER, priceSource)
            assertEquals("ENOC", stationBrand)
            assertFalse(isFull)
            assertEquals(draft.timestamp, timestamp)
        }
        second.onOdometer("45622")
        second.save()
        waitFor("save") { second.state.value.done }

        val saved = fills().single()
        assertEquals(draft.id, saved.id)
        assertEquals(45622.0, saved.odometerKm)
        assertEquals(32.5, saved.amount)
        assertTrue(drafts().isEmpty())
    }

    @Test
    fun `saving a draft again updates it`() {
        val first = fillSheet()
        first.onTotal("50")
        first.saveDraft()
        waitFor("draft") { first.state.value.done }

        val second = fillSheet(drafts().single().id)
        second.onTotal("100")
        second.saveDraft()
        waitFor("draft") { second.state.value.done }

        assertEquals("100", (drafts().single() as SavedDraft.Fill).totalText)
    }

    @Test
    fun `half filled expense is kept, resumed and finished`() {
        val first = expenseSheet()
        first.onCategory(ExpenseCategoryKey.SERVICE)
        first.onTitle("Oil change")
        assertFalse(first.state.value.canSave)
        first.saveDraft()
        waitFor("draft") { first.state.value.done }
        assertTrue(costs().isEmpty())

        val draft = drafts().single()
        val second = expenseSheet(draft.id)
        assertEquals(ExpenseCategoryKey.SERVICE, second.state.value.category)
        assertEquals("Oil change", second.state.value.title)
        second.onAmount("250")
        second.save()
        waitFor("save") { second.state.value.done }

        val saved = costs().single()
        assertEquals(draft.id, saved.id)
        assertEquals(250.0, saved.amountAed)
        assertTrue(drafts().isEmpty())
    }

    @Test
    fun `deleting a draft leaves nothing behind`() {
        val first = expenseSheet()
        first.onNote("ask for the bill")
        first.saveDraft()
        waitFor("draft") { first.state.value.done }

        val second = expenseSheet(drafts().single().id)
        second.delete()
        waitFor("delete") { second.state.value.done }

        assertTrue(drafts().isEmpty())
        assertTrue(costs().isEmpty())
    }
}
