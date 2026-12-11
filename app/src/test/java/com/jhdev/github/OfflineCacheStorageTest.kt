package com.jhdev.github

import com.jhdev.github.data.local.CachedFileDao
import com.jhdev.github.data.local.CachedFileEntity
import com.jhdev.github.data.local.CachedGistDao
import com.jhdev.github.data.local.CachedGistEntity
import com.jhdev.github.data.local.CachedRepoDetailEntity
import com.jhdev.github.data.local.RepoDetailCacheDao
import com.jhdev.github.data.remote.GistDto
import com.jhdev.github.data.remote.GistFileDto
import com.jhdev.github.data.repository.RepoOfflineCacheHelper
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class OfflineCacheStorageTest {

  private lateinit var helper: RepoOfflineCacheHelper

  @Before
  fun setup() {
    helper = RepoOfflineCacheHelper(
      detailDao = FakeRepoDetailCacheDao(),
      fileDao = FakeCachedFileDao(),
      gistDao = FakeCachedGistDao(),
    )
  }

  @Test
  fun `computeOfflineStorageBreakdown calculates sizes and deletes single repo cleanly`() = runBlocking {
    helper.saveReadme("alice/app-one", "main", "# App One\nOffline docs")
    helper.markSavedForOffline("alice/app-one", saved = true)
    helper.saveFileContent("alice/app-one", "main", "src/Main.kt", "sha1", "fun main() = Unit")
    helper.saveFileContent("alice/app-one", "main", "README.md", "sha2", "# App One")

    helper.saveReadme("alice/app-two", "main", "# App Two")
    helper.saveFileContent("alice/app-two", "main", "index.html", "sha3", "<h1>Hello</h1>")

    helper.upsertGist(
      ownerLogin = "alice",
      gist = GistDto(
        id = "gist1",
        description = "Sample",
        isPublic = true,
        updatedAt = "2026-01-01T00:00:00Z",
        files = mapOf("snippet.kt" to GistFileDto(filename = "snippet.kt", content = "val x = 1")),
      ),
    )

    val summary = helper.computeOfflineStorageBreakdown(
      repoListCount = 2,
      repoListBytes = 512L,
      syncLogCount = 3,
      diskTempAndApkBytes = 1024L,
      apkCacheBytes = 512L,
    )

    assertEquals(2, summary.offlineRepoCount)
    assertEquals(1, summary.explicitlySavedCount)
    assertEquals(3, summary.cachedFilesCount)
    assertEquals(1, summary.cachedGistsCount)
    assertEquals(2, summary.cachedRepoListCount)
    assertTrue(summary.repoDetailsBytes > 0L)
    assertTrue(summary.cachedFilesBytes > 0L)
    assertTrue(summary.cachedGistsBytes > 0L)
    assertTrue(summary.totalBytes > 1536L)

    helper.deleteRepoOfflineData("alice/app-one")
    val afterDelete = helper.computeOfflineStorageBreakdown()
    assertEquals(1, afterDelete.offlineRepoCount)
    assertEquals(0, afterDelete.explicitlySavedCount)
    assertEquals(1, afterDelete.cachedFilesCount)
    assertEquals("alice/app-two", afterDelete.cachedRepos.single().fullName)

    helper.clearAllOfflineContent()
    val afterClear = helper.computeOfflineStorageBreakdown()
    assertEquals(0L, afterClear.totalBytes)
    assertEquals(0, afterClear.offlineRepoCount)
    assertEquals(0, afterClear.cachedFilesCount)
    assertEquals(0, afterClear.cachedGistsCount)
    assertTrue(afterClear.cachedRepos.isEmpty())
  }
}

private class FakeRepoDetailCacheDao : RepoDetailCacheDao {
  private val state = MutableStateFlow<Map<String, CachedRepoDetailEntity>>(emptyMap())

  override suspend fun getDetail(fullName: String): CachedRepoDetailEntity? = state.value[fullName]

  override fun observeAllDetails(): Flow<List<CachedRepoDetailEntity>> =
    state.map { map -> map.values.sortedByDescending { it.updatedAtMs } }

  override suspend fun getAllDetails(): List<CachedRepoDetailEntity> =
    state.value.values.sortedByDescending { it.updatedAtMs }

  override fun observeOfflineFullNames(): Flow<List<String>> =
    state.map { map ->
      map.values.filter { it.savedForOffline || it.readmeText.isNotEmpty() || it.filesJson.isNotEmpty() }
        .map { it.fullName }
    }

  override suspend fun upsert(detail: CachedRepoDetailEntity) {
    state.value = state.value + (detail.fullName to detail)
  }

  override suspend fun deleteByFullName(fullName: String) {
    state.value = state.value - fullName
  }

  override suspend fun clearAll() {
    state.value = emptyMap()
  }
}

private class FakeCachedFileDao : CachedFileDao {
  private val state = MutableStateFlow<Map<String, CachedFileEntity>>(emptyMap())

  override suspend fun getFile(cacheKey: String): CachedFileEntity? = state.value[cacheKey]

  override fun observeAllFiles(): Flow<List<CachedFileEntity>> =
    state.map { map -> map.values.sortedByDescending { it.updatedAtMs } }

  override suspend fun getAllFiles(): List<CachedFileEntity> =
    state.value.values.sortedByDescending { it.updatedAtMs }

  override suspend fun upsert(file: CachedFileEntity) {
    state.value = state.value + (file.cacheKey to file)
  }

  override suspend fun deleteFile(cacheKey: String) {
    state.value = state.value - cacheKey
  }

  override suspend fun deleteByFullName(fullName: String) {
    state.value = state.value.filterValues { it.fullName != fullName }
  }

  override suspend fun clearAll() {
    state.value = emptyMap()
  }
}

private class FakeCachedGistDao : CachedGistDao {
  private val state = MutableStateFlow<Map<String, CachedGistEntity>>(emptyMap())

  override suspend fun getGistsForOwner(ownerLogin: String): List<CachedGistEntity> =
    state.value.values.filter { it.ownerLogin == ownerLogin }.sortedByDescending { it.updatedAtMs }

  override fun observeAllGists(): Flow<List<CachedGistEntity>> =
    state.map { map -> map.values.sortedByDescending { it.updatedAtMs } }

  override suspend fun getAllGists(): List<CachedGistEntity> =
    state.value.values.sortedByDescending { it.updatedAtMs }

  override suspend fun getGist(id: String): CachedGistEntity? = state.value[id]

  override suspend fun upsertAll(gists: List<CachedGistEntity>) {
    val updated = state.value.toMutableMap()
    gists.forEach { updated[it.id] = it }
    state.value = updated
  }

  override suspend fun upsert(gist: CachedGistEntity) {
    state.value = state.value + (gist.id to gist)
  }

  override suspend fun deleteById(id: String) {
    state.value = state.value - id
  }

  override suspend fun clearAll() {
    state.value = emptyMap()
  }
}
