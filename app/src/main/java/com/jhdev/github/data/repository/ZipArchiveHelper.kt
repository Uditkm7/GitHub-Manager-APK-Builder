package com.jhdev.github.data.repository

import android.content.Context
import android.net.Uri
import android.util.Base64
import java.io.File
import java.io.InputStream
import java.util.zip.ZipInputStream

data class ImportedZipEntry(
  val relativePath: String,
  val bytes: ByteArray,
) {
  fun toBase64(): String = Base64.encodeToString(bytes, Base64.NO_WRAP)
}

object ZipArchiveHelper {
  private const val MAX_FILE_BYTES = 2 * 1024 * 1024 // 2 MB per file for API upload safety
  private const val MAX_FILES = 150

  fun readZipEntries(context: Context, uri: Uri): List<ImportedZipEntry> {
    val rawEntries = mutableListOf<ImportedZipEntry>()
    val inputStream: InputStream = context.contentResolver.openInputStream(uri)
      ?: throw IllegalStateException("Could not open selected ZIP file.")

    inputStream.use { stream ->
      ZipInputStream(stream).use { zis ->
        var entry = zis.nextEntry
        while (entry != null) {
          if (!entry.isDirectory) {
            val normalized = sanitizeRelativePath(entry.name)
            if (normalized != null && !shouldSkipPath(normalized)) {
              val data = zis.readBytes()
              if (data.size <= MAX_FILE_BYTES) {
                rawEntries.add(ImportedZipEntry(normalized, data))
              }
            }
          }
          zis.closeEntry()
          if (rawEntries.size >= MAX_FILES) break
          entry = zis.nextEntry
        }
      }
    }

    if (rawEntries.isEmpty()) {
      throw IllegalStateException("The selected ZIP archive has no importable files.")
    }

    // If all entries share a single top-level directory (like GitHub zipball owner-repo-sha/...), strip that wrapper folder!
    val firstSegments = rawEntries.mapNotNull { it.relativePath.substringBefore('/', "") }.toSet()
    val allHaveSlash = rawEntries.all { '/' in it.relativePath }
    return if (allHaveSlash && firstSegments.size == 1) {
      val prefix = firstSegments.first() + "/"
      rawEntries.map { it.copy(relativePath = it.relativePath.removePrefix(prefix)) }
        .filter { it.relativePath.isNotBlank() }
    } else {
      rawEntries
    }
  }

  private fun sanitizeRelativePath(rawName: String): String? {
    val cleaned = rawName.replace('\\', '/').trimStart('/')
    if (cleaned.isEmpty()) return null
    val segments = cleaned.split('/').filter { it.isNotEmpty() && it != "." }
    if (segments.any { it == ".." }) return null // Zip Slip prevention
    return segments.joinToString("/")
  }

  private fun shouldSkipPath(path: String): Boolean {
    return path.startsWith(".git/") ||
      path.startsWith("__MACOSX/") ||
      path.endsWith(".DS_Store")
  }

  fun createExportTempFile(context: Context, fileName: String): File {
    val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
    return File(exportDir, fileName)
  }
}
