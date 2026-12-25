package nickrout.lenslauncher.lens

import android.graphics.Bitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import nickrout.lenslauncher.data.apps.AppKey
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SharpIconsTest {

    private val rendered = mutableListOf<Pair<AppKey, Int>>()
    private var renders: (AppKey, Int) -> Bitmap? = { _, size -> bitmap(size) }
    private val sharp = SharpIcons(CoroutineScope(Dispatchers.Unconfined), { key, size ->
        rendered += key to size
        renders(key, size)
    }, Dispatchers.Unconfined)
    private val style = LensStyle()

    private fun bitmap(size: Int) = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)

    private fun app(name: String, icon: Bitmap = bitmap(BASE)) = LensItem(AppKey(name, "$name.Main", 0), name, icon)

    @Test
    fun anIconDrawnAboutItsOwnSize_isDrawnAsItIs() {
        val app = app("a")
        assertThat(sharp.iconFor(app, app.icon, BASE * 1.05f, style)).isSameInstanceAs(app.icon)
        assertThat(rendered).isEmpty()
    }

    @Test
    fun aMagnifiedIcon_isRenderedAtTheFirstSizeCoveringIt_andThenDrawnFromThat() {
        val app = app("a")
        val first = sharp.iconFor(app, app.icon, BASE * 2f, style)
        assertThat(rendered).containsExactly(app.key to 225)
        val second = sharp.iconFor(app, app.icon, BASE * 2f, style)
        assertThat(second.width).isEqualTo(225)
        assertThat(first).isSameInstanceAs(second)
        assertThat(rendered).hasSize(1)
    }

    @Test
    fun whileALargerCopyRenders_theLargestMadeStandsIn() {
        val app = app("a")
        val small = sharp.iconFor(app, app.icon, BASE * 1.4f, style)
        renders = { _, _ -> null }
        val large = sharp.iconFor(app, app.icon, BASE * 3f, style)
        assertThat(large).isSameInstanceAs(small)
    }

    @Test
    fun anIconThatCantBeRendered_isntAskedForAgain() {
        renders = { _, _ -> null }
        val app = app("a")
        assertThat(sharp.iconFor(app, app.icon, BASE * 2f, style)).isSameInstanceAs(app.icon)
        assertThat(sharp.iconFor(app, app.icon, BASE * 2f, style)).isSameInstanceAs(app.icon)
        assertThat(rendered).hasSize(1)
    }

    @Test
    fun aNewLoadedIcon_getsNewCopies() {
        val app = app("a")
        sharp.iconFor(app, app.icon, BASE * 2f, style)
        val reloaded = app.copy(icon = bitmap(BASE))
        sharp.iconFor(reloaded, reloaded.icon, BASE * 2f, style)
        assertThat(rendered).hasSize(2)
    }

    @Test
    fun aMagnifiedGroup_isAFolderOfItsAppsRenderedSharp() {
        val apps = listOf(app("a"), app("b"))
        val group = LensItem(AppKey("group", "a", 0), "A", bitmap(BASE), children = apps)
        val icon = sharp.iconFor(group, group.icon, BASE * 2f, style)
        assertThat(icon.width).isEqualTo(225)
        assertThat(rendered.map { it.first }).containsExactly(apps[0].key, apps[1].key)
    }

    private companion object {
        const val BASE = 100
    }
}
