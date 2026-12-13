package nickrout.lenslauncher.data.apps

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class AppSearchTest {

    private val apps = listOf("Google Maps", "Maps", "Camera", "Café Bar", "Photomath", "Smart Map", "Mail")

    private fun search(query: String) = AppSearch.rank(apps, query) { it }

    @Test
    fun startsWith_thenAWordStartsWith_thenContains() {
        assertThat(search("map")).containsExactly("Maps", "Google Maps", "Smart Map").inOrder()
        assertThat(search("ma")).containsExactly("Maps", "Mail", "Google Maps", "Smart Map", "Photomath").inOrder()
    }

    @Test
    fun ignoresCaseAccentsAndSurroundingSpace() {
        assertThat(search("  CAFE ")).containsExactly("Café Bar")
        assertThat(search("café")).containsExactly("Café Bar")
    }

    @Test
    fun blankQuery_matchesEverythingInOrder() {
        assertThat(search(" ")).isEqualTo(apps)
    }

    @Test
    fun noMatch_isEmpty() {
        assertThat(search("zzz")).isEmpty()
    }
}
