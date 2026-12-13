package nickrout.lenslauncher.apps

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import nickrout.lenslauncher.data.apps.AppEntry
import nickrout.lenslauncher.data.apps.AppKey
import nickrout.lenslauncher.data.settings.ThemeMode
import nickrout.lenslauncher.fakeApp
import nickrout.lenslauncher.settings.AppsScreen
import nickrout.lenslauncher.settings.AppsUiState
import nickrout.lenslauncher.settings.pro.ProFeature
import nickrout.lenslauncher.theme.LensTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowToast

/** Asks nothing, answering each request as told and keeping what was asked. */
private class FakeAuthenticator(var hasScreenLock: Boolean = true, var answer: Boolean = true) : Authenticator {
    val asked = mutableListOf<Pair<String, String?>>()

    override fun available() = hasScreenLock

    override suspend fun authenticate(title: String, subtitle: String?): Boolean {
        asked += title to subtitle
        return answer
    }
}

/** Lets through what [answer] says, keeping what was asked. */
private class FakeGate(var answer: Boolean = true) : AppGate {
    val opened = mutableListOf<AppKey>()
    val changed = mutableListOf<Pair<AppKey, Boolean>>()

    override suspend fun mayOpen(key: AppKey, label: String, locked: Boolean): Boolean {
        if (locked) opened += key
        return !locked || answer
    }

    override suspend fun mayChangeLock(key: AppKey, label: String, lock: Boolean): Boolean {
        changed += key to lock
        return answer
    }
}

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xhdpi")
class AppLockTest {

    @get:Rule val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val authenticator = FakeAuthenticator()
    private val unlocked = UnlockedApps(context)
    private val gate = LockGate(context, authenticator, unlocked)
    private val camera = AppEntry(fakeApp(0, "Camera"))
    private val maps = AppEntry(fakeApp(1, "Maps"))

    @Test
    fun unlockedApp_opensWithoutAsking() = runTest {
        assertThat(gate.mayOpen(camera.app.key, "Camera", locked = false)).isTrue()
        assertThat(authenticator.asked).isEmpty()
    }

    @Test
    fun lockedApp_asks_thenOpensWithoutAskingUntilTheScreenTurnsOff() = runTest {
        assertThat(gate.mayOpen(camera.app.key, "Camera", locked = true)).isTrue()
        assertThat(authenticator.asked).containsExactly("Unlock Camera" to null)

        assertThat(gate.mayOpen(camera.app.key, "Camera", locked = true)).isTrue()
        assertThat(authenticator.asked).hasSize(1)

        context.sendBroadcast(Intent(Intent.ACTION_SCREEN_OFF))
        shadowOf(android.os.Looper.getMainLooper()).idle()
        gate.mayOpen(camera.app.key, "Camera", locked = true)
        assertThat(authenticator.asked).hasSize(2)
    }

    @Test
    fun lockedApp_cancelled_staysShut_andAsksAgain() = runTest {
        authenticator.answer = false
        assertThat(gate.mayOpen(camera.app.key, "Camera", locked = true)).isFalse()
        assertThat(gate.mayOpen(camera.app.key, "Camera", locked = true)).isFalse()
        assertThat(authenticator.asked).hasSize(2)
    }

    @Test
    fun unlockingOneApp_leavesTheOthersLocked() = runTest {
        gate.mayOpen(camera.app.key, "Camera", locked = true)
        gate.mayOpen(maps.app.key, "Maps", locked = true)
        assertThat(authenticator.asked.map { it.first }).containsExactly("Unlock Camera", "Unlock Maps")
    }

    @Test
    fun lockedApp_withNoScreenLockLeft_opens() = runTest {
        authenticator.hasScreenLock = false
        assertThat(gate.mayOpen(camera.app.key, "Camera", locked = true)).isTrue()
        assertThat(authenticator.asked).isEmpty()
    }

    @Test
    fun locking_asksAndExplains_andTheAppThenOpensWithoutAsking() = runTest {
        assertThat(gate.mayChangeLock(camera.app.key, "Camera", lock = true)).isTrue()
        assertThat(authenticator.asked).containsExactly(
            "Lock Camera" to "Opening it from Lens Launcher will ask for your fingerprint, face or screen lock",
        )
        gate.mayOpen(camera.app.key, "Camera", locked = true)
        assertThat(authenticator.asked).hasSize(1)
    }

    @Test
    fun removingALock_asks() = runTest {
        authenticator.answer = false
        assertThat(gate.mayChangeLock(camera.app.key, "Camera", lock = false)).isFalse()
        assertThat(authenticator.asked).containsExactly("Remove lock from Camera" to null)
    }

