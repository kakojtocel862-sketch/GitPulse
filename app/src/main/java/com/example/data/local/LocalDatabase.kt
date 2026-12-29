package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

enum class ChangeType {
    ADD,
    MODIFY,
    DELETE,
}

@Entity(
    tableName = "staged_changes",
    indices = [
        Index(value = ["repoFullName", "branch", "filePath"], unique = true),
    ],
)
data class StagedChangeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val repoFullName: String,
    val branch: String,
    val filePath: String,
    val changeType: String,
    val originalContent: String,
    val newContent: String,
    val originalSha: String? = null,
    val updatedAt: Long = System.currentTimeMillis(),
)

@Dao
interface StagedChangeDao {
    @Query(
        "SELECT * FROM staged_changes " +
            "WHERE repoFullName = :repoFullName AND branch = :branch " +
            "ORDER BY updatedAt DESC",
    )
    fun observeChanges(repoFullName: String, branch: String): Flow<List<StagedChangeEntity>>

    @Query(
        "SELECT * FROM staged_changes " +
            "WHERE repoFullName = :repoFullName AND branch = :branch",
    )
    suspend fun getChanges(repoFullName: String, branch: String): List<StagedChangeEntity>

    @Query(
        "SELECT * FROM staged_changes " +
            "WHERE repoFullName = :repoFullName AND branch = :branch AND filePath = :filePath " +
            "LIMIT 1",
    )
    suspend fun findByPath(
        repoFullName: String,
        branch: String,
        filePath: String,
    ): StagedChangeEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: StagedChangeEntity)

    @Query("DELETE FROM staged_changes WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM staged_changes WHERE repoFullName = :repoFullName AND branch = :branch")
    suspend fun clearForBranch(repoFullName: String, branch: String)
}

@Database(
    entities = [StagedChangeEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class GitPulseDatabase : RoomDatabase() {
    abstract fun stagedChangeDao(): StagedChangeDao

    companion object {
        @Volatile
        private var instance: GitPulseDatabase? = null

        fun getInstance(context: Context): GitPulseDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    GitPulseDatabase::class.java,
                    "gitpulse_local.db",
                ).build().also { instance = it }
            }
    }
}
