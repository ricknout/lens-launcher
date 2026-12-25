package nickrout.lenslauncher.home

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.UserManager
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationManagerCompat
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import nickrout.lenslauncher.data.notifications.BadgeKey
import nickrout.lenslauncher.data.notifications.BadgeNotification
import nickrout.lenslauncher.data.notifications.NotificationBadges

/**
 * Reads which apps have notifications, for the dots and counts on the lens. Android binds it once the user gives Lens
 * Launcher notification access, and recounts everything ([NotificationBadges.update]) whenever a notification changes.
 */
@AndroidEntryPoint
class LensNotificationListener : NotificationListenerService() {

    @Inject lateinit var badges: NotificationBadges

    @Inject lateinit var userManager: UserManager

    override fun onListenerConnected() = recount()

    override fun onListenerDisconnected() = badges.clear()

    override fun onNotificationPosted(sbn: StatusBarNotification?, rankingMap: RankingMap?) = recount()

    override fun onNotificationRemoved(sbn: StatusBarNotification?, rankingMap: RankingMap?) = recount()

    override fun onNotificationRankingUpdate(rankingMap: RankingMap?) = recount()

    private fun recount() {
        // The service can be called as access is taken away, when reading notifications throws.
        val active = try {
            activeNotifications.orEmpty()
        } catch (_: RuntimeException) {
            return badges.clear()
        }
        val ranking = currentRanking
        val each = Ranking()
        badges.update(
            active.map { sbn ->
                val ranked = ranking?.getRanking(sbn.key, each) == true
                val extras = sbn.notification.extras
                BadgeNotification(
                    key = BadgeKey(sbn.packageName, userManager.getSerialNumberForUser(sbn.user)),
                    canShowBadge = !ranked || each.canShowBadge(),
                    isGroupSummary = sbn.notification.flags and Notification.FLAG_GROUP_SUMMARY != 0,
                    isOngoing = sbn.isOngoing,
                    channelId = sbn.notification.channelId,
                    hasContent = !extras.getCharSequence(Notification.EXTRA_TITLE).isNullOrBlank() ||
                        !extras.getCharSequence(Notification.EXTRA_TEXT).isNullOrBlank(),
                    number = sbn.notification.number,
                )
            },
        )
    }

    companion object {
        /** Whether the user has given Lens Launcher notification access. */
        fun hasAccess(context: Context): Boolean =
            context.packageName in NotificationManagerCompat.getEnabledListenerPackages(context)

        /** Opens Android's notification access screen: for Lens Launcher itself where Android can (11+). */
        fun accessSettings(context: Context): Intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).putExtra(
                Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
                ComponentName(context, LensNotificationListener::class.java).flattenToString(),
            )
        } else {
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
        }
    }
}
