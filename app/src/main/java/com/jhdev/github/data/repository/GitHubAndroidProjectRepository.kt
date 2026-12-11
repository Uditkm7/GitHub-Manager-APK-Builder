package com.jhdev.github.data.repository

import android.content.Context
import android.util.Base64
import com.jhdev.github.data.remote.DeleteFileRequest
import com.jhdev.github.data.remote.GitBlobRequest
import com.jhdev.github.data.remote.GitCommitRequest
import com.jhdev.github.data.remote.GitTreeItemRequest
import com.jhdev.github.data.remote.GitTreeListEntryDto
import com.jhdev.github.data.remote.GitTreeRequest
import com.jhdev.github.data.remote.UpdateRefRequest
import com.jhdev.github.util.AndroidProjectConfigPatcher
import com.jhdev.github.util.AndroidRepoProjectInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicInteger

class GitHubAndroidProjectRepository(private val context: Context) {
  private val baseRepo by lazy { GitHubRepository.getInstance(context) }
  private val api get() = baseRepo.api

  suspend fun inspectRepoAndroidIdentity(
    owner: String,
    repo: String,
    branch: String,
  ): Result<AndroidRepoProjectInfo> = withContext(Dispatchers.IO) {
    runCatching {
      val cleanBranch = branch.ifBlank { "main" }
      val headResp = api.getHeadRef(owner, repo, cleanBranch)
      if (!headResp.isSuccessful || headResp.body() == null) {
        return@runCatching AndroidRepoProjectInfo(isAndroidProject = false)
      }
      val headSha = headResp.body()!!.refObject.sha
      val treeResp = api.getGitTree(owner, repo, headSha, recursive = 1)
      val entries = if (treeResp.isSuccessful) {
        treeResp.body()?.tree.orEmpty().filter { it.type == "blob" }
      } else {
        emptyList()
      }
      val allPaths = entries.map { it.path }

      val gradlePath = allPaths.firstOrNull {
        it == "app/build.gradle.kts" || it == "app/build.gradle"
      } ?: allPaths.firstOrNull {
        (it.endsWith("/build.gradle.kts") || it.endsWith("/build.gradle")) &&
          !it.startsWith("build.") &&
          !it.startsWith("buildSrc/")
      } ?: allPaths.firstOrNull {
        it == "build.gradle.kts" || it == "build.gradle"
      }

      val modulePrefix = when {
        gradlePath == null -> "app"
        gradlePath.contains('/') -> gradlePath.substringBeforeLast('/')
        else -> ""
      }

      val stringsPath = findPreferredPath(
        allPaths,
        listOfNotNull(
          prefixPath(modulePrefix, "src/main/res/values/strings.xml"),
          "app/src/main/res/values/strings.xml",
          "src/main/res/values/strings.xml",
        ),
      ) ?: allPaths.firstOrNull { it.endsWith("res/values/strings.xml") }

      val manifestPath = findPreferredPath(
        allPaths,
        listOfNotNull(
          prefixPath(modulePrefix, "src/main/AndroidManifest.xml"),
          "app/src/main/AndroidManifest.xml",
          "src/main/AndroidManifest.xml",
        ),
      ) ?: allPaths.firstOrNull { it.endsWith("AndroidManifest.xml") }

      val settingsPath = allPaths.firstOrNull {
        it == "settings.gradle.kts" || it == "settings.gradle"
      }
      val hasMetadataJson = allPaths.any { it == "metadata.json" }
      val googleServicesPath = findPreferredPath(
        allPaths,
        listOfNotNull(
          prefixPath(modulePrefix, "google-services.json"),
          "app/google-services.json",
          "google-services.json",
        ),
      )

      val isAndroid = gradlePath != null || manifestPath != null || stringsPath != null
      if (!isAndroid) {
        return@runCatching AndroidRepoProjectInfo(isAndroidProject = false)
      }

      val iconCandidates = findLauncherIconCandidates(allPaths, modulePrefix)

      val fetchedTexts = coroutineScope {
        val gradleDef = async { gradlePath?.let { fetchTextSafe(owner, repo, it, cleanBranch) } }
        val stringsDef = async { stringsPath?.let { fetchTextSafe(owner, repo, it, cleanBranch) } }
        val manifestDef = async { manifestPath?.let { fetchTextSafe(owner, repo, it, cleanBranch) } }
        val settingsDef = async { settingsPath?.let { fetchTextSafe(owner, repo, it, cleanBranch) } }
        val bgXmlDef = async {
          val bgPath = allPaths.firstOrNull {
            it.endsWith("res/drawable/ic_launcher_background.xml") ||
              it.endsWith("res/values/ic_launcher_background.xml")
          }
          bgPath?.let { fetchTextSafe(owner, repo, it, cleanBranch) }
        }
        val iconDef = async {
          val firstRaster = iconCandidates.firstOrNull {
            it.endsWith(".png", true) || it.endsWith(".jpg", true) || it.endsWith(".jpeg", true) || it.endsWith(".webp", true)
          }
          firstRaster?.let { it to fetchBytesSafe(owner, repo, it, cleanBranch) }
        }
        arrayOf(
          gradleDef.await(),
          stringsDef.await(),
          manifestDef.await(),
          settingsDef.await(),
          bgXmlDef.await(),
          iconDef.await(),
        )
      }

      val gradleText = fetchedTexts[0] as? String
      val stringsText = fetchedTexts[1] as? String
      val manifestText = fetchedTexts[2] as? String
      val settingsText = fetchedTexts[3] as? String
      val bgXmlText = fetchedTexts[4] as? String
      @Suppress("UNCHECKED_CAST")
      val iconPair = fetchedTexts[5] as? Pair<String, ByteArray?>

      val parsedGradle = gradleText?.let { AndroidProjectConfigPatcher.parseGradleFields(it) }
      val parsedAppName = stringsText?.let { AndroidProjectConfigPatcher.parseAppNameFromStringsXml(it) }
      val parsedRootName = settingsText?.let { AndroidProjectConfigPatcher.parseRootProjectNameFromSettings(it) }
      val manifestPkg = manifestText?.let { AndroidProjectConfigPatcher.parseManifestPackage(it) }
      val bgHex = bgXmlText?.let { AndroidProjectConfigPatcher.parseHexColorFromXml(it) } ?: "#1D4ED8"

      val resolvedNamespace = parsedGradle?.namespace?.ifBlank { manifestPkg.orEmpty() }
        ?: manifestPkg.orEmpty()
      val resolvedAppId = parsedGradle?.applicationId?.ifBlank { resolvedNamespace }
        ?: resolvedNamespace

      AndroidRepoProjectInfo(
        isAndroidProject = true,
        modulePrefix = modulePrefix.ifBlank { "app" },
        appName = parsedAppName ?: parsedRootName ?: repo,
        rootProjectName = parsedRootName ?: parsedAppName ?: repo,
        applicationId = resolvedAppId,
        namespace = resolvedNamespace,
        versionName = parsedGradle?.versionName.orEmpty(),
        versionCode = parsedGradle?.versionCode.orEmpty(),
        minSdk = parsedGradle?.minSdk.orEmpty(),
        targetSdk = parsedGradle?.targetSdk.orEmpty(),
        compileSdk = parsedGradle?.compileSdk.orEmpty(),
        hasMetadataJson = hasMetadataJson,
        hasGoogleServicesJson = googleServicesPath != null,
        stringsXmlPath = stringsPath,
        gradleBuildPath = gradlePath,
        settingsGradlePath = settingsPath,
        manifestPath = manifestPath,
        iconCandidatePaths = iconCandidates,
        iconPreviewBytes = iconPair?.second,
        iconBackgroundHex = bgHex,
        detectedIconPath = iconPair?.first,
      )
    }
  }

