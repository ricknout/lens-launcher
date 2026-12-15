package nickrout.lenslauncher.widgets

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import com.google.common.truth.Truth.assertThat
import nickrout.lenslauncher.data.settings.ThemeMode
import nickrout.lenslauncher.data.widgets.HomeWidget
import nickrout.lenslauncher.fakeWidget
import nickrout.lenslauncher.theme.LensTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xhdpi")
class WidgetsPageTest {

    @get:Rule val compose = createComposeRule()

    private var editing: Int? by mutableStateOf(null)
    private val removed = mutableListOf<Int>()
    private var added = 0
    private val reordered = mutableListOf<List<Int>>()
    private val resized = mutableListOf<Triple<Int, Int, Int>>()
    private val colors = listOf(Color(0xFF4285F4), Color(0xFFDB4437), Color(0xFFF4B400), Color(0xFF0F9D58))

    private fun page(widgets: List<HomeWidget>, placeholder: Int? = null) {
        compose.setContent {
            LensTheme(ThemeMode.DARK, dynamicColor = false) {
                Box(Modifier.fillMaxSize().background(Color(0xFF263238))) {
                    WidgetsPage(
                        widgets = widgets,
                        editing = editing,
                        onEditingChange = { editing = it },
                        limits = { _, grid -> SpanLimits(1, grid.columns, 1, MAX_ROWS) },
                        onResize = { id, cols, rows -> resized += Triple(id, cols, rows) },
                        onReorder = { reordered += it },
                        onRemove = { removed += it },
                        onAdd = { added++ },
                        contentPadding = PaddingValues(top = 24.dp),
                        label = { "Widget ${it.id} name" },
                    ) { widget, _ ->
                        if (widget.id == placeholder) {
                            WidgetPlaceholder("Weather", onClick = {})
                        } else {
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .background(colors[widget.id % colors.size], RoundedCornerShape(24.dp))
                                    .testTag("widget-${widget.id}"),
                                contentAlignment = Alignment.Center,
                            ) { Text("Widget ${widget.id}", color = Color.White) }
                        }
                    }
                }
            }
        }
    }

    private val widgets = listOf(fakeWidget(1, 4, 2), fakeWidget(2, 2, 2), fakeWidget(3, 2, 1), fakeWidget(4, 2, 1))

    @Test
    fun longPress_editsTheWidget_andRemoveRemovesIt() {
        page(widgets)
        compose.onNodeWithTag("widget-2").performTouchInput { longClick() }
        compose.waitForIdle()
        assertThat(editing).isEqualTo(2)
        compose.onNodeWithContentDescription("Remove widget").performClick()
        assertThat(removed).containsExactly(2)
    }

    /** Runs the screen reader action called [label] on the widget named [name]. */
    private fun accessibilityAction(name: String, label: String) {
        val node = compose.onNodeWithContentDescription(name)
        val action = node.fetchSemanticsNode().config[SemanticsActions.CustomActions].single { it.label == label }
        compose.runOnIdle { action.action() }
    }

    private fun actionsOf(name: String): List<String> = compose.onNodeWithContentDescription(name).fetchSemanticsNode()
        .config[SemanticsActions.CustomActions].map { it.label }

    @Test
    fun aScreenReader_findsEachWidgetByName_withOnlyTheActionsThatApply() {
        page(widgets)
        // The first can't move earlier, and at full width can't widen; the last can't move later.
        assertThat(actionsOf("Widget 1 name")).containsExactly(
            "Move later",
            "Make narrower",
            "Make taller",
            "Make shorter",
            "Remove widget",
            "Add widget",
        ).inOrder()
        assertThat(actionsOf("Widget 4 name")).containsExactly(
            "Move earlier",
            "Make wider",
            "Make narrower",
            "Make taller",
            "Remove widget",
            "Add widget",
        ).inOrder()
    }

    @Test
    fun aScreenReader_movesResizesRemovesAndAdds() {
        page(widgets)
        accessibilityAction("Widget 2 name", "Move earlier")
        assertThat(reordered).containsExactly(listOf(2, 1, 3, 4))
        accessibilityAction("Widget 3 name", "Make taller")
        assertThat(resized).containsExactly(Triple(3, 2, 2))
        accessibilityAction("Widget 3 name", "Remove widget")
        assertThat(removed).containsExactly(3)
        accessibilityAction("Widget 1 name", "Add widget")
        assertThat(added).isEqualTo(1)
    }

    @Test
    fun aTapAwayFromTheWidget_finishesEditing() {
        editing = 1
        page(widgets)
        compose.onNodeWithTag("widget-3").performClick()
        compose.waitForIdle()
        assertThat(editing).isNull()
    }

    @Test
    fun withWidgets_thereIsNoButton_andALongPressOnEmptySpaceAdds() {
        page(widgets)
        compose.onNodeWithText("Add widget").assertDoesNotExist()
        compose.onRoot().performTouchInput { longClick(Offset(centerX, bottom - 200f)) }
        compose.waitForIdle()
        assertThat(added).isEqualTo(1)
        assertThat(editing).isNull()
    }

    @Test
    fun whileEditing_aLongPressOnEmptySpace_finishesAndAdds() {
        editing = 2
        page(widgets)
        compose.onRoot().performTouchInput { longClick(Offset(centerX, bottom - 200f)) }
        compose.waitForIdle()
        assertThat(added).isEqualTo(1)
        assertThat(editing).isNull()
    }

    @Test
    fun whileEditing_aLongPressOnAnotherWidget_editsThatOne() {
        editing = 2
        page(widgets)
        compose.onNodeWithTag("widget-3").performTouchInput { longClick() }
        compose.waitForIdle()
        assertThat(editing).isEqualTo(3)
        assertThat(added).isEqualTo(0)
    }

    @Test
    fun addWidget_opensThePicker() {
        page(emptyList())
        compose.onNodeWithText("Add widget").performClick()
        assertThat(added).isEqualTo(1)
    }

    @Test
    fun screenshot_widgets() {
        page(widgets)
        compose.onRoot().captureRoboImage("src/test/screenshots/widgets_page.png")
    }

    @Test
    fun screenshot_editing_withAPlaceholder() {
        editing = 2
        page(widgets, placeholder = 4)
        compose.onRoot().captureRoboImage("src/test/screenshots/widgets_page_editing.png")
    }

    @Test
    fun screenshot_empty() {
        page(emptyList())
        compose.onRoot().captureRoboImage("src/test/screenshots/widgets_page_empty.png")
    }
}
