package nickrout.lenslauncher.data.db

import androidx.room.AutoMigration
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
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

@Database(
    entities = [AppPrefsEntity::class],
    version = 3,
    exportSchema = true,
    autoMigrations = [AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3)],
)
abstract class LensDatabase : RoomDatabase() {
    abstract fun appPrefsDao(): AppPrefsDao

    companion object {
        const val NAME = "lens.db"
    }
}
