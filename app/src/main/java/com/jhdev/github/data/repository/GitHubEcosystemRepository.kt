package com.jhdev.github.data.repository

import android.content.Context
import android.net.Uri
import com.jhdev.github.data.local.AuthMode
import com.jhdev.github.data.local.CachedRepoEntity
import com.jhdev.github.data.remote.ArtifactDto
import com.jhdev.github.data.remote.CreateGistRequest
import com.jhdev.github.data.remote.CreatePagesRequest
import com.jhdev.github.data.remote.CreatePullRequestRequest
import com.jhdev.github.data.remote.CreateReleaseRequest
import com.jhdev.github.data.remote.DispatchWorkflowRequest
import com.jhdev.github.data.remote.GistDto
import com.jhdev.github.data.remote.GistFileContentRequest
import com.jhdev.github.data.remote.GistUpdateFileRequest
import com.jhdev.github.data.remote.GitHubEventDto
import com.jhdev.github.data.remote.GitHubOrgDto
import com.jhdev.github.data.remote.MergePullRequestRequest
import com.jhdev.github.data.remote.MergePullRequestResponse
import com.jhdev.github.data.remote.NotificationDto
import com.jhdev.github.data.remote.PagesDto
import com.jhdev.github.data.remote.PagesSourceDto
import com.jhdev.github.data.remote.PullRequestDto
import com.jhdev.github.data.remote.ReleaseAssetDto
import com.jhdev.github.data.remote.ReleaseDto
import com.jhdev.github.data.remote.RepoOwnerDto
import com.jhdev.github.data.remote.UpdateGistRequest
import com.jhdev.github.data.remote.WorkflowDto
import com.jhdev.github.data.remote.WorkflowRunDto
import com.jhdev.github.util.ApkBuildFilterHelper
import com.jhdev.github.util.ApkInstallerHelper
import com.jhdev.github.util.BuildTelemetryParser
import com.jhdev.github.util.CloudBuildTelemetry
import com.jhdev.github.util.GitHubUrlParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.FilterInputStream
import java.io.InputStream
import java.util.zip.ZipInputStream

internal const val DEFAULT_APK_WORKFLOW_PATH = ".github/workflows/build-apk.yml"

internal val DEFAULT_APK_WORKFLOW_YAML = """name: Build Debug APK

on:
  workflow_dispatch:

jobs:
  build-debug-apk:
    name: Assemble Debug APK
    runs-on: ubuntu-latest

    steps:
      - name: Checkout repository
        uses: actions/checkout@v4

      - name: Set up JDK 17
        uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: '17'

      - name: Setup Gradle caching
        uses: gradle/actions/setup-gradle@v4
        with:
          gradle-home-cache-cleanup: true

      - name: Set up Android SDK
        uses: android-actions/setup-android@v4
        with:
          packages: platform-tools

      - name: Prepare debug keystore
        run: |
          if [ ! -f debug.keystore ]; then
            if [ -f debug.keystore.base64 ]; then
              base64 -d debug.keystore.base64 > debug.keystore
            else
              printf '%s' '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' | base64 -d > debug.keystore
            fi
          fi
          mkdir -p ~/.android
          cp -f debug.keystore ~/.android/debug.keystore

      - name: Prepare Gradle wrapper
        run: |
          if [ -f gradlew ]; then
            chmod +x gradlew
          else
            gradle wrapper && chmod +x gradlew
          fi

      - name: Build Debug APK
        run: ./gradlew assembleDebug --no-daemon --parallel --build-cache --console=plain

      - name: Print APK Signing SHA-1 & SHA-256
        run: |
          APK_PATH="$(find . -path '*/build/outputs/apk/debug/*.apk' -type f | head -n 1)"
          if [ -n "${'$'}APK_PATH" ] && [ -f "${'$'}APK_PATH" ]; then
            keytool -printcert -jarfile "${'$'}APK_PATH" || true
          fi
          if [ -f ~/.android/debug.keystore ]; then
            keytool -list -v -keystore ~/.android/debug.keystore -alias androiddebugkey -storepass android -keypass android | grep -E "SHA1:|SHA256:" || true
          fi

      - name: Upload app-debug.apk artifact
        uses: actions/upload-artifact@v4
        with:
          name: app-debug.apk
          path: "**/build/outputs/apk/debug/*.apk"
          compression-level: 0
          if-no-files-found: error
"""

class GitHubEcosystemRepository(private val context: Context) {
  private val baseRepo by lazy { GitHubRepository.getInstance(context) }
  private val api get() = baseRepo.api
  private val offlineCache get() = baseRepo.offlineCache

  suspend fun fetchNotifications(): Result<List<NotificationDto>> = withContext(Dispatchers.IO) {
    runCatching {
      val resp = api.getNotifications(includeRead = true)
      if (!resp.isSuccessful) throw IllegalStateException("Notifications unavailable (${resp.code()})")
      resp.body().orEmpty()
    }
  }

  suspend fun markNotificationRead(threadId: String): Result<Unit> = withContext(Dispatchers.IO) {
    runCatching {
      val resp = api.markNotificationRead(threadId)
      if (!resp.isSuccessful) throw IllegalStateException("Could not mark read (${resp.code()})")
    }
  }

  suspend fun markAllNotificationsRead(): Result<Unit> = withContext(Dispatchers.IO) {
    runCatching {
      val resp = api.markAllNotificationsRead()
      if (!resp.isSuccessful) throw IllegalStateException("Could not clear notifications (${resp.code()})")
      baseRepo.recordSyncEvent("Notifications Cleared", "Marked all threads as read", "SYNC")
    }
  }

