package nickrout.lenslauncher.settings

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertWithMessage
import java.io.File
import nickrout.lenslauncher.data.iconpack.AndroidIconPackRepository
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Android 11 and later hide other apps unless the manifest declares them in `<queries>`, so an icon pack intent
 * missing there finds nothing on most devices while still working on old ones.
 */
@RunWith(AndroidJUnit4::class)
class IconPackQueriesTest {

    @Test
    fun everyIconPackIntent_isDeclaredInTheManifestQueries() {
        val queries = File(
            "src/main/AndroidManifest.xml",
        ).readText().substringAfter("<queries>").substringBefore("</queries>")
        AndroidIconPackRepository.ICON_PACK_INTENTS.forEach { intent ->
            assertWithMessage("action of $intent").that(queries).contains("\"${intent.action}\"")
            intent.categories?.forEach { assertWithMessage("category of $intent").that(queries).contains("\"$it\"") }
        }
    }
}
