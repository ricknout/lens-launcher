package nickrout.lenslauncher.data.db

import androidx.room.AutoMigration
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "app_prefs")
data class AppPrefsEntity(
    @PrimaryKey val id: String,
    val hidden: Boolean = false,
    @ColumnInfo(name = "open_count") val openCount: Long = 0,
    @ColumnInfo(name = "last_opened_at") val lastOpenedAt: Long? = null,
    /** The app's place in the custom order, or null if it has none yet (it then sorts after those that do). */
    val position: Int? = null,
    /** The name the user gave the app, or null for its own. */
    @ColumnInfo(name = "custom_label") val customLabel: String? = null,
    /** When the user's own icon for the app was saved (see CustomIcons), or null for its own icon. */
    @ColumnInfo(name = "custom_icon_at") val customIconAt: Long? = null,
    /** Whether opening the app from Lens Launcher asks for the user's fingerprint, face or screen lock first. */
    @ColumnInfo(defaultValue = "0") val locked: Boolean = false,
    /** The user's folder ([FolderEntity.id]) the app is in, or null. */
    @ColumnInfo(name = "folder_id") val folderId: Long? = null,
)

@Dao
interface AppPrefsDao {

    @Query("SELECT * FROM app_prefs")
    fun observeAll(): Flow<List<AppPrefsEntity>>

    @Query("INSERT OR IGNORE INTO app_prefs (id, hidden, open_count) VALUES (:id, 0, 0)")
    suspend fun ensure(id: String)

    @Query("UPDATE app_prefs SET hidden = :hidden WHERE id = :id")
    suspend fun updateHidden(id: String, hidden: Boolean)

    @Query("UPDATE app_prefs SET open_count = open_count + 1, last_opened_at = :now WHERE id = :id")
    suspend fun updateOpened(id: String, now: Long)

    @Query("UPDATE app_prefs SET hidden = 0")
    suspend fun unhideAll()

    @Query("UPDATE app_prefs SET custom_label = :label WHERE id = :id")
    suspend fun updateCustomLabel(id: String, label: String?)

    @Query("UPDATE app_prefs SET custom_icon_at = :at WHERE id = :id")
    suspend fun updateCustomIcon(id: String, at: Long?)

    @Transaction
    suspend fun setCustomLabel(id: String, label: String?) {
        ensure(id)
        updateCustomLabel(id, label)
    }

    @Transaction
    suspend fun setCustomIcon(id: String, at: Long?) {
        ensure(id)
        updateCustomIcon(id, at)
    }

    @Query("UPDATE app_prefs SET locked = :locked WHERE id = :id")
    suspend fun updateLocked(id: String, locked: Boolean)

    @Transaction
    suspend fun setLocked(id: String, locked: Boolean) {
        ensure(id)
        updateLocked(id, locked)
    }

    @Query("UPDATE app_prefs SET position = :position WHERE id = :id")
    suspend fun updatePosition(id: String, position: Int)

    /** Stores [ids] as the custom order, first to last. */
    @Transaction
    suspend fun setOrder(ids: List<String>) {
        ids.forEachIndexed { position, id ->
            ensure(id)
            updatePosition(id, position)
        }
    }

    @Query("UPDATE app_prefs SET folder_id = :folderId WHERE id = :id")
    suspend fun updateFolder(id: String, folderId: Long?)

    @Transaction
    suspend fun setFolder(id: String, folderId: Long?) {
        ensure(id)
        updateFolder(id, folderId)
    }

    @Transaction
    suspend fun setHidden(id: String, hidden: Boolean) {
        ensure(id)
        updateHidden(id, hidden)
    }

    @Transaction
    suspend fun recordOpened(id: String, now: Long) {
        ensure(id)
        updateOpened(id, now)
    }
}

/** One of the user's folders: a group of their own choosing on the lens. Apps join it by [AppPrefsEntity.folderId]. */
@Entity(tableName = "folders")
data class FolderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /** Its place among the folders where they're listed, such as the Apps screen's folder picker. */
    val position: Int,
)

@Dao
interface FolderDao {

    @Query("SELECT * FROM folders ORDER BY position, id")
    fun observeAll(): Flow<List<FolderEntity>>

    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM folders")
    suspend fun nextPosition(): Int

    @Insert
    suspend fun insert(folder: FolderEntity): Long

    /** Adds a folder called [name] after the others. @return its ID */
    @Transaction
    suspend fun create(name: String): Long = insert(FolderEntity(name = name, position = nextPosition()))

    @Query("UPDATE folders SET name = :name WHERE id = :id")
    suspend fun rename(id: Long, name: String)

    @Query("DELETE FROM folders WHERE id = :id")
    suspend fun deleteFolder(id: Long)

