package nickrout.lenslauncher.data.apps

import android.graphics.Bitmap
import android.net.Uri
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.stateIn
import nickrout.lenslauncher.data.db.AppPrefsDao
import nickrout.lenslauncher.data.db.FolderDao
import nickrout.lenslauncher.data.di.ApplicationScope
import nickrout.lenslauncher.data.pro.ProRepository
import nickrout.lenslauncher.data.pro.ProState
import nickrout.lenslauncher.data.pro.isPro
import nickrout.lenslauncher.data.settings.GroupingType
import nickrout.lenslauncher.data.settings.IconShape
import nickrout.lenslauncher.data.settings.SettingsRepository
import nickrout.lenslauncher.data.settings.SortType

/** What to do with an app's icon when customizing it. */
sealed interface IconChange {
    /** Leave it as it is. */
    data object Keep : IconChange

    /** Go back to the app's own icon. */
    data object Reset : IconChange

    /** Use the image at [source]. */
    data class Set(val source: Uri) : IconChange
}

interface AppRepository {

    /** Every launchable app, sorted per settings, including hidden ones. Null until the first load. */
    val apps: StateFlow<List<AppEntry>?>

    /** The user's folders, in their order. */
    val folders: StateFlow<List<Folder>>

    /**
     * Home's lens: the visible apps, gathered into groups per the grouping setting (none without Pro, if it's a Pro
     * one). Null until the first load.
     */
    val homeNodes: StateFlow<List<HomeNode>?>

    /** Adds a folder called [name] (trimmed and cut to [MAX_LABEL_LENGTH]). @return its ID */
    suspend fun createFolder(name: String): Long

    /** Renames the folder [id] to [name] (trimmed and cut to [MAX_LABEL_LENGTH]). */
    suspend fun renameFolder(id: Long, name: String)

    /** Deletes the folder [id], leaving its apps loose. */
    suspend fun deleteFolder(id: Long)

    /** Moves [key] into the folder [folderId], or out of any folder for null. */
    suspend fun moveToFolder(key: AppKey, folderId: Long?)

    suspend fun setHidden(key: AppKey, hidden: Boolean)

    suspend fun unhideAll()

    /** Locks or unlocks [key]: a locked app asks for the user's fingerprint, face or screen lock before it opens. */
    suspend fun setLocked(key: AppKey, locked: Boolean)

    /** Stores [keys] as the custom order, first to last. */
    suspend fun setOrder(keys: List<AppKey>)

    /**
     * Gives [key] the name [label] (trimmed and cut to [MAX_LABEL_LENGTH]; blank for its own name) and applies
     * [icon]. Shown only with Pro. @return false if a chosen image couldn't be read, leaving the icon as it was
     */
    suspend fun customize(key: AppKey, label: String?, icon: IconChange): Boolean

    companion object {
        const val MAX_LABEL_LENGTH = 30
    }

    suspend fun recordLaunch(key: AppKey)

    /**
     * App [key]'s icon as [apps] shows it, its own or the one the user chose, but at [sizePx], or null if it can't be
     * drawn. For the lens, which magnifies icons past the size they're loaded at.
     */
    suspend fun renderIcon(key: AppKey, sizePx: Int): Bitmap? = null
}

