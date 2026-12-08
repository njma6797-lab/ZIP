package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "build_history")
data class BuildHistoryEntity(
  @PrimaryKey val buildId: String,
  val appName: String,
  val packageId: String,
  val versionName: String,
  val versionCode: Int,
  val projectType: String,
  val outputFormat: String,
  val buildProfile: String,
  val status: String,
  val stage: String,
  val apkDownloadUrl: String?,
  val apkFileName: String?,
  val apkSizeBytes: Long,
  val apkSha256: String?,
  val localApkPath: String?,
  val errorMessage: String?,
  val failedStage: String?,
  val failedFile: String?,
  val logsPreview: String,
  val durationMs: Long,
  val createdAtMs: Long,
)

@Dao
interface BuildHistoryDao {
  @Query("SELECT * FROM build_history ORDER BY createdAtMs DESC")
  fun observeAllBuilds(): Flow<List<BuildHistoryEntity>>

  @Query("SELECT COUNT(*) FROM build_history WHERE status = 'SUCCEEDED'")
  fun observeSuccessCount(): Flow<Int>

  @Query("SELECT COUNT(*) FROM build_history WHERE status = 'FAILED'")
  fun observeFailureCount(): Flow<Int>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertBuild(entity: BuildHistoryEntity)

  @Query("UPDATE build_history SET localApkPath = :localPath WHERE buildId = :buildId")
  suspend fun updateLocalApkPath(buildId: String, localPath: String)

  @Query("DELETE FROM build_history WHERE buildId = :buildId")
  suspend fun deleteById(buildId: String)

  @Query("DELETE FROM build_history")
  suspend fun clearAll()
}

@Database(entities = [BuildHistoryEntity::class], version = 1, exportSchema = false)
abstract class NegmDatabase : RoomDatabase() {
  abstract fun buildHistoryDao(): BuildHistoryDao

  companion object {
    @Volatile private var instance: NegmDatabase? = null

    fun getInstance(context: Context): NegmDatabase {
      return instance
        ?: synchronized(this) {
          instance
            ?: Room.databaseBuilder(
                context.applicationContext,
                NegmDatabase::class.java,
                "negm_builder.db",
              )
              .build()
              .also { instance = it }
        }
    }
  }
}