  suspend fun fetchGists(username: String, isTokenMode: Boolean): Result<List<GistDto>> =
    withContext(Dispatchers.IO) {
      val ownerKey = username.ifBlank { "default" }
      val remoteRes = runCatching {
        val resp = if (isTokenMode) api.getMyGists(perPage = 60) else api.getUserGists(username, perPage = 60)
        if (!resp.isSuccessful) throw IllegalStateException("Gists unavailable (${resp.code()})")
        resp.body().orEmpty()
      }
      if (remoteRes.isSuccess) {
        val gists = remoteRes.getOrThrow()
        offlineCache.saveGists(ownerKey, gists)
        remoteRes
      } else {
        val cached = offlineCache.readGists(ownerKey)
        if (cached.isNotEmpty()) Result.success(cached) else remoteRes
      }
    }

  suspend fun fetchGistDetail(gistId: String): Result<GistDto> = withContext(Dispatchers.IO) {
    val ownerLogin = runCatching { baseRepo.sessionFlow.first().userLogin }.getOrDefault("default")
    val remoteRes = runCatching {
      val resp = api.getGist(gistId)
      if (!resp.isSuccessful || resp.body() == null) {
        throw IllegalStateException("Unable to load gist (${resp.code()})")
      }
      resp.body()!!
    }
    if (remoteRes.isSuccess) {
      offlineCache.upsertGist(ownerLogin.ifBlank { "default" }, remoteRes.getOrThrow())
      remoteRes
    } else {
      val cached = offlineCache.readGistById(gistId)
      if (cached != null) Result.success(cached) else remoteRes
    }
  }

  suspend fun createGist(
    description: String,
    files: Map<String, String>,
    isPublic: Boolean,
  ): Result<GistDto> = withContext(Dispatchers.IO) {
    runCatching {
      val cleanFiles = files
        .mapKeys { it.key.trim() }
        .filter { it.key.isNotEmpty() && it.value.isNotEmpty() }
      require(cleanFiles.isNotEmpty()) { "Add at least one file with content." }

      val resp = api.createGist(
        CreateGistRequest(
          description = description.trim().ifEmpty { null },
          isPublic = isPublic,
          files = cleanFiles.mapValues { GistFileContentRequest(it.value) },
        )
      )
      if (!resp.isSuccessful || resp.body() == null) {
        val err = resp.errorBody()?.string().orEmpty()
        if (resp.code() == 404 || resp.code() == 403) {
          val activeScopes = baseRepo.lastRateLimit.scopes.orEmpty()
          throw IllegalStateException(
            "Create gist failed (${resp.code()}): Your GitHub token lacks the 'gist' permission" +
              (if (activeScopes.isNotBlank()) " (current scopes: $activeScopes)" else "") +
              ". Update your token on GitHub with the 'gist' scope (or Account -> Gists: Read & write).",
          )
        }
        throw IllegalStateException("Create gist failed (${resp.code()}): ${err.ifBlank { resp.message() }}")
      }
      val ownerLogin = runCatching { baseRepo.sessionFlow.first().userLogin }.getOrDefault("default")
      offlineCache.upsertGist(ownerLogin.ifBlank { "default" }, resp.body()!!)
      baseRepo.recordSyncEvent("Gist Created", cleanFiles.keys.first(), "CREATE")
      resp.body()!!
    }
  }

  suspend fun updateGist(
    gistId: String,
    description: String,
    originalFiles: Set<String>,
    updatedFiles: Map<String, String>,
  ): Result<GistDto> = withContext(Dispatchers.IO) {
    runCatching {
      val cleaned = updatedFiles
        .mapKeys { it.key.trim() }
        .filter { it.key.isNotEmpty() && it.value.isNotEmpty() }
      require(cleaned.isNotEmpty()) { "Gist must have at least one non-empty file." }

      val patchMap = linkedMapOf<String, GistUpdateFileRequest?>()
      cleaned.forEach { (name, content) ->
        patchMap[name] = GistUpdateFileRequest(content = content)
      }
      // Mark removed files as null so GitHub deletes them
      originalFiles.filter { it !in cleaned.keys }.forEach { removedName ->
        patchMap[removedName] = null
      }

      val resp = api.updateGist(
        gistId = gistId,
        request = UpdateGistRequest(
          description = description.trim().ifEmpty { null },
          files = patchMap,
        ),
      )
      if (!resp.isSuccessful || resp.body() == null) {
        val err = resp.errorBody()?.string().orEmpty()
        if (resp.code() == 404 || resp.code() == 403) {
          throw IllegalStateException("Update gist blocked (${resp.code()}): Verify your token has the 'gist' scope.")
        }
        throw IllegalStateException("Update gist failed (${resp.code()}): ${err.ifBlank { resp.message() }}")
      }
      val ownerLogin = runCatching { baseRepo.sessionFlow.first().userLogin }.getOrDefault("default")
      offlineCache.upsertGist(ownerLogin.ifBlank { "default" }, resp.body()!!)
      baseRepo.recordSyncEvent("Gist Updated", cleaned.keys.first(), "EDIT")
      resp.body()!!
    }
  }