    @Query("UPDATE app_prefs SET folder_id = NULL WHERE folder_id = :id")
    suspend fun emptyFolder(id: Long)

    /** Deletes the folder [id], leaving its apps loose. */
    @Transaction
    suspend fun delete(id: Long) {
        emptyFolder(id)
        deleteFolder(id)
    }
}

/** A widget on the widgets page, in its place in the page's order, with its size in the page's grid. */
@Entity(tableName = "widgets")
data class WidgetEntity(
    @PrimaryKey @ColumnInfo(name = "app_widget_id") val appWidgetId: Int,
    val position: Int,
    @ColumnInfo(name = "col_span") val colSpan: Int,
    @ColumnInfo(name = "row_span") val rowSpan: Int,
    /** The provider's flattened component name, so a widget whose ID is lost (as after a restore) can be added again.
     */
    val provider: String,
    /** The serial number of the user (profile) the provider belongs to. */
    @ColumnInfo(name = "user_serial") val userSerial: Long,
)

@Dao
interface WidgetDao {

    @Query("SELECT * FROM widgets ORDER BY position")
    fun observeAll(): Flow<List<WidgetEntity>>

    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM widgets")
    suspend fun nextPosition(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(widget: WidgetEntity)

    /** Adds [widget] at the end of the page, whatever its [WidgetEntity.position]. */
    @Transaction
    suspend fun append(widget: WidgetEntity) {
        insert(widget.copy(position = nextPosition()))
    }

    @Query("SELECT * FROM widgets WHERE app_widget_id = :id")
    suspend fun get(id: Int): WidgetEntity?

    @Query("DELETE FROM widgets WHERE app_widget_id = :id")
    suspend fun delete(id: Int)

    /** Puts [widget] where the widget [oldId] was, in its place on the page and at its size. */
    @Transaction
    suspend fun replace(oldId: Int, widget: WidgetEntity) {
        val old = get(oldId)
        delete(oldId)
        insert(
            if (old == null) {
                widget.copy(position = nextPosition())
            } else {
                widget.copy(position = old.position, colSpan = old.colSpan, rowSpan = old.rowSpan)
            },
        )
    }

    /** The widgets from [packageName] in the profile [userSerial]. Matched exactly: `_` in a package isn't a wildcard. */
    @Query(
        "SELECT app_widget_id FROM widgets WHERE user_serial = :userSerial " +
            "AND substr(provider, 1, length(:packageName) + 1) = :packageName || '/'",
    )
    suspend fun idsFrom(packageName: String, userSerial: Long): List<Int>

    /** Removes the widgets from [packageName] in the profile [userSerial]. @return their IDs */
    @Transaction
    suspend fun deleteFrom(packageName: String, userSerial: Long): List<Int> =
        idsFrom(packageName, userSerial).onEach { delete(it) }

    @Query("UPDATE widgets SET col_span = :colSpan, row_span = :rowSpan WHERE app_widget_id = :id")
    suspend fun updateSpan(id: Int, colSpan: Int, rowSpan: Int)

    @Query("UPDATE widgets SET position = :position WHERE app_widget_id = :id")
    suspend fun updatePosition(id: Int, position: Int)

    /** Stores [ids] as the page's order, first to last. */
    @Transaction
    suspend fun setOrder(ids: List<Int>) {
        ids.forEachIndexed { position, id -> updatePosition(id, position) }
    }

    @Query("UPDATE widgets SET app_widget_id = :newId WHERE app_widget_id = :oldId")
    suspend fun updateId(oldId: Int, newId: Int)

    @Query("UPDATE widgets SET app_widget_id = -app_widget_id - 1 WHERE app_widget_id < 0")
    suspend fun flipNegativeIds()

    /**
     * Renames each of [oldIds] to the matching one of [newIds]. The two can overlap, so every ID first moves to a
     * negative stand-in (widget IDs are never negative), then to its new value.
     */
    @Transaction
    suspend fun remap(oldIds: IntArray, newIds: IntArray) {
        oldIds.zip(newIds).forEach { (old, new) -> updateId(old, -new - 1) }
        flipNegativeIds()
    }
}

@Database(
    entities = [AppPrefsEntity::class, WidgetEntity::class, FolderEntity::class],
    version = 6,
    exportSchema = true,
    autoMigrations = [
        AutoMigration(from = 1, to = 2),
        AutoMigration(from = 2, to = 3),
        AutoMigration(from = 3, to = 4),
        AutoMigration(from = 4, to = 5),
        AutoMigration(from = 5, to = 6),
    ],
)
abstract class LensDatabase : RoomDatabase() {
    abstract fun appPrefsDao(): AppPrefsDao

    abstract fun widgetDao(): WidgetDao

    abstract fun folderDao(): FolderDao

    companion object {
        const val NAME = "lens.db"
    }
}
