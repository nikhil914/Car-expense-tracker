package ae.sayyara.app.platform

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

sealed interface UpdateState {
    data object None : UpdateState

    /** [urgent] updates skip the app's own dialog and open the full-screen store flow. */
    data class Available(val urgent: Boolean) : UpdateState
    data object Downloading : UpdateState
    data object ReadyToInstall : UpdateState
    data object Failed : UpdateState
}

/** Offers a newer version of the app. The UI depends on this, never on the store API. */
interface AppUpdater {
    val state: StateFlow<UpdateState>

    /** Starts the offered update, or retries a failed one. */
    fun update()

    /** Hides the current prompt; an available version stays hidden for 3 days. */
    fun later()

    /** Restarts the app into the downloaded version. */
    fun install()
}

/** For installs that did not come from the store: never shows anything. */
object NoAppUpdater : AppUpdater {
    override val state: StateFlow<UpdateState> = MutableStateFlow(UpdateState.None)
    override fun update() = Unit
    override fun later() = Unit
    override fun install() = Unit
}
