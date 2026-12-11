package com.jhdev.github.data.repository

import android.content.Context
import android.net.Uri
import com.jhdev.github.data.local.CachedRepoEntity
import com.jhdev.github.data.remote.CreateRepoRequest
import com.jhdev.github.data.remote.GitBlobRequest
import com.jhdev.github.data.remote.GitCommitRequest
import com.jhdev.github.data.remote.GitHubApiService
import com.jhdev.github.data.remote.GitHubClientProvider
import com.jhdev.github.data.remote.GitHubRepoDto
import com.jhdev.github.data.remote.GitTreeItemRequest
import com.jhdev.github.data.remote.GitTreeRequest
import com.jhdev.github.data.remote.PutFileRequest
import com.jhdev.github.data.remote.UpdateRefRequest
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Types
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File

@JsonClass(generateAdapter = true)
data class PortfolioBackupDto(
  val exportedAtMs: Long,
  val userLogin: String,
  val pinnedRepos: List<String>,
  val repositories: List<PortfolioRepoSummaryDto>,
)

@JsonClass(generateAdapter = true)
data class PortfolioRepoSummaryDto(
  val fullName: String,
  val description: String,
  val htmlUrl: String,
  val defaultBranch: String,
  val language: String,
  val isPrivate: Boolean,
)