  suspend fun deleteGist(gistId: String): Result<Unit> = withContext(Dispatchers.IO) {
    runCatching {
      val resp = api.deleteGist(gistId)
      if (!resp.isSuccessful) {
        if (resp.code() == 404 || resp.code() == 403) {
          throw IllegalStateException("Delete gist blocked (${resp.code()}): Verify your token has the 'gist' scope.")
        }
        throw IllegalStateException("Delete gist failed (${resp.code()})")
      }
      offlineCache.deleteCachedGist(gistId)
      baseRepo.recordSyncEvent("Gist Deleted", gistId.take(8), "DELETE")
    }
  }

  suspend fun fetchUserEvents(username: String): Result<List<GitHubEventDto>> =
    withContext(Dispatchers.IO) {
      runCatching {
        if (username.isBlank()) return@runCatching emptyList()
        val combined = mutableListOf<GitHubEventDto>()
        val firstResp = api.getUserEvents(username = username, perPage = 100, page = 1)
        if (firstResp.isSuccessful) {
          combined.addAll(firstResp.body().orEmpty())
          if (combined.size == 100) {
            val secondResp = api.getUserEvents(username = username, perPage = 100, page = 2)
            if (secondResp.isSuccessful) {
              combined.addAll(secondResp.body().orEmpty())
            }
          }
        }
        combined.distinctBy { it.id }
      }
    }

  suspend fun fetchOrgs(username: String, isTokenMode: Boolean): Result<List<GitHubOrgDto>> =
    withContext(Dispatchers.IO) {
      runCatching {
        val resp = if (isTokenMode) api.getMyOrgs() else api.getUserOrgs(username)
        if (!resp.isSuccessful) return@runCatching emptyList()
        resp.body().orEmpty()
      }
    }

  suspend fun searchGlobalRepositories(query: String): Result<List<CachedRepoEntity>> =
    withContext(Dispatchers.IO) {
      runCatching {
        val q = query.trim()
        require(q.isNotEmpty()) { "Enter a search query or GitHub URL." }

        val parsed = GitHubUrlParser.parse(q)
        if (parsed != null) {
          val exactResp = api.getRepository(parsed.owner, parsed.repo)
          if (exactResp.isSuccessful && exactResp.body() != null) {
            val mapped = baseRepo.mapSearchRepoToEntity(exactResp.body()!!).let { entity ->
              if (!parsed.branch.isNullOrBlank()) entity.copy(defaultBranch = parsed.branch) else entity
            }
            if (q.contains("github.com", ignoreCase = true) || q.startsWith("git@")) {
              return@runCatching listOf(mapped)
            }
            val searchResp = runCatching { api.searchRepositories(q) }.getOrNull()
            val extra = if (searchResp?.isSuccessful == true && searchResp.body() != null) {
              searchResp.body()!!.items
                .map { baseRepo.mapSearchRepoToEntity(it) }
                .filterNot { it.fullName.equals(mapped.fullName, ignoreCase = true) }
            } else {
              emptyList()
            }
            return@runCatching listOf(mapped) + extra
          } else if (q.contains("github.com", ignoreCase = true) || q.startsWith("git@")) {
            throw IllegalStateException("Repository '${parsed.fullName}' not found (${exactResp.code()})")
          }
        }

        val resp = api.searchRepositories(q)
        if (!resp.isSuccessful || resp.body() == null) {
          throw IllegalStateException("Search failed (${resp.code()})")
        }
        resp.body()!!.items.map { baseRepo.mapSearchRepoToEntity(it) }
      }
    }

  suspend fun fetchSingleRepo(owner: String, repo: String): Result<CachedRepoEntity> =
    withContext(Dispatchers.IO) {
      runCatching {
        val resp = api.getRepository(owner, repo)
        if (!resp.isSuccessful || resp.body() == null) {
          throw IllegalStateException("Repository '$owner/$repo' unavailable (${resp.code()})")
        }
        val dto = resp.body()!!
        val entity = baseRepo.mapSearchRepoToEntity(dto)
        if (dto.permissions == null) {
          val activeSession = runCatching { baseRepo.sessionFlow.first() }.getOrNull()
          val isOwn = activeSession?.authMode == AuthMode.TOKEN &&
            activeSession.userLogin.equals(dto.owner.login, ignoreCase = true)
          entity.copy(canPush = isOwn, canAdmin = isOwn)
        } else {
          entity
        }
      }
    }

  suspend fun fetchWorkflowRuns(owner: String, repo: String): Result<List<WorkflowRunDto>> =
    withContext(Dispatchers.IO) {
      runCatching {
        val resp = api.getWorkflowRuns(owner, repo)
        if (!resp.isSuccessful) return@runCatching emptyList()
        resp.body()?.workflowRuns.orEmpty()
      }
    }

  suspend fun rerunWorkflow(owner: String, repo: String, runId: Long): Result<Unit> =
    withContext(Dispatchers.IO) {
      runCatching {
        val resp = api.rerunWorkflow(owner, repo, runId)
        if (!resp.isSuccessful) throw IllegalStateException("Re-run failed (${resp.code()})")
        baseRepo.recordSyncEvent("Workflow Re-run", "$owner/$repo #$runId", "SYNC")
      }
    }

  suspend fun fetchReleases(owner: String, repo: String): Result<List<ReleaseDto>> =
    withContext(Dispatchers.IO) {
      runCatching {
        val resp = api.getReleases(owner, repo)
        if (!resp.isSuccessful) return@runCatching emptyList()
        resp.body().orEmpty()
      }
    }

