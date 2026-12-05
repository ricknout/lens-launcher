package nickrout.lenslauncher.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LegacyDataCleanupTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun deletesLegacyDatabaseAndPreferences() {
        context.openOrCreateDatabase("app_persistent.db", Context.MODE_PRIVATE, null).close()
        val prefsName = "${context.packageName}_preferences"
        context.getSharedPreferences(prefsName, Context.MODE_PRIVATE).edit().putFloat("distortion_factor", 3f).commit()

        LegacyDataCleanup(context).run()

        assertThat(context.getDatabasePath("app_persistent.db").exists()).isFalse()
        assertThat(context.getSharedPreferences(prefsName, Context.MODE_PRIVATE).all).isEmpty()
    }

    @Test
    fun isSafeWhenNothingToClean() {
        LegacyDataCleanup(context).run()
    }
}
