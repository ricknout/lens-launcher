package nickrout.lenslauncher.data.apps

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
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.stateIn
import nickrout.lenslauncher.data.db.AppPrefsDao
import nickrout.lenslauncher.data.di.ApplicationScope
import nickrout.lenslauncher.data.pro.ProRepository
import nickrout.lenslauncher.data.pro.ProState
import nickrout.lenslauncher.data.pro.isPro
import nickrout.lenslauncher.data.settings.SettingsRepository
import nickrout.lenslauncher.data.settings.SortType

interface AppRepository {

    /** Every launchable app, sorted per settings, including hidden ones. Null until the first load. */
    val apps: StateFlow<List<AppEntry>?>

    suspend fun setHidden(key: AppKey, hidden: Boolean)

    suspend fun unhideAll()

    /** Stores [keys] as the custom order, first to last. */
    suspend fun setOrder(keys: List<AppKey>)

    suspend fun recordLaunch(key: AppKey)
}

@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class DefaultAppRepository @Inject constructor(
    private val source: AppSource,
    private val dao: AppPrefsDao,
    settings: SettingsRepository,
    pro: ProRepository,
    private val clock: Clock,
    @ApplicationScope scope: CoroutineScope,
) : AppRepository {

    private val installed = settings.settings
        .map { it.iconShape to it.iconPack }
        .distinctUntilChanged()
        .flatMapLatest { (shape, iconPack) ->
            val changes = if (iconPack == null) source.changes else merge(source.changes, source.dateChanges)
            changes.flatMapLatest { flow { emit(source.loadApps(shape, iconPack)) } }
        }

    override val apps: StateFlow<List<AppEntry>?> = combine(
        installed,
        dao.observeAll(),
        effectiveSortType(settings, pro),
    ) { apps, prefs, sortType ->
        val prefsById = prefs.associateBy { it.id }
        val entries = apps.map { app ->
            val pref = prefsById[app.key.id]
            AppEntry(
                app = app,
                hidden = pref?.hidden ?: false,
                openCount = pref?.openCount ?: 0,
                lastOpenedAt = pref?.lastOpenedAt,
                position = pref?.position,
            )
        }
        AppSorter.sort(entries, sortType)
    }.stateIn(scope, SharingStarted.WhileSubscribed(KEEP_ALIVE_MS), null)

    override suspend fun setHidden(key: AppKey, hidden: Boolean) = dao.setHidden(key.id, hidden)

    override suspend fun unhideAll() = dao.unhideAll()

    override suspend fun setOrder(keys: List<AppKey>) = dao.setOrder(keys.map { it.id })

    override suspend fun recordLaunch(key: AppKey) = dao.recordOpened(key.id, clock.millis())

    private companion object {
        /**
         * The stored sort order, unless it's the Pro-only custom order without Pro (after a refund, say). Then apps
         * sort by name, while the custom order stays stored for if Pro comes back. Waits until Pro's state is known,
         * so the order doesn't jump at launch.
         */
        fun effectiveSortType(settings: SettingsRepository, pro: ProRepository) = combine(
            settings.settings.map { it.sortType },
            pro.state.filter { it != ProState.UNKNOWN }.map { it.isPro },
        ) { sortType, isPro -> if (sortType == SortType.CUSTOM && !isPro) SortType.LABEL_ASCENDING else sortType }
            .distinctUntilChanged()

        /** Keep the loaded list while Home briefly stops, e.g. when launching an app. */
        const val KEEP_ALIVE_MS = 5 * 60_000L
    }
}