  suspend fun createRelease(
    owner: String,
    repo: String,
    tagName: String,
    title: String,
    notes: String,
    isPrerelease: Boolean,
  ): Result<ReleaseDto> = withContext(Dispatchers.IO) {
    runCatching {
      val resp = api.createRelease(
        owner,
        repo,
        CreateReleaseRequest(
          tagName = tagName.trim(),
          name = title.trim().ifEmpty { tagName.trim() },
          body = notes.trim().ifEmpty { null },
          prerelease = isPrerelease,
        ),
      )
      if (!resp.isSuccessful || resp.body() == null) {
        throw IllegalStateException("Create release failed (${resp.code()})")
      }
      baseRepo.recordSyncEvent("Release Published", "$owner/$repo ${tagName.trim()}", "CREATE")
      resp.body()!!
    }
  }

  suspend fun deleteRelease(owner: String, repo: String, releaseId: Long): Result<Unit> =
    withContext(Dispatchers.IO) {
      runCatching {
        val resp = api.deleteRelease(owner, repo, releaseId)
        if (!resp.isSuccessful) throw IllegalStateException("Delete release failed (${resp.code()})")
        baseRepo.recordSyncEvent("Release Deleted", "$owner/$repo #$releaseId", "DELETE")
      }
    }

  suspend fun createPullRequest(
    owner: String,
    repo: String,
    title: String,
    headBranch: String,
    baseBranch: String,
    body: String,
  ): Result<PullRequestDto> = withContext(Dispatchers.IO) {
    runCatching {
      val resp = api.createPullRequest(
        owner,
        repo,
        CreatePullRequestRequest(
          title = title.trim(),
          head = headBranch.trim(),
          base = baseBranch.trim(),
          body = body.trim().ifEmpty { null },
        ),
      )
      if (!resp.isSuccessful || resp.body() == null) {
        val err = resp.errorBody()?.string().orEmpty()
        throw IllegalStateException("Create PR failed (${resp.code()}): $err")
      }
      baseRepo.recordSyncEvent("Pull Request Opened", "$owner/$repo #${resp.body()!!.number}", "CREATE")
      resp.body()!!
    }
  }

  suspend fun mergePullRequest(
    owner: String,
    repo: String,
    pullNumber: Int,
    mergeMethod: String,
  ): Result<MergePullRequestResponse> = withContext(Dispatchers.IO) {
    runCatching {
      val resp = api.mergePullRequest(
        owner,
        repo,
        pullNumber,
        MergePullRequestRequest(mergeMethod = mergeMethod),
      )
      if (!resp.isSuccessful || resp.body() == null) {
        val err = resp.errorBody()?.string().orEmpty()
        throw IllegalStateException("Merge failed (${resp.code()}): $err")
      }
      baseRepo.recordSyncEvent("PR Merged", "$owner/$repo #$pullNumber ($mergeMethod)", "EDIT")
      resp.body()!!
    }
  }

  suspend fun fetchLanguages(owner: String, repo: String): Result<Map<String, Long>> =
    withContext(Dispatchers.IO) {
      val fullName = "$owner/$repo"
      val remoteRes = runCatching {
        val resp = api.getRepoLanguages(owner, repo)
        if (!resp.isSuccessful) throw IllegalStateException("Languages unavailable")
        resp.body().orEmpty()
      }
      if (remoteRes.isSuccess) {
        val map = remoteRes.getOrThrow()
        if (map.isNotEmpty()) offlineCache.saveLanguages(fullName, map)
        remoteRes
      } else {
        Result.success(offlineCache.readLanguages(fullName))
      }
    }

  suspend fun fetchCollaborators(owner: String, repo: String): Result<List<RepoOwnerDto>> =
    withContext(Dispatchers.IO) {
      runCatching {
        val resp = api.getCollaborators(owner, repo)
        if (!resp.isSuccessful) return@runCatching emptyList()
        resp.body().orEmpty()
      }
    }

  suspend fun fetchGitHubPages(owner: String, repo: String): Result<PagesDto?> =
    withContext(Dispatchers.IO) {
      runCatching {
        val resp = api.getPages(owner, repo)
        if (resp.code() == 404) return@runCatching null
        if (!resp.isSuccessful) {
          val err = resp.errorBody()?.string().orEmpty()
          throw IllegalStateException("Pages check failed (${resp.code()}): ${err.ifBlank { resp.message() }}")
        }
        resp.body()
      }
    }

