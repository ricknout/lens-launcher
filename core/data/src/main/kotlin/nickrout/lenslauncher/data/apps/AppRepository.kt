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
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.stateIn
import nickrout.lenslauncher.data.db.AppPrefsDao
import nickrout.lenslauncher.data.di.ApplicationScope
import nickrout.lenslauncher.data.settings.SettingsRepository

interface AppRepository {

    /** Every launchable app, sorted per settings, including hidden ones. Null until the first load. */
    val apps: StateFlow<List<AppEntry>?>

    suspend fun setHidden(key: AppKey, hidden: Boolean)

    suspend fun unhideAll()

    suspend fun recordLaunch(key: AppKey)
}

@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class DefaultAppRepository @Inject constructor(
    private val source: AppSource,
    private val dao: AppPrefsDao,
    settings: SettingsRepository,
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
        settings.settings.map { it.sortType }.distinctUntilChanged(),
    ) { apps, prefs, sortType ->
        val prefsById = prefs.associateBy { it.id }
        val entries = apps.map { app ->
            val pref = prefsById[app.key.id]
            AppEntry(
                app = app,
                hidden = pref?.hidden ?: false,
                openCount = pref?.openCount ?: 0,
                lastOpenedAt = pref?.lastOpenedAt,
            )
        }
        AppSorter.sort(entries, sortType)
    }.stateIn(scope, SharingStarted.WhileSubscribed(KEEP_ALIVE_MS), null)

    override suspend fun setHidden(key: AppKey, hidden: Boolean) = dao.setHidden(key.id, hidden)

    override suspend fun unhideAll() = dao.unhideAll()

    override suspend fun recordLaunch(key: AppKey) = dao.recordOpened(key.id, clock.millis())

    private companion object {
        /** Keep the loaded list while Home briefly stops, e.g. when launching an app. */
        const val KEEP_ALIVE_MS = 5 * 60_000L
    }
}
