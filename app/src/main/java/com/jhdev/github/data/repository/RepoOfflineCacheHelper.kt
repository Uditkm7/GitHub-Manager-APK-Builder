package com.jhdev.github.data.repository

import com.jhdev.github.data.local.CachedFileDao
import com.jhdev.github.data.local.CachedFileEntity
import com.jhdev.github.data.local.CachedGistDao
import com.jhdev.github.data.local.CachedGistEntity
import com.jhdev.github.data.local.CachedRepoDetailEntity
import com.jhdev.github.data.local.RepoDetailCacheDao
import com.jhdev.github.data.remote.BranchDto
import com.jhdev.github.data.remote.CommitListItemDto
import com.jhdev.github.data.remote.GistDto
import com.jhdev.github.data.remote.IssueDto
import com.jhdev.github.data.remote.PullRequestDto
import com.jhdev.github.data.remote.RepoContentDto
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

class RepoOfflineCacheHelper(
  private val detailDao: RepoDetailCacheDao,
  private val fileDao: CachedFileDao,
  private val gistDao: CachedGistDao,
) {
  private val moshi: Moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()

  private val branchesAdapter = moshi.adapter<List<BranchDto>>(
    Types.newParameterizedType(List::class.java, BranchDto::class.java)
  )
  private val commitsAdapter = moshi.adapter<List<CommitListItemDto>>(
    Types.newParameterizedType(List::class.java, CommitListItemDto::class.java)
  )
  private val filesAdapter = moshi.adapter<List<RepoContentDto>>(
    Types.newParameterizedType(List::class.java, RepoContentDto::class.java)
  )
  private val issuesAdapter = moshi.adapter<List<IssueDto>>(
    Types.newParameterizedType(List::class.java, IssueDto::class.java)
  )
  private val pullsAdapter = moshi.adapter<List<PullRequestDto>>(
    Types.newParameterizedType(List::class.java, PullRequestDto::class.java)
  )
  private val languagesAdapter = moshi.adapter<Map<String, Long>>(
    Types.newParameterizedType(Map::class.java, String::class.java, Long::class.javaObjectType)
  )
  private val gistAdapter = moshi.adapter(GistDto::class.java)

  private suspend fun getOrCreate(fullName: String): CachedRepoDetailEntity {
    return detailDao.getDetail(fullName) ?: CachedRepoDetailEntity(fullName = fullName)
  }

  suspend fun saveBranches(fullName: String, branches: List<BranchDto>) {
    val cur = getOrCreate(fullName)
    detailDao.upsert(
      cur.copy(
        branchesJson = runCatching { branchesAdapter.toJson(branches) }.getOrDefault(cur.branchesJson),
        updatedAtMs = System.currentTimeMillis(),
      )
    )
  }

  suspend fun readBranches(fullName: String): List<BranchDto> {
    val json = detailDao.getDetail(fullName)?.branchesJson.orEmpty()
    if (json.isBlank()) return emptyList()
    return runCatching { branchesAdapter.fromJson(json).orEmpty() }.getOrDefault(emptyList())
  }

  suspend fun saveRootFiles(fullName: String, branch: String, files: List<RepoContentDto>) {
    val cur = getOrCreate(fullName)
    detailDao.upsert(
      cur.copy(
        defaultBranch = branch,
        filesJson = runCatching { filesAdapter.toJson(files) }.getOrDefault(cur.filesJson),
        updatedAtMs = System.currentTimeMillis(),
      )
    )
  }

  suspend fun readRootFiles(fullName: String): List<RepoContentDto> {
    val json = detailDao.getDetail(fullName)?.filesJson.orEmpty()
    if (json.isBlank()) return emptyList()
    return runCatching { filesAdapter.fromJson(json).orEmpty() }.getOrDefault(emptyList())
  }

  suspend fun saveReadme(fullName: String, branch: String, readmeText: String) {
    val cur = getOrCreate(fullName)
    detailDao.upsert(
      cur.copy(
        defaultBranch = branch,
        readmeText = readmeText,
        updatedAtMs = System.currentTimeMillis(),
      )
    )
  }

  suspend fun readReadme(fullName: String): String {
    return detailDao.getDetail(fullName)?.readmeText.orEmpty()
  }

  suspend fun saveCommits(fullName: String, commits: List<CommitListItemDto>) {
    val cur = getOrCreate(fullName)
    detailDao.upsert(
      cur.copy(
        commitsJson = runCatching { commitsAdapter.toJson(commits) }.getOrDefault(cur.commitsJson),
        updatedAtMs = System.currentTimeMillis(),
      )
    )
  }

  suspend fun readCommits(fullName: String): List<CommitListItemDto> {
    val json = detailDao.getDetail(fullName)?.commitsJson.orEmpty()
    if (json.isBlank()) return emptyList()
    return runCatching { commitsAdapter.fromJson(json).orEmpty() }.getOrDefault(emptyList())
  }

  suspend fun saveIssues(fullName: String, issues: List<IssueDto>) {
    val cur = getOrCreate(fullName)
    detailDao.upsert(
      cur.copy(
        issuesJson = runCatching { issuesAdapter.toJson(issues) }.getOrDefault(cur.issuesJson),
        updatedAtMs = System.currentTimeMillis(),
      )
    )
  }

  suspend fun readIssues(fullName: String): List<IssueDto> {
    val json = detailDao.getDetail(fullName)?.issuesJson.orEmpty()
    if (json.isBlank()) return emptyList()
    return runCatching { issuesAdapter.fromJson(json).orEmpty() }.getOrDefault(emptyList())
  }

  suspend fun savePulls(fullName: String, pulls: List<PullRequestDto>) {
    val cur = getOrCreate(fullName)
    detailDao.upsert(
      cur.copy(
        prsJson = runCatching { pullsAdapter.toJson(pulls) }.getOrDefault(cur.prsJson),
        updatedAtMs = System.currentTimeMillis(),
      )
    )
  }

  suspend fun readPulls(fullName: String): List<PullRequestDto> {
    val json = detailDao.getDetail(fullName)?.prsJson.orEmpty()
    if (json.isBlank()) return emptyList()
    return runCatching { pullsAdapter.fromJson(json).orEmpty() }.getOrDefault(emptyList())
  }

  suspend fun saveLanguages(fullName: String, languages: Map<String, Long>) {
    val cur = getOrCreate(fullName)
    detailDao.upsert(
      cur.copy(
        languagesJson = runCatching { languagesAdapter.toJson(languages) }.getOrDefault(cur.languagesJson),
        updatedAtMs = System.currentTimeMillis(),
      )
    )
  }

  suspend fun readLanguages(fullName: String): Map<String, Long> {
    val json = detailDao.getDetail(fullName)?.languagesJson.orEmpty()
    if (json.isBlank()) return emptyMap()
    return runCatching { languagesAdapter.fromJson(json).orEmpty() }.getOrDefault(emptyMap())
  }

  suspend fun markSavedForOffline(fullName: String, saved: Boolean = true) {
    val cur = getOrCreate(fullName)
    detailDao.upsert(cur.copy(savedForOffline = saved, updatedAtMs = System.currentTimeMillis()))
  }

  suspend fun saveFileContent(fullName: String, branch: String, path: String, sha: String, text: String) {
    val cleanPath = path.trim('/')
    val key = "$fullName|$branch|$cleanPath"
    fileDao.upsert(
      CachedFileEntity(
        cacheKey = key,
        fullName = fullName,
        branch = branch,
        path = cleanPath,
        sha = sha,
        contentText = text,
      )
    )
  }

  suspend fun readFileContent(fullName: String, branch: String, path: String): CachedFileEntity? {
    val cleanPath = path.trim('/')
    return fileDao.getFile("$fullName|$branch|$cleanPath")
  }

  suspend fun saveGists(ownerLogin: String, gists: List<GistDto>) {
    val now = System.currentTimeMillis()
    val entities = gists.mapNotNull { gist ->
      val json = runCatching { gistAdapter.toJson(gist) }.getOrNull() ?: return@mapNotNull null
      CachedGistEntity(id = gist.id, ownerLogin = ownerLogin.lowercase(), gistJson = json, updatedAtMs = now)
    }
    gistDao.upsertAll(entities)
  }

  suspend fun upsertGist(ownerLogin: String, gist: GistDto) {
    val json = runCatching { gistAdapter.toJson(gist) }.getOrNull() ?: return
    gistDao.upsert(CachedGistEntity(id = gist.id, ownerLogin = ownerLogin.lowercase(), gistJson = json))
  }

  suspend fun readGists(ownerLogin: String): List<GistDto> {
    return gistDao.getGistsForOwner(ownerLogin.lowercase()).mapNotNull { entity ->
      runCatching { gistAdapter.fromJson(entity.gistJson) }.getOrNull()
    }
  }

  suspend fun readGistById(gistId: String): GistDto? {
    val entity = gistDao.getGist(gistId) ?: return null
    return runCatching { gistAdapter.fromJson(entity.gistJson) }.getOrNull()
  }

  suspend fun deleteCachedGist(gistId: String) {
    gistDao.deleteById(gistId)
  }

  suspend fun deleteRepoOfflineData(fullName: String) {
    detailDao.deleteByFullName(fullName)
    fileDao.deleteByFullName(fullName)
  }

  suspend fun clearAllOfflineContent() {
    detailDao.clearAll()
    fileDao.clearAll()
    gistDao.clearAll()
  }

  suspend fun computeOfflineStorageBreakdown(
    repoListCount: Int = 0,
    repoListBytes: Long = 0L,
    syncLogCount: Int = 0,
    diskTempAndApkBytes: Long = 0L,
    apkCacheBytes: Long = 0L,
  ): OfflineCacheSummary {
    val details = detailDao.getAllDetails()
    val files = fileDao.getAllFiles()
    val gists = gistDao.getAllGists()

    val filesByRepo = files.groupBy { it.fullName }
    val detailBytesByRepo = LinkedHashMap<String, Long>()
    var totalDetailBytes = 0L
    details.forEach { d ->
      val size = utf8Size(d.fullName) +
        utf8Size(d.defaultBranch) +
        utf8Size(d.readmeText) +
        utf8Size(d.languagesJson) +
        utf8Size(d.branchesJson) +
        utf8Size(d.commitsJson) +
        utf8Size(d.filesJson) +
        utf8Size(d.issuesJson) +
        utf8Size(d.prsJson)
      detailBytesByRepo[d.fullName] = size
      totalDetailBytes += size
    }

    var totalFilesBytes = 0L
    val fileBytesByRepo = LinkedHashMap<String, Long>()
    files.forEach { f ->
      val size = utf8Size(f.path) + utf8Size(f.contentText)
      totalFilesBytes += size
      fileBytesByRepo[f.fullName] = (fileBytesByRepo[f.fullName] ?: 0L) + size
    }

    val totalGistsBytes = gists.sumOf { utf8Size(it.id) + utf8Size(it.gistJson) }

    val allRepoKeys = (detailBytesByRepo.keys + fileBytesByRepo.keys).distinct()
    val detailByKey = details.associateBy { it.fullName }
    val repoItems = allRepoKeys.map { fullName ->
      val detail = detailByKey[fullName]
      val repoFiles = filesByRepo[fullName].orEmpty()
      val detailBytes = detailBytesByRepo[fullName] ?: 0L
      val fileBytes = fileBytesByRepo[fullName] ?: 0L
      val latestUpdate = maxOf(
        detail?.updatedAtMs ?: 0L,
        repoFiles.maxOfOrNull { it.updatedAtMs } ?: 0L,
      )
      CachedRepoStorageItem(
        fullName = fullName,
        totalBytes = detailBytes + fileBytes,
        cachedFilesCount = repoFiles.size,
        explicitlySavedOffline = detail?.savedForOffline == true,
        updatedAtMs = latestUpdate,
      )
    }.sortedByDescending { it.totalBytes }

    val totalBytes = totalDetailBytes + totalFilesBytes + totalGistsBytes + repoListBytes + diskTempAndApkBytes

    return OfflineCacheSummary(
      totalBytes = totalBytes,
      repoDetailsBytes = totalDetailBytes,
      cachedFilesBytes = totalFilesBytes,
      cachedGistsBytes = totalGistsBytes,
      repoListBytes = repoListBytes,
      diskTempAndApkBytes = diskTempAndApkBytes,
      apkCacheBytes = apkCacheBytes,
      offlineRepoCount = repoItems.size,
      explicitlySavedCount = details.count { it.savedForOffline },
      cachedFilesCount = files.size,
      cachedGistsCount = gists.size,
      cachedRepoListCount = repoListCount,
      syncLogCount = syncLogCount,
      cachedRepos = repoItems,
    )
  }

  private fun utf8Size(text: String): Long {
    if (text.isEmpty()) return 0L
    return text.toByteArray(Charsets.UTF_8).size.toLong()
  }
}

data class CachedRepoStorageItem(
  val fullName: String,
  val totalBytes: Long,
  val cachedFilesCount: Int,
  val explicitlySavedOffline: Boolean,
  val updatedAtMs: Long,
)

data class OfflineCacheSummary(
  val totalBytes: Long = 0L,
  val repoDetailsBytes: Long = 0L,
  val cachedFilesBytes: Long = 0L,
  val cachedGistsBytes: Long = 0L,
  val repoListBytes: Long = 0L,
  val diskTempAndApkBytes: Long = 0L,
  val apkCacheBytes: Long = 0L,
  val offlineRepoCount: Int = 0,
  val explicitlySavedCount: Int = 0,
  val cachedFilesCount: Int = 0,
  val cachedGistsCount: Int = 0,
  val cachedRepoListCount: Int = 0,
  val syncLogCount: Int = 0,
  val cachedRepos: List<CachedRepoStorageItem> = emptyList(),
)