  suspend fun enableOrUpdateGitHubPages(
    owner: String,
    repo: String,
    branch: String = "main",
    path: String = "/",
  ): Result<PagesDto> = withContext(Dispatchers.IO) {
    runCatching {
      val cleanPath = if (path == "/docs") "/docs" else "/"
      val repoDto = runCatching { api.getRepository(owner, repo).body() }.getOrNull()
      val requestedBranch = branch.trim().ifBlank { repoDto?.defaultBranch?.ifBlank { "main" } ?: "main" }

      // Verify requested branch exists, falling back to repo default branch if needed
      val activeBranch = runCatching {
        val refCheck = api.getHeadRef(owner, repo, requestedBranch)
        if (refCheck.isSuccessful) requestedBranch
        else {
          val fallback = repoDto?.defaultBranch?.ifBlank { "main" } ?: "main"
          if (fallback != requestedBranch && api.getHeadRef(owner, repo, fallback).isSuccessful) fallback else requestedBranch
        }
      }.getOrDefault(requestedBranch)

      val req = CreatePagesRequest(source = PagesSourceDto(branch = activeBranch, path = cleanPath))
      var createResp = api.createPages(owner, repo, req)

      // Retry briefly if branch/commit was just pushed moments ago
      if (!createResp.isSuccessful && (createResp.code() == 404 || createResp.code() == 422)) {
        for (attempt in 1..3) {
          kotlinx.coroutines.delay(800L * attempt)
          createResp = api.createPages(owner, repo, req)
          if (createResp.isSuccessful || createResp.code() == 409) break
        }
      }

      val pages = when {
        createResp.isSuccessful && createResp.body() != null -> createResp.body()!!
        createResp.code() == 409 -> {
          val updResp = api.updatePages(owner, repo, req)
          if (!updResp.isSuccessful) {
            val updErr = updResp.errorBody()?.string().orEmpty()
            throw IllegalStateException("Update Pages failed (${updResp.code()}): ${updErr.ifBlank { updResp.message() }}")
          }
          runCatching { api.getPages(owner, repo).body() }.getOrNull()
            ?: PagesDto(
              url = buildExpectedPagesUrl(owner, repo),
              htmlUrl = buildExpectedPagesUrl(owner, repo),
              status = "building",
              source = PagesSourceDto(activeBranch, cleanPath),
            )
        }
        else -> {
          val err = createResp.errorBody()?.string().orEmpty()
          val privateNote = if (repoDto?.isPrivate == true) {
            " This repository is Private — GitHub Free plans require Public repos for GitHub Pages (tap 'Make Public & Deploy')."
          } else ""
          val docsNote = if (createResp.code() == 422 && cleanPath == "/docs") {
            " Ensure a /docs folder exists on branch '$activeBranch'."
          } else ""
          val scopeNote = if (createResp.code() == 403) {
            " Ensure your token has 'repo' (Classic) or 'Pages: Read & write' (Fine-grained) permission."
          } else ""
          throw IllegalStateException("Pages deploy failed (${createResp.code()}): ${err.ifBlank { createResp.message() }}$privateNote$docsNote$scopeNote")
        }
      }
      runCatching { api.requestPagesBuild(owner, repo) }
      baseRepo.recordSyncEvent("Website Deployed", buildExpectedPagesUrl(owner, repo), "CREATE")
      if (pages.htmlUrl.isNullOrBlank()) {
        pages.copy(htmlUrl = pages.url.ifBlank { buildExpectedPagesUrl(owner, repo) })
      } else {
        pages
      }
    }
  }

  suspend fun disableGitHubPages(owner: String, repo: String): Result<Unit> =
    withContext(Dispatchers.IO) {
      runCatching {
        val resp = api.deletePages(owner, repo)
        if (!resp.isSuccessful && resp.code() != 404) {
          throw IllegalStateException("Disable Pages failed (${resp.code()})")
        }
        baseRepo.recordSyncEvent("Pages Disabled", "$owner/$repo", "DELETE")
      }
    }

  suspend fun triggerPagesBuild(owner: String, repo: String): Result<PagesDto?> =
    withContext(Dispatchers.IO) {
      runCatching {
        api.requestPagesBuild(owner, repo)
        val resp = api.getPages(owner, repo)
        if (resp.isSuccessful) resp.body() else null
      }
    }

  suspend fun readTextFromUri(uri: Uri): Result<String> = withContext(Dispatchers.IO) {
    runCatching {
      context.contentResolver.openInputStream(uri)?.use { stream ->
        stream.bufferedReader(Charsets.UTF_8).readText()
      } ?: throw IllegalStateException("Could not open selected HTML file.")
    }
  }

  fun buildExpectedPagesUrl(owner: String, repo: String, filePath: String = "index.html"): String {
    val cleanOwner = owner.trim()
    val cleanRepo = repo.trim()
    val base = if (cleanRepo.equals("$cleanOwner.github.io", ignoreCase = true)) {
      "https://$cleanOwner.github.io/"
    } else {
      "https://$cleanOwner.github.io/$cleanRepo/"
    }
    val normalizedFile = filePath.trim().trimStart('/')
    return if (normalizedFile.isBlank() || normalizedFile.equals("index.html", ignoreCase = true)) {
      base
    } else {
      "$base$normalizedFile"
    }
  }

  suspend fun fetchWorkflows(owner: String, repo: String): Result<List<WorkflowDto>> =
    withContext(Dispatchers.IO) {
      runCatching {
        val resp = api.getWorkflows(owner, repo)
        if (!resp.isSuccessful) return@runCatching emptyList()
        resp.body()?.workflows.orEmpty()
      }
    }

  suspend fun inspectApkWorkflowPushTrigger(
    owner: String,
    repo: String,
    branch: String,
    workflowPaths: List<String> = emptyList(),
  ): Boolean = withContext(Dispatchers.IO) {
    val candidates = (listOf(DEFAULT_APK_WORKFLOW_PATH) + workflowPaths)
      .map { it.trim() }
      .filter { it.isNotBlank() && !it.startsWith("dynamic/", ignoreCase = true) }
      .distinct()
    for (path in candidates) {
      val text = baseRepo.fetchFileText(owner, repo, path, branch)
        .getOrNull()?.second.orEmpty()
      if (text.isNotBlank()) {
        return@withContext ApkBuildFilterHelper.workflowYamlHasPushTrigger(text)
      }
    }
    false
  }

