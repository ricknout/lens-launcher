package nickrout.lenslauncher.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.luminance
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import nickrout.lenslauncher.apps.BiometricAuthenticator
import nickrout.lenslauncher.apps.LocalAppGate
import nickrout.lenslauncher.apps.LockGate
import nickrout.lenslauncher.apps.UnlockedApps
import nickrout.lenslauncher.settings.SettingsApp
import nickrout.lenslauncher.settings.SettingsViewModel
import nickrout.lenslauncher.settings.pro.ProViewModel
import nickrout.lenslauncher.theme.LensTheme

/** Settings. Its class name is kept from 3.x so existing app-drawer shortcuts keep working. */
@AndroidEntryPoint
class SettingsActivity : FragmentActivity() {

    @Inject lateinit var unlockedApps: UnlockedApps

    // FragmentActivity, for the biometric prompt that opening or locking a locked app shows.
    private val gate by lazy { LockGate(this, BiometricAuthenticator(this), unlockedApps) }

    private val viewModel: SettingsViewModel by viewModels()
    private val proViewModel: ProViewModel by viewModels()

    // The role request dialog only appears when started for a result: it needs to know the calling package.
    private val homeRoleRequest = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        viewModel.refreshDefaultHome()
        // After repeated denials Android returns at once without showing the dialog; offer the system chooser
        // instead. A slower return means the user saw the dialog and chose Cancel, which is respected.
        val elapsed = SystemClock.elapsedRealtime() - homeRoleRequestedAt
        if (!viewModel.isDefaultHome.value && elapsed < DIALOG_NOT_SHOWN_MS) openHomeSettings()
    }
    private var homeRoleRequestedAt = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Follows the system theme until settings load, then the theme chosen in them.
        val systemNight = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK ==
            Configuration.UI_MODE_NIGHT_YES
        drawEdgeToEdge(lightSystemBars = !systemNight)
        setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val s = settings ?: return@setContent
            LensTheme(s.themeMode) {
                val lightBars = MaterialTheme.colorScheme.background.luminance() > 0.5f
                LaunchedEffect(lightBars) { setLightSystemBars(lightBars) }
                CompositionLocalProvider(LocalAppGate provides gate) {
                    SettingsApp(
                        settingsViewModel = viewModel,
                        onSetDefaultHome = ::requestDefaultHome,
                        onShowApps = ::showApps,
                        onExit = ::finish,
                        proViewModel = proViewModel,
                    )
                }
            }
        }
    }

    private fun requestDefaultHome() {
        try {
            homeRoleRequestedAt = SystemClock.elapsedRealtime()
            homeRoleRequest.launch(viewModel.homeRoleRequestIntent())
        } catch (_: ActivityNotFoundException) {
            openHomeSettings()
        }
    }

    private fun openHomeSettings() {
        try {
            startActivity(Intent(android.provider.Settings.ACTION_HOME_SETTINGS))
        } catch (_: ActivityNotFoundException) {
            startActivity(Intent(android.provider.Settings.ACTION_SETTINGS))
        }
    }

    /** Opens the lens directly, so it can be tried without making Lens the default home app. */
    private fun showApps() {
        startActivity(Intent(this, HomeActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private companion object {
        const val DIALOG_NOT_SHOWN_MS = 500L
    }
}
