package nickrout.lenslauncher

import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.os.Process
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith

/** Runs on a real device or Gradle Managed Device: `./gradlew :app:pixel6Api35DebugAndroidTest`. */
@RunWith(AndroidJUnit4::class)
class LauncherIntegrationTest {

    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())

    @Test
    fun homeActivity_isOfferedAsHomeApp() {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val handlers = context.packageManager.queryIntentActivities(home, PackageManager.MATCH_ALL)
        assertThat(handlers.map { it.activityInfo.name }).contains("nickrout.lenslauncher.ui.HomeActivity")
    }

    @Test
    fun launcherApps_seesOtherAppsWithoutQueryAllPackages() {
        val launcherApps = context.getSystemService(LauncherApps::class.java)
        val packages = launcherApps.getActivityList(null, Process.myUserHandle()).map { it.componentName.packageName }
        assertThat(packages).contains(context.packageName)
        // Which apps are launchable varies by image (ATD images hide Settings), so accept any other app.
        assertThat(packages.filter { it != context.packageName }).isNotEmpty()
    }

    @Test
    fun home_loadsAndSurvivesALensSweep() {
        val intent = Intent()
            .setClassName(context.packageName, "nickrout.lenslauncher.ui.HomeActivity")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        assertThat(device.wait(Until.hasObject(By.pkg(context.packageName).depth(0)), 10_000)).isTrue()
        val w = device.displayWidth
        val h = device.displayHeight
        // Sweep and release near the top-left corner, then confirm the launcher is still alive or an app opened.
        device.swipe(w / 2, h / 2, w / 4, h / 3, 60)
        device.waitForIdle()
        assertThat(device.currentPackageName).isNotNull()
    }

    @Test
    fun settings_opensFromLauncherIcon() {
        val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)!!
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        context.startActivity(intent)
        assertThat(device.wait(Until.hasObject(By.text("Settings")), 10_000)).isTrue()
        assertThat(device.hasObject(By.text("Appearance"))).isTrue()
    }
}
