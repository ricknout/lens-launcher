package nickrout.lenslauncher.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import kotlinx.coroutines.launch
import nickrout.lenslauncher.R
import nickrout.lenslauncher.data.apps.AppSearch
import nickrout.lenslauncher.lens.LensItem
import nickrout.lenslauncher.settings.components.AppIcon
import nickrout.lenslauncher.settings.components.GridUnit
import nickrout.lenslauncher.settings.components.PageMargin
import nickrout.lenslauncher.settings.components.SearchField
import nickrout.lenslauncher.settings.components.SearchFieldBottomPadding
import nickrout.lenslauncher.settings.components.contentCenteringInset

/**
 * Search on home: a field, focused with the keyboard up, over every app (hidden ones too), best matches first (see
 * [AppSearch.rank]). Tapping an app opens it, and the keyboard's search action opens the first. [onOpen] says whether
 * it opened (a locked app may not), and search closes once one does. Back closes it.
 *
 * @param initialQuery what's typed already, as when typing on a keyboard opened search
 */
@Composable
fun SearchPage(
    items: List<LensItem>,
    initialQuery: String,
    onOpen: suspend (LensItem) -> Boolean,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var query by remember { mutableStateOf(initialQuery) }
    val results = remember(items, query) { AppSearch.rank(items, query) { it.label } }
    val scope = rememberCoroutineScope()
    val focus = remember { FocusRequester() }
    fun open(item: LensItem) {
        scope.launch { if (onOpen(item)) onClose() }
    }
    BackHandler(onBack = onClose)
    LaunchedEffect(Unit) { focus.requestFocus() }
    val colors = MaterialTheme.colorScheme
    Column(
        modifier
            .fillMaxSize()
            .background(colors.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding()
            // As wide as a settings page at most, centered on a wide screen.
            .padding(horizontal = contentCenteringInset()),
    ) {
        SearchField(
            query = initialQuery,
            onQueryChange = { query = it },
            placeholder = stringResource(R.string.search_apps),
            onSearch = { results.firstOrNull()?.let(::open) },
            modifier = Modifier
                .padding(start = PageMargin, end = PageMargin, top = GridUnit * 2, bottom = SearchFieldBottomPadding)
                .focusRequester(focus),
        )
        if (results.isEmpty()) {
            Text(
                stringResource(R.string.no_apps_found),
                color = colors.secondary,
                modifier = Modifier.padding(horizontal = PageMargin, vertical = GridUnit * 2),
            )
        }
        LazyColumn(Modifier.fillMaxWidth(), contentPadding = PaddingValues(bottom = GridUnit * 2)) {
            items(results, key = { it.key.id }) { item ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(GridUnit * 2),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { open(item) }
                        .padding(horizontal = PageMargin, vertical = GridUnit * 2),
                ) {
                    AppIcon(remember(item.icon) { item.icon.asImageBitmap() }, GridUnit * 5)
                    Text(item.label, color = colors.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}