  suspend fun commitAndroidIdentityChanges(
    owner: String,
    repo: String,
    branch: String,
    projectInfo: AndroidRepoProjectInfo,
    newAppName: String?,
    newApplicationId: String?,
    refactorNamespaceAndPackages: Boolean,
    iconFilesToWrite: Map<String, ByteArray>,
    commitMessage: String,
    onProgress: (String) -> Unit = {},
  ): Result<Int> = withContext(Dispatchers.IO) {
    runCatching {
      val cleanBranch = branch.ifBlank { "main" }
      onProgress("Reading repository tree...")
      val headResp = api.getHeadRef(owner, repo, cleanBranch)
      if (!headResp.isSuccessful || headResp.body() == null) {
        throw IllegalStateException("Could not load branch '$cleanBranch' (${headResp.code()}).")
      }
      val parentCommitSha = headResp.body()!!.refObject.sha
      val treeResp = api.getGitTree(owner, repo, parentCommitSha, recursive = 1)
      if (!treeResp.isSuccessful || treeResp.body() == null) {
        throw IllegalStateException("Could not read repository file tree (${treeResp.code()}).")
      }
      val treeBody = treeResp.body()!!
      val existingBlobs = treeBody.tree.filter { it.type == "blob" }
      val allPaths = existingBlobs.map { it.path }.toSet()

      val filesToWrite = linkedMapOf<String, ByteArray>()
      val pathsToDelete = linkedSetOf<String>()

      // 1. Update App Name across strings.xml, settings.gradle(.kts), and metadata.json
      val trimmedName = newAppName?.trim().orEmpty()
      if (trimmedName.isNotEmpty()) {
        val targetStringsPath = projectInfo.stringsXmlPath
          ?: "${projectInfo.modulePrefix}/src/main/res/values/strings.xml"
        val currentStrings = fetchTextSafe(owner, repo, targetStringsPath, cleanBranch).orEmpty()
        val updatedStrings = AndroidProjectConfigPatcher.updateStringsXmlAppName(currentStrings, trimmedName)
        filesToWrite[targetStringsPath] = updatedStrings.toByteArray(Charsets.UTF_8)

        projectInfo.settingsGradlePath?.let { settingsPath ->
          val currentSettings = fetchTextSafe(owner, repo, settingsPath, cleanBranch)
          if (!currentSettings.isNullOrBlank()) {
            val updatedSettings = AndroidProjectConfigPatcher.updateSettingsGradleRootName(currentSettings, trimmedName)
            if (updatedSettings != currentSettings) {
              filesToWrite[settingsPath] = updatedSettings.toByteArray(Charsets.UTF_8)
            }
          }
        }

        if (projectInfo.hasMetadataJson) {
          val metaText = fetchTextSafe(owner, repo, "metadata.json", cleanBranch)
          if (!metaText.isNullOrBlank()) {
            val updatedMeta = AndroidProjectConfigPatcher.updateMetadataJsonName(metaText, trimmedName)
            if (updatedMeta != metaText) {
              filesToWrite["metadata.json"] = updatedMeta.toByteArray(Charsets.UTF_8)
            }
          }
        }
      }

      // 2. Update Package Name / Application ID (+ optional full Namespace & Kotlin/Java package refactor)
      val cleanPkg = newApplicationId?.trim().orEmpty()
      if (cleanPkg.isNotEmpty()) {
        AndroidProjectConfigPatcher.packageNameValidationError(cleanPkg)?.let {
          throw IllegalArgumentException(it)
        }
        val oldNamespace = projectInfo.namespace.ifBlank { projectInfo.applicationId }

        projectInfo.gradleBuildPath?.let { gradlePath ->
          val gradleText = fetchTextSafe(owner, repo, gradlePath, cleanBranch)
          if (!gradleText.isNullOrBlank()) {
            val updatedGradle = AndroidProjectConfigPatcher.updateGradlePackageIds(
              gradleText = gradleText,
              newApplicationId = cleanPkg,
              alsoUpdateNamespace = refactorNamespaceAndPackages,
            )
            if (updatedGradle != gradleText) {
              filesToWrite[gradlePath] = updatedGradle.toByteArray(Charsets.UTF_8)
            }
          }
        }

        val oldAppId = projectInfo.applicationId.trim()
        val manifestPaths = buildList {
          projectInfo.manifestPath?.let { add(it) }
          existingBlobs.forEach { entry ->
            if ((entry.path == "AndroidManifest.xml" || entry.path.endsWith("/AndroidManifest.xml")) &&
              entry.path !in this
            ) {
              add(entry.path)
            }
          }
        }
        manifestPaths.forEach { manifestPath ->
          val manifestText = fetchTextSafe(owner, repo, manifestPath, cleanBranch)
          if (!manifestText.isNullOrBlank()) {
            val updatedManifest = AndroidProjectConfigPatcher.updateManifestPackage(
              manifestXml = manifestText,
              oldNamespace = oldNamespace,
              newNamespace = cleanPkg,
              alsoRenameNamespace = refactorNamespaceAndPackages,
              oldApplicationId = oldAppId,
            )
            if (updatedManifest != manifestText) {
              filesToWrite[manifestPath] = updatedManifest.toByteArray(Charsets.UTF_8)
            }
          }
        }

        val googleServicesCandidates = listOf(
          "${projectInfo.modulePrefix}/google-services.json",
          "google-services.json",
        )
        googleServicesCandidates.firstOrNull { it in allPaths }?.let { gsPath ->
          val gsText = fetchTextSafe(owner, repo, gsPath, cleanBranch)
          if (!gsText.isNullOrBlank()) {
            val updatedGs = AndroidProjectConfigPatcher.updateGoogleServicesPackageName(
              jsonText = gsText,
              oldPackageId = oldAppId.ifBlank { oldNamespace },
              newPackageId = cleanPkg,
            )
            if (updatedGs != gsText) {
              filesToWrite[gsPath] = updatedGs.toByteArray(Charsets.UTF_8)
            }
          }
        }

        if (refactorNamespaceAndPackages && oldNamespace.isNotBlank() && oldNamespace != cleanPkg) {
          val allJvmEntries = existingBlobs.filter { entry ->
            entry.path.endsWith(".kt", ignoreCase = true) ||
              entry.path.endsWith(".java", ignoreCase = true)
          }
          val resXmlEntries = existingBlobs.filter { entry ->
            (entry.path.contains("/res/") || entry.path.startsWith("res/")) &&
              entry.path.endsWith(".xml", ignoreCase = true) &&
              !entry.path.endsWith("/strings.xml", ignoreCase = true) &&
              !entry.path.endsWith("AndroidManifest.xml", ignoreCase = true) &&
              entry.path != projectInfo.stringsXmlPath
          }
          val proguardEntries = existingBlobs.filter { entry ->
            entry.path.endsWith(".pro", ignoreCase = true)
          }

          onProgress(
            "Scanning ${allJvmEntries.size} Kotlin/Java, ${resXmlEntries.size} XML & ${proguardEntries.size} ProGuard files...",
          )
          val semaphore = Semaphore(8)

          val jvmResults = coroutineScope {
            allJvmEntries.map { srcEntry ->
              async {
                val remapped = AndroidProjectConfigPatcher.remapSourcePathForPackage(
                  path = srcEntry.path,
                  oldPkg = oldNamespace,
                  newPkg = cleanPkg,
                )
                if (remapped != null && remapped != srcEntry.path && remapped in allPaths) {
                  // Target file already exists (partial migration): drop stale duplicate; existing target will be refactored.
                  Triple<String, String?, String?>(srcEntry.path, null, srcEntry.path)
                } else {
                  val rawSrc = semaphore.withPermit {
                    fetchTextSafe(owner, repo, srcEntry.path, cleanBranch)
                  }
                  if (rawSrc == null) {
                    Triple<String, String?, String?>(srcEntry.path, null, null)
                  } else {
                    val refactored = AndroidProjectConfigPatcher.refactorKotlinOrJavaSource(
                      source = rawSrc,
                      oldPkg = oldNamespace,
                      newPkg = cleanPkg,
                    )
                    if (remapped != null && remapped != srcEntry.path) {
                      Triple(remapped, refactored, srcEntry.path)
                    } else if (refactored != rawSrc) {
                      Triple(srcEntry.path, refactored, null)
                    } else {
                      Triple(srcEntry.path, null, null)
                    }
                  }
                }
              }
            }.awaitAll()
          }
          jvmResults.forEach { (targetPath, newContent, deleteOldPath) ->
            if (newContent != null) {
              filesToWrite[targetPath] = newContent.toByteArray(Charsets.UTF_8)
            }
            if (deleteOldPath != null) {
              pathsToDelete.add(deleteOldPath)
            }
          }

          val xmlResults = coroutineScope {
            resXmlEntries.map { xmlEntry ->
              async {
                val rawXml = semaphore.withPermit {
                  fetchTextSafe(owner, repo, xmlEntry.path, cleanBranch)
                } ?: return@async null
                var updatedXml = AndroidProjectConfigPatcher.refactorXmlPackageReferences(
                  xml = rawXml,
                  oldPkg = oldNamespace,
                  newPkg = cleanPkg,
                )
                if (oldAppId.isNotBlank() && oldAppId != oldNamespace && oldAppId != cleanPkg) {
                  updatedXml = AndroidProjectConfigPatcher.refactorXmlPackageReferences(
                    xml = updatedXml,
                    oldPkg = oldAppId,
                    newPkg = cleanPkg,
                  )
                }
                if (updatedXml != rawXml) xmlEntry.path to updatedXml else null
              }
            }.awaitAll().filterNotNull()
          }
          xmlResults.forEach { (path, content) ->
            filesToWrite[path] = content.toByteArray(Charsets.UTF_8)
          }

          val proguardResults = coroutineScope {
            proguardEntries.map { proEntry ->
              async {
                val rawPro = semaphore.withPermit {
                  fetchTextSafe(owner, repo, proEntry.path, cleanBranch)
                } ?: return@async null
                var updatedPro = AndroidProjectConfigPatcher.refactorProguardPackageReferences(
                  text = rawPro,
                  oldPkg = oldNamespace,
                  newPkg = cleanPkg,
                )
                if (oldAppId.isNotBlank() && oldAppId != oldNamespace && oldAppId != cleanPkg) {
                  updatedPro = AndroidProjectConfigPatcher.refactorProguardPackageReferences(
                    text = updatedPro,
                    oldPkg = oldAppId,
                    newPkg = cleanPkg,
                  )
                }
                if (updatedPro != rawPro) proEntry.path to updatedPro else null
              }
            }.awaitAll().filterNotNull()
          }
          proguardResults.forEach { (path, content) ->
            filesToWrite[path] = content.toByteArray(Charsets.UTF_8)
          }
        }
      }

      // 3. Replace App Launcher Icons cleanly (avoiding duplicate resource conflicts!)
      if (iconFilesToWrite.isNotEmpty()) {
        val resRoot = "${projectInfo.modulePrefix.trim('/').ifBlank { "app" }}/src/main/res/"
        allPaths.filter { path ->
          path.startsWith(resRoot) && isConflictingLauncherResource(path) && path !in iconFilesToWrite.keys
        }.forEach { conflictingPath ->
          pathsToDelete.add(conflictingPath)
        }
        filesToWrite.putAll(iconFilesToWrite)
      }

      if (filesToWrite.isEmpty() && pathsToDelete.isEmpty()) {
        throw IllegalStateException("No changes to commit.")
      }

      onProgress("Uploading ${filesToWrite.size} updated file(s)...")
      val totalUploads = filesToWrite.size
      val completedUploads = AtomicInteger(0)
      val uploadSemaphore = Semaphore(6)
      val uploadedPairs = coroutineScope {
        filesToWrite.entries.map { (path, bytes) ->
          async {
            val sha = uploadSemaphore.withPermit {
              val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
              val blobResp = api.createBlob(
                owner = owner,
                repo = repo,
                request = GitBlobRequest(content = b64, encoding = "base64"),
              )
              if (!blobResp.isSuccessful || blobResp.body() == null) {
                throw IllegalStateException("Failed uploading $path (${blobResp.code()})")
              }
              blobResp.body()!!.sha
            }
            val idx = completedUploads.incrementAndGet()
            onProgress("Uploaded $idx/$totalUploads: ${path.substringAfterLast('/')}")
            path to sha
          }
        }.awaitAll()
      }
      val uploadedBlobs = linkedMapOf<String, String>().apply {
        uploadedPairs.forEach { (path, sha) -> put(path, sha) }
      }

      onProgress("Creating atomic Git commit...")
      val cleanCommitMsg = commitMessage.trim().ifBlank { "Update Android app icon, name & package via GitHub Pro" }
      val blobShaByPath = existingBlobs.associate { it.path to it.sha }
      val pendingStaleDeletes = pathsToDelete.filterNot { it in uploadedBlobs.keys }

      val treeRequest = if (!treeBody.truncated && pendingStaleDeletes.isNotEmpty()) {
        val mergedItems = buildFullTreeWithoutDeletions(
          existingBlobs = existingBlobs,
          pathsToDelete = pendingStaleDeletes.toSet(),
          updatedBlobs = uploadedBlobs,
        )
        GitTreeRequest(tree = mergedItems, baseTree = null)
      } else {
        val items = uploadedBlobs.map { (path, sha) ->
          GitTreeItemRequest(path = path, mode = "100644", type = "blob", sha = sha)
        }
        GitTreeRequest(tree = items, baseTree = parentCommitSha)
      }

      val createdTreeResp = api.createTree(owner, repo, treeRequest)
      if (!createdTreeResp.isSuccessful || createdTreeResp.body() == null) {
        throw IllegalStateException("Failed creating Git tree (${createdTreeResp.code()})")
      }

      val commitResp = api.createGitCommit(
        owner = owner,
        repo = repo,
        request = GitCommitRequest(
          message = cleanCommitMsg,
          tree = createdTreeResp.body()!!.sha,
          parents = listOf(parentCommitSha),
        ),
      )
      if (!commitResp.isSuccessful || commitResp.body() == null) {
        throw IllegalStateException("Failed creating Git commit (${commitResp.code()})")
      }

      val updateRefResp = api.updateHeadRef(
        owner = owner,
        repo = repo,
        branch = cleanBranch,
        request = UpdateRefRequest(sha = commitResp.body()!!.sha, force = false),
      )
      if (!updateRefResp.isSuccessful) {
        throw IllegalStateException("Failed updating '$cleanBranch' (${updateRefResp.code()})")
      }

      if (treeBody.truncated && pendingStaleDeletes.isNotEmpty()) {
        onProgress("Cleaning up ${pendingStaleDeletes.size} replaced file(s)...")
        pendingStaleDeletes.forEach { oldPath ->
          val sha = blobShaByPath[oldPath]
            ?: runCatching { api.getFileContent(owner, repo, oldPath, cleanBranch).body()?.sha }.getOrNull()
          if (!sha.isNullOrBlank()) {
            runCatching {
              api.deleteFileContent(
                owner = owner,
                repo = repo,
                path = oldPath,
                request = DeleteFileRequest(
                  message = "Remove replaced file $oldPath",
                  sha = sha,
                  branch = cleanBranch,
                ),
              )
            }
          }
        }
      }

      baseRepo.recordSyncEvent(
        "App Identity Updated",
        "$owner/$repo • ${filesToWrite.size} file(s)",
        "EDIT",
      )
      filesToWrite.size
    }
  }

