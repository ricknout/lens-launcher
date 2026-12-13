package nickrout.lenslauncher.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import nickrout.lenslauncher.R
import nickrout.lenslauncher.data.apps.AppSearch
import nickrout.lenslauncher.lens.LensAppMenuDropdown
import nickrout.lenslauncher.lens.LensItem
import nickrout.lenslauncher.lens.LensMenuEntry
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
    /** An app's menu, opened by long-pressing its result, as holding on the lens opens it; none without. */
    loadMenu: (suspend (LensItem) -> List<LensMenuEntry>)? = null,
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
    // The menu open on a result: its app's key, and its entries.
    var menu by remember { mutableStateOf<Pair<Any, List<LensMenuEntry>>?>(null) }
    // A menu is placed as it opens, so the keyboard goes first: with it up, there's rarely room below the result, and
    // the menu would open above it, over the search field, and stay there once the keyboard closed.
    val keyboard = LocalSoftwareKeyboardController.current
    val density = LocalDensity.current
    val ime = WindowInsets.ime
    suspend fun keyboardGone() {
        keyboard?.hide()
        withTimeoutOrNull(KEYBOARD_WAIT_MS) { snapshotFlow { ime.getBottom(density) }.first { it == 0 } }
    }
    // Touch ripples and the like in the page's primary color, as in settings (black by default, unseen in dark).
    CompositionLocalProvider(LocalContentColor provides colors.primary) {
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
                    .padding(
                        start = PageMargin,
                        end = PageMargin,
                        top = GridUnit * 2,
                        bottom = SearchFieldBottomPadding,
                    )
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
                    SearchResult(
                        item = item,
                        onOpen = { open(item) },
                        onMenu = loadMenu?.let { load ->
                            {
                                scope.launch {
                                    val entries = load(item)
                                    keyboardGone()
                                    menu = item.key to entries
                                }
                            }
                        },
                        menu = menu?.takeIf { it.first == item.key }?.second,
                        onMenuDismiss = { menu = null },
                    )
                }
            }
        }
    }
}

/** How long a menu waits for the keyboard to close before opening anyway. */
private const val KEYBOARD_WAIT_MS = 1_000L

/** One app in the results: a tap opens it, and a long press opens its [menu] with [onMenu], if it has one. */
@Composable
private fun SearchResult(
    item: LensItem,
    onOpen: () -> Unit,
    onMenu: (() -> Unit)?,
    menu: List<LensMenuEntry>?,
    onMenuDismiss: () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    Box {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(GridUnit * 2),
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(
                    onLongClickLabel = if (onMenu != null) stringResource(R.string.more_options) else null,
                    onLongClick = onMenu?.let { show ->
                        {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            show()
                        }
                    },
                    onClick = onOpen,
                )
                .padding(horizontal = PageMargin, vertical = GridUnit * 2),
        ) {
            AppIcon(remember(item.icon) { item.icon.asImageBitmap() }, GridUnit * 5)
            Text(
                item.label,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        LensAppMenuDropdown(
            menu.orEmpty(),
            expanded = menu != null,
            onDismiss = onMenuDismiss,
            offset = DpOffset(PageMargin, 0.dp),
        )
    }
}
