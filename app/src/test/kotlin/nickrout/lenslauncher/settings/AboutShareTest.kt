package nickrout.lenslauncher.settings

import android.app.Application
import android.content.Intent
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import nickrout.lenslauncher.data.settings.ThemeMode
import nickrout.lenslauncher.theme.LensTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

@RunWith(AndroidJUnit4::class)
class AboutShareTest {

    @get:Rule val compose = createComposeRule()

    @Test
    fun share_opensATitledChooserWithTheTaglineAndPlayLink() {
        compose.setContent { LensTheme(ThemeMode.LIGHT, dynamicColor = false) { AboutScreen({}, {}) } }

        compose.onNodeWithContentDescription("Share").performClick()

        val chooser = shadowOf(ApplicationProvider.getApplicationContext<Application>()).nextStartedActivity
        assertThat(chooser.action).isEqualTo(Intent.ACTION_CHOOSER)
        assertThat(chooser.getCharSequenceExtra(Intent.EXTRA_TITLE)).isEqualTo("Share Lens Launcher")
        @Suppress("DEPRECATION")
        val send = chooser.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)!!
        assertThat(send.action).isEqualTo(Intent.ACTION_SEND)
        assertThat(send.type).isEqualTo("text/plain")
        assertThat(send.getStringExtra(Intent.EXTRA_TITLE)).isEqualTo("Share Lens Launcher")
        assertThat(send.getStringExtra(Intent.EXTRA_TEXT)).isEqualTo(
            "Check out Lens Launcher - A unique, efficient way to browse and launch your apps.\n" +
                "https://play.google.com/store/apps/details?id=nickrout.lenslauncher",
        )
    }
}
