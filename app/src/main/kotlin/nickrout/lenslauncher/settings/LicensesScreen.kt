package nickrout.lenslauncher.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.mikepenz.aboutlibraries.Libs
import com.mikepenz.aboutlibraries.entity.Library
import com.mikepenz.aboutlibraries.ui.compose.android.produceLibraries
import com.mikepenz.aboutlibraries.ui.compose.m3.LibrariesContainer
import nickrout.lenslauncher.R
import nickrout.lenslauncher.settings.components.GridUnit
import nickrout.lenslauncher.settings.components.LensTopBar
import nickrout.lenslauncher.settings.components.PageMargin
import nickrout.lenslauncher.settings.components.SettingRow
import nickrout.lenslauncher.settings.components.centered
import nickrout.lenslauncher.settings.components.contentCenteringInset

/**
 * Every bundled library, laid out like the other settings pages: the page title, then one row per library with
 * its name, authors and version, and its licenses as secondary pills. Tapping a row shows its license text.
 */
@Composable
fun LicensesScreen(onBack: () -> Unit) {
    val libraries by produceLibraries(R.raw.aboutlibraries)
    LicensesScreen(libraries, onBack)
}

/** The screen for already-parsed [libraries], or an empty list while they're null (still loading). */
@Composable
internal fun LicensesScreen(libraries: Libs?, onBack: () -> Unit) {
    val title = stringResource(R.string.about_licenses)
    val listState = rememberLazyListState()
    val titleScrolledAway by remember { derivedStateOf { listState.firstVisibleItemIndex > 0 } }
    var shown by remember { mutableStateOf<Library?>(null) }
    val colors = MaterialTheme.colorScheme
    val inset = contentCenteringInset()
    Scaffold(
        containerColor = colors.background,
        topBar = {
            LensTopBar(
                title = title,
                showTitle = titleScrolledAway,
                onBack = onBack,
                contentInset = inset,
            )
        },
    ) { padding ->
        LibrariesContainer(
            libraries,
            Modifier.fillMaxSize(),
            contentPadding = padding.centered(inset),
            lazyListState = listState,
            header = {
                item(key = "page-title") {
                    Text(
                        title,
                        style = MaterialTheme.typography.headlineLarge,
                        color = colors.primary,
                        modifier = Modifier.semantics { heading() }.padding(
                            start = PageMargin,
                            end = PageMargin,
                            top = GridUnit * 2,
                            bottom = GridUnit * 3,
                        ),
                    )
                }
            },
            libraryRow = { _, library, _, _, _ -> LibraryRow(library, onClick = { shown = library }) },
        )
    }
    shown?.let { library ->
        AlertDialog(
            onDismissRequest = { shown = null },
            containerColor = colors.background,
            titleContentColor = colors.primary,
            textContentColor = colors.secondary,
            title = { Text(library.name) },
            text = {
                Text(
                    library.licenses.mapNotNull { it.licenseContent ?: it.url }.joinToString("\n\n"),
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                )
            },
            confirmButton = { TextButton(onClick = { shown = null }) { Text(stringResource(R.string.done)) } },
        )
    }
}

@Composable
private fun LibraryRow(library: Library, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val authors = library.developers.mapNotNull { it.name }.joinToString().ifEmpty { library.organization?.name }
    SettingRow(
        title = library.name,
        modifier = Modifier.clickable(onClick = onClick),
        summary = {
            authors?.let { Text(it) }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(GridUnit),
                verticalArrangement = Arrangement.spacedBy(GridUnit),
                modifier = Modifier.padding(top = GridUnit),
            ) {
                library.licenses.forEach { license ->
                    Surface(shape = CircleShape, color = colors.secondary, contentColor = colors.background) {
                        Text(
                            license.name,
                            modifier = Modifier.padding(horizontal = GridUnit * 2, vertical = GridUnit / 2),
                        )
                    }
                }
            }
        },
        trailing = library.artifactVersion?.let { version -> { Text(version) } },
    )
}
