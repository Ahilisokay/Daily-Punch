package com.daily.punch.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "tasks")
data class TaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val colorArgb: Int,
    val startEpochDay: Long,
    val sortOrder: Int,
)

@Entity(
    tableName = "entries",
    primaryKeys = ["taskId", "epochDay"],
    foreignKeys = [
        ForeignKey(
            entity = TaskEntity::class,
            parentColumns = ["id"],
            childColumns = ["taskId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("epochDay")],
)
data class EntryEntity(
    val taskId: Long,
    val epochDay: Long,
    val timestampMillis: Long,
)

@Dao
interface PunchDao {

    @Query("SELECT * FROM tasks ORDER BY sortOrder ASC, id ASC")
    fun observeTasks(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks ORDER BY sortOrder ASC, id ASC")
    suspend fun getAllTasks(): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE id = :id")
    suspend fun getTask(id: Long): TaskEntity?

    @Query("SELECT COUNT(*) FROM tasks")
    suspend fun countTasks(): Int

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM tasks")
    suspend fun maxSortOrder(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTask(task: TaskEntity): Long

    @Query("UPDATE tasks SET sortOrder = :sortOrder WHERE id = :id")
    suspend fun updateTaskOrder(id: Long, sortOrder: Int)

    @Query("UPDATE tasks SET startEpochDay = :startEpochDay WHERE id = :id")
    suspend fun updateTaskStart(id: Long, startEpochDay: Long)

    @Query("DELETE FROM tasks WHERE id = :id")
    suspend fun deleteTask(id: Long): Int

    @Query("SELECT * FROM entries ORDER BY taskId ASC, epochDay ASC")
    fun observeEntries(): Flow<List<EntryEntity>>

    @Query("SELECT * FROM entries ORDER BY taskId ASC, epochDay ASC")
    suspend fun getAllEntries(): List<EntryEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertEntry(entry: EntryEntity): Long

    @Query("DELETE FROM entries WHERE taskId = :taskId")
    suspend fun deleteEntriesForTask(taskId: Long): Int
}

@Database(
    entities = [TaskEntity::class, EntryEntity::class],
    version = 2,
    exportSchema = true,
)
abstract class PunchDatabase : RoomDatabase() {

    abstract fun punchDao(): PunchDao

    companion object {
        @Volatile
        private var instance: PunchDatabase? = null

        /** v1 stored one implicit task in `punches`/`app_meta`. */
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    "CREATE TABLE IF NOT EXISTS `tasks` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`name` TEXT NOT NULL, " +
                        "`colorArgb` INTEGER NOT NULL, " +
                        "`startEpochDay` INTEGER NOT NULL, " +
                        "`sortOrder` INTEGER NOT NULL)",
                )
                database.execSQL(
                    "CREATE TABLE IF NOT EXISTS `entries` (" +
                        "`taskId` INTEGER NOT NULL, " +
                        "`epochDay` INTEGER NOT NULL, " +
                        "`timestampMillis` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`taskId`, `epochDay`), " +
                        "FOREIGN KEY(`taskId`) REFERENCES `tasks`(`id`) " +
                        "ON UPDATE NO ACTION ON DELETE CASCADE )",
                )
                database.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_entries_epochDay` ON `entries` (`epochDay`)",
                )

                // -45824 is 0xFFFF4D00, the v1 Safety Orange.
                database.execSQL(
                    "INSERT INTO tasks (`name`, `colorArgb`, `startEpochDay`, `sortOrder`) " +
                        "SELECT 'DAILY', -45824, " +
                        "COALESCE(" +
                        "(SELECT firstUseEpochDay FROM app_meta WHERE id = 0), " +
                        "(SELECT MIN(epochDay) FROM punches), " +
                        "CAST(strftime('%s', 'now') AS INTEGER) / 86400" +
                        "), 0",
                )
                database.execSQL(
                    "INSERT INTO entries (`taskId`, `epochDay`, `timestampMillis`) " +
                        "SELECT (SELECT id FROM tasks ORDER BY sortOrder ASC, id ASC LIMIT 1), " +
                        "epochDay, timestampMillis FROM punches",
                )
                database.execSQL("DROP TABLE IF EXISTS `punches`")
                database.execSQL("DROP TABLE IF EXISTS `app_meta`")
            }
        }

        fun getInstance(context: Context): PunchDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    PunchDatabase::class.java,
                    "daily_punch.db",
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { instance = it }
            }
    }
}
