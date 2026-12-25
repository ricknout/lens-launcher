package nickrout.lenslauncher.lens

import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import nickrout.lenslauncher.CrossPlatformOptions
import nickrout.lenslauncher.data.settings.ThemeMode
import nickrout.lenslauncher.fakeApp
import nickrout.lenslauncher.theme.LensTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Notification dots and counts on the lens's apps and groups. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h640dp-xhdpi")
class LensNotificationsTest {

    @get:Rule val compose = createComposeRule()

    private fun app(i: Int, label: String = "App $i", notifications: Int = 0) =
        fakeApp(i).let { LensItem(it.key, label, it.icon, notifications = notifications) }

    private val travel = (0 until 4).map { app(100 + it, "Inside $it", notifications = if (it < 2) 2 else 0) }

    /** 24 places, some with notifications (1, 12, 150), and a group whose apps have four between them. */
    private val items = (0 until 24).map { i ->
        when (i) {
            GROUP -> travel.first().copy(label = "Travel", children = travel, notifications = 4)
            11 -> app(i, notifications = 1)
            12 -> app(i, notifications = 12)
            13 -> app(i, notifications = 150)
            16 -> app(i, notifications = 3)
            else -> app(i)
        }
    }

    private fun style(indicator: NotificationIndicator, iconSize: Dp = 36.dp) = LensStyle(
        iconSize = iconSize,
        scaleFactor = 2.5f,
        backgroundColor = Color(0xFF263238),
        highlightColor = Color(0xFFC1E8FF),
        notificationTextColor = Color(0xFF001E2C),
        groupColor = Color(0xFF191C1E),
        groupContentColor = Color(0xFFC1E8FF),
        notificationIndicator = indicator,
    )

    private fun setContent(indicator: NotificationIndicator, iconSize: Dp) {
        compose.setContent {
            LensTheme(ThemeMode.DARK, dynamicColor = false) {
                LensGrid(
                    items = items,
                    style = style(indicator, iconSize),
                    onLaunch = { _, _ -> },
                    modifier = Modifier.size(360.dp, 640.dp).testTag("lens"),
                )
            }
        }
    }

    private fun restingCenter(index: Int): Offset {
        val engine = LensEngine()
        val density = compose.density.density
        val size = IntSize((360 * density).toInt(), (640 * density).toInt())
        engine.compute(items.size, size, LensInsets(), 36 * density, null, 0f, style(NotificationIndicator.DOTS))
        return engine.rect(index).center
    }

    private fun capture(indicator: NotificationIndicator, name: String, raised: Boolean, iconSize: Dp = 36.dp) {
        setContent(indicator, iconSize)
        if (raised) {
            val target = (restingCenter(12) + restingCenter(13)) / 2f
            compose.mainClock.autoAdvance = false
            compose.onNodeWithTag("lens").performTouchInput {
                down(target - Offset(60f, 60f))
                moveTo(target - Offset(20f, 20f))
                moveTo(target)
            }
            compose.mainClock.advanceTimeBy(1_500)
        }
        compose.onRoot().captureRoboImage("src/test/screenshots/$name.png", CrossPlatformOptions)
    }

    @Test
    fun screenshot_dots() = capture(NotificationIndicator.DOTS, "lens_notification_dots", raised = false)

    @Test
    fun screenshot_dots_raised() = capture(NotificationIndicator.DOTS, "lens_notification_dots_raised", raised = true)

    @Test
    fun screenshot_counts() = capture(NotificationIndicator.NUMBERS, "lens_notification_counts", raised = false)

    @Test
    fun screenshot_counts_raised() =
        capture(NotificationIndicator.NUMBERS, "lens_notification_counts_raised", raised = true)

    /** At the smallest icon size, dots and counts are no smaller than the new-app tag. */
    @Test
    fun screenshot_dots_smallest() =
        capture(NotificationIndicator.DOTS, "lens_notification_dots_smallest", raised = false, iconSize = 10.dp)

    @Test
    fun screenshot_counts_smallest() =
        capture(NotificationIndicator.NUMBERS, "lens_notification_counts_smallest", raised = false, iconSize = 10.dp)

    private companion object {
        const val GROUP = 7
    }
}
