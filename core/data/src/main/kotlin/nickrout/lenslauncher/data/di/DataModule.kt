package nickrout.lenslauncher.data.di

import android.content.Context
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.os.UserManager
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room.Room
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.time.Clock
import javax.inject.Qualifier
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import nickrout.lenslauncher.data.apps.AppRepository
import nickrout.lenslauncher.data.apps.AppSource
import nickrout.lenslauncher.data.apps.CustomIcons
import nickrout.lenslauncher.data.apps.DefaultAppRepository
import nickrout.lenslauncher.data.apps.FileCustomIcons
import nickrout.lenslauncher.data.apps.IconTonesSource
import nickrout.lenslauncher.data.apps.LauncherAppsSource
import nickrout.lenslauncher.data.apps.ThemeIconTones
import nickrout.lenslauncher.data.db.AppPrefsDao
import nickrout.lenslauncher.data.db.FolderDao
import nickrout.lenslauncher.data.db.LensDatabase
import nickrout.lenslauncher.data.db.WidgetDao
import nickrout.lenslauncher.data.iconpack.AndroidIconPackRepository
import nickrout.lenslauncher.data.iconpack.IconPackRepository
import nickrout.lenslauncher.data.launcher.AndroidAppLauncher
import nickrout.lenslauncher.data.launcher.AndroidAppShortcuts
import nickrout.lenslauncher.data.launcher.AndroidHomeRole
import nickrout.lenslauncher.data.launcher.AppLauncher
import nickrout.lenslauncher.data.launcher.AppShortcuts
import nickrout.lenslauncher.data.launcher.HomeRole
import nickrout.lenslauncher.data.pro.ProStore
import nickrout.lenslauncher.data.settings.DataStoreSettingsRepository
import nickrout.lenslauncher.data.settings.SettingsRepository
import nickrout.lenslauncher.data.widgets.DefaultWidgetRepository
import nickrout.lenslauncher.data.widgets.WidgetRepository

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ApplicationScope

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class IoDispatcher

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class DefaultDispatcher

@Module
@InstallIn(SingletonComponent::class)
abstract class DataBindings {
    @Binds abstract fun appSource(impl: LauncherAppsSource): AppSource

    @Binds abstract fun iconTones(impl: ThemeIconTones): IconTonesSource

    @Binds abstract fun appShortcuts(impl: AndroidAppShortcuts): AppShortcuts

    @Binds abstract fun customIcons(impl: FileCustomIcons): CustomIcons

    @Binds abstract fun appRepository(impl: DefaultAppRepository): AppRepository

    @Binds abstract fun widgetRepository(impl: DefaultWidgetRepository): WidgetRepository

    @Binds abstract fun settingsRepository(impl: DataStoreSettingsRepository): SettingsRepository

    @Binds abstract fun appLauncher(impl: AndroidAppLauncher): AppLauncher

    @Binds abstract fun homeRole(impl: AndroidHomeRole): HomeRole

    @Binds abstract fun iconPackRepository(impl: AndroidIconPackRepository): IconPackRepository
}

@Module
@InstallIn(SingletonComponent::class)
object DataModule {

    @Provides @Singleton @ApplicationScope
    fun applicationScope(@DefaultDispatcher dispatcher: CoroutineDispatcher): CoroutineScope =
        CoroutineScope(SupervisorJob() + dispatcher)

    @Provides @IoDispatcher
    fun ioDispatcher(): CoroutineDispatcher = Dispatchers.IO

    @Provides @DefaultDispatcher
    fun defaultDispatcher(): CoroutineDispatcher = Dispatchers.Default

    @Provides
    fun clock(): Clock = Clock.systemUTC()

    @Provides @Singleton
    fun dataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        PreferenceDataStoreFactory.create { context.preferencesDataStoreFile("settings") }

    @Provides @Singleton @ProStore
    fun proDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        PreferenceDataStoreFactory.create { context.preferencesDataStoreFile("pro") }

    @Provides @Singleton
    fun database(@ApplicationContext context: Context): LensDatabase =
        Room.databaseBuilder(context, LensDatabase::class.java, LensDatabase.NAME).build()

    @Provides
    fun appPrefsDao(db: LensDatabase): AppPrefsDao = db.appPrefsDao()

    @Provides
    fun widgetDao(db: LensDatabase): WidgetDao = db.widgetDao()

    @Provides
    fun folderDao(db: LensDatabase): FolderDao = db.folderDao()

    @Provides
    fun launcherApps(@ApplicationContext context: Context): LauncherApps =
        context.getSystemService(LauncherApps::class.java)

    @Provides
    fun userManager(@ApplicationContext context: Context): UserManager =
        context.getSystemService(UserManager::class.java)

    @Provides
    fun packageManager(@ApplicationContext context: Context): PackageManager = context.packageManager
}
