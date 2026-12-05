package nickrout.lenslauncher.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import nickrout.lenslauncher.settings.SettingsApp
import nickrout.lenslauncher.settings.SettingsViewModel
import nickrout.lenslauncher.theme.LensTheme

/** Settings. Its class name is kept from 3.x so existing app-drawer shortcuts keep working. */
@AndroidEntryPoint
class SettingsActivity : ComponentActivity() {

    private val viewModel: SettingsViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val s = settings ?: return@setContent
            LensTheme(s.themeMode, s.dynamicColor) {
                SettingsApp(
                    settingsViewModel = viewModel,
                    onSetDefaultHome = ::requestDefaultHome,
                    onShowApps = ::showApps,
                    onExit = ::finish,
                )
            }
        }
    }

    private fun requestDefaultHome() {
        try {
            startActivity(viewModel.homeRoleRequestIntent())
        } catch (_: ActivityNotFoundException) {
            startActivity(Intent(android.provider.Settings.ACTION_SETTINGS))
        }
    }

    private fun showApps() {
        val intent = if (viewModel.isDefaultHome.value) {
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        } else {
            Intent(this, HomeActivity::class.java)
        }
        startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