@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class DefaultAppRepository @Inject constructor(
    private val source: AppSource,
    private val dao: AppPrefsDao,
    private val folderDao: FolderDao,
    private val settings: SettingsRepository,
    pro: ProRepository,
    private val customIcons: CustomIcons,
    private val tones: IconTonesSource,
    private val clock: Clock,
    @ApplicationScope scope: CoroutineScope,
) : AppRepository {

    private val installed = combine(settings.settings, tones.tones) { s, t ->
        IconLook(s.iconShape, s.iconPack, t.takeIf { s.monochromeIcons })
    }
        .distinctUntilChanged()
        .flatMapLatest { look ->
            val changes = if (look.pack == null) source.changes else merge(source.changes, source.dateChanges)
            changes.flatMapLatest { flow { emit(source.loadApps(look.shape, look.pack, look.monochrome)) } }
        }

    /** What app icons are drawn with. */
    private data class IconLook(val shape: IconShape, val pack: String?, val monochrome: IconTones?)

    override val apps: StateFlow<List<AppEntry>?> = combine(
        installed,
        dao.observeAll(),
        effectiveSortType(settings, pro),
        isPro(pro),
        settings.settings.map { it.iconShape }.distinctUntilChanged(),
    ) { apps, prefs, sortType, isPro, shape ->
        val prefsById = prefs.associateBy { it.id }
        val entries = apps.map { app ->
            val pref = prefsById[app.key.id]
            AppEntry(
                app = if (isPro && pref != null) app.customized(pref.customLabel, pref.customIconAt, shape) else app,
                hidden = pref?.hidden ?: false,
                openCount = pref?.openCount ?: 0,
                lastOpenedAt = pref?.lastOpenedAt,
                position = pref?.position,
                customLabel = pref?.customLabel,
                customIcon = pref?.customIconAt != null,
                originalLabel = app.label,
                originalIcon = app.icon,
                locked = isPro && pref?.locked == true,
                folderId = pref?.folderId,
            )
        }
        AppSorter.sort(entries, sortType)
    }.stateIn(scope, SharingStarted.WhileSubscribed(KEEP_ALIVE_MS), null)

    override val folders: StateFlow<List<Folder>> = folderDao.observeAll()
        .map { all -> all.map { Folder(it.id, it.name, it.position) } }
        .stateIn(scope, SharingStarted.WhileSubscribed(KEEP_ALIVE_MS), emptyList())

    override val homeNodes: StateFlow<List<HomeNode>?> = combine(
        apps,
        folders,
        effectiveGrouping(settings, pro),
        settings.settings.map { it.groupSingleApps }.distinctUntilChanged(),
    ) { apps, folders, grouping, singleApps ->
        apps?.let { all -> AppGrouper.group(all.filterNot { it.hidden }, grouping, folders, singleApps) }
    }.stateIn(scope, SharingStarted.WhileSubscribed(KEEP_ALIVE_MS), null)

    override suspend fun createFolder(name: String): Long = folderDao.create(name.asName())

    override suspend fun renameFolder(id: Long, name: String) = folderDao.rename(id, name.asName())

    override suspend fun deleteFolder(id: Long) = folderDao.delete(id)

    override suspend fun moveToFolder(key: AppKey, folderId: Long?) = dao.setFolder(key.id, folderId)

    private fun String.asName() = trim().take(AppRepository.MAX_LABEL_LENGTH)

    override suspend fun setHidden(key: AppKey, hidden: Boolean) = dao.setHidden(key.id, hidden)

    override suspend fun unhideAll() = dao.unhideAll()

    override suspend fun setLocked(key: AppKey, locked: Boolean) = dao.setLocked(key.id, locked)

    override suspend fun setOrder(keys: List<AppKey>) = dao.setOrder(keys.map { it.id })

    override suspend fun recordLaunch(key: AppKey) = dao.recordOpened(key.id, clock.millis())

    override suspend fun renderIcon(key: AppKey, sizePx: Int): Bitmap? {
        val current = settings.settings.first()
        val monochrome = if (current.monochromeIcons) tones.tones.first() else null
        // A chosen icon shows only with Pro, so look at what's shown rather than what's stored.
        val custom = apps.value?.firstOrNull { it.app.key == key }?.let { it.app.icon !== it.originalIcon } == true
        return custom.takeIf { it }?.let { customIcons.renderOnce(key.id, current.iconShape, sizePx) }
            ?: source.renderIcon(key, sizePx, current.iconShape, current.iconPack, monochrome)
    }

    override suspend fun customize(key: AppKey, label: String?, icon: IconChange): Boolean {
        val iconSaved = when (icon) {
            IconChange.Keep -> true

            IconChange.Reset -> {
                customIcons.delete(key.id)
                dao.setCustomIcon(key.id, null)
                true
            }

            is IconChange.Set -> customIcons.save(key.id, icon.source).also { saved ->
                if (saved) dao.setCustomIcon(key.id, clock.millis())
            }
        }
        dao.setCustomLabel(key.id, label?.trim()?.take(AppRepository.MAX_LABEL_LENGTH)?.ifEmpty { null })
        return iconSaved
    }

    /** This app with the user's [label] and icon (saved at [iconAt]), where they've chosen them. */
    private suspend fun LauncherApp.customized(label: String?, iconAt: Long?, shape: IconShape): LauncherApp {
        val customIcon = iconAt?.let { customIcons.render(key.id, it, shape, icon.width) }
        if (label == null && customIcon == null) return this
        return copy(
            label = label ?: this.label,
            icon = customIcon ?: icon,
            dominantColor = customIcon?.let(IconRenderer::dominantColor) ?: dominantColor,
        )
    }

    private companion object {
        /** Whether Pro is owned, once that's known, so customizations don't flicker in at launch. */
        fun isPro(pro: ProRepository) =
            pro.state.filter { it != ProState.UNKNOWN }.map { it.isPro }.distinctUntilChanged()

        /**
         * The stored sort order, unless it's the Pro-only custom order without Pro (after a refund, say). Then apps
         * sort by name, while the custom order stays stored for if Pro comes back. Waits until Pro's state is known,
         * so the order doesn't jump at launch.
         */
        fun effectiveSortType(settings: SettingsRepository, pro: ProRepository) = combine(
            settings.settings.map { it.sortType },
            isPro(pro),
        ) { sortType, isPro -> if (sortType == SortType.CUSTOM && !isPro) SortType.LABEL_ASCENDING else sortType }
            .distinctUntilChanged()

        /**
         * The stored grouping, unless it's a Pro one without Pro. Then apps aren't grouped, while the setting and the
         * folders stay stored for if Pro comes back.
         */
        fun effectiveGrouping(settings: SettingsRepository, pro: ProRepository) = combine(
            settings.settings.map { it.grouping },
            isPro(pro),
        ) { grouping, isPro -> if (grouping.isPro && !isPro) GroupingType.NONE else grouping }
            .distinctUntilChanged()

        /** Keep the loaded list while Home briefly stops, e.g. when launching an app. */
        const val KEEP_ALIVE_MS = 5 * 60_000L
    }
}
