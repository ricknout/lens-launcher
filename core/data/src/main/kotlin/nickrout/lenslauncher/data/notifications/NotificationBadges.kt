package nickrout.lenslauncher.data.notifications

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import nickrout.lenslauncher.data.apps.AppKey

/** An app's notifications are counted together: every one of its activities, in one profile. */
data class BadgeKey(val packageName: String, val userSerial: Long)

val AppKey.badgeKey: BadgeKey get() = BadgeKey(packageName, userSerial)

/** What a notification counts for, as Lens Launcher's notification listener reads it. */
data class BadgeNotification(
    val key: BadgeKey,
    /** The ranking allows a badge: the app and its channel show notification dots. */
    val canShowBadge: Boolean,
    val isGroupSummary: Boolean,
    val isOngoing: Boolean,
    val channelId: String?,
    /** It has a title or text, so there's something to read. */
    val hasContent: Boolean,
    /** The count the app gave it (Notification.number), or 0. */
    val number: Int,
)

/** How many notifications each app has, for the dots and counts on the lens. */
@Singleton
class NotificationBadges @Inject constructor() {

    private val _counts = MutableStateFlow<Map<BadgeKey, Int>>(emptyMap())
    val counts: StateFlow<Map<BadgeKey, Int>> = _counts.asStateFlow()

    /** Counts [notifications] afresh: the listener calls this with all of them whenever any change. */
    fun update(notifications: List<BadgeNotification>) {
        _counts.value = count(notifications)
    }

    /** The listener disconnected, its access taken away: nothing is known about notifications. */
    fun clear() {
        _counts.value = emptyMap()
    }

    companion object {
        /** Android's channel for apps that don't make their own. */
        const val MISCELLANEOUS_CHANNEL = "miscellaneous"

        /**
         * Each app's count, as Pixel Launcher's dots count them: notifications that may show a badge, leaving out a
         * group's summary (its notifications count instead), ongoing ones in the miscellaneous channel (a foreground
         * service's, say) and ones with nothing to read. Each counts the number its app gave it, or one.
         */
        fun count(notifications: List<BadgeNotification>): Map<BadgeKey, Int> = notifications
            .filter { it.canShowBadge && !it.isGroupSummary && it.hasContent }
            .filterNot { it.isOngoing && it.channelId == MISCELLANEOUS_CHANNEL }
            .groupBy { it.key }
            .mapValues { (_, each) -> each.sumOf { if (it.number > 0) it.number else 1 } }
    }
}
