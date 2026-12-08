package nickrout.lenslauncher.data.iconpack

import android.content.ComponentName
import android.util.Xml
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppFilterTest {

    private fun parse(xml: String): AppFilter = AppFilter.parse(Xml.newPullParser().apply { setInput(xml.reader()) })

    private val maps = ComponentName("com.google.android.apps.maps", "com.google.android.maps.MapsActivity")

    @Test
    fun parse_readsMappingsAndFallbackImages() {
        val filter = parse(
            """
            <resources>
                <iconback img1="back_a" img2="back_b" />
                <iconmask img1="mask" />
                <iconupon img1="front" />
                <scale factor="0.75" />
                <item component="ComponentInfo{com.google.android.apps.maps/com.google.android.maps.MapsActivity}"
                    drawable="maps" />
            </resources>
            """,
        )
        assertThat(filter.backImages).containsExactly("back_a", "back_b").inOrder()
        assertThat(filter.maskImage).isEqualTo("mask")
        assertThat(filter.frontImage).isEqualTo("front")
        assertThat(filter.scale).isEqualTo(0.75f)
        assertThat(filter.hasFallback).isTrue()
        assertThat(filter.drawableFor(maps, 1)).isEqualTo("maps")
    }

    @Test
    fun parse_firstMappingForAComponentWins() {
        val filter = parse(
            """
            <resources>
                <item component="ComponentInfo{com.google.android.apps.maps/com.google.android.maps.MapsActivity}"
                    drawable="maps" />
                <item component="ComponentInfo{com.google.android.apps.maps/com.google.android.maps.MapsActivity}"
                    drawable="maps_alt" />
            </resources>
            """,
        )
        assertThat(filter.drawableFor(maps, 1)).isEqualTo("maps")
    }

    @Test
    fun drawableFor_fallsBackToAnotherActivityOfTheSamePackage() {
        val filter = parse(
            """
            <resources>
                <item component="ComponentInfo{com.google.android.apps.maps/com.google.android.maps.OldActivity}"
                    drawable="maps" />
            </resources>
            """,
        )
        assertThat(filter.drawableFor(maps, 1)).isEqualTo("maps")
        assertThat(filter.drawableFor(ComponentName("com.other", "com.other.Main"), 1)).isNull()
    }

    @Test
    fun calendar_appendsTheDayOfTheMonth() {
        val calendar = ComponentName("com.google.android.calendar", "com.android.calendar.AllInOneActivity")
        val filter = parse(
            """
            <resources>
                <item component="ComponentInfo{com.google.android.calendar/com.android.calendar.AllInOneActivity}"
                    drawable="calendar" />
                <calendar component="ComponentInfo{com.google.android.calendar/com.android.calendar.AllInOneActivity}"
                    prefix="calendar_" />
            </resources>
            """,
        )
        assertThat(filter.drawableFor(calendar, 7)).isEqualTo("calendar_7")
    }

    @Test
    fun parse_toleratesTheFormsPacksActuallyUse() {
        val filter = parse(
            """
            <resources>
                <item component=" ComponentInfo{com.example.relative/.Main} " drawable="@drawable/relative" />
                <item component="com.example.bare/com.example.bare.Main" drawable="bare.png" />
                <item component="ComponentInfo{{com.example.typo/com.example.typo.Main}" drawable="typo" />
                <item component="ComponentInfo{:LAUNCHER_ACTION_APP_DRAWER}" drawable="drawer" />
                <item component="ComponentInfo{com.example.nodrawable/.Main}" />
                <scale factor="not a number" />
            </resources>
            """,
        )
        assertThat(filter.drawableFor(ComponentName("com.example.relative", "com.example.relative.Main"), 1))
            .isEqualTo("relative")
        assertThat(filter.drawableFor(ComponentName("com.example.bare", "com.example.bare.Main"), 1))
            .isEqualTo("bare")
        assertThat(filter.drawableFor(ComponentName("com.example.typo", "com.example.typo.Main"), 1))
            .isEqualTo("typo")
        assertThat(filter.size).isEqualTo(3)
        assertThat(filter.scale).isEqualTo(1f)
        assertThat(filter.hasFallback).isFalse()
    }

    @Test
    fun parse_keepsWhatPrecedesMalformedXml() {
        val filter = parse(
            """
            <resources>
                <item component="ComponentInfo{com.google.android.apps.maps/com.google.android.maps.MapsActivity}"
                    drawable="maps" />
                <item component="ComponentInfo{com.broken/.Main" drawable="broken" < />
            </resources>
            """,
        )
        assertThat(filter.drawableFor(maps, 1)).isEqualTo("maps")
    }
}
