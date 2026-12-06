package nickrout.lenslauncher.settings

import android.content.Context
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.mikepenz.aboutlibraries.Libs
import nickrout.lenslauncher.R
import nickrout.lenslauncher.data.settings.ThemeMode
import nickrout.lenslauncher.theme.LensTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LicensesScreenTest {

    @get:Rule val compose = createComposeRule()

    @Test
    fun rendersGeneratedLibraryList() {
        // Parse the generated metadata here, synchronously, rather than waiting on the screen's background load.
        val context = ApplicationProvider.getApplicationContext<Context>()
        val json = context.resources.openRawResource(R.raw.aboutlibraries).bufferedReader().use { it.readText() }
        val libraries = Libs.Builder().withJson(json).build()

        compose.setContent {
            LensTheme(ThemeMode.LIGHT, dynamicColor = false) { LicensesScreen(libraries, onBack = {}) }
        }

        compose.onAllNodesWithText("Apache License 2.0", useUnmergedTree = true).onFirst().assertExists()
    }
}
