package nickrout.lenslauncher.settings

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

@RunWith(AndroidJUnit4::class)
class WallpaperPickerTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun addHandler(packageName: String, activity: String, system: Boolean) {
        val packageManager = shadowOf(context.packageManager)
        packageManager.installPackage(
            PackageInfo().apply {
                this.packageName = packageName
                applicationInfo = ApplicationInfo().apply {
                    this.packageName = packageName
                    flags = if (system) ApplicationInfo.FLAG_SYSTEM else 0
                }
            },
        )
        val component = ComponentName(packageName, activity)
        packageManager.addActivityIfNotPresent(component)
        val filter = IntentFilter(Intent.ACTION_SET_WALLPAPER).apply { addCategory(Intent.CATEGORY_DEFAULT) }
        packageManager.addIntentFilterForActivity(component, filter)
    }

    @Test
    fun nothingCanSetAWallpaper_noIntent() {
        assertThat(WallpaperPicker.intent(context)).isNull()
    }

    @Test
    fun targetsTheSystemPicker_notPhotosOrLiveWallpapers() {
        addHandler("com.android.wallpaper.livepicker", "LiveWallpaperActivity", system = true)
        addHandler("com.google.android.apps.photos", "SetWallpaperActivity", system = true)
        addHandler("com.google.android.apps.wallpaper", "CustomizationPickerActivity", system = true)

        val intent = WallpaperPicker.intent(context)!!

        assertThat(intent.action).isEqualTo(Intent.ACTION_SET_WALLPAPER)
        assertThat(intent.component?.packageName).isEqualTo("com.google.android.apps.wallpaper")
        assertThat(intent.component?.className).isEqualTo("CustomizationPickerActivity")
    }

    @Test
    fun noRecognizablePicker_fallsBackToTheChooser() {
        addHandler("com.example.wallpapers", "PickActivity", system = false)
        addHandler("com.google.android.apps.photos", "SetWallpaperActivity", system = true)

        val intent = WallpaperPicker.intent(context)!!

        assertThat(intent.action).isEqualTo(Intent.ACTION_SET_WALLPAPER)
        assertThat(intent.component).isNull()
    }
}
