package com.jhdev.github.util

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

sealed interface ApkInstallOutcome {
  data object Launched : ApkInstallOutcome
  data class NeedsUnknownSourcesPermission(val settingsIntent: Intent) : ApkInstallOutcome
  data class Failed(val reason: String) : ApkInstallOutcome
}

object ApkInstallerHelper {

  private val validatedApkCache = ConcurrentHashMap<String, Long>()

  fun apkCacheDir(context: Context): File =
    File(context.cacheDir, "apk_builds").apply { mkdirs() }

  fun listLocalApksForRepo(context: Context, owner: String, repo: String): List<File> {
    val prefix = "${sanitizeSegment(owner)}_${sanitizeSegment(repo)}_"
    return apkCacheDir(context)
      .listFiles { file ->
        file.isFile &&
          file.name.endsWith(".apk", ignoreCase = true) &&
          file.name.startsWith(prefix, ignoreCase = true) &&
          file.length() > 100L
      }
      ?.sortedByDescending { it.lastModified() }
      .orEmpty()
  }

  fun listAllLocalApks(context: Context): List<File> {
    return apkCacheDir(context)
      .listFiles { file ->
        file.isFile &&
          file.name.endsWith(".apk", ignoreCase = true) &&
          file.length() > 100L
      }
      ?.sortedByDescending { it.lastModified() }
      .orEmpty()
  }

  fun sanitizeSegment(raw: String): String =
    raw.trim().replace(Regex("[^A-Za-z0-9._-]"), "_")

  fun markApkValidated(apkFile: File) {
    if (apkFile.exists() && apkFile.isFile) {
      validatedApkCache[apkFile.absolutePath] = apkFile.lastModified()
    }
  }

  private fun hasZipMagicHeader(apkFile: File): Boolean {
    val header = ByteArray(4)
    val bytesRead = apkFile.inputStream().use { it.read(header) }
    return bytesRead == 4 &&
      header[0] == 0x50.toByte() &&
      header[1] == 0x4B.toByte() &&
      header[2] == 0x03.toByte() &&
      header[3] == 0x04.toByte()
  }

  fun validateApkFile(context: Context, apkFile: File): Result<PackageInfo> = runCatching {
    require(apkFile.exists() && apkFile.isFile) { "APK file does not exist." }
    require(apkFile.length() > 100L) { "Downloaded APK file is empty or truncated." }
    require(hasZipMagicHeader(apkFile)) {
      "Downloaded file is not a valid APK archive (server may have returned an error page)."
    }

    val pm = context.packageManager
    val packageInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      pm.getPackageArchiveInfo(
        apkFile.absolutePath,
        PackageManager.PackageInfoFlags.of(0L),
      )
    } else {
      @Suppress("DEPRECATION")
      pm.getPackageArchiveInfo(apkFile.absolutePath, 0)
    }
    require(packageInfo != null && !packageInfo.packageName.isNullOrBlank()) {
      "APK package manifest could not be parsed (corrupt or unsigned package)."
    }
    markApkValidated(apkFile)
    packageInfo
  }

  fun canRequestPackageInstalls(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      context.packageManager.canRequestPackageInstalls()
    } else {
      true
    }
  }

  fun launchInstallApk(context: Context, apkFile: File): ApkInstallOutcome {
    if (!apkFile.exists() || !apkFile.isFile || apkFile.length() <= 100L) {
      return ApkInstallOutcome.Failed("APK file does not exist or is empty.")
    }

    val alreadyValidated = validatedApkCache[apkFile.absolutePath] == apkFile.lastModified()
    if (alreadyValidated) {
      val headerOk = runCatching { hasZipMagicHeader(apkFile) }.getOrDefault(false)
      if (!headerOk) {
        validatedApkCache.remove(apkFile.absolutePath)
        return ApkInstallOutcome.Failed("Downloaded file is not a valid APK archive.")
      }
    } else {
      val validation = validateApkFile(context, apkFile)
      if (validation.isFailure) {
        return ApkInstallOutcome.Failed(
          validation.exceptionOrNull()?.message ?: "APK file is missing or invalid.",
        )
      }
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
      val settingsIntent = Intent(
        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
        Uri.parse("package:${context.packageName}"),
      ).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
      return ApkInstallOutcome.NeedsUnknownSourcesPermission(settingsIntent)
    }

    return runCatching {
      val apkUri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        apkFile,
      )
      val installIntent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(apkUri, "application/vnd.android.package-archive")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
      context.startActivity(installIntent)
      ApkInstallOutcome.Launched
    }.getOrElse { err ->
      ApkInstallOutcome.Failed(err.message ?: "Unable to open Android package installer.")
    }
  }

  fun copyFileToUri(context: Context, sourceFile: File, destUri: Uri): Result<Long> = runCatching {
    require(sourceFile.exists() && sourceFile.length() > 0L) { "APK file is not available." }
    context.contentResolver.openOutputStream(destUri)?.use { out ->
      sourceFile.inputStream().buffered(128 * 1024).use { input ->
        input.copyTo(out, 128 * 1024)
      }
    } ?: throw IllegalStateException("Could not open destination file.")
    sourceFile.length()
  }

  fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val kb = 1024.0
    val mb = kb * 1024.0
    return when {
      bytes >= mb -> String.format(Locale.US, "%.1f MB", bytes / mb)
      bytes >= kb -> String.format(Locale.US, "%.0f KB", bytes / kb)
      else -> "$bytes B"
    }
  }
}
