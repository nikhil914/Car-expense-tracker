package ae.sayyara.app.platform

import ae.sayyara.core.update.UpdateMode
import ae.sayyara.core.update.UpdatePolicy
import android.app.Activity
import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.edit
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * [AppUpdater] on the Play In-App Updates API. Scoped to one activity: it checks on every
 * resume and lets go of the install listener when the download ends or the activity is destroyed.
 */
class PlayAppUpdater internal constructor(
    private val manager: AppUpdateManager,
    private val prefs: SharedPreferences,
    private val launcher: ActivityResultLauncher<IntentSenderRequest>,
    private val now: () -> Long = System::currentTimeMillis,
) : AppUpdater, DefaultLifecycleObserver {

    private val _state = MutableStateFlow<UpdateState>(UpdateState.None)
    override val state: StateFlow<UpdateState> = _state.asStateFlow()

    private var offeredVersionCode = 0
    private var flowOpen = false
    private var listening = false
    private var closed = false

    /** Set when a restart or urgent prompt is turned down, so returning from it does not reopen it. */
    private var quietUntilBackground = false

    private val installListener = InstallStateUpdatedListener { onInstallStatus(it.installStatus()) }

    override fun onResume(owner: LifecycleOwner) = check()

    override fun onStop(owner: LifecycleOwner) {
        quietUntilBackground = false
    }

    override fun onDestroy(owner: LifecycleOwner) {
        closed = true
        listen(false)
    }

    private fun check() {
        if (flowOpen) return
        manager.appUpdateInfo.addOnSuccessListener { if (!closed && !flowOpen) onInfo(it) }
    }

    private fun onInfo(info: AppUpdateInfo) {
        offeredVersionCode = info.availableVersionCode()
        val status = info.installStatus()
        when {
            isImmediateInterrupted(info) -> launch(info, UpdateMode.IMMEDIATE)
            status == InstallStatus.DOWNLOADED || status == InstallStatus.PENDING || status == InstallStatus.DOWNLOADING ->
                onInstallStatus(status)
            // Play can report no install status for a moment after the user accepts.
            _state.value == UpdateState.Downloading || _state.value == UpdateState.Failed -> Unit
            else -> _state.value = offer(info)
        }
    }

    private fun offer(info: AppUpdateInfo): UpdateState {
        if (info.updateAvailability() != UpdateAvailability.UPDATE_AVAILABLE || quietUntilBackground) return UpdateState.None
        return when (modeFor(info)) {
            UpdateMode.IMMEDIATE -> UpdateState.Available(urgent = true)
            UpdateMode.FLEXIBLE -> if (isPostponed(offeredVersionCode)) UpdateState.None else UpdateState.Available(urgent = false)
            null -> UpdateState.None
        }
    }

    private fun onInstallStatus(status: Int) {
        when (status) {
            InstallStatus.PENDING, InstallStatus.DOWNLOADING -> {
                listen(true)
                _state.value = UpdateState.Downloading
            }
            InstallStatus.DOWNLOADED -> {
                listen(false)
                _state.value = if (quietUntilBackground) UpdateState.None else UpdateState.ReadyToInstall
            }
            InstallStatus.FAILED -> fail()
            InstallStatus.CANCELED -> {
                listen(false)
                later()
            }
        }
    }

    override fun update() {
        if (flowOpen) return
        flowOpen = true
        _state.value = UpdateState.None
        manager.appUpdateInfo
            .addOnSuccessListener { info ->
                if (closed) return@addOnSuccessListener
                val mode = modeFor(info)
                if (info.installStatus() == InstallStatus.DOWNLOADED) {
                    flowOpen = false
                    install()
                } else if (mode == null || info.updateAvailability() == UpdateAvailability.UPDATE_NOT_AVAILABLE) {
                    flowOpen = false
                } else {
                    launch(info, mode)
                }
            }
            .addOnFailureListener { fail() }
    }

    override fun later() {
        if (_state.value == UpdateState.ReadyToInstall) quietUntilBackground = true else postpone()
        _state.value = UpdateState.None
    }

    override fun install() {
        _state.value = UpdateState.None
        manager.completeUpdate().addOnFailureListener { fail() }
    }

    private fun launch(info: AppUpdateInfo, mode: UpdateMode) {
        val immediate = mode == UpdateMode.IMMEDIATE
        flowOpen = true
        _state.value = UpdateState.None
        prefs.edit { putBoolean(KEY_IMMEDIATE, immediate) }
        listen(!immediate)
        val options = AppUpdateOptions.newBuilder(if (immediate) AppUpdateType.IMMEDIATE else AppUpdateType.FLEXIBLE).build()
        runCatching { manager.startUpdateFlowForResult(info, launcher, options) }.onFailure { fail() }
    }

    internal fun onFlowResult(resultCode: Int) {
        flowOpen = false
        val immediate = prefs.getBoolean(KEY_IMMEDIATE, false)
        when (resultCode) {
            Activity.RESULT_OK -> if (!immediate && _state.value == UpdateState.None) onInstallStatus(InstallStatus.PENDING)
            Activity.RESULT_CANCELED -> {
                listen(false)
                prefs.edit { remove(KEY_IMMEDIATE) }
                if (immediate) quietUntilBackground = true else postpone()
                _state.value = UpdateState.None
            }
            else -> fail()
        }
    }

    private fun fail() {
        flowOpen = false
        listen(false)
        prefs.edit { remove(KEY_IMMEDIATE) }
        _state.value = UpdateState.Failed
    }

    private fun modeFor(info: AppUpdateInfo): UpdateMode? = UpdatePolicy.mode(
        priority = info.updatePriority(),
        immediateAllowed = info.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE),
        flexibleAllowed = info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE),
    )

    /** Play reports flexible downloads as "in progress" too, so the started type is remembered. */
    private fun isImmediateInterrupted(info: AppUpdateInfo): Boolean =
        info.updateAvailability() == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS &&
            prefs.getBoolean(KEY_IMMEDIATE, false) &&
            info.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE)

    private fun listen(on: Boolean) {
        if (on == listening) return
        listening = on
        if (on) manager.registerListener(installListener) else manager.unregisterListener(installListener)
    }

    private fun postpone() = prefs.edit {
        putInt(KEY_LATER_VERSION, offeredVersionCode)
        putLong(KEY_LATER_AT, now())
    }

    private fun isPostponed(versionCode: Int): Boolean =
        UpdatePolicy.isPostponed(versionCode, prefs.getInt(KEY_LATER_VERSION, 0), prefs.getLong(KEY_LATER_AT, 0), now())

    companion object {
        private const val PREFS = "app_update"
        private const val KEY_LATER_VERSION = "later_version_code"
        private const val KEY_LATER_AT = "later_at"
        private const val KEY_IMMEDIATE = "immediate_started"
        private const val PLAY_STORE = "com.android.vending"

        /** Call from onCreate: the result launcher has to be registered before the activity starts. */
        fun create(activity: ComponentActivity): AppUpdater {
            if (!installedFromPlay(activity)) return NoAppUpdater
            lateinit var updater: PlayAppUpdater
            val launcher = activity.registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
                updater.onFlowResult(it.resultCode)
            }
            updater = PlayAppUpdater(
                manager = AppUpdateManagerFactory.create(activity.applicationContext),
                prefs = activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE),
                launcher = launcher,
            )
            activity.lifecycle.addObserver(updater)
            return updater
        }

        private fun installedFromPlay(context: Context): Boolean = runCatching {
            val pm = context.packageManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                pm.getInstallSourceInfo(context.packageName).installingPackageName
            } else {
                @Suppress("DEPRECATION")
                pm.getInstallerPackageName(context.packageName)
            }
        }.getOrNull() == PLAY_STORE
    }
}
