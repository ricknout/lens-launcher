package nickrout.lenslauncher.baselineprofile

import android.content.Intent
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until

const val PACKAGE = "nickrout.lenslauncher"

/** Opens Home explicitly (Lens Launcher may not be the default home on the test device) and waits for the grid. */
fun MacrobenchmarkScope.startHome() {
    startActivityAndWait(Intent().setClassName(PACKAGE, "$PACKAGE.ui.HomeActivity"))
    device.waitForIdle()
}

/** Raises the lens and sweeps it across the grid, then lifts outside any icon's launch path. */
fun MacrobenchmarkScope.sweepLens() {
    val w = device.displayWidth
    val h = device.displayHeight
    device.swipe(w / 5, h / 4, w * 4 / 5, h * 3 / 4, 120)
    device.swipe(w * 4 / 5, h / 4, w / 5, h * 3 / 4, 120)
    device.pressHome()
}

fun MacrobenchmarkScope.openSettingsCategories() {
    startActivityAndWait(Intent().setClassName(PACKAGE, "$PACKAGE.ui.SettingsActivity"))
    device.wait(Until.hasObject(By.text("Lens")), 5_000)
    device.findObject(By.text("Lens"))?.click()
    device.waitForIdle()
    device.pressBack()
    device.findObject(By.text("Apps"))?.click()
    device.waitForIdle()
}
