package com.jhdev.github.data.repository

import android.content.Context
import android.net.Uri
import android.util.Base64
import androidx.glance.appwidget.updateAll
import com.jhdev.github.data.local.AppPreferences
import com.jhdev.github.data.local.AuthMode
import com.jhdev.github.data.local.CachedRepoEntity
import com.jhdev.github.data.local.RepoPulseDatabase
import com.jhdev.github.data.local.SavedAccount
import com.jhdev.github.data.local.SyncActivityEntity
import com.jhdev.github.data.local.UserSessionPrefs
import com.jhdev.github.data.remote.BranchDto
import com.jhdev.github.data.remote.CommitDetailResponseDto
import com.jhdev.github.data.remote.CommitListItemDto
import com.jhdev.github.data.remote.CreateIssueRequest
import com.jhdev.github.data.remote.CreateRefRequest
import com.jhdev.github.data.remote.CreateRepoRequest
import com.jhdev.github.data.remote.DeleteFileRequest
import com.jhdev.github.data.remote.DeviceCodeResponse
import com.jhdev.github.data.remote.GitHubClientProvider
import com.jhdev.github.data.remote.GitHubRepoDto
import com.jhdev.github.data.remote.IssueDto
import com.jhdev.github.data.remote.PullRequestDto
import com.jhdev.github.data.remote.PutFileRequest
import com.jhdev.github.data.remote.RepoContentDto
import com.jhdev.github.data.remote.TopicsRequest
import com.jhdev.github.data.remote.UpdateIssueRequest
import com.jhdev.github.data.remote.UpdateRepoRequest
import com.jhdev.github.ui.theme.ThemePreference
import com.jhdev.github.widget.RepoPulseWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class GitHubRepository private constructor(private val context: Context) {

  private val clientProvider = GitHubClientProvider()
  private val prefs = AppPreferences(context)
  private val db = RepoPulseDatabase.getInstance(context)
  private val repoDao = db.repoDao()
  private val activityDao = db.syncActivityDao()
  val offlineCache = RepoOfflineCacheHelper(
    detailDao = db.repoDetailCacheDao(),
    fileDao = db.cachedFileDao(),
    gistDao = db.cachedGistDao(),
  )
  private val transferHelper = GitHubTransferHelper(context, clientProvider)
  private val repoScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  val api get() = clientProvider.apiService
  val httpClient get() = clientProvider.okHttpClient
  private val oauthApi get() = clientProvider.oauthService

  init {
    repoScope.launch {
      prefs.sessionFlow.collect { session ->
        clientProvider.token = session.token.ifBlank { null }
      }
    }
  }

  val lastRateLimit get() = clientProvider.lastRateLimit

  private val diskCacheGeneration = MutableStateFlow(0L)

  val sessionFlow: Flow<UserSessionPrefs> = prefs.sessionFlow
  val reposFlow: Flow<List<CachedRepoEntity>> = repoDao.observeAllRepos()
  val syncActivityFlow: Flow<List<SyncActivityEntity>> = activityDao.observeRecentActivity()
  val offlineRepoKeysFlow: Flow<Set<String>> =
    db.repoDetailCacheDao().observeOfflineFullNames().map { it.toSet() }
  val offlineCacheChangeFlow: Flow<Long> = combine(
    repoDao.observeAllRepos(),
    db.repoDetailCacheDao().observeAllDetails(),
    db.cachedFileDao().observeAllFiles(),
    db.cachedGistDao().observeAllGists(),
    diskCacheGeneration,
  ) { repos, details, files, gists, gen ->
    gen + repos.size + details.sumOf { it.updatedAtMs } + files.sumOf { it.updatedAtMs } + gists.sumOf { it.updatedAtMs }
  }

  fun readBootstrapSession(): UserSessionPrefs = prefs.readBootstrapSession()

  suspend fun makeRepositoryPublic(owner: String, repo: String): Result<CachedRepoEntity> = withContext(Dispatchers.IO) {
    runCatching {
      val resp = api.updateRepository(owner, repo, UpdateRepoRequest(isPrivate = false))
      if (!resp.isSuccessful || resp.body() == null) {
        val err = resp.errorBody()?.string().orEmpty()
        throw IllegalStateException("Could not make repository public (${resp.code()}): ${err.ifBlank { resp.message() }}")
      }
      val updated = resp.body()!!.toEntity()
      repoDao.upsert(updated)
      logActivity("Made Public", updated.fullName, "EDIT")
      updated
    }
  }

  suspend fun recordSyncEvent(title: String, detail: String, category: String) {
    logActivity(title, detail, category)
  }

  fun mapSearchRepoToEntity(dto: GitHubRepoDto): CachedRepoEntity = dto.toEntity()

  fun observeRepo(fullName: String): Flow<CachedRepoEntity?> = repoDao.observeRepo(fullName)

  suspend fun signInWithToken(rawToken: String): Result<UserSessionPrefs> = withContext(Dispatchers.IO) {
    runCatching {
      val cleanToken = rawToken.trim()
      require(cleanToken.isNotEmpty()) { "Please enter a valid GitHub Personal Access Token." }
      clientProvider.token = cleanToken
      val response = api.getAuthenticatedUser()
      if (!response.isSuccessful || response.body() == null) {
        clientProvider.token = null
        val err = response.errorBody()?.string().orEmpty()
        throw IllegalStateException("GitHub authentication failed (${response.code()}): ${err.ifBlank { response.message() }}")
      }
      val user = response.body()!!
      val scopes = response.headers()["X-OAuth-Scopes"].orEmpty()
      prefs.saveTokenSession(
        token = cleanToken,
        login = user.login,
        name = user.name ?: user.login,
        avatarUrl = user.avatarUrl.orEmpty(),
        bio = user.bio.orEmpty(),
        publicRepos = user.publicRepos,
        privateRepos = user.totalPrivateRepos ?: 0,
        scopes = scopes,
      )
      logActivity("Authenticated", "Signed in as @${user.login}", "SYNC")
      syncRepositories(forceRefresh = true).getOrThrow()
      prefs.sessionFlow.first()
    }
  }

  suspend fun updateAccountToken(
    targetAccountKey: String?,
    rawNewToken: String,
  ): Result<UserSessionPrefs> = withContext(Dispatchers.IO) {
    runCatching {
      val cleanToken = rawNewToken.trim()
      require(cleanToken.isNotEmpty()) { "Enter a valid GitHub Personal Access Token." }

      val response = api.getAuthenticatedUserWithHeader("Bearer $cleanToken")
      if (!response.isSuccessful || response.body() == null) {
        val err = response.errorBody()?.string().orEmpty()
        throw IllegalStateException(
          "Token verification failed (${response.code()}): ${err.ifBlank { response.message() }}",
        )
      }
      val user = response.body()!!
      val scopes = response.headers()["X-OAuth-Scopes"].orEmpty()
      val updatedAccount = SavedAccount(
        accountKey = "${AuthMode.TOKEN.name}:${user.login.lowercase()}",
        authMode = AuthMode.TOKEN,
        token = cleanToken,
        userLogin = user.login,
        userName = user.name ?: user.login,
        userAvatarUrl = user.avatarUrl.orEmpty(),
        userBio = user.bio.orEmpty(),
        publicReposCount = user.publicRepos,
        privateReposCount = user.totalPrivateRepos ?: 0,
        oauthScopes = scopes,
      )
      val currentSession = prefs.sessionFlow.first()
      prefs.replaceAccountToken(targetAccountKey, updatedAccount)
      val isUpdatingActive = targetAccountKey.isNullOrBlank() ||
        targetAccountKey == currentSession.activeAccountKey ||
        updatedAccount.accountKey == currentSession.activeAccountKey
      if (isUpdatingActive) {
        clientProvider.token = cleanToken
        syncRepositories(forceRefresh = true)
      }
      logActivity("API Token Updated", "@${user.login} (${scopes.ifBlank { "fine-grained / default" }})", "SYNC")
      prefs.sessionFlow.first()
    }
  }

  suspend fun signInPublicExplorer(username: String): Result<UserSessionPrefs> = withContext(Dispatchers.IO) {
    runCatching {
      val cleanUser = username.trim()
      require(cleanUser.isNotEmpty()) { "Please enter a GitHub username." }
      clientProvider.token = null
      val response = api.getPublicUser(cleanUser)
      if (!response.isSuccessful || response.body() == null) {
        throw IllegalStateException("User '$cleanUser' not found (${response.code()}).")
      }
      val user = response.body()!!
      prefs.savePublicExplorerSession(
        login = user.login,
        name = user.name ?: user.login,
        avatarUrl = user.avatarUrl.orEmpty(),
        bio = user.bio.orEmpty(),
        publicRepos = user.publicRepos,
      )
      logActivity("Explorer Mode", "Viewing public repos for @${user.login}", "SYNC")
      syncRepositories(forceRefresh = true).getOrThrow()
      prefs.sessionFlow.first()
    }
  }

  suspend fun requestOAuthDeviceCode(clientId: String): Result<DeviceCodeResponse> = withContext(Dispatchers.IO) {
    runCatching {
      val cleanId = clientId.trim()
      require(cleanId.isNotEmpty()) { "Enter your GitHub OAuth Client ID first." }
      val resp = oauthApi.requestDeviceCode(clientId = cleanId)
      if (!resp.isSuccessful || resp.body() == null) {
        throw IllegalStateException("Device code request failed (${resp.code()}).")
      }
      resp.body()!!
    }
  }

  suspend fun pollOAuthDeviceToken(clientId: String, deviceCode: String): Result<String?> = withContext(Dispatchers.IO) {
    runCatching {
      val resp = oauthApi.pollAccessToken(clientId = clientId.trim(), deviceCode = deviceCode)
      if (!resp.isSuccessful || resp.body() == null) {
        throw IllegalStateException("Token check failed (${resp.code()}).")
      }
      val body = resp.body()!!
      when {
        !body.accessToken.isNullOrBlank() -> body.accessToken
        body.error == "authorization_pending" || body.error == "slow_down" -> null
        else -> throw IllegalStateException(body.errorDescription ?: body.error ?: "OAuth failed.")
      }
    }
  }

  suspend fun switchAccount(accountKey: String): Result<UserSessionPrefs> = withContext(Dispatchers.IO) {
    runCatching {
      val switched = prefs.switchToAccount(accountKey)
        ?: throw IllegalStateException("Selected account no longer exists.")
      clientProvider.token = switched.token.ifBlank { null }
      repoDao.clearAll()
      logActivity("Switched Account", "Active account: @${switched.userLogin}", "SYNC")
      syncRepositories(forceRefresh = true)
      prefs.sessionFlow.first()
    }
  }

  suspend fun removeAccount(accountKey: String): Result<Unit> = withContext(Dispatchers.IO) {
    runCatching {
      val previousActive = prefs.sessionFlow.first().activeAccountKey
      val nextActive = prefs.removeAccount(accountKey)
      if (nextActive == null) {
        clientProvider.token = null
        repoDao.clearAll()
        activityDao.clearAll()
        notifyWidgets()
      } else if (previousActive == accountKey) {
        clientProvider.token = nextActive.token.ifBlank { null }
        repoDao.clearAll()
        logActivity("Account Switched", "Removed previous, active: @${nextActive.userLogin}", "SYNC")
        syncRepositories(forceRefresh = true)
      }
      Unit
    }
  }

  suspend fun signOut() = withContext(Dispatchers.IO) {
    clientProvider.token = null
    prefs.clearSession()
    repoDao.clearAll()
    activityDao.clearAll()
    db.repoDetailCacheDao().clearAll()
    db.cachedFileDao().clearAll()
    db.cachedGistDao().clearAll()
    notifyWidgets()
  }

  suspend fun syncRepositories(forceRefresh: Boolean = false): Result<Int> = withContext(Dispatchers.IO) {
    runCatching {
      val session = prefs.sessionFlow.first()
      if (session.authMode == AuthMode.NONE) return@runCatching 0

      clientProvider.token = session.token.ifBlank { null }
      val etagHeader = if (forceRefresh) null else session.lastReposEtag.ifBlank { null }

      val response = when (session.authMode) {
        AuthMode.TOKEN -> api.getAuthenticatedRepos(ifNoneMatch = etagHeader, page = 1)
        AuthMode.PUBLIC_EXPLORER -> api.getPublicUserRepos(username = session.userLogin, ifNoneMatch = etagHeader, page = 1)
        AuthMode.NONE -> return@runCatching 0
      }

      val now = System.currentTimeMillis()
      val rateSnap = clientProvider.lastRateLimit

      if (response.code() == 304) {
        prefs.updateSyncMetadata(
          timestampMs = now,
          etag = session.lastReposEtag,
          rateRemaining = rateSnap.remaining,
          rateTotal = rateSnap.limit,
          scopes = rateSnap.scopes,
        )
        return@runCatching 0
      }

      if (!response.isSuccessful) {
        val msg = response.errorBody()?.string().orEmpty().ifBlank { response.message() }
        logActivity("Sync Warning", "GitHub returned ${response.code()}: $msg", "ERROR")
        throw IllegalStateException("Sync failed (${response.code()}): $msg")
      }

      val allRemoteRepos = response.body().orEmpty().toMutableList()
      var currentPageSize = allRemoteRepos.size
      var page = 2
      while (currentPageSize >= 100 && page <= 4) {
        val pageResp = when (session.authMode) {
          AuthMode.TOKEN -> api.getAuthenticatedRepos(ifNoneMatch = null, page = page)
          AuthMode.PUBLIC_EXPLORER -> api.getPublicUserRepos(username = session.userLogin, ifNoneMatch = null, page = page)
          AuthMode.NONE -> break
        }
        val extra = if (pageResp.isSuccessful) pageResp.body().orEmpty() else emptyList()
        if (extra.isEmpty()) break
        allRemoteRepos.addAll(extra)
        currentPageSize = extra.size
        page++
      }

      val starredSet = if (session.authMode == AuthMode.TOKEN) {
        runCatching {
          api.getStarredRepos(perPage = 100).body().orEmpty().map { it.fullName }.toSet()
        }.getOrDefault(emptySet())
      } else {
        emptySet()
      }

      val distinctRepos = allRemoteRepos.distinctBy { it.id }
      val entities = distinctRepos.map { it.toEntity(isStarred = it.fullName in starredSet, syncedAtMs = now) }
      repoDao.clearAll()
      repoDao.upsertAll(entities)

      val newEtag = response.headers()["ETag"] ?: ""
      prefs.updateSyncMetadata(
        timestampMs = now,
        etag = newEtag,
        rateRemaining = rateSnap.remaining,
        rateTotal = rateSnap.limit,
        scopes = rateSnap.scopes,
      )

      if (session.pinnedRepos.isEmpty() && entities.isNotEmpty()) {
        prefs.setPinnedRepos(entities.take(3).map { it.fullName })
      }

      logActivity("Real-Time Sync", "Synced ${entities.size} repositories from GitHub", "SYNC")
      notifyWidgets()
      entities.size
    }
  }

  suspend fun createRepository(
    name: String,
    description: String,
    isPrivate: Boolean,
    autoInit: Boolean,
    gitignoreTemplate: String?,
    licenseTemplate: String?,
  ): Result<CachedRepoEntity> = withContext(Dispatchers.IO) {
    runCatching {
      val resp = api.createRepository(
        CreateRepoRequest(
          name = name.trim(),
          description = description.trim().ifEmpty { null },
          isPrivate = isPrivate,
          autoInit = autoInit,
          gitignoreTemplate = gitignoreTemplate?.takeIf { it.isNotBlank() && it != "None" },
          licenseTemplate = licenseTemplate?.takeIf { it.isNotBlank() && it != "None" },
        )
      )
      if (!resp.isSuccessful || resp.body() == null) {
        val err = resp.errorBody()?.string().orEmpty()
        throw IllegalStateException("Create failed (${resp.code()}): $err")
      }
      val entity = resp.body()!!.toEntity()
      repoDao.upsert(entity)
      logActivity("Repository Created", entity.fullName, "CREATE")
      notifyWidgets()
      entity
    }
  }

  suspend fun updateRepository(
    owner: String,
    repo: String,
    newName: String,
    description: String,
    homepage: String,
    isPrivate: Boolean,
    defaultBranch: String,
    archived: Boolean,
    hasIssues: Boolean,
    hasWiki: Boolean,
    topics: List<String>,
  ): Result<CachedRepoEntity> = withContext(Dispatchers.IO) {
    runCatching {
      val oldFullName = "$owner/$repo"
      val resp = api.updateRepository(
        owner = owner,
        repo = repo,
        request = UpdateRepoRequest(
          name = newName.trim().takeIf { it.isNotEmpty() && it != repo },
          description = description.trim(),
          homepage = homepage.trim(),
          isPrivate = isPrivate,
          defaultBranch = defaultBranch.trim().takeIf { it.isNotEmpty() },
          archived = archived,
          hasIssues = hasIssues,
          hasWiki = hasWiki,
        ),
      )
      if (!resp.isSuccessful || resp.body() == null) {
        val err = resp.errorBody()?.string().orEmpty()
        throw IllegalStateException("Update failed (${resp.code()}): $err")
      }
      var updatedDto = resp.body()!!
      val cleanTopics = topics.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.distinct()
      val topicsResp = api.replaceTopics(updatedDto.owner.login, updatedDto.name, TopicsRequest(cleanTopics))
      if (topicsResp.isSuccessful && topicsResp.body() != null) {
        updatedDto = updatedDto.copy(topics = topicsResp.body()!!.names)
      }

      if (updatedDto.fullName != oldFullName) {
        repoDao.deleteByFullName(oldFullName)
      }
      val entity = updatedDto.toEntity()
      repoDao.upsert(entity)
      logActivity("Repository Edited", "Updated ${entity.fullName}", "EDIT")
      notifyWidgets()
      entity
    }
  }

  suspend fun deleteRepository(owner: String, repo: String): Result<Unit> = withContext(Dispatchers.IO) {
    runCatching {
      val resp = api.deleteRepository(owner, repo)
      if (!resp.isSuccessful) {
        val hint = if (resp.code() == 403 || resp.code() == 404) {
          "Ensure your GitHub token includes the 'delete_repo' scope."
        } else ""
        throw IllegalStateException("Delete failed (${resp.code()}). $hint")
      }
      val fullName = "$owner/$repo"
      repoDao.deleteByFullName(fullName)
      val currentPinned = prefs.sessionFlow.first().pinnedRepos
      if (fullName in currentPinned) {
        prefs.setPinnedRepos(currentPinned.filterNot { it == fullName })
      }
      logActivity("Repository Deleted", fullName, "DELETE")
      notifyWidgets()
    }
  }

  suspend fun toggleStar(fullName: String): Result<Boolean> = withContext(Dispatchers.IO) {
    runCatching {
      val existing = repoDao.getRepo(fullName) ?: throw IllegalStateException("Repository not cached.")
      val nextStar = !existing.isStarred
      val resp = if (nextStar) {
        api.starRepository(existing.ownerLogin, existing.name)
      } else {
        api.unstarRepository(existing.ownerLogin, existing.name)
      }
      if (!resp.isSuccessful) {
        throw IllegalStateException("Star update failed (${resp.code()})")
      }
      val nextCount = (existing.starsCount + if (nextStar) 1 else -1).coerceAtLeast(0)
      repoDao.updateStarState(fullName, nextStar, nextCount)
      logActivity(if (nextStar) "Starred" else "Unstarred", fullName, "EDIT")
      notifyWidgets()
      nextStar
    }
  }

  suspend fun forkRepository(owner: String, repo: String): Result<CachedRepoEntity> = withContext(Dispatchers.IO) {
    runCatching {
      val resp = api.forkRepository(owner, repo)
      if (!resp.isSuccessful || resp.body() == null) {
        throw IllegalStateException("Fork failed (${resp.code()})")
      }
      val entity = resp.body()!!.toEntity()
      repoDao.upsert(entity)
      logActivity("Repository Forked", "Forked $owner/$repo -> ${entity.fullName}", "IMPORT")
      notifyWidgets()
      entity
    }
  }

  suspend fun fetchDirectoryContents(
    owner: String,
    repo: String,
    path: String,
    branch: String,
  ): Result<List<RepoContentDto>> = withContext(Dispatchers.IO) {
    val fullName = "$owner/$repo"
    val cleanPath = path.trim('/')
    val remoteRes = runCatching {
      val resp = api.getContents(owner, repo, cleanPath, branch)
      if (resp.code() == 404 && cleanPath.isEmpty()) {
        emptyList()
      } else if (!resp.isSuccessful) {
        throw IllegalStateException("Unable to load files (${resp.code()})")
      } else {
        resp.body().orEmpty().sortedWith(compareBy<RepoContentDto> { it.type != "dir" }.thenBy { it.name.lowercase() })
      }
    }
    if (remoteRes.isSuccess) {
      val list = remoteRes.getOrThrow()
      if (cleanPath.isEmpty()) offlineCache.saveRootFiles(fullName, branch, list)
      remoteRes
    } else if (cleanPath.isEmpty()) {
      val cached = offlineCache.readRootFiles(fullName)
      if (cached.isNotEmpty()) Result.success(cached) else remoteRes
    } else {
      remoteRes
    }
  }

  suspend fun fetchFileText(
    owner: String,
    repo: String,
    path: String,
    branch: String,
  ): Result<Pair<RepoContentDto, String>> = withContext(Dispatchers.IO) {
    val fullName = "$owner/$repo"
    val cleanPath = path.trim('/')
    val remoteRes = runCatching {
      val resp = api.getFileContent(owner, repo, cleanPath, branch)
      if (!resp.isSuccessful || resp.body() == null) {
        throw IllegalStateException("Unable to load file (${resp.code()})")
      }
      val dto = resp.body()!!
      val decoded = decodeBase64Content(dto.content)
      offlineCache.saveFileContent(fullName, branch, cleanPath, dto.sha, decoded)
      dto to decoded
    }
    if (remoteRes.isSuccess) {
      remoteRes
    } else {
      val cached = offlineCache.readFileContent(fullName, branch, cleanPath)
      if (cached != null) {
        Result.success(
          RepoContentDto(
            name = cleanPath.substringAfterLast('/'),
            path = cleanPath,
            sha = cached.sha,
            size = cached.contentText.length.toLong(),
            type = "file",
          ) to cached.contentText
        )
      } else {
        remoteRes
      }
    }
  }

  suspend fun fetchReadmeText(owner: String, repo: String, branch: String): Result<String> = withContext(Dispatchers.IO) {
    val fullName = "$owner/$repo"
    val remoteRes = runCatching {
      val resp = api.getReadme(owner, repo, branch)
      if (!resp.isSuccessful || resp.body() == null) {
        return@runCatching ""
      }
      decodeBase64Content(resp.body()!!.content)
    }
    if (remoteRes.isSuccess) {
      val text = remoteRes.getOrThrow()
      if (text.isNotBlank()) offlineCache.saveReadme(fullName, branch, text)
      remoteRes
    } else {
      val cached = offlineCache.readReadme(fullName)
      if (cached.isNotBlank()) Result.success(cached) else remoteRes
    }
  }

  suspend fun commitFileChange(
    owner: String,
    repo: String,
    path: String,
    contentText: String,
    commitMessage: String,
    existingSha: String?,
    branch: String,
  ): Result<String> = withContext(Dispatchers.IO) {
    runCatching {
      val encoded = Base64.encodeToString(contentText.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
      val resp = api.putFileContent(
        owner = owner,
        repo = repo,
        path = path.trim('/'),
        request = PutFileRequest(
          message = commitMessage.ifBlank { "Update $path via GitHub Pro" },
          content = encoded,
          sha = existingSha,
          branch = branch,
        ),
      )
      if (!resp.isSuccessful || resp.body() == null) {
        val err = resp.errorBody()?.string().orEmpty()
        throw IllegalStateException("Commit failed (${resp.code()}): $err")
      }
      val newSha = resp.body()!!.content?.sha.orEmpty()
      offlineCache.saveFileContent("$owner/$repo", branch, path, newSha, contentText)
      logActivity("File Committed", "$owner/$repo: $path", "EDIT")
      newSha
    }
  }

  suspend fun deleteFile(
    owner: String,
    repo: String,
    path: String,
    sha: String,
    branch: String,
    commitMessage: String,
  ): Result<Unit> = withContext(Dispatchers.IO) {
    runCatching {
      val resp = api.deleteFileContent(
        owner = owner,
        repo = repo,
        path = path.trim('/'),
        request = DeleteFileRequest(
          message = commitMessage.ifBlank { "Delete $path via GitHub Pro" },
          sha = sha,
          branch = branch,
        ),
      )
      if (!resp.isSuccessful) {
        throw IllegalStateException("Delete file failed (${resp.code()})")
      }
      logActivity("File Deleted", "$owner/$repo: $path", "DELETE")
    }
  }

  suspend fun fetchBranches(owner: String, repo: String): Result<List<BranchDto>> = withContext(Dispatchers.IO) {
    val fullName = "$owner/$repo"
    val remoteRes = runCatching {
      val resp = api.getBranches(owner, repo)
      if (!resp.isSuccessful) throw IllegalStateException("Branches unavailable (${resp.code()})")
      resp.body().orEmpty()
    }
    if (remoteRes.isSuccess) {
      val list = remoteRes.getOrThrow()
      offlineCache.saveBranches(fullName, list)
      remoteRes
    } else {
      val cached = offlineCache.readBranches(fullName)
      if (cached.isNotEmpty()) Result.success(cached) else remoteRes
    }
  }

  suspend fun createBranch(
    owner: String,
    repo: String,
    newBranchName: String,
    fromCommitSha: String,
  ): Result<String> = withContext(Dispatchers.IO) {
    runCatching {
      val clean = newBranchName.trim()
      require(clean.isNotEmpty()) { "Branch name cannot be empty." }
      val resp = api.createRef(owner, repo, CreateRefRequest(ref = "refs/heads/$clean", sha = fromCommitSha))
      if (!resp.isSuccessful) {
        val err = resp.errorBody()?.string().orEmpty()
        throw IllegalStateException("Create branch failed (${resp.code()}): ${err.ifBlank { resp.message() }}")
      }
      logActivity("Branch Created", "$owner/$repo -> $clean", "CREATE")
      clean
    }
  }

  suspend fun deleteBranch(owner: String, repo: String, branchName: String): Result<Unit> = withContext(Dispatchers.IO) {
    runCatching {
      val clean = branchName.trim()
      val resp = api.deleteBranchRef(owner, repo, clean)
      if (!resp.isSuccessful) {
        throw IllegalStateException("Delete branch failed (${resp.code()})")
      }
      logActivity("Branch Deleted", "$owner/$repo -> $clean", "DELETE")
    }
  }

  suspend fun fetchCommits(owner: String, repo: String, branch: String): Result<List<CommitListItemDto>> =
    withContext(Dispatchers.IO) {
      val fullName = "$owner/$repo"
      val remoteRes = runCatching {
        val resp = api.getCommits(owner, repo, branch)
        if (resp.code() == 409) return@runCatching emptyList()
        if (!resp.isSuccessful) throw IllegalStateException("Commits failed (${resp.code()})")
        resp.body().orEmpty()
      }
      if (remoteRes.isSuccess) {
        val list = remoteRes.getOrThrow()
        if (list.isNotEmpty()) offlineCache.saveCommits(fullName, list)
        remoteRes
      } else {
        val cached = offlineCache.readCommits(fullName)
        if (cached.isNotEmpty()) Result.success(cached) else remoteRes
      }
    }

  suspend fun fetchCommitDetail(owner: String, repo: String, sha: String): Result<CommitDetailResponseDto> =
    withContext(Dispatchers.IO) {
      runCatching {
        val resp = api.getCommitDetail(owner, repo, sha)
        if (!resp.isSuccessful || resp.body() == null) {
          throw IllegalStateException("Commit diff unavailable (${resp.code()})")
        }
        resp.body()!!
      }
    }

  suspend fun fetchIssues(owner: String, repo: String, state: String = "open"): Result<List<IssueDto>> =
    withContext(Dispatchers.IO) {
      val fullName = "$owner/$repo"
      val remoteRes = runCatching {
        val resp = api.getIssues(owner, repo, state)
        if (!resp.isSuccessful) throw IllegalStateException("Issues failed (${resp.code()})")
        resp.body().orEmpty().filter { it.pullRequest == null }
      }
      if (remoteRes.isSuccess) {
        if (state == "open") offlineCache.saveIssues(fullName, remoteRes.getOrThrow())
        remoteRes
      } else {
        val cached = offlineCache.readIssues(fullName)
        if (cached.isNotEmpty()) Result.success(cached) else remoteRes
      }
    }

  suspend fun createIssue(owner: String, repo: String, title: String, body: String): Result<IssueDto> =
    withContext(Dispatchers.IO) {
      runCatching {
        val resp = api.createIssue(owner, repo, CreateIssueRequest(title.trim(), body.trim().ifEmpty { null }))
        if (!resp.isSuccessful || resp.body() == null) {
          throw IllegalStateException("Create issue failed (${resp.code()})")
        }
        logActivity("Issue Opened", "$owner/$repo #${resp.body()!!.number}", "CREATE")
        resp.body()!!
      }
    }

  suspend fun updateIssueState(owner: String, repo: String, issueNumber: Int, nextState: String): Result<IssueDto> =
    withContext(Dispatchers.IO) {
      runCatching {
        val resp = api.updateIssue(owner, repo, issueNumber, UpdateIssueRequest(state = nextState))
        if (!resp.isSuccessful || resp.body() == null) {
          throw IllegalStateException("Issue update failed (${resp.code()})")
        }
        logActivity("Issue ${nextState.replaceFirstChar { it.uppercase() }}", "$owner/$repo #$issueNumber", "EDIT")
        resp.body()!!
      }
    }

  suspend fun fetchPullRequests(owner: String, repo: String, state: String = "open"): Result<List<PullRequestDto>> =
    withContext(Dispatchers.IO) {
      val fullName = "$owner/$repo"
      val remoteRes = runCatching {
        val resp = api.getPullRequests(owner, repo, state = state)
        if (!resp.isSuccessful) throw IllegalStateException("Pull requests failed (${resp.code()})")
        resp.body().orEmpty()
      }
      if (remoteRes.isSuccess) {
        if (state == "open") offlineCache.savePulls(fullName, remoteRes.getOrThrow())
        remoteRes
      } else {
        val cached = offlineCache.readPulls(fullName)
        if (cached.isNotEmpty()) Result.success(cached) else remoteRes
      }
    }

  suspend fun saveRepositoryForOffline(
    owner: String,
    repo: String,
    branch: String,
    onProgress: (percent: Int, stage: String) -> Unit = { _, _ -> },
  ): Result<Int> =
    withContext(Dispatchers.IO) {
      runCatching {
        val fullName = "$owner/$repo"
        onProgress(10, "Caching branches...")
        fetchBranches(owner, repo)
        onProgress(22, "Caching README...")
        fetchReadmeText(owner, repo, branch)
        onProgress(35, "Caching commit history...")
        fetchCommits(owner, repo, branch)
        onProgress(48, "Caching open issues...")
        fetchIssues(owner, repo, "open")
        onProgress(60, "Caching pull requests...")
        fetchPullRequests(owner, repo, "open")
        onProgress(68, "Caching language breakdown...")
        val langs = runCatching { api.getRepoLanguages(owner, repo).body().orEmpty() }.getOrDefault(emptyMap())
        if (langs.isNotEmpty()) offlineCache.saveLanguages(fullName, langs)
        onProgress(74, "Listing root source files...")
        val rootFiles = fetchDirectoryContents(owner, repo, "", branch).getOrDefault(emptyList())
        val targets = rootFiles.filter { it.type == "file" && it.size in 1L..250_000L }.take(12)
        var savedCount = 0
        targets.forEachIndexed { index, file ->
          val pct = 75 + (((index + 1) * 23) / targets.size.coerceAtLeast(1))
          onProgress(pct.coerceIn(75, 98), "Caching ${file.path} (${index + 1}/${targets.size})...")
          if (fetchFileText(owner, repo, file.path, branch).isSuccess) {
            savedCount++
          }
        }
        offlineCache.markSavedForOffline(fullName, true)
        onProgress(100, "Saved offline ($savedCount source files)")
        logActivity("Saved Offline", "$fullName ($savedCount files cached)", "SYNC")
        savedCount
      }
    }

  suspend fun exportRepoZipToUri(
    owner: String,
    repo: String,
    branch: String,
    uri: Uri,
    onProgress: (percent: Int, stage: String) -> Unit = { _, _ -> },
  ): Result<Long> {
    val result = transferHelper.exportRepoZipToUri(owner, repo, branch, uri, onProgress)
    if (result.isSuccess) {
      logActivity("Repository Exported", "$owner/$repo ($branch.zip)", "EXPORT")
    }
    return result
  }

  suspend fun exportRepoZipToShareFile(
    owner: String,
    repo: String,
    branch: String,
    onProgress: (percent: Int, stage: String) -> Unit = { _, _ -> },
  ): Result<File> {
    val result = transferHelper.exportRepoZipToShareFile(owner, repo, branch, onProgress)
    if (result.isSuccess) {
      logActivity("Archive Shared", "$owner/$repo ($branch.zip)", "EXPORT")
    }
    return result
  }

  suspend fun exportPortfolioBackup(
    uri: Uri,
    onProgress: (percent: Int, stage: String) -> Unit = { _, _ -> },
  ): Result<Int> {
    val session = prefs.sessionFlow.first()
    val repos = repoDao.observeAllRepos().first()
    val result = transferHelper.exportPortfolioJsonToUri(session.userLogin, session.pinnedRepos, repos, uri, onProgress)
    if (result.isSuccess) {
      logActivity("Portfolio Exported", "Saved ${repos.size} repository records", "EXPORT")
    }
    return result
  }

  suspend fun importPortfolioBackup(
    uri: Uri,
    onProgress: (percent: Int, stage: String) -> Unit = { _, _ -> },
  ): Result<Int> = withContext(Dispatchers.IO) {
    onProgress(20, "Reading backup manifest...")
    val parsed = transferHelper.readPortfolioJsonFromUri(uri)
    parsed.mapCatching { backup ->
      onProgress(65, "Restoring pinned shortcuts...")
      if (backup.pinnedRepos.isNotEmpty()) {
        prefs.setPinnedRepos(backup.pinnedRepos)
      }
      logActivity("Portfolio Imported", "Restored ${backup.pinnedRepos.size} pinned shortcuts", "IMPORT")
      notifyWidgets()
      onProgress(100, "Restored ${backup.repositories.size} entries")
      backup.repositories.size
    }
  }

  suspend fun importZipToNewRepository(
    zipUri: Uri,
    repoName: String,
    description: String,
    isPrivate: Boolean,
    commitMessage: String,
    addNoJekyll: Boolean = false,
    onProgress: (percent: Int, stage: String) -> Unit = { _, _ -> },
  ): Result<Pair<CachedRepoEntity, Int>> {
    val res = transferHelper.importZipIntoNewRepo(
      zipUri = zipUri,
      repoName = repoName,
      description = description,
      isPrivate = isPrivate,
      commitMessage = commitMessage,
      addNoJekyll = addNoJekyll,
      onProgress = onProgress,
    )
    return res.mapCatching { (dto, count) ->
      val entity = dto.toEntity()
      repoDao.upsert(entity)
      logActivity("ZIP Imported", "Created ${entity.fullName} with $count files", "IMPORT")
      notifyWidgets()
      entity to count
    }
  }

  suspend fun importZipToExistingRepository(
    zipUri: Uri,
    owner: String,
    repo: String,
    branch: String,
    commitMessage: String,
    onProgress: (percent: Int, stage: String) -> Unit = { _, _ -> },
  ): Result<Int> {
    val res = transferHelper.importZipIntoExistingRepo(zipUri, owner, repo, branch, commitMessage, onProgress)
    if (res.isSuccess) {
      logActivity("ZIP Merged", "Uploaded ${res.getOrNull()} files to $owner/$repo ($branch)", "IMPORT")
    }
    return res
  }

  suspend fun setThemePreference(theme: ThemePreference) = prefs.setThemePreference(theme)
  suspend fun setUseDynamicColor(enabled: Boolean) = prefs.setUseDynamicColor(enabled)
  suspend fun setThemeSeedColor(argb: Int) = prefs.setThemeSeedColor(argb)
  suspend fun setSyncIntervalSeconds(seconds: Int) = prefs.setSyncIntervalSeconds(seconds)
  suspend fun setDirectDeleteEnabled(enabled: Boolean) = prefs.setDirectDeleteEnabled(enabled)
  suspend fun setDirectHomeOnLaunch(enabled: Boolean) = prefs.setDirectHomeOnLaunch(enabled)

  suspend fun togglePinRepoForWidget(fullName: String): Boolean {
    val current = prefs.sessionFlow.first().pinnedRepos.toMutableList()
    val isNowPinned = if (fullName in current) {
      current.remove(fullName)
      false
    } else {
      if (current.size >= 4) current.removeAt(current.lastIndex)
      current.add(0, fullName)
      true
    }
    prefs.setPinnedRepos(current)
    notifyWidgets()
    return isNowPinned
  }

  suspend fun notifyWidgets() {
    runCatching {
      RepoPulseWidget().updateAll(context)
    }
  }

  suspend fun computeOfflineCacheSummary(): OfflineCacheSummary = withContext(Dispatchers.IO) {
    val repos = repoDao.getAllRepos()
    val repoListBytes = repos.sumOf { repo ->
      (repo.name.length + repo.fullName.length + repo.description.length +
        repo.topicsJoined.length + repo.homepage.length + repo.language.length + 128).toLong()
    }
    val syncCount = activityDao.getCount()
    val apkDir = File(context.cacheDir, "apk_builds")
    val apkBytes = directorySizeBytes(apkDir)
    val diskCacheBytes = directorySizeBytes(context.cacheDir)
    offlineCache.computeOfflineStorageBreakdown(
      repoListCount = repos.size,
      repoListBytes = repoListBytes,
      syncLogCount = syncCount,
      diskTempAndApkBytes = diskCacheBytes,
      apkCacheBytes = apkBytes,
    )
  }

  suspend fun deleteOfflineCacheForRepo(fullName: String) = withContext(Dispatchers.IO) {
    offlineCache.deleteRepoOfflineData(fullName)
    diskCacheGeneration.value += 1L
    notifyWidgets()
  }

  suspend fun clearOfflineContentCache() = withContext(Dispatchers.IO) {
    offlineCache.clearAllOfflineContent()
    diskCacheGeneration.value += 1L
    logActivity("Offline Cache Cleared", "Deleted cached repo details, source files & gists", "DELETE")
    notifyWidgets()
  }

  suspend fun clearDiskTempAndApkCache() = withContext(Dispatchers.IO) {
    clearCacheDirContents(context.cacheDir)
    diskCacheGeneration.value += 1L
    logActivity("Temp & APK Cache Cleared", "Freed downloaded APKs, ZIP exports & image cache", "DELETE")
  }

  suspend fun resetAllOfflineAndAppCache() = withContext(Dispatchers.IO) {
    offlineCache.clearAllOfflineContent()
    repoDao.clearAll()
    activityDao.clearAll()
    prefs.clearSyncEtag()
    clearCacheDirContents(context.cacheDir)
    diskCacheGeneration.value += 1L
    notifyWidgets()
  }

  private fun clearCacheDirContents(dir: File) {
    if (!dir.exists()) return
    dir.listFiles()?.forEach { child ->
      runCatching { child.deleteRecursively() }
    }
  }

  private fun directorySizeBytes(file: File): Long {
    if (!file.exists()) return 0L
    if (file.isFile) return file.length()
    return file.listFiles()?.sumOf { directorySizeBytes(it) } ?: 0L
  }

  private suspend fun logActivity(title: String, detail: String, category: String) {
    activityDao.insert(SyncActivityEntity(title = title, detail = detail, category = category))
  }

  private fun decodeBase64Content(raw: String?): String {
    if (raw.isNullOrBlank()) return ""
    val cleaned = raw.replace("\n", "").replace("\r", "")
    return runCatching {
      String(Base64.decode(cleaned, Base64.DEFAULT), Charsets.UTF_8)
    }.getOrDefault("")
  }

  private fun GitHubRepoDto.toEntity(
    isStarred: Boolean = false,
    syncedAtMs: Long = System.currentTimeMillis(),
  ) = CachedRepoEntity(
    id = id,
    name = name,
    fullName = fullName,
    ownerLogin = owner.login,
    ownerAvatarUrl = owner.avatarUrl.orEmpty(),
    description = description.orEmpty(),
    htmlUrl = htmlUrl,
    isPrivate = isPrivate,
    isFork = fork,
    isArchived = archived,
    defaultBranch = defaultBranch,
    language = language.orEmpty(),
    starsCount = stargazersCount,
    forksCount = forksCount,
    openIssuesCount = openIssuesCount,
    topicsJoined = topics.joinToString(","),
    homepage = homepage.orEmpty(),
    hasIssues = hasIssues,
    hasWiki = hasWiki,
    hasProjects = hasProjects,
    updatedAt = updatedAt,
    pushedAt = pushedAt ?: updatedAt,
    sizeKb = size,
    isStarred = isStarred,
    canPush = permissions?.push ?: true,
    canAdmin = permissions?.admin ?: true,
    syncedAtMs = syncedAtMs,
  )

  companion object {
    @Volatile
    private var INSTANCE: GitHubRepository? = null

    fun getInstance(context: Context): GitHubRepository {
      return INSTANCE ?: synchronized(this) {
        INSTANCE ?: GitHubRepository(context.applicationContext).also { INSTANCE = it }
      }
    }
  }
}
