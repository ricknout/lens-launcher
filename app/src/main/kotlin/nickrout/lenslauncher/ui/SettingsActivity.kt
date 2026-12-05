package nickrout.lenslauncher.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.Text
import dagger.hilt.android.AndroidEntryPoint
import nickrout.lenslauncher.theme.LensTheme

/** Settings. Its class name is kept from 3.x so existing app-drawer shortcuts keep working. */
@AndroidEntryPoint
class SettingsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent { LensTheme { Text("Settings") } }
    }
}
