package nickrout.lenslauncher.data.apps

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class FileCustomIconsTest {

    @Test
    fun centerSquare_cropsTheMiddleOfTheLongerSide() {
        assertThat(FileCustomIcons.centerSquare(4000, 3000)).isEqualTo(FileCustomIcons.Square(500, 0, 3000))
        assertThat(FileCustomIcons.centerSquare(1080, 1920)).isEqualTo(FileCustomIcons.Square(0, 420, 1080))
        assertThat(FileCustomIcons.centerSquare(500, 500)).isEqualTo(FileCustomIcons.Square(0, 0, 500))
    }

    @Test
    fun sampleSize_decodesNoSmallerThanTheStoredSize() {
        assertThat(FileCustomIcons.sampleSize(4000, 3000)).isEqualTo(4)
        assertThat(FileCustomIcons.sampleSize(864, 864)).isEqualTo(2)
        assertThat(FileCustomIcons.sampleSize(863, 2000)).isEqualTo(1)
        assertThat(FileCustomIcons.sampleSize(100, 100)).isEqualTo(1)
    }
}
