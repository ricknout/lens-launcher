package nickrout.lenslauncher.data.db

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LensDatabaseMigrationTest {

    @get:Rule val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), LensDatabase::class.java)

    @Test
    fun v1ToV2_keepsPrefs_andLeavesAppsUnplaced() {
        helper.createDatabase(DB, 1).use { db ->
            db.execSQL("INSERT INTO app_prefs (id, hidden, open_count, last_opened_at) VALUES ('a', 1, 3, 42)")
        }
        helper.runMigrationsAndValidate(DB, 2, true).use { db ->
            db.query("SELECT hidden, open_count, last_opened_at, position FROM app_prefs WHERE id = 'a'").use {
                assertThat(it.moveToFirst()).isTrue()
                assertThat(it.getInt(0)).isEqualTo(1)
                assertThat(it.getLong(1)).isEqualTo(3)
                assertThat(it.getLong(2)).isEqualTo(42)
                assertThat(it.isNull(3)).isTrue()
            }
        }
    }

    @Test
    fun v2ToV3_keepsPrefs_withNoCustomizations() {
        helper.createDatabase(DB, 2).use { db ->
            db.execSQL("INSERT INTO app_prefs (id, hidden, open_count, position) VALUES ('a', 1, 3, 7)")
        }
        helper.runMigrationsAndValidate(DB, 3, true).use { db ->
            db.query("SELECT hidden, open_count, position, custom_label, custom_icon_at FROM app_prefs WHERE id = 'a'")
                .use {
                    assertThat(it.moveToFirst()).isTrue()
                    assertThat(it.getInt(0)).isEqualTo(1)
                    assertThat(it.getLong(1)).isEqualTo(3)
                    assertThat(it.getInt(2)).isEqualTo(7)
                    assertThat(it.isNull(3)).isTrue()
                    assertThat(it.isNull(4)).isTrue()
                }
        }
    }

    @Test
    fun v3ToV4_keepsPrefs_andAddsAnEmptyWidgetsTable() {
        helper.createDatabase(DB, 3).use { db ->
            db.execSQL("INSERT INTO app_prefs (id, hidden, open_count, custom_label) VALUES ('a', 0, 2, 'Mine')")
        }
        helper.runMigrationsAndValidate(DB, 4, true).use { db ->
            db.query("SELECT custom_label FROM app_prefs WHERE id = 'a'").use {
                assertThat(it.moveToFirst()).isTrue()
                assertThat(it.getString(0)).isEqualTo("Mine")
            }
            db.query("SELECT COUNT(*) FROM widgets").use {
                assertThat(it.moveToFirst()).isTrue()
                assertThat(it.getInt(0)).isEqualTo(0)
            }
        }
    }

    @Test
    fun v4ToV5_keepsPrefs_withNoAppLocked() {
        helper.createDatabase(DB, 4).use { db ->
            db.execSQL("INSERT INTO app_prefs (id, hidden, open_count, custom_label) VALUES ('a', 0, 2, 'Mine')")
        }
        helper.runMigrationsAndValidate(DB, 5, true).use { db ->
            db.query("SELECT custom_label, locked FROM app_prefs WHERE id = 'a'").use {
                assertThat(it.moveToFirst()).isTrue()
                assertThat(it.getString(0)).isEqualTo("Mine")
                assertThat(it.getInt(1)).isEqualTo(0)
            }
        }
    }

    @Test
    fun v5ToV6_keepsPrefs_withNoAppInAFolder_andAddsAnEmptyFoldersTable() {
        helper.createDatabase(DB, 5).use { db ->
            db.execSQL("INSERT INTO app_prefs (id, hidden, open_count, custom_label) VALUES ('a', 0, 2, 'Mine')")
        }
        helper.runMigrationsAndValidate(DB, 6, true).use { db ->
            db.query("SELECT custom_label, folder_id FROM app_prefs WHERE id = 'a'").use {
                assertThat(it.moveToFirst()).isTrue()
                assertThat(it.getString(0)).isEqualTo("Mine")
                assertThat(it.isNull(1)).isTrue()
            }
            db.query("SELECT COUNT(*) FROM folders").use {
                assertThat(it.moveToFirst()).isTrue()
                assertThat(it.getInt(0)).isEqualTo(0)
            }
        }
    }

    private companion object {
        const val DB = "migration-test.db"
    }
}
