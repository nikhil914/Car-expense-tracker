package ae.sayyara.core.update

enum class UpdateMode { FLEXIBLE, IMMEDIATE }

/** When and how a new app version is offered. */
object UpdatePolicy {
    const val LATER_MS: Long = 3L * 24 * 60 * 60 * 1000
    const val URGENT_PRIORITY = 4

    /** Flexible unless the release is urgent and an immediate update is allowed; null when neither fits. */
    fun mode(priority: Int, immediateAllowed: Boolean, flexibleAllowed: Boolean): UpdateMode? = when {
        priority >= URGENT_PRIORITY && immediateAllowed -> UpdateMode.IMMEDIATE
        flexibleAllowed -> UpdateMode.FLEXIBLE
        else -> null
    }

    /** True while "Later" hides [versionCode]. A version newer than the postponed one is never hidden. */
    fun isPostponed(versionCode: Int, postponedVersionCode: Int, postponedAtMs: Long, nowMs: Long): Boolean =
        versionCode <= postponedVersionCode && nowMs - postponedAtMs in 0 until LATER_MS
}
