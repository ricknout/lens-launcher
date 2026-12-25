package nickrout.lenslauncher.settings

import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import nickrout.lenslauncher.data.apps.AppEntry
import nickrout.lenslauncher.data.apps.AppGrouper
import nickrout.lenslauncher.data.apps.AppKey
import nickrout.lenslauncher.data.apps.AppRepository
import nickrout.lenslauncher.data.apps.CustomIcons
import nickrout.lenslauncher.data.apps.Folder
import nickrout.lenslauncher.data.apps.GroupKey
import nickrout.lenslauncher.data.apps.HomeNode
import nickrout.lenslauncher.data.apps.IconChange
import nickrout.lenslauncher.data.launcher.AppLauncher
import nickrout.lenslauncher.data.launcher.AppShortcut
import nickrout.lenslauncher.data.launcher.AppShortcuts
import nickrout.lenslauncher.data.pro.ProRepository
import nickrout.lenslauncher.data.pro.isPro
import nickrout.lenslauncher.data.settings.GroupingType
import nickrout.lenslauncher.data.settings.SettingsRepository
import nickrout.lenslauncher.data.settings.SortType
import nickrout.lenslauncher.home.GroupLabels

data class AppsUiState(
    val loading: Boolean = true,
    val query: String = "",
    val apps: List<AppEntry> = emptyList(),
    val hiddenCount: Int = 0,
    val sortType: SortType = SortType.LABEL_ASCENDING,
    val grouping: GroupingType = GroupingType.NONE,
    /** The whole list in groups, as the lens groups it; empty when apps aren't grouped or a search is showing. */
    val sections: List<AppSection> = emptyList(),
    /** The user's folders, in their order. */
    val folders: List<Folder> = emptyList(),
    /** Whether Pro features (the custom order, customizing apps) are offered at all: not before Pro is on sale. */
    val proOffered: Boolean = false,
    /** Whether Pro features need Pro, which isn't owned. */
    val proLocked: Boolean = true,
) {
    /** Apps can be dragged into order: the custom order is on and the whole list is showing. */
    val reorderable: Boolean get() = sortType == SortType.CUSTOM && query.isBlank()
}

/**
 * A run of apps on the Apps screen: a group under its [title], or apps outside any group, with no title. A group
 * that's one of the user's folders is [folder]; in Folders mode, a folder with no apps yet is a section of none.
 */
data class AppSection(val title: String?, val apps: List<AppEntry>, val folder: Folder? = null)

