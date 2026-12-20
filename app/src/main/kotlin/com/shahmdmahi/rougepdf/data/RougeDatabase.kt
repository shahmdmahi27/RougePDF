package com.shahmdmahi.rougepdf.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "recent_files")
data class RecentFileEntity(
    @PrimaryKey val uriString: String,
    val displayName: String,
    val sizeBytes: Long,
    val pageCount: Int,
    val isEncrypted: Boolean,
    val lastOpenedEpochMs: Long,
)

@Dao
interface RecentFileDao {
    @Query("SELECT * FROM recent_files ORDER BY lastOpenedEpochMs DESC LIMIT 50")
    fun observeRecents(): Flow<List<RecentFileEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: RecentFileEntity)

    @Query("DELETE FROM recent_files WHERE uriString = :uriString")
    suspend fun deleteByUri(uriString: String)

    @Query("DELETE FROM recent_files")
    suspend fun clearAll()
}

@Database(
    entities = [RecentFileEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class RougeDatabase : RoomDatabase() {
    abstract fun recentFileDao(): RecentFileDao
}