  private fun buildFullTreeWithoutDeletions(
    existingBlobs: List<GitTreeListEntryDto>,
    pathsToDelete: Set<String>,
    updatedBlobs: Map<String, String>,
  ): List<GitTreeItemRequest> {
    val map = linkedMapOf<String, GitTreeItemRequest>()
    existingBlobs.forEach { entry ->
      if (entry.path !in pathsToDelete) {
        map[entry.path] = GitTreeItemRequest(
          path = entry.path,
          mode = entry.mode.ifBlank { "100644" },
          type = "blob",
          sha = entry.sha,
        )
      }
    }
    updatedBlobs.forEach { (path, sha) ->
      map[path] = GitTreeItemRequest(
        path = path,
        mode = "100644",
        type = "blob",
        sha = sha,
      )
    }
    return map.values.toList()
  }

  private fun isConflictingLauncherResource(path: String): Boolean {
    val name = path.substringAfterLast('/')
    val parent = path.substringBeforeLast('/').substringAfterLast('/')
    return when {
      parent.startsWith("mipmap-anydpi") && (name == "ic_launcher.xml" || name == "ic_launcher_round.xml") -> true
      parent.startsWith("mipmap-") && (name.startsWith("ic_launcher.") || name.startsWith("ic_launcher_round.")) -> true
      parent.startsWith("drawable") && (
        name.startsWith("ic_launcher_foreground.") ||
          name.startsWith("ic_launcher_background.") ||
          name.startsWith("ic_launcher_art_")
        ) -> true
      else -> false
    }
  }