  suspend fun installApkBuildWorkflow(
    owner: String,
    repo: String,
    branch: String,
  ): Result<Unit> = withContext(Dispatchers.IO) {
    runCatching {
      val existingSha = baseRepo.fetchFileText(owner, repo, DEFAULT_APK_WORKFLOW_PATH, branch)
        .getOrNull()?.first?.sha
      val isUpdate = existingSha != null
      val commitRes = baseRepo.commitFileChange(
        owner = owner,
        repo = repo,
        path = DEFAULT_APK_WORKFLOW_PATH,
        contentText = DEFAULT_APK_WORKFLOW_YAML,
        commitMessage = if (isUpdate) {
          "Update GitHub Actions Android APK build workflow"
        } else {
          "Add GitHub Actions Android APK build workflow"
        },
        existingSha = existingSha,
        branch = branch,
      )
      commitRes.onFailure { err ->
        val raw = err.message.orEmpty()
        val hint = if (raw.contains("403") || raw.contains("404") || raw.contains("refused")) {
          " Ensure your GitHub token has the 'workflow' permission scope."
        } else {
          ""
        }
        throw IllegalStateException("${raw.ifBlank { "Could not add workflow file." }}$hint")
      }.getOrThrow()
      baseRepo.recordSyncEvent(
        if (isUpdate) "APK Workflow Updated" else "APK Workflow Added",
        "$owner/$repo ($branch)",
        if (isUpdate) "UPDATE" else "CREATE",
      )
    }
  }

  suspend fun triggerApkBuildWorkflow(
    owner: String,
    repo: String,
    workflowId: Long,
    branch: String,
  ): Result<Unit> = withContext(Dispatchers.IO) {
    runCatching {
      val cleanBranch = branch.ifBlank { "main" }
      val resp = api.dispatchWorkflow(
        owner = owner,
        repo = repo,
        workflowId = workflowId,
        request = DispatchWorkflowRequest(ref = cleanBranch),
      )
      if (!resp.isSuccessful) {
        val err = resp.errorBody()?.string().orEmpty()
        val hint = if (resp.code() == 422 && err.contains("workflow_dispatch", ignoreCase = true)) {
          " This workflow needs 'workflow_dispatch:' trigger enabled."
        } else {
          ""
        }
        throw IllegalStateException("APK build trigger failed (${resp.code()}): ${err.ifBlank { resp.message() }}$hint")
      }
      baseRepo.recordSyncEvent("APK Build Started", "$owner/$repo ($cleanBranch)", "SYNC")
    }
  }

  suspend fun fetchRepoArtifacts(owner: String, repo: String): Result<List<ArtifactDto>> =
    withContext(Dispatchers.IO) {
      runCatching {
        val resp = api.getRepoArtifacts(owner, repo, perPage = 30)
        if (!resp.isSuccessful) return@runCatching emptyList()
        resp.body()?.artifacts.orEmpty().filter { !it.expired }
      }
    }

  suspend fun fetchRunArtifacts(owner: String, repo: String, runId: Long): Result<List<ArtifactDto>> =
    withContext(Dispatchers.IO) {
      runCatching {
        val resp = api.getRunArtifacts(owner, repo, runId, perPage = 20)
        if (!resp.isSuccessful) return@runCatching emptyList()
        resp.body()?.artifacts.orEmpty().filter { !it.expired }
      }
    }