    @Test
    fun locking_withNoScreenLock_saysToSetOne() = runTest {
        authenticator.hasScreenLock = false
        assertThat(gate.mayChangeLock(camera.app.key, "Camera", lock = true)).isFalse()
        assertThat(authenticator.asked).isEmpty()
        assertThat(ShadowToast.getTextOfLatestToast()).isEqualTo("Set a screen lock in Settings to lock apps")
    }

    private fun apps(
        entries: List<AppEntry>,
        gate: AppGate = OpenGate,
        proOffered: Boolean = true,
        proLocked: Boolean = false,
        onOpen: (AppKey) -> Unit = {},
        onLockChange: (AppKey, Boolean) -> Unit = { _, _ -> },
        onLocked: (ProFeature) -> Unit = {},
        dark: Boolean = false,
    ) = themed(dark) {
        CompositionLocalProvider(LocalAppGate provides gate) {
            AppsScreen(
                state = AppsUiState(loading = false, apps = entries, proOffered = proOffered, proLocked = proLocked),
                onQueryChange = {},
                onVisibleChange = { _, _ -> },
                onShowAll = {},
                onSortTypeChange = {},
                onAppInfo = {},
                onUninstall = {},
                onBack = {},
                onLocked = onLocked,
                onOpen = onOpen,
                onLockChange = onLockChange,
            )
        }
    }

    private fun themed(dark: Boolean, content: @Composable () -> Unit) {
        compose.setContent {
            LensTheme(if (dark) ThemeMode.DARK else ThemeMode.LIGHT, dynamicColor = false, content = content)
        }
    }

    @Test
    fun apps_lockedApp_opensOnlyOnceTheGateLetsIt() {
        val fake = FakeGate(answer = false)
        val opened = mutableListOf<AppKey>()
        apps(listOf(camera.copy(locked = true), maps), gate = fake, onOpen = { opened += it })
        compose.onNodeWithText("Camera").performClick()
        compose.waitForIdle()
        assertThat(fake.opened).containsExactly(camera.app.key)
        assertThat(opened).isEmpty()

        fake.answer = true
        compose.onNodeWithText("Camera").performClick()
        compose.onNodeWithText("Maps").performClick()
        compose.waitForIdle()
        assertThat(opened).containsExactly(camera.app.key, maps.app.key).inOrder()
    }

    @Test
    fun apps_lock_changesOnlyOnceTheGateLetsIt() {
        val fake = FakeGate(answer = false)
        val changes = mutableListOf<Pair<AppKey, Boolean>>()
        apps(listOf(camera), gate = fake, onLockChange = { key, lock -> changes += key to lock })
        compose.onNodeWithContentDescription("More options").performClick()
        compose.onNodeWithText("Lock").performClick()
        compose.waitForIdle()
        assertThat(fake.changed).containsExactly(camera.app.key to true)
        assertThat(changes).isEmpty()

        fake.answer = true
        compose.onNodeWithContentDescription("More options").performClick()
        compose.onNodeWithText("Lock").performClick()
        compose.waitForIdle()
        assertThat(changes).containsExactly(camera.app.key to true)
    }

    @Test
    fun apps_lockedApp_saysSo_andItsMenuRemovesTheLock() {
        val changes = mutableListOf<Pair<AppKey, Boolean>>()
        apps(listOf(camera.copy(locked = true)), onLockChange = { key, lock -> changes += key to lock })
        compose.onNodeWithText("Locked").assertExists()
        compose.onNodeWithContentDescription("More options").performClick()
        compose.onNodeWithText("Lock").assertDoesNotExist()
        compose.onNodeWithText("Remove lock").performClick()
        compose.waitForIdle()
        assertThat(changes).containsExactly(camera.app.key to false)
    }

    @Test
    fun apps_lockWithoutPro_opensPro() {
        var locked: ProFeature? = null
        apps(listOf(camera), proLocked = true, onLocked = { locked = it })
        compose.onNodeWithContentDescription("More options").performClick()
        compose.onAllNodesWithText("Pro").assertCountEquals(2)
        compose.onNodeWithText("Lock").performClick()
        assertThat(locked).isEqualTo(ProFeature.LOCKED_APPS)
    }

    @Test
    fun apps_lockNotOffered_isntListed() {
        apps(listOf(camera), proOffered = false)
        compose.onNodeWithContentDescription("More options").performClick()
        compose.onNodeWithText("App info").assertExists()
        compose.onNodeWithText("Lock").assertDoesNotExist()
    }

    @OptIn(ExperimentalRoborazziApi::class)
    @Test
    fun screenshot_lockedAppAndItsMenu() {
        apps(listOf(camera.copy(locked = true), maps), dark = true)
        compose.onAllNodesWithContentDescription("More options")[0].performClick()
        compose.waitForIdle()
        // The whole screen, as the menu is a window of its own.
        captureScreenRoboImage("src/test/screenshots/settings_apps_locked.png")
    }
}
