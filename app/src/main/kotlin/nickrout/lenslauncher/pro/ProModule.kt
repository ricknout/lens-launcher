package nickrout.lenslauncher.pro

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Provider
import javax.inject.Singleton
import nickrout.lenslauncher.BuildConfig
import nickrout.lenslauncher.billing.PlayProRepository
import nickrout.lenslauncher.data.pro.ProRepository

/**
 * Debug builds can't buy Pro (Play only sells to the release package), so they unlock it from a switch instead.
 * Release builds sell it through Play once [BuildConfig.PRO_FOR_SALE] is on, and don't offer it until then.
 */
@Module
@InstallIn(SingletonComponent::class)
object ProModule {
    @Provides @Singleton
    fun proRepository(debug: Provider<DebugProRepository>, play: Provider<PlayProRepository>): ProRepository = when {
        BuildConfig.DEBUG -> debug.get()
        BuildConfig.PRO_FOR_SALE -> play.get()
        else -> NotOfferedProRepository
    }
}
