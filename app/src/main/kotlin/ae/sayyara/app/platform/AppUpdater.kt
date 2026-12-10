package ae.sayyara.app.platform

import ae.sayyara.app.BuildConfig
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

sealed interface UpdatePrompt {
    /** A newer GitHub release exists for a sideloaded install. */
    data class Available(val version: String, val downloadUrl: String) : UpdatePrompt

    /** A Play flexible update finished downloading and needs a restart. */
    data object ReadyToInstall : UpdatePrompt
}

/**
 * Prompts the user to update. Play installs use the Play In-App Updates API: a flexible
 * update by default, an immediate one when the release has in-app update priority 4 or 5.
 * Sideloaded installs check the GitHub releases the APKs are published to.
 *
 * Create it during [ComponentActivity.onCreate], before the activity is started.
 */
class AppUpdater(private val activity: ComponentActivity) {

    private val prefs = activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val play: AppUpdateManager? =
        if (installedFromPlay(activity)) AppUpdateManagerFactory.create(activity) else null

    private val _prompt = MutableStateFlow<UpdatePrompt?>(null)
    val prompt: StateFlow<UpdatePrompt?> = _prompt.asStateFlow()

    private var offeredVersionCode = 0
    private var immediateStarted = false

    private val launcher: ActivityResultLauncher<IntentSenderRequest> =
        activity.registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
            if (result.resultCode != Activity.RESULT_OK && !immediateStarted) snooze(offeredVersionCode.toString())
        }

    private val installListener = InstallStateUpdatedListener { state ->
        if (state.installStatus() == InstallStatus.DOWNLOADED) _prompt.value = UpdatePrompt.ReadyToInstall
    }

    fun start() {
        val manager = play
        if (manager != null) {
            manager.registerListener(installListener)
            manager.appUpdateInfo.addOnSuccessListener(::onPlayInfo)
        } else {
            activity.lifecycleScope.launch { checkGithub() }
        }
    }

    /** Play does not resume flexible or immediate updates by itself. */
    fun resume() {
        val manager = play ?: return
        manager.appUpdateInfo.addOnSuccessListener { info ->
            when {
                info.installStatus() == InstallStatus.DOWNLOADED -> _prompt.value = UpdatePrompt.ReadyToInstall
                immediateStarted &&
                    info.updateAvailability() == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS ->
                    launch(manager, info, AppUpdateType.IMMEDIATE)
            }
        }
    }

    fun stop() {
        play?.unregisterListener(installListener)
    }

    fun accept() {
        when (val p = _prompt.value) {
            is UpdatePrompt.Available -> try {
                activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(p.downloadUrl)))
            } catch (_: ActivityNotFoundException) {
            }
            UpdatePrompt.ReadyToInstall -> play?.completeUpdate()
            null -> Unit
        }
        _prompt.value = null
    }

    fun dismiss() {
        (_prompt.value as? UpdatePrompt.Available)?.let { snooze(it.version) }
        _prompt.value = null
    }

    private fun onPlayInfo(info: AppUpdateInfo) {
        val manager = play ?: return
        if (info.installStatus() == InstallStatus.DOWNLOADED) {
            _prompt.value = UpdatePrompt.ReadyToInstall
            return
        }
        if (info.updateAvailability() != UpdateAvailability.UPDATE_AVAILABLE) return
        offeredVersionCode = info.availableVersionCode()
        when {
            info.updatePriority() >= URGENT_PRIORITY && info.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE) ->
                launch(manager, info, AppUpdateType.IMMEDIATE)
            info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE) && !isSnoozed(offeredVersionCode.toString()) ->
                launch(manager, info, AppUpdateType.FLEXIBLE)
        }
    }

    private fun launch(manager: AppUpdateManager, info: AppUpdateInfo, type: Int) {
        immediateStarted = type == AppUpdateType.IMMEDIATE
        runCatching { manager.startUpdateFlowForResult(info, launcher, AppUpdateOptions.newBuilder(type).build()) }
    }

    private suspend fun checkGithub() {
        val latest = withContext(Dispatchers.IO) { runCatching { latestGithubRelease() }.getOrNull() } ?: return
        if (isNewerVersion(latest.version, BuildConfig.VERSION_NAME) && !isSnoozed(latest.version)) {
            _prompt.value = latest
        }
    }

    private fun latestGithubRelease(): UpdatePrompt.Available? {
        val conn = URL(RELEASES_URL).openConnection() as HttpURLConnection
        val body = try {
            conn.connectTimeout = 10_000
            conn.readTimeout = 15_000
            conn.setRequestProperty("Accept", "application/vnd.github+json")
            if (conn.responseCode != HttpURLConnection.HTTP_OK) return null
            conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
        return Json.parseToJsonElement(body).jsonArray
            .map { it.jsonObject }
            .filter { it["draft"]?.jsonPrimitive?.boolean != true }
            .mapNotNull { release ->
                val tag = release["tag_name"]?.jsonPrimitive?.content ?: return@mapNotNull null
                val apk = release["assets"]?.jsonArray.orEmpty()
                    .map { it.jsonObject }
                    .firstOrNull { it["name"]?.jsonPrimitive?.content?.let { n -> n.startsWith("sayyara-phone") && n.endsWith(".apk") } == true }
                    ?.get("browser_download_url")?.jsonPrimitive?.content
                val page = release["html_url"]?.jsonPrimitive?.content ?: return@mapNotNull null
                UpdatePrompt.Available(tag.removePrefix("v"), apk ?: page)
            }
            .maxWithOrNull { a, b -> if (isNewerVersion(a.version, b.version)) 1 else if (isNewerVersion(b.version, a.version)) -1 else 0 }
    }

    private fun snooze(version: String) {
        prefs.edit().putString(KEY_VERSION, version).putLong(KEY_AT, System.currentTimeMillis()).apply()
    }

    private fun isSnoozed(version: String): Boolean =
        prefs.getString(KEY_VERSION, null) == version &&
            System.currentTimeMillis() - prefs.getLong(KEY_AT, 0) < SNOOZE_MS

    companion object {
        private const val PREFS = "app_update"
        private const val KEY_VERSION = "snoozed_version"
        private const val KEY_AT = "snoozed_at"
        private const val SNOOZE_MS = 3L * 24 * 60 * 60 * 1000
        private const val URGENT_PRIORITY = 4
        private const val PLAY_STORE = "com.android.vending"
        private const val RELEASES_URL = "https://api.github.com/repos/nikhil914/Car-expense-tracker/releases?per_page=10"

        private fun installedFromPlay(context: Context): Boolean {
            val pm = context.packageManager
            val installer = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    pm.getInstallSourceInfo(context.packageName).installingPackageName
                } else {
                    @Suppress("DEPRECATION")
                    pm.getInstallerPackageName(context.packageName)
                }
            }.getOrNull()
            return installer == PLAY_STORE
        }
    }
}

/** Compares dotted versions such as "0.2.1" and "v0.10.0"; suffixes after '-' are ignored. */
internal fun isNewerVersion(candidate: String, current: String): Boolean {
    fun parts(v: String) = v.trim().removePrefix("v").substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
    val a = parts(candidate)
    val b = parts(current)
    for (i in 0 until maxOf(a.size, b.size)) {
        val x = a.getOrElse(i) { 0 }
        val y = b.getOrElse(i) { 0 }
        if (x != y) return x > y
    }
    return false
}