@HiltViewModel
class AppsViewModel @Inject constructor(
    private val appRepository: AppRepository,
    private val settingsRepository: SettingsRepository,
    private val appLauncher: AppLauncher,
    private val pro: ProRepository,
    private val appShortcuts: AppShortcuts,
    private val customIcons: CustomIcons,
    private val groupLabels: GroupLabels,
) : ViewModel() {

    private val query = MutableStateFlow("")

    val uiState: StateFlow<AppsUiState> = combine(
        appRepository.apps,
        appRepository.folders,
        settingsRepository.settings,
        query,
        pro.state,
    ) { apps, folders, settings, query, proState ->
        val all = apps.orEmpty()
        val locked = !proState.isPro
        // Without Pro, Pro groupings aren't applied (apps aren't grouped), so that's what the chip shows.
        val grouping = if (settings.grouping.isPro && locked) GroupingType.NONE else settings.grouping
        AppsUiState(
            loading = apps == null,
            query = query,
            apps = if (query.isBlank()) all else all.filter { it.app.label.contains(query.trim(), ignoreCase = true) },
            hiddenCount = all.count { it.hidden },
            // Without Pro the custom order isn't applied (apps sort by name), so that's what the chip shows.
            sortType = if (settings.sortType == SortType.CUSTOM &&
                locked
            ) {
                SortType.LABEL_ASCENDING
            } else {
                settings.sortType
            },
            grouping = grouping,
            sections = if (query.isBlank() &&
                grouping != GroupingType.NONE
            ) {
                sections(all, grouping, folders, settings.groupSingleApps)
            } else {
                emptyList()
            },
            folders = folders,
            proOffered = pro.offered,
            proLocked = locked,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppsUiState())

    /** [apps] grouped as on the lens, hidden ones too: each group in a section, and each run of loose apps in one. */
    private fun sections(
        apps: List<AppEntry>,
        grouping: GroupingType,
        folders: List<Folder>,
        singleApps: Boolean,
    ): List<AppSection> {
        val sections = mutableListOf<AppSection>()
        for (node in AppGrouper.group(apps, grouping, folders, singleApps)) {
            when (node) {
                is HomeNode.Group ->
                    sections += AppSection(
                        groupLabels.labelFor(node.key),
                        node.apps,
                        (node.key as? GroupKey.InFolder)?.folder,
                    )

                is HomeNode.App -> {
                    val last = sections.lastOrNull()
                    if (last != null && last.title == null) {
                        sections[sections.lastIndex] = last.copy(apps = last.apps + node.entry)
                    } else {
                        sections += AppSection(null, listOf(node.entry))
                    }
                }
            }
        }
        if (grouping == GroupingType.FOLDERS) {
            // Folders with no apps aren't on the lens, but they're listed last, so apps can be moved into them.
            val filled = sections.mapNotNullTo(HashSet()) { it.folder?.id }
            folders.filter { it.id !in filled }.forEach { sections += AppSection(it.name, emptyList(), it) }
        }
        return sections
    }

    fun setGrouping(grouping: GroupingType) {
        viewModelScope.launch { settingsRepository.update { it.copy(grouping = grouping) } }
    }

    /** Adds a folder called [name], and moves [moving] into it if given. */
    fun createFolder(name: String, moving: AppKey? = null) {
        viewModelScope.launch {
            val id = appRepository.createFolder(name)
            if (moving != null) appRepository.moveToFolder(moving, id)
        }
    }

    fun renameFolder(id: Long, name: String) {
        viewModelScope.launch { appRepository.renameFolder(id, name) }
    }

    fun deleteFolder(id: Long) {
        viewModelScope.launch { appRepository.deleteFolder(id) }
    }

    fun moveToFolder(key: AppKey, folderId: Long?) {
        viewModelScope.launch { appRepository.moveToFolder(key, folderId) }
    }

    /** Stores [keys] as the custom order and moves each app in [moves] into its folder (or none), as a drop does. */
    fun reorder(keys: List<AppKey>, moves: Map<AppKey, Long?>) {
        viewModelScope.launch {
            moves.forEach { (key, folder) -> appRepository.moveToFolder(key, folder) }
            appRepository.setOrder(keys)
        }
    }

    fun setQuery(value: String) {
        query.value = value
    }

    fun setVisible(key: AppKey, visible: Boolean) {
        viewModelScope.launch { appRepository.setHidden(key, !visible) }
    }

    fun setLocked(key: AppKey, locked: Boolean) {
        viewModelScope.launch { appRepository.setLocked(key, locked) }
    }

    fun showAll() {
        viewModelScope.launch { appRepository.unhideAll() }
    }

    fun setSortType(sortType: SortType) {
        viewModelScope.launch {
            // The first time, the custom order starts as the order on screen, so nothing jumps.
            val apps = appRepository.apps.value.orEmpty()
            if (sortType == SortType.CUSTOM && apps.none { it.position != null }) {
                appRepository.setOrder(apps.map { it.app.key })
            }
            settingsRepository.update { it.copy(sortType = sortType) }
        }
    }

    /** Stores [keys] as the custom order, first to last. */
    fun setOrder(keys: List<AppKey>) {
        viewModelScope.launch { appRepository.setOrder(keys) }
    }

    /** [key]'s shortcuts for its menu; none unless Lens Launcher is the home app. */
    suspend fun shortcuts(key: AppKey): List<AppShortcut> = appShortcuts.shortcutsFor(key)

    fun startShortcut(shortcut: AppShortcut) = appShortcuts.start(shortcut)

    /** Renames [key] and applies [icon]. @return false if a chosen image couldn't be read */
    suspend fun customize(key: AppKey, label: String?, icon: IconChange): Boolean =
        appRepository.customize(key, label, icon)

    /** [source] as an icon in the current shape, to preview before saving. */
    suspend fun previewIcon(source: Uri, sizePx: Int): Bitmap? =
        customIcons.preview(source, settingsRepository.settings.first().iconShape, sizePx)

    /** Opens [key], counting it as opened as the home grid does. @return false if it couldn't be opened */
    fun open(key: AppKey): Boolean = appLauncher.launch(key, null, null).also { opened ->
        if (opened) viewModelScope.launch { appRepository.recordLaunch(key) }
    }

    fun openAppInfo(key: AppKey) = appLauncher.openAppInfo(key)

    fun uninstall(key: AppKey) = appLauncher.uninstall(key)
}
