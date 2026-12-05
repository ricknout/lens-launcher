package nickrout.lenslauncher.ui

import android.app.ActivityOptions
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.addCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.luminance
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import nickrout.lenslauncher.R
import nickrout.lenslauncher.data.launcher.HomeRole
import nickrout.lenslauncher.home.HomeEvent
import nickrout.lenslauncher.home.HomeScreen
import nickrout.lenslauncher.home.HomeViewModel
import nickrout.lenslauncher.lens.LensItem
import nickrout.lenslauncher.lens.toLensStyle
import nickrout.lenslauncher.theme.LensTheme

/** The home screen. Its class name is kept from 3.x so the default-home choice survives upgrades. */
@AndroidEntryPoint
class HomeActivity : ComponentActivity() {

    private val viewModel: HomeViewModel by viewModels()

    @Inject lateinit var homeRole: HomeRole
    private var resetKey by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        // Back does nothing on a home screen, but leaves the lens when it is being tried out from Settings.
        onBackPressedDispatcher.addCallback(this) {
            if (!homeRole.isDefaultHome()) finish()
        }

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            LensTheme(state.settings.themeMode, state.settings.dynamicColor) {
                val background = state.settings.toLensStyle(MaterialTheme.colorScheme).backgroundColor
                LaunchedEffect(background) {
                    val lightBars = background != null && background.luminance() > 0.5f
                    WindowCompat.getInsetsController(window, window.decorView).apply {
                        isAppearanceLightStatusBars = lightBars
                        isAppearanceLightNavigationBars = lightBars
                    }
                }
                HomeScreen(state = state, onLaunch = ::launch, resetKey = resetKey)
            }
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.events.collect { event ->
                    when (event) {
                        HomeEvent.AppNotFound ->
                            Toast.makeText(this@HomeActivity, R.string.error_app_not_found, Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.hasCategory(Intent.CATEGORY_HOME)) resetKey++
    }

    private fun launch(item: LensItem, bounds: Rect) {
        val root = window.decorView
        val location = IntArray(2).also(root::getLocationOnScreen)
        val left = bounds.left.roundToInt()
        val top = bounds.top.roundToInt()
        val width = bounds.width.roundToInt().coerceAtLeast(1)
        val height = bounds.height.roundToInt().coerceAtLeast(1)
        val screenBounds = android.graphics.Rect(
            left + location[0],
            top + location[1],
            left + location[0] + width,
            top + location[1] + height,
        )
        val options = ActivityOptions.makeClipRevealAnimation(root, left, top, width, height).toBundle()
        viewModel.launch(item.key, screenBounds, options)
    }
}
