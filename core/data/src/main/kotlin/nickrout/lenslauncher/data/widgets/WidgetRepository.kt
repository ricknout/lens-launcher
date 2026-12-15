package nickrout.lenslauncher.data.widgets

import android.content.ComponentName
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import nickrout.lenslauncher.data.db.WidgetDao
import nickrout.lenslauncher.data.db.WidgetEntity

/**
 * A widget on the widgets page: its [id] from the widget host, its size in the page's grid, in columns
 * ([WidgetLayout.columnsFor]) and rows of [WidgetLayout.ROW_HEIGHT_DP], and the [provider] (in the profile [userSerial]) it came from.
 */
data class HomeWidget(
    val id: Int,
    val colSpan: Int,
    val rowSpan: Int,
    val provider: ComponentName,
    val userSerial: Long,
)

/** The widgets on the widgets page, in order. */
interface WidgetRepository {

    val widgets: Flow<List<HomeWidget>>

    /** Adds [widget] at the end of the page. */
    suspend fun add(widget: HomeWidget)

    /**
     * Puts [widget] in place of the widget [oldId], at its size, as when one lost in a restore is added again. Its
     * own spans apply only if [oldId] is gone.
     */
    suspend fun replace(oldId: Int, widget: HomeWidget)

    suspend fun remove(id: Int)

    suspend fun resize(id: Int, colSpan: Int, rowSpan: Int)

    /** Stores [ids] as the page's order. */
    suspend fun reorder(ids: List<Int>)

    /** Gives restored widgets their new IDs: each of [oldIds] becomes the matching one of [newIds]. */
    suspend fun remap(oldIds: IntArray, newIds: IntArray)

    /** Removes the widgets from the app [packageName] in the profile [userSerial], as when it's uninstalled. @return their IDs */
    suspend fun removeApp(packageName: String, userSerial: Long): List<Int>
}

@Singleton
class DefaultWidgetRepository @Inject constructor(private val dao: WidgetDao) : WidgetRepository {

    override val widgets: Flow<List<HomeWidget>> = dao.observeAll().map { rows ->
        rows.mapNotNull { row ->
            val provider = ComponentName.unflattenFromString(row.provider) ?: return@mapNotNull null
            HomeWidget(row.appWidgetId, row.colSpan, row.rowSpan, provider, row.userSerial)
        }
    }

    override suspend fun add(widget: HomeWidget) = dao.append(widget.toEntity())

    override suspend fun replace(oldId: Int, widget: HomeWidget) = dao.replace(oldId, widget.toEntity())

    override suspend fun remove(id: Int) = dao.delete(id)

    override suspend fun resize(id: Int, colSpan: Int, rowSpan: Int) =
        dao.updateSpan(id, colSpan.coerceIn(1, WidgetLayout.MAX_COLUMNS), rowSpan.coerceAtLeast(1))

    override suspend fun reorder(ids: List<Int>) = dao.setOrder(ids)

    override suspend fun remap(oldIds: IntArray, newIds: IntArray) = dao.remap(oldIds, newIds)

    override suspend fun removeApp(packageName: String, userSerial: Long): List<Int> =
        dao.deleteFrom(packageName, userSerial)

    private fun HomeWidget.toEntity() = WidgetEntity(
        appWidgetId = id,
        position = 0,
        colSpan = colSpan.coerceIn(1, WidgetLayout.MAX_COLUMNS),
        rowSpan = rowSpan.coerceAtLeast(1),
        provider = provider.flattenToString(),
        userSerial = userSerial,
    )
}
