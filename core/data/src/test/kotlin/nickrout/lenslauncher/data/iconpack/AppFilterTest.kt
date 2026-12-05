package nickrout.lenslauncher.data.iconpack

import android.util.Xml
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import java.io.StringReader
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppFilterTest {

    private fun parse(xml: String): AppFilter {
        val parser = Xml.newPullParser()
        parser.setInput(StringReader(xml))
        return AppFilter.parse(parser)
    }

    @Test
    fun parsesAllElements() {
        val filter = parse(
            """
            <resources>
                <iconback img1="back_1" img2="back_2" />
                <iconmask img1="mask" />
                <iconupon img1="upon" />
                <scale factor="0.75" />
                <item component="ComponentInfo{com.a/com.a.Main}" drawable="a_icon" />
                <item component="ComponentInfo{com.b/com.b.Main}" drawable="b_icon" />
                <item component="ComponentInfo{com.a/com.a.Main}" drawable="a_duplicate" />
            </resources>
            """.trimIndent(),
        )
        assertThat(filter.backImages).containsExactly("back_1", "back_2").inOrder()
        assertThat(filter.maskImage).isEqualTo("mask")
        assertThat(filter.frontImage).isEqualTo("upon")
        assertThat(filter.scale).isEqualTo(0.75f)
        assertThat(filter.components).containsExactly(
            "ComponentInfo{com.a/com.a.Main}",
            "a_icon",
            "ComponentInfo{com.b/com.b.Main}",
            "b_icon",
        )
    }

    @Test
    fun malformedScale_defaultsToOne() {
        assertThat(parse("""<resources><scale factor="abc" /></resources>""").scale).isEqualTo(1f)
    }

    @Test
    fun itemsWithoutDrawable_areIgnored() {
        assertThat(parse("""<resources><item component="x" /></resources>""").components).isEmpty()
    }

    @Test
    fun emptyFile_yieldsEmptyFilter() {
        assertThat(parse("<resources/>")).isEqualTo(AppFilter())
    }
}
