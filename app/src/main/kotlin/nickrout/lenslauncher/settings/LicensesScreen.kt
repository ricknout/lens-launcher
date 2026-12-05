@file:OptIn(ExperimentalMaterial3Api::class)

package nickrout.lenslauncher.settings

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.mikepenz.aboutlibraries.ui.compose.LibraryDefaults
import com.mikepenz.aboutlibraries.ui.compose.android.produceLibraries
import com.mikepenz.aboutlibraries.ui.compose.m3.LibrariesContainer
import com.mikepenz.aboutlibraries.ui.compose.m3.style.m3VariantColors
import com.mikepenz.aboutlibraries.ui.compose.style.LicenseHueResolver
import nickrout.lenslauncher.R

@Composable
fun LicensesScreen(onBack: () -> Unit) {
    val libraries = produceLibraries(R.raw.aboutlibraries)
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.about_licenses)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.navigate_back))
                    }
                },
            )
        },
    ) { padding ->
        val colors = MaterialTheme.colorScheme
        LibrariesContainer(
            libraries.value,
            Modifier.fillMaxSize().padding(padding),
            // AboutLibraries tints each licence chip with a hue offset from primary (Apache sits 60° below it),
            // which lands on magenta with a monochrome palette and is off-theme with any other. Use the same
            // tonal secondaryContainer as the app's other pills instead, and turn the per-licence hue off.
            variantColors = LibraryDefaults.m3VariantColors(
                licenseHueResolver = LicenseHueResolver.None,
                licenseBadgeContainer = colors.secondaryContainer,
                licenseBadgeContent = colors.onSecondaryContainer,
            ),
        )
    }
}
