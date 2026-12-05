package nickrout.lenslauncher.data.apps

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class IconColorTest {

    private val transparent = 0x00000000
    private val white = 0xFFFFFFFF.toInt()
    private val black = 0xFF000000.toInt()
    private val red = 0xFFE53935.toInt()
    private val green = 0xFF43A047.toInt()
    private val blue = 0xFF1E88E5.toInt()
    private val gray = 0xFF9E9E9E.toInt()

    /** A 100-pixel icon made of [parts], each a colour and its pixel count. */
    private fun icon(vararg parts: Pair<Int, Int>): IntArray =
        parts.flatMap { (color, count) -> List(count) { color } }.toIntArray()

    private fun hueOf(vararg parts: Pair<Int, Int>) = IconColor.hue(IconColor.of(icon(*parts)))

    @Test
    fun solidColour_isThatHue() {
        assertThat(hueOf(red to 100)).isWithin(3f).of(IconColor.hue(red))
        assertThat(hueOf(blue to 100)).isWithin(3f).of(IconColor.hue(blue))
    }

    @Test
    fun colouredGlyphOnWhite_readsAsTheGlyphColour() {
        assertThat(IconColor.isNeutral(IconColor.of(icon(white to 85, green to 15)))).isFalse()
        assertThat(hueOf(white to 85, green to 15)).isWithin(3f).of(IconColor.hue(green))
    }

    @Test
    fun strongestColourWins_overMoreNumerousMutedPixels() {
        val mutedBlue = 0xFF7F8A99.toInt() // grey-blue, chroma ~0.1, below the pixel threshold
        assertThat(hueOf(mutedBlue to 70, red to 30)).isWithin(3f).of(IconColor.hue(red))
    }

    @Test
    fun gradient_averagesWithinTheDominantBand() {
        val orange = 0xFFFB8C00.toInt()
        val amber = 0xFFFFB300.toInt()
        val hue = hueOf(orange to 50, amber to 50)
        assertThat(hue).isGreaterThan(IconColor.hue(orange))
        assertThat(hue).isLessThan(IconColor.hue(amber))
    }

    @Test
    fun blackWhiteAndGreyIcons_areNeutral_withTheirLightness() {
        val blackIcon = IconColor.of(icon(black to 90, white to 10))
        val whiteIcon = IconColor.of(icon(white to 90, black to 10))
        assertThat(IconColor.isNeutral(blackIcon)).isTrue()
        assertThat(IconColor.isNeutral(whiteIcon)).isTrue()
        assertThat(IconColor.isNeutral(IconColor.of(icon(gray to 100)))).isTrue()
        assertThat(IconColor.lightness(whiteIcon)).isGreaterThan(IconColor.lightness(blackIcon))
    }

    @Test
    fun aTinyAccent_doesNotMakeAnIconColourful() {
        assertThat(IconColor.isNeutral(IconColor.of(icon(white to 98, red to 2)))).isTrue()
    }

    @Test
    fun transparentPixels_areIgnored() {
        assertThat(hueOf(transparent to 80, blue to 20)).isWithin(3f).of(IconColor.hue(blue))
        assertThat(IconColor.isNeutral(IconColor.of(icon(transparent to 100)))).isTrue()
    }
}
