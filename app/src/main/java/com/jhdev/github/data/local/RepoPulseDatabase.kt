package com.jhdev.github.data.local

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

@Entity(tableName = "cached_repos")
data class CachedRepoEntity(
  @PrimaryKey val id: Long,
  val name: String,
  val fullName: String,
  val ownerLogin: String,
  val ownerAvatarUrl: String,
  val description: String,
  val htmlUrl: String,
  val isPrivate: Boolean,
  val isFork: Boolean,
  val isArchived: Boolean,
  val defaultBranch: String,
  val language: String,
  val starsCount: Int,
  val forksCount: Int,
  val openIssuesCount: Int,
  val topicsJoined: String,
  val homepage: String,
  val hasIssues: Boolean,
  val hasWiki: Boolean,
  val hasProjects: Boolean,
  val updatedAt: String,
  val pushedAt: String,
  val sizeKb: Int,
  val isStarred: Boolean = false,
  val canPush: Boolean = true,
  val canAdmin: Boolean = true,
  val syncedAtMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "sync_activity")
data class SyncActivityEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val title: String,
  val detail: String,
  val category: String, // SYNC, EDIT, CREATE, DELETE, IMPORT, EXPORT, ERROR
  val timestampMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "cached_repo_details")
data class CachedRepoDetailEntity(
  @PrimaryKey val fullName: String,
  val defaultBranch: String = "main",
  val readmeText: String = "",
  val languagesJson: String = "",
  val branchesJson: String = "",
  val commitsJson: String = "",
  val filesJson: String = "",
  val issuesJson: String = "",
  val prsJson: String = "",
  val savedForOffline: Boolean = false,
  val updatedAtMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "cached_files")
data class CachedFileEntity(
  @PrimaryKey val cacheKey: String,
  val fullName: String,
  val branch: String,
  val path: String,
  val sha: String,
  val contentText: String,
  val updatedAtMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "cached_gists")
data class CachedGistEntity(
  @PrimaryKey val id: String,
  val ownerLogin: String,
  val gistJson: String,
  val updatedAtMs: Long = System.currentTimeMillis(),
)

@Dao
interface RepoDao {
  @Query("SELECT * FROM cached_repos ORDER BY pushedAt DESC, updatedAt DESC")
  fun observeAllRepos(): Flow<List<CachedRepoEntity>>

  @Query("SELECT * FROM cached_repos ORDER BY pushedAt DESC, updatedAt DESC")
  suspend fun getAllRepos(): List<CachedRepoEntity>

  @Query("SELECT * FROM cached_repos ORDER BY pushedAt DESC, updatedAt DESC LIMIT :limit")
  suspend fun getTopRepos(limit: Int = 5): List<CachedRepoEntity>

  @Query("SELECT * FROM cached_repos WHERE fullName = :fullName LIMIT 1")
  fun observeRepo(fullName: String): Flow<CachedRepoEntity?>

  @Query("SELECT * FROM cached_repos WHERE fullName = :fullName LIMIT 1")
  suspend fun getRepo(fullName: String): CachedRepoEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertAll(repos: List<CachedRepoEntity>)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(repo: CachedRepoEntity)

  @Query("DELETE FROM cached_repos WHERE fullName = :fullName")
  suspend fun deleteByFullName(fullName: String)

  @Query("DELETE FROM cached_repos")
  suspend fun clearAll()

  @Query("UPDATE cached_repos SET isStarred = :starred, starsCount = :starsCount WHERE fullName = :fullName")
  suspend fun updateStarState(fullName: String, starred: Boolean, starsCount: Int)
}

@Dao
interface SyncActivityDao {
  @Query("SELECT * FROM sync_activity ORDER BY timestampMs DESC LIMIT 120")
  fun observeRecentActivity(): Flow<List<SyncActivityEntity>>

  @Query("SELECT COUNT(*) FROM sync_activity")
  suspend fun getCount(): Int

  @Insert
  suspend fun insert(event: SyncActivityEntity)

  @Query("DELETE FROM sync_activity")
  suspend fun clearAll()
}