  private fun findLauncherIconCandidates(allPaths: List<String>, modulePrefix: String): List<String> {
    val cleanMod = modulePrefix.trim('/')
    val prefixes = listOfNotNull(
      if (cleanMod.isNotBlank()) "$cleanMod/src/main/res/" else null,
      "app/src/main/res/",
      "src/main/res/",
    ).distinct()
    val preferredRelative = listOf(
      "mipmap-xxxhdpi/ic_launcher.png",
      "mipmap-xxxhdpi/ic_launcher.webp",
      "mipmap-xxhdpi/ic_launcher.png",
      "mipmap-xxhdpi/ic_launcher.webp",
      "mipmap-xhdpi/ic_launcher.png",
      "mipmap-hdpi/ic_launcher.png",
      "mipmap-mdpi/ic_launcher.png",
      "drawable-nodpi/ic_launcher_foreground.png",
      "drawable/ic_launcher_foreground.png",
      "drawable/ic_launcher_foreground.jpg",
    )
    val ordered = mutableListOf<String>()
    prefixes.forEach { prefix ->
      preferredRelative.forEach { rel ->
        val full = "$prefix$rel"
        if (full in allPaths && full !in ordered) ordered.add(full)
      }
    }
    allPaths.filter { p ->
      val lower = p.lowercase()
      (lower.contains("ic_launcher") || lower.contains("app_icon")) &&
        (lower.endsWith(".png") || lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".webp"))
    }.forEach { if (it !in ordered) ordered.add(it) }
    return ordered
  }

  private fun findPreferredPath(allPaths: List<String>, candidates: List<String>): String? =
    candidates.firstOrNull { it in allPaths }

  private fun prefixPath(modulePrefix: String, rel: String): String =
    if (modulePrefix.isBlank()) rel else "${modulePrefix.trim('/')}/$rel"

  private suspend fun fetchTextSafe(owner: String, repo: String, path: String, branch: String): String? =
    baseRepo.fetchFileText(owner, repo, path, branch).getOrNull()?.second

  private suspend fun fetchBytesSafe(owner: String, repo: String, path: String, branch: String): ByteArray? {
    val resp = runCatching { api.getFileContent(owner, repo, path, branch) }.getOrNull() ?: return null
    if (!resp.isSuccessful) return null
    val dto = resp.body() ?: return null
    val encoded = dto.content?.replace("\n", "")?.replace("\r", "")
    if (!encoded.isNullOrBlank()) {
      return runCatching { Base64.decode(encoded, Base64.DEFAULT) }.getOrNull()
    }
    val dlUrl = dto.downloadUrl
    if (!dlUrl.isNullOrBlank()) {
      val req = okhttp3.Request.Builder().url(dlUrl).get().build()
      return runCatching {
        baseRepo.httpClient.newCall(req).execute().use { r ->
          if (r.isSuccessful) r.body?.bytes() else null
        }
      }.getOrNull()
    }
    return null
  }
}
