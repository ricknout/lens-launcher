package nickrout.lenslauncher.store

import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import nickrout.lenslauncher.data.apps.AppRepository
import nickrout.lenslauncher.data.notifications.NotificationBadges
import nickrout.lenslauncher.data.settings.SettingsRepository
import nickrout.lenslauncher.data.widgets.WidgetRepository
import nickrout.lenslauncher.pro.DebugProRepository
import nickrout.lenslauncher.settings.LensPreviewDensity

/**
 * What StoreScreenshots (an instrumented test, run in the app's own process) uses to set Lens Launcher up as the
 * screenshots show it: its settings, Pro unlocked with the debug switch, the widgets page, notification counts, its
 * apps, to find one on the lens, and the lens preview's density. Debug builds only.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface StoreScreenshotsEntryPoint {
    fun apps(): AppRepository

    fun settings(): SettingsRepository

    fun debugPro(): DebugProRepository

    fun widgets(): WidgetRepository

    fun notificationBadges(): NotificationBadges

    fun lensPreviewDensity(): LensPreviewDensity
}