@Dao
interface RepoDetailCacheDao {
  @Query("SELECT * FROM cached_repo_details WHERE fullName = :fullName LIMIT 1")
  suspend fun getDetail(fullName: String): CachedRepoDetailEntity?

  @Query("SELECT * FROM cached_repo_details ORDER BY updatedAtMs DESC")
  fun observeAllDetails(): Flow<List<CachedRepoDetailEntity>>

  @Query("SELECT * FROM cached_repo_details ORDER BY updatedAtMs DESC")
  suspend fun getAllDetails(): List<CachedRepoDetailEntity>

  @Query("SELECT fullName FROM cached_repo_details WHERE savedForOffline = 1 OR readmeText != '' OR filesJson != ''")
  fun observeOfflineFullNames(): Flow<List<String>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(detail: CachedRepoDetailEntity)

  @Query("DELETE FROM cached_repo_details WHERE fullName = :fullName")
  suspend fun deleteByFullName(fullName: String)

  @Query("DELETE FROM cached_repo_details")
  suspend fun clearAll()
}

@Dao
interface CachedFileDao {
  @Query("SELECT * FROM cached_files WHERE cacheKey = :cacheKey LIMIT 1")
  suspend fun getFile(cacheKey: String): CachedFileEntity?

  @Query("SELECT * FROM cached_files ORDER BY updatedAtMs DESC")
  fun observeAllFiles(): Flow<List<CachedFileEntity>>

  @Query("SELECT * FROM cached_files ORDER BY updatedAtMs DESC")
  suspend fun getAllFiles(): List<CachedFileEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(file: CachedFileEntity)

  @Query("DELETE FROM cached_files WHERE cacheKey = :cacheKey")
  suspend fun deleteFile(cacheKey: String)

  @Query("DELETE FROM cached_files WHERE fullName = :fullName")
  suspend fun deleteByFullName(fullName: String)

  @Query("DELETE FROM cached_files")
  suspend fun clearAll()
}

@Dao
interface CachedGistDao {
  @Query("SELECT * FROM cached_gists WHERE ownerLogin = :ownerLogin ORDER BY updatedAtMs DESC")
  suspend fun getGistsForOwner(ownerLogin: String): List<CachedGistEntity>

  @Query("SELECT * FROM cached_gists ORDER BY updatedAtMs DESC")
  fun observeAllGists(): Flow<List<CachedGistEntity>>

  @Query("SELECT * FROM cached_gists ORDER BY updatedAtMs DESC")
  suspend fun getAllGists(): List<CachedGistEntity>

  @Query("SELECT * FROM cached_gists WHERE id = :id LIMIT 1")
  suspend fun getGist(id: String): CachedGistEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertAll(gists: List<CachedGistEntity>)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(gist: CachedGistEntity)

  @Query("DELETE FROM cached_gists WHERE id = :id")
  suspend fun deleteById(id: String)

  @Query("DELETE FROM cached_gists")
  suspend fun clearAll()
}

@Database(
  entities = [
    CachedRepoEntity::class,
    SyncActivityEntity::class,
    CachedRepoDetailEntity::class,
    CachedFileEntity::class,
    CachedGistEntity::class,
  ],
  version = 2,
  exportSchema = false,
)
abstract class RepoPulseDatabase : RoomDatabase() {
  abstract fun repoDao(): RepoDao
  abstract fun syncActivityDao(): SyncActivityDao
  abstract fun repoDetailCacheDao(): RepoDetailCacheDao
  abstract fun cachedFileDao(): CachedFileDao
  abstract fun cachedGistDao(): CachedGistDao

  companion object {
    @Volatile
    private var INSTANCE: RepoPulseDatabase? = null

    fun getInstance(context: Context): RepoPulseDatabase {
      return INSTANCE ?: synchronized(this) {
        INSTANCE ?: Room.databaseBuilder(
          context.applicationContext,
          RepoPulseDatabase::class.java,
          "repopulse_cache.db",
        )
          .fallbackToDestructiveMigration(dropAllTables = true)
          .build()
          .also { INSTANCE = it }
      }
    }
  }
}