  suspend fun downloadAndExtractApkFromArtifact(
    owner: String,
    repo: String,
    artifact: ArtifactDto,
    onProgress: (percent: Int, stage: String) -> Unit = { _, _ -> },
  ): Result<File> = withContext(Dispatchers.IO) {
    runCatching {
      require(!artifact.expired) { "This build artifact has expired on GitHub." }
      val dir = ApkInstallerHelper.apkCacheDir(context)
      val safeOwner = ApkInstallerHelper.sanitizeSegment(owner)
      val safeRepo = ApkInstallerHelper.sanitizeSegment(repo)
      val prefix = "${safeOwner}_${safeRepo}_art${artifact.id}_"

      val existingCached = dir.listFiles { file ->
        file.isFile && file.name.startsWith(prefix) && file.name.endsWith(".apk", ignoreCase = true) && file.length() > 0L
      }?.firstOrNull()
      if (existingCached != null) {
        if (ApkInstallerHelper.validateApkFile(context, existingCached).isSuccess) {
          onProgress(100, "APK ready (${ApkInstallerHelper.formatBytes(existingCached.length())})")
          return@runCatching existingCached
        } else {
          existingCached.delete()
        }
      }

      onProgress(5, "Connecting to GitHub artifact...")
      val downloadUrl = artifact.archiveDownloadUrl.ifBlank {
        "https://api.github.com/repos/$owner/$repo/actions/artifacts/${artifact.id}/zip"
      }
      val request = Request.Builder()
        .url(downloadUrl)
        .header("Accept", "application/vnd.github+json")
        .build()

      var extractedApk: File? = null
      var extractedIsPreferred = false
      val foundEntries = mutableListOf<String>()

      try {
        baseRepo.httpClient.newCall(request).execute().use { resp ->
          if (!resp.isSuccessful) {
            throw IllegalStateException("Artifact download failed (${resp.code})")
          }
          val body = resp.body ?: throw IllegalStateException("Empty artifact response.")
          val expectedLen = body.contentLength().takeIf { it > 0L } ?: artifact.sizeInBytes.takeIf { it > 0L } ?: -1L
          var lastPct = 5
          var lastReportedBytes = 0L

          val countingStream = object : FilterInputStream(body.byteStream()) {
            private var totalRead = 0L

            private fun reportBytes(delta: Int) {
              if (delta <= 0) return
              totalRead += delta
              if (expectedLen > 0L) {
                val pct = (10 + ((totalRead * 82) / expectedLen).toInt()).coerceIn(10, 92)
                if (pct - lastPct >= 4) {
                  lastPct = pct
                  onProgress(pct, "Downloading & extracting APK (${ApkInstallerHelper.formatBytes(totalRead)})...")
                }
              } else if (totalRead - lastReportedBytes >= 64 * 1024L) {
                lastReportedBytes = totalRead
                val pct = (12 + (78 * (1.0 - kotlin.math.exp(-totalRead / (2.5 * 1024 * 1024)))).toInt()).coerceIn(12, 90)
                onProgress(pct, "Downloading & extracting APK (${ApkInstallerHelper.formatBytes(totalRead)})...")
              }
            }

            override fun read(): Int {
              val b = super.read()
              if (b >= 0) reportBytes(1)
              return b
            }

            override fun read(b: ByteArray, off: Int, len: Int): Int {
              val read = super.read(b, off, len)
              if (read > 0) reportBytes(read)
              return read
            }
          }

          ZipInputStream(BufferedInputStream(countingStream, 128 * 1024)).use { zis ->
            while (true) {
              val entry = zis.nextEntry ?: break
              if (!entry.isDirectory) {
                val entryName = File(entry.name).name
                foundEntries.add(entryName)
                if (entryName.endsWith(".apk", ignoreCase = true)) {
                  val isPreferred = entryName.contains("debug", ignoreCase = true) ||
                    entryName.equals("app-debug.apk", ignoreCase = true)
                  if (extractedApk == null || (isPreferred && !extractedIsPreferred)) {
                    extractedApk?.delete()
                    val safeName = ApkInstallerHelper.sanitizeSegment(entryName)
                    val destApk = File(dir, "$prefix$safeName")
                    BufferedOutputStream(FileOutputStream(destApk), 128 * 1024).use { out ->
                      zis.copyTo(out, 128 * 1024)
                    }
                    extractedApk = destApk
                    extractedIsPreferred = isPreferred
                  }
                }
              }
              zis.closeEntry()
            }
          }
        }

        val finalApk = extractedApk ?: throw IllegalStateException(
          if (foundEntries.isEmpty()) "Artifact ZIP is empty."
          else "No .apk file inside artifact (found: ${foundEntries.take(4).joinToString()}).",
        )
        onProgress(95, "Verifying APK package...")
        ApkInstallerHelper.validateApkFile(context, finalApk).getOrElse { err ->
          finalApk.delete()
          throw err
        }
        onProgress(100, "APK ready (${ApkInstallerHelper.formatBytes(finalApk.length())})")
        baseRepo.recordSyncEvent("APK Downloaded", "$owner/$repo • ${finalApk.name}", "EXPORT")
        finalApk
      } catch (t: Throwable) {
        extractedApk?.delete()
        throw t
      }
    }
  }

