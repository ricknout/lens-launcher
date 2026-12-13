package nickrout.lenslauncher.data.widgets

import android.content.ComponentName
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import nickrout.lenslauncher.data.db.LensDatabase
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DefaultWidgetRepositoryTest {

    private val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), LensDatabase::class.java)
        .allowMainThreadQueries()
        .build()
    private val repository = DefaultWidgetRepository(db.widgetDao())

    @After fun tearDown() = db.close()

    private fun widget(id: Int, colSpan: Int = 2, rowSpan: Int = 2) =
        HomeWidget(id, colSpan, rowSpan, ComponentName("com.example", "com.example.Widget$id"), 0L)

    private suspend fun ids() = repository.widgets.first().map { it.id }

    @Test
    fun added_widgetsGoToTheEnd_andKeepTheirProvider() = runTest {
        repository.add(widget(7))
        repository.add(widget(3, colSpan = 1, rowSpan = 1))
        val widgets = repository.widgets.first()
        assertThat(widgets.map { it.id }).containsExactly(7, 3).inOrder()
        assertThat(widgets[1]).isEqualTo(widget(3, colSpan = 1, rowSpan = 1))
    }

    @Test
    fun reorder_resize_andRemove() = runTest {
        listOf(1, 2, 3).forEach { repository.add(widget(it)) }
        repository.reorder(listOf(3, 1, 2))
        assertThat(ids()).containsExactly(3, 1, 2).inOrder()
        repository.resize(1, colSpan = 1, rowSpan = 4)
        assertThat(repository.widgets.first().single { it.id == 1 }.let { it.colSpan to it.rowSpan })
            .isEqualTo(1 to 4)
        repository.remove(3)
        assertThat(ids()).containsExactly(1, 2).inOrder()
    }

    @Test
    fun removeApp_removesOnlyThatAppsWidgets_inThatProfile() = runTest {
        repository.add(widget(1))
        repository.add(HomeWidget(2, 2, 2, ComponentName("com.example", ".Short"), 0L))
        repository.add(HomeWidget(3, 2, 2, ComponentName("com.example", "com.example.Widget3"), 10L))
        repository.add(HomeWidget(4, 2, 2, ComponentName("com.example.more", "com.example.more.Widget"), 0L))
        repository.add(HomeWidget(5, 2, 2, ComponentName("comXexample", "comXexample.Widget"), 0L))
        assertThat(repository.removeApp("com.example", 0L)).containsExactly(1, 2)
        assertThat(ids()).containsExactly(3, 4, 5).inOrder()
        assertThat(repository.removeApp("com_example", 0L)).isEmpty()
    }

    @Test
    fun replace_keepsThePlaceAndSize() = runTest {
        listOf(1, 2, 3).forEach { repository.add(widget(it)) }
        repository.resize(2, colSpan = 1, rowSpan = 6)
        repository.replace(2, widget(9, colSpan = 2, rowSpan = 2))
        val widgets = repository.widgets.first()
        assertThat(widgets.map { it.id }).containsExactly(1, 9, 3).inOrder()
        assertThat(widgets[1].colSpan to widgets[1].rowSpan).isEqualTo(1 to 6)
    }

    @Test
    fun remap_handlesOverlappingIds() = runTest {
        listOf(1, 2, 3).forEach { repository.add(widget(it)) }
        // After a restore the host can hand out IDs the old ones already used: 1 → 2, 2 → 3, 3 → 1.
        repository.remap(intArrayOf(1, 2, 3), intArrayOf(2, 3, 1))
        val widgets = repository.widgets.first()
        assertThat(widgets.map { it.id }).containsExactly(2, 3, 1).inOrder()
        assertThat(widgets.map { it.provider.className })
            .containsExactly("com.example.Widget1", "com.example.Widget2", "com.example.Widget3").inOrder()
    }
}
