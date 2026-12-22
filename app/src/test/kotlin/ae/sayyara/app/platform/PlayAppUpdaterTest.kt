package ae.sayyara.app.platform

import ae.sayyara.core.update.UpdatePolicy
import android.app.Activity
import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.app.ActivityOptionsCompat
import androidx.lifecycle.LifecycleOwner
import com.google.android.play.core.appupdate.testing.FakeAppUpdateManager
import com.google.android.play.core.install.model.ActivityResult
import com.google.android.play.core.install.model.AppUpdateType
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class PlayAppUpdaterTest {

    private object NoLauncher : ActivityResultLauncher<IntentSenderRequest>() {
        override val contract: ActivityResultContract<IntentSenderRequest, *> =
            ActivityResultContracts.StartIntentSenderForResult()
        override fun launch(input: IntentSenderRequest, options: ActivityOptionsCompat?) = Unit
        override fun unregister() = Unit
    }

    private val context: Context get() = RuntimeEnvironment.getApplication()
    private val owner: LifecycleOwner = Robolectric.buildActivity(androidx.activity.ComponentActivity::class.java).get()
    private lateinit var play: FakeAppUpdateManager
    private var clock = 1_000_000L

    @Before
    fun setUp() {
        play = FakeAppUpdateManager(context)
    }

    private fun updater() = PlayAppUpdater(play, context.getSharedPreferences("test", Context.MODE_PRIVATE), NoLauncher) { clock }

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    private fun PlayAppUpdater.resume() = apply { onResume(owner); idle() }

    private fun PlayAppUpdater.accept() {
        update(); idle()
        play.userAcceptsUpdate()
        onFlowResult(Activity.RESULT_OK); idle()
    }

    private fun offer(version: Int = 9, priority: Int = 0) {
        play.setUpdateAvailable(version)
        play.setUpdatePriority(priority)
    }

    @Test
    fun noUpdateShowsNothing() {
        assertEquals(UpdateState.None, updater().resume().state.value)
    }

    @Test
    fun flexibleUpdateDownloadsThenAsksForRestart() {
        offer()
        val u = updater().resume()
        assertEquals(UpdateState.Available(urgent = false), u.state.value)

        u.accept()
        assertEquals(UpdateState.Downloading, u.state.value)
        play.downloadStarts(); idle()
        play.downloadCompletes(); idle()
        assertEquals(UpdateState.ReadyToInstall, u.state.value)

        u.install(); idle()
        assertTrue(play.isInstallSplashScreenVisible)
    }

    @Test
    fun laterHidesTheVersionForThreeDaysAcrossRestarts() {
        offer()
        updater().resume().later()
        assertEquals(UpdateState.None, updater().resume().state.value)

        clock += UpdatePolicy.LATER_MS
        assertEquals(UpdateState.Available(urgent = false), updater().resume().state.value)
    }

    @Test
    fun newerVersionIsOfferedAfterLater() {
        offer(version = 9)
        updater().resume().later()
        offer(version = 10)
        assertEquals(UpdateState.Available(urgent = false), updater().resume().state.value)
    }

    @Test
    fun cancellingThePlayDialogCountsAsLater() {
        offer()
        val u = updater().resume()
        u.update(); idle()
        assertTrue(play.isConfirmationDialogVisible)
        play.userRejectsUpdate()
        u.onFlowResult(Activity.RESULT_CANCELED)
        assertEquals(UpdateState.None, u.resume().state.value)
    }

    @Test
    fun urgentReleaseOpensTheImmediateFlow() {
        offer(priority = 4)
        val u = updater().resume()
        assertEquals(UpdateState.Available(urgent = true), u.state.value)
        u.update(); idle()
        assertTrue(play.isImmediateFlowVisible)
    }

    @Test
    fun urgentReleaseFallsBackToFlexibleWhenImmediateIsNotAllowed() {
        play.setUpdateAvailable(9, AppUpdateType.FLEXIBLE)
        play.setUpdatePriority(5)
        assertEquals(UpdateState.Available(urgent = false), updater().resume().state.value)
    }

    @Test
    fun cancelledUrgentUpdateReturnsOnlyAfterLeavingTheApp() {
        offer(priority = 5)
        val u = updater().resume()
        u.update(); idle()
        play.userRejectsUpdate()
        u.onFlowResult(Activity.RESULT_CANCELED)
        assertEquals(UpdateState.None, u.resume().state.value)

        u.onStop(owner)
        assertEquals(UpdateState.Available(urgent = true), u.resume().state.value)
    }

    @Test
    fun interruptedImmediateUpdateResumes() {
        offer(priority = 5)
        val first = updater().resume()
        first.update(); idle()
        play.userAcceptsUpdate()
        first.onDestroy(owner)

        updater().resume()
        assertTrue(play.isImmediateFlowVisible)
    }

    @Test
    fun downloadFinishedWhileTheAppWasClosedAsksForRestart() {
        offer()
        val first = updater().resume()
        first.accept()
        first.onDestroy(owner)
        play.downloadStarts()
        play.downloadCompletes(); idle()
        assertFalse(first.state.value == UpdateState.ReadyToInstall)

        assertEquals(UpdateState.ReadyToInstall, updater().resume().state.value)
    }

    @Test
    fun failedDownloadIsReported() {
        offer()
        val u = updater().resume()
        u.accept()
        play.downloadStarts(); idle()
        play.downloadFails(); idle()
        assertEquals(UpdateState.Failed, u.state.value)
    }

    @Test
    fun failedFlowIsReported() {
        offer()
        val u = updater().resume()
        u.update(); idle()
        u.onFlowResult(ActivityResult.RESULT_IN_APP_UPDATE_FAILED)
        assertEquals(UpdateState.Failed, u.state.value)
    }
}