class GitHubTransferHelper(
  private val context: Context,
  private val clientProvider: GitHubClientProvider,
) {
  private val api: GitHubApiService get() = clientProvider.apiService

  suspend fun exportRepoZipToUri(
    owner: String,
    repo: String,
    branch: String,
    destinationUri: Uri,
    onProgress: (percent: Int, stage: String) -> Unit = { _, _ -> },
  ): Result<Long> = withContext(Dispatchers.IO) {
    runCatching {
      onProgress(5, "Connecting to GitHub archive...")
      val url = "https://api.github.com/repos/$owner/$repo/zipball/$branch"
      val request = Request.Builder().url(url).get().build()
      clientProvider.okHttpClient.newCall(request).execute().use { response ->
        if (!response.isSuccessful) {
          throw IllegalStateException("Export failed (${response.code}): ${response.message}")
        }
        val body = response.body ?: throw IllegalStateException("Empty archive response from GitHub.")
        val totalBytes = body.contentLength()
        val output = context.contentResolver.openOutputStream(destinationUri)
          ?: throw IllegalStateException("Unable to open destination file for writing.")
        var copiedBytes = 0L
        var lastReported = 5
        output.use { out ->
          body.byteStream().use { input ->
            val buffer = ByteArray(8 * 1024)
            while (true) {
              val read = input.read(buffer)
              if (read == -1) break
              out.write(buffer, 0, read)
              copiedBytes += read
              val pct = if (totalBytes > 0L) {
                ((copiedBytes * 95L) / totalBytes).toInt().coerceIn(5, 98)
              } else {
                val kb = (copiedBytes / 1024L).toInt()
                (10 + (kb / 32)).coerceIn(10, 92)
              }
              if (pct >= lastReported + 2) {
                lastReported = pct
                val kbText = (copiedBytes / 1024L).coerceAtLeast(1L)
                onProgress(pct, "Downloading archive ($kbText KB)...")
              }
            }
          }
        }
        onProgress(100, "Export saved (${(copiedBytes / 1024L).coerceAtLeast(1L)} KB)")
        copiedBytes
      }
    }
  }

  suspend fun exportRepoZipToShareFile(
    owner: String,
    repo: String,
    branch: String,
    onProgress: (percent: Int, stage: String) -> Unit = { _, _ -> },
  ): Result<File> = withContext(Dispatchers.IO) {
    runCatching {
      onProgress(8, "Preparing share archive...")
      val url = "https://api.github.com/repos/$owner/$repo/zipball/$branch"
      val request = Request.Builder().url(url).get().build()
      clientProvider.okHttpClient.newCall(request).execute().use { response ->
        if (!response.isSuccessful) {
          throw IllegalStateException("Export failed (${response.code}): ${response.message}")
        }
        val body = response.body ?: throw IllegalStateException("Empty archive response.")
        val totalBytes = body.contentLength()
        val safeName = "${repo}_${branch.replace('/', '_')}.zip"
        val file = ZipArchiveHelper.createExportTempFile(context, safeName)
        var copiedBytes = 0L
        var lastReported = 8
        file.outputStream().use { out ->
          body.byteStream().use { input ->
            val buffer = ByteArray(8 * 1024)
            while (true) {
              val read = input.read(buffer)
              if (read == -1) break
              out.write(buffer, 0, read)
              copiedBytes += read
              val pct = if (totalBytes > 0L) {
                ((copiedBytes * 95L) / totalBytes).toInt().coerceIn(8, 98)
              } else {
                (15 + (copiedBytes / (32 * 1024)).toInt()).coerceIn(15, 92)
              }
              if (pct >= lastReported + 2) {
                lastReported = pct
                onProgress(pct, "Downloading ZIP (${(copiedBytes / 1024L).coerceAtLeast(1L)} KB)...")
              }
            }
          }
        }
        onProgress(100, "Archive ready to share")
        file
      }
    }
  }

  suspend fun exportPortfolioJsonToUri(
    userLogin: String,
    pinnedRepos: List<String>,
    repos: List<CachedRepoEntity>,
    destinationUri: Uri,
    onProgress: (percent: Int, stage: String) -> Unit = { _, _ -> },
  ): Result<Int> = withContext(Dispatchers.IO) {
    runCatching {
      onProgress(20, "Serializing ${repos.size} repositories...")
      val backup = PortfolioBackupDto(
        exportedAtMs = System.currentTimeMillis(),
        userLogin = userLogin,
        pinnedRepos = pinnedRepos,
        repositories = repos.map {
          PortfolioRepoSummaryDto(
            fullName = it.fullName,
            description = it.description,
            htmlUrl = it.htmlUrl,
            defaultBranch = it.defaultBranch,
            language = it.language,
            isPrivate = it.isPrivate,
          )
        },
      )
      onProgress(60, "Writing JSON backup file...")
      val adapter = clientProvider.moshi.adapter(PortfolioBackupDto::class.java).indent("  ")
      val json = adapter.toJson(backup)
      val out = context.contentResolver.openOutputStream(destinationUri)
        ?: throw IllegalStateException("Unable to write portfolio JSON.")
      out.use { it.write(json.toByteArray(Charsets.UTF_8)) }
      onProgress(100, "Exported ${repos.size} repository entries")
      repos.size
    }
  }

  fun readPortfolioJsonFromUri(uri: Uri): Result<PortfolioBackupDto> {
    return runCatching {
      val raw = context.contentResolver.openInputStream(uri)?.use {
        it.readBytes().toString(Charsets.UTF_8)
      } ?: throw IllegalStateException("Could not read selected JSON file.")
      val adapter = clientProvider.moshi.adapter(PortfolioBackupDto::class.java)
      adapter.fromJson(raw) ?: throw IllegalStateException("Invalid portfolio backup JSON.")
    }
  }

  suspend fun importZipIntoNewRepo(
    zipUri: Uri,
    repoName: String,
    description: String,
    isPrivate: Boolean,
    commitMessage: String,
    addNoJekyll: Boolean = false,
    onProgress: (percent: Int, stage: String) -> Unit = { _, _ -> },
  ): Result<Pair<GitHubRepoDto, Int>> = withContext(Dispatchers.IO) {
    runCatching {
      onProgress(5, "Unpacking ZIP archive...")
      val rawEntries = ZipArchiveHelper.readZipEntries(context, zipUri)
      val entries = if (addNoJekyll && rawEntries.none { it.relativePath.equals(".nojekyll", ignoreCase = true) }) {
        rawEntries + ImportedZipEntry(".nojekyll", ByteArray(0))
      } else {
        rawEntries
      }
      onProgress(12, "Creating repository '$repoName' on GitHub...")
      val createdResp = api.createRepository(
        CreateRepoRequest(
          name = repoName.trim(),
          description = description.trim().ifEmpty { "Imported via GitHub Pro" },
          isPrivate = isPrivate,
          autoInit = true,
        )
      )
      if (!createdResp.isSuccessful) {
        val errText = createdResp.errorBody()?.string().orEmpty()
        throw IllegalStateException("Failed to create repository (${createdResp.code()}): ${errText.ifBlank { createdResp.message() }}")
      }
      val repoDto = createdResp.body() ?: throw IllegalStateException("Missing created repository.")
      val owner = repoDto.owner.login
      val branch = repoDto.defaultBranch.ifBlank { "main" }

      // Give GitHub a brief moment if auto_init commit reference is still settling
      val count = uploadEntriesToRepo(
        owner = owner,
        repo = repoDto.name,
        branch = branch,
        entries = entries,
        commitMessage = commitMessage.ifBlank { "Import ${entries.size} files via GitHub Pro" },
        basePercent = 18,
        onProgress = onProgress,
      )
      onProgress(100, "Uploaded $count files to ${repoDto.fullName}")
      repoDto to count
    }
  }

  suspend fun importZipIntoExistingRepo(
    zipUri: Uri,
    owner: String,
    repo: String,
    branch: String,
    commitMessage: String,
    onProgress: (percent: Int, stage: String) -> Unit = { _, _ -> },
  ): Result<Int> = withContext(Dispatchers.IO) {
    runCatching {
      onProgress(6, "Reading ZIP archive...")
      val entries = ZipArchiveHelper.readZipEntries(context, zipUri)
      val uploaded = uploadEntriesToRepo(
        owner = owner,
        repo = repo,
        branch = branch,
        entries = entries,
        commitMessage = commitMessage.ifBlank { "Import ${entries.size} files via GitHub Pro" },
        basePercent = 14,
        onProgress = onProgress,
      )
      onProgress(100, "Merged $uploaded files into $owner/$repo")
      uploaded
    }
  }

  private suspend fun uploadEntriesToRepo(
    owner: String,
    repo: String,
    branch: String,
    entries: List<ImportedZipEntry>,
    commitMessage: String,
    basePercent: Int,
    onProgress: (percent: Int, stage: String) -> Unit,
  ): Int {
    val total = entries.size.coerceAtLeast(1)
    val uploadSpan = 92 - basePercent
    var headResp = api.getHeadRef(owner, repo, branch)
    if (!headResp.isSuccessful) {
      for (attempt in 1..3) {
        kotlinx.coroutines.delay(500L * attempt)
        headResp = api.getHeadRef(owner, repo, branch)
        if (headResp.isSuccessful) break
      }
    }

    if (headResp.isSuccessful && headResp.body() != null) {
      val parentCommitSha = headResp.body()!!.refObject.sha
      val treeItems = mutableListOf<GitTreeItemRequest>()
      entries.forEachIndexed { idx, entry ->
        val filePct = basePercent + (((idx + 1) * uploadSpan) / total)
        onProgress(filePct.coerceIn(basePercent, 92), "Uploading ${idx + 1}/$total: ${entry.relativePath.substringAfterLast('/')}")
        val blobResp = api.createBlob(
          owner = owner,
          repo = repo,
          request = GitBlobRequest(content = entry.toBase64(), encoding = "base64"),
        )
        if (!blobResp.isSuccessful || blobResp.body() == null) {
          throw IllegalStateException("Failed uploading ${entry.relativePath} (${blobResp.code()})")
        }
        treeItems.add(
          GitTreeItemRequest(
            path = entry.relativePath,
            sha = blobResp.body()!!.sha,
          )
        )
      }

      onProgress(94, "Building Git tree...")
      val treeResp = api.createTree(
        owner = owner,
        repo = repo,
        request = GitTreeRequest(tree = treeItems, baseTree = parentCommitSha),
      )
      if (!treeResp.isSuccessful || treeResp.body() == null) {
        throw IllegalStateException("Failed creating git tree (${treeResp.code()})")
      }

      onProgress(97, "Creating commit on $branch...")
      val commitResp = api.createGitCommit(
        owner = owner,
        repo = repo,
        request = GitCommitRequest(
          message = commitMessage,
          tree = treeResp.body()!!.sha,
          parents = listOf(parentCommitSha),
        ),
      )
      if (!commitResp.isSuccessful || commitResp.body() == null) {
        throw IllegalStateException("Failed creating commit (${commitResp.code()})")
      }

      onProgress(99, "Updating branch reference...")
      val updateRefResp = api.updateHeadRef(
        owner = owner,
        repo = repo,
        branch = branch,
        request = UpdateRefRequest(sha = commitResp.body()!!.sha, force = false),
      )
      if (!updateRefResp.isSuccessful) {
        throw IllegalStateException("Failed updating branch ref (${updateRefResp.code()})")
      }
      return entries.size
    } else {
      var uploaded = 0
      entries.forEachIndexed { idx, entry ->
        val filePct = basePercent + (((idx + 1) * (98 - basePercent)) / total)
        onProgress(filePct.coerceIn(basePercent, 98), "Uploading ${idx + 1}/$total: ${entry.relativePath.substringAfterLast('/')}")
        val encoded = entry.toBase64()
        var putResp = api.putFileContent(
          owner = owner,
          repo = repo,
          path = entry.relativePath,
          request = PutFileRequest(
            message = commitMessage,
            content = encoded,
            branch = branch,
          ),
        )
        if (putResp.code() == 409 || putResp.code() == 422) {
          val existingSha = runCatching { api.getFileContent(owner, repo, entry.relativePath, branch).body()?.sha }.getOrNull()
          if (!existingSha.isNullOrBlank()) {
            putResp = api.putFileContent(
              owner = owner,
              repo = repo,
              path = entry.relativePath,
              request = PutFileRequest(
                message = commitMessage,
                content = encoded,
                sha = existingSha,
                branch = branch,
              ),
            )
          }
        }
        if (!putResp.isSuccessful) {
          val errBody = putResp.errorBody()?.string().orEmpty()
          throw IllegalStateException("Failed importing ${entry.relativePath} (${putResp.code()}): ${errBody.ifBlank { putResp.message() }}")
        }
        uploaded++
      }
      return uploaded
    }
  }

  @Suppress("unused")
  private fun jsonListAdapter() = clientProvider.moshi.adapter<List<String>>(
    Types.newParameterizedType(List::class.java, String::class.java)
  )
}
