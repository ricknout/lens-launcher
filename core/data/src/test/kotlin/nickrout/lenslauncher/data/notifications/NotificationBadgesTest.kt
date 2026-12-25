package nickrout.lenslauncher.data.notifications

import com.google.common.truth.Truth.assertThat
import nickrout.lenslauncher.data.apps.AppKey
import org.junit.Test

class NotificationBadgesTest {

    private val mail = BadgeKey("com.example.mail", 0)
    private val workMail = BadgeKey("com.example.mail", 10)
    private val music = BadgeKey("com.example.music", 0)

    private fun notification(
        key: BadgeKey = mail,
        canShowBadge: Boolean = true,
        isGroupSummary: Boolean = false,
        isOngoing: Boolean = false,
        channelId: String? = "messages",
        hasContent: Boolean = true,
        number: Int = 0,
    ) = BadgeNotification(key, canShowBadge, isGroupSummary, isOngoing, channelId, hasContent, number)

    @Test
    fun eachNotification_countsOne_perAppAndProfile() {
        val counts = NotificationBadges.count(
            listOf(notification(), notification(), notification(key = workMail), notification(key = music)),
        )
        assertThat(counts).containsExactly(mail, 2, workMail, 1, music, 1)
    }

    @Test
    fun aNotificationsOwnNumber_countsInsteadOfOne() {
        assertThat(NotificationBadges.count(listOf(notification(number = 5), notification())))
            .containsExactly(mail, 6)
    }

    @Test
    fun leavesOut_whatPixelLauncherDoesntCount() {
        val counts = NotificationBadges.count(
            listOf(
                notification(canShowBadge = false),
                notification(isGroupSummary = true, number = 3),
                notification(isOngoing = true, channelId = NotificationBadges.MISCELLANEOUS_CHANNEL),
                notification(hasContent = false),
            ),
        )
        assertThat(counts).isEmpty()
    }

    @Test
    fun anOngoingNotification_inItsOwnChannel_counts() {
        // A timer or a call, say: the app chose to show it.
        assertThat(NotificationBadges.count(listOf(notification(isOngoing = true, channelId = "timers"))))
            .containsExactly(mail, 1)
    }

    @Test
    fun update_replacesTheCounts_andClear_forgetsThem() {
        val badges = NotificationBadges()
        badges.update(listOf(notification(), notification(key = music)))
        assertThat(badges.counts.value).containsExactly(mail, 1, music, 1)
        badges.update(listOf(notification(key = music)))
        assertThat(badges.counts.value).containsExactly(music, 1)
        badges.clear()
        assertThat(badges.counts.value).isEmpty()
    }

    @Test
    fun anAppsKey_countsAcrossItsActivities_inItsProfile() {
        assertThat(AppKey("com.example.mail", "com.example.mail.Inbox", 10).badgeKey).isEqualTo(workMail)
    }
}