  suspend fun downloadReleaseAssetApk(
    owner: String,
    repo: String,
    asset: ReleaseAssetDto,
    onProgress: (percent: Int, stage: String) -> Unit = { _, _ -> },
  ): Result<File> = withContext(Dispatchers.IO) {
    runCatching {
      val dir = ApkInstallerHelper.apkCacheDir(context)
      val safeOwner = ApkInstallerHelper.sanitizeSegment(owner)
      val safeRepo = ApkInstallerHelper.sanitizeSegment(repo)
      val safeAsset = ApkInstallerHelper.sanitizeSegment(asset.name.ifBlank { "release.apk" })
      val destFile = File(dir, "${safeOwner}_${safeRepo}_rel${asset.id}_$safeAsset")
      if (destFile.exists() && destFile.length() > 0L) {
        if (ApkInstallerHelper.validateApkFile(context, destFile).isSuccess) {
          onProgress(100, "APK ready (${ApkInstallerHelper.formatBytes(destFile.length())})")
          return@runCatching destFile
        } else {
          destFile.delete()
        }
      }

      onProgress(8, "Downloading ${asset.name}...")
      val targetUrl = asset.url.ifBlank { asset.browserDownloadUrl }
      val request = Request.Builder()
        .url(targetUrl)
        .header("Accept", "application/octet-stream")
        .build()

      try {
        baseRepo.httpClient.newCall(request).execute().use { resp ->
          if (!resp.isSuccessful) {
            throw IllegalStateException("Release APK download failed (${resp.code})")
          }
          val body = resp.body ?: throw IllegalStateException("Empty APK response.")
          val expectedLen = body.contentLength().takeIf { it > 0L } ?: asset.size.takeIf { it > 0L } ?: -1L
          body.byteStream().use { input ->
            BufferedOutputStream(FileOutputStream(destFile), 128 * 1024).use { output ->
              val buffer = ByteArray(128 * 1024)
              var totalRead = 0L
              var lastPct = 8
              var lastReportedBytes = 0L
              while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                output.write(buffer, 0, read)
                totalRead += read
                if (expectedLen > 0L) {
                  val pct = (10 + ((totalRead * 88) / expectedLen).toInt()).coerceIn(10, 98)
                  if (pct - lastPct >= 4) {
                    lastPct = pct
                    onProgress(pct, "Downloading APK (${ApkInstallerHelper.formatBytes(totalRead)})...")
                  }
                } else if (totalRead - lastReportedBytes >= 64 * 1024L) {
                  lastReportedBytes = totalRead
                  val pct = (12 + (82 * (1.0 - kotlin.math.exp(-totalRead / (2.5 * 1024 * 1024)))).toInt()).coerceIn(12, 95)
                  onProgress(pct, "Downloading APK (${ApkInstallerHelper.formatBytes(totalRead)})...")
                }
              }
            }
          }
        }

        ApkInstallerHelper.validateApkFile(context, destFile).getOrElse { err ->
          destFile.delete()
          throw err
        }
        onProgress(100, "APK ready (${ApkInstallerHelper.formatBytes(destFile.length())})")
        baseRepo.recordSyncEvent("Release APK Downloaded", "$owner/$repo • ${asset.name}", "EXPORT")
        destFile
      } catch (t: Throwable) {
        destFile.delete()
        throw t
      }
    }
  }

  suspend fun fetchFailedWorkflowRunReport(
    owner: String,
    repo: String,
    runId: Long,
  ): Result<String> = withContext(Dispatchers.IO) {
    runCatching {
      val jobsResp = api.getWorkflowRunJobs(owner, repo, runId)
      if (!jobsResp.isSuccessful) {
        throw IllegalStateException("Could not load workflow jobs (${jobsResp.code()})")
      }
      val jobs = jobsResp.body()?.jobs.orEmpty()
      val targetJobs = jobs.filter { it.conclusion == "failure" || it.conclusion == "cancelled" }
        .ifEmpty { jobs.take(1) }

      val report = StringBuilder()
      report.appendLine("Workflow Run #$runId on $owner/$repo")
      if (targetJobs.isEmpty()) {
        report.appendLine("No job details returned by GitHub Actions.")
        return@runCatching report.toString()
      }

      targetJobs.forEach { job ->
        report.appendLine("Job: ${job.name} (status=${job.status}, conclusion=${job.conclusion})")
        val failedSteps = job.steps.filter { it.conclusion == "failure" || it.conclusion == "cancelled" }
        if (failedSteps.isNotEmpty()) {
          report.appendLine("Failed Steps:")
          failedSteps.forEach { step ->
            report.appendLine("  - Step ${step.number}: ${step.name} (${step.conclusion})")
          }
        }
        val logReq = Request.Builder()
          .url("https://api.github.com/repos/$owner/$repo/actions/jobs/${job.id}/logs")
          .header("Accept", "application/vnd.github+json")
          .build()
        runCatching {
          baseRepo.httpClient.newCall(logReq).execute().use { logResp ->
            if (logResp.isSuccessful) {
              val rawLines = logResp.body?.string().orEmpty().lines()
              val errorHighlights = rawLines.filter { line ->
                line.contains("FAILURE:", ignoreCase = true) ||
                  line.contains("What went wrong", ignoreCase = true) ||
                  line.contains("Execution failed", ignoreCase = true) ||
                  line.contains("e: file:", ignoreCase = false) ||
                  line.contains("BUILD FAILED", ignoreCase = true) ||
                  line.contains("error:", ignoreCase = true) ||
                  line.contains("Exception", ignoreCase = false)
              }.takeLast(40)
              val tailLines = rawLines.takeLast(65)
              if (errorHighlights.isNotEmpty()) {
                report.appendLine()
                report.appendLine("Highlighted Error Lines:")
                errorHighlights.forEach { report.appendLine(it.take(320)) }
              }
              if (tailLines.isNotEmpty()) {
                report.appendLine()
                report.appendLine("Log Tail:")
                tailLines.forEach { report.appendLine(it.take(320)) }
              }
            } else {
              report.appendLine(
                ApkBuildFilterHelper.formatUnavailableJobLogNote(
                  conclusion = job.conclusion,
                  httpCode = logResp.code,
                ),
              )
            }
          }
        }.onFailure { err ->
          report.appendLine("Job log unavailable: ${err.message}")
        }
      }
      report.toString()
    }
  }

  suspend fun fetchLiveBuildTelemetry(
    owner: String,
    repo: String,
    run: WorkflowRunDto,
    matchedArtifact: ArtifactDto? = null,
    localApkSha1: String = "",
    localApkSha256: String = "",
  ): Result<CloudBuildTelemetry> = withContext(Dispatchers.IO) {
    runCatching {
      val jobsResp = api.getWorkflowRunJobs(owner, repo, run.id)
      val jobs = if (jobsResp.isSuccessful) jobsResp.body()?.jobs.orEmpty() else emptyList()

      val targetJob = jobs.firstOrNull {
        it.conclusion == "failure" || it.status == "completed" || it.status == "in_progress"
      } ?: jobs.firstOrNull()

      var rawJobLogs = ""
      val shouldFetchLogs = targetJob != null &&
        (targetJob.status == "completed" || run.status == "completed") &&
        !run.conclusion.equals("cancelled", ignoreCase = true)
      if (shouldFetchLogs && targetJob != null) {
        val logReq = Request.Builder()
          .url("https://api.github.com/repos/$owner/$repo/actions/jobs/${targetJob.id}/logs")
          .header("Accept", "application/vnd.github+json")
          .build()
        runCatching {
          baseRepo.httpClient.newCall(logReq).execute().use { logResp ->
            if (logResp.isSuccessful) {
              rawJobLogs = logResp.body?.string().orEmpty()
            }
          }
        }
      }

      BuildTelemetryParser.buildTelemetry(
        run = run,
        jobs = jobs,
        rawJobLogs = rawJobLogs,
        matchedArtifact = matchedArtifact,
        localApkSha1 = localApkSha1,
        localApkSha256 = localApkSha256,
      )
    }
  }
}
