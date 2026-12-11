package com.jhdev.github.util

import android.content.Context
import android.os.Build
import android.util.Log
import com.jhdev.github.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class ErrorDiagnosticEntry(
  val id: String = UUID.randomUUID().toString(),
  val timestampMs: Long = System.currentTimeMillis(),
  val source: String,
  val summary: String,
  val details: String,
  val repoFullName: String? = null,
  val isFatalCrash: Boolean = false,
)

object ErrorDiagnosticsBus {
  private const val CRASH_PREFS = "github_pro_crash_capture"
  private const val KEY_CRASH_TRACE = "pending_crash_trace"
  private const val KEY_CRASH_TIME = "pending_crash_time"
  private const val KEY_CRASH_THREAD = "pending_crash_thread"

  @Volatile
  private var crashHandlerInstalled = false

  private val _entries = MutableStateFlow<List<ErrorDiagnosticEntry>>(emptyList())
  val entries: StateFlow<List<ErrorDiagnosticEntry>> = _entries.asStateFlow()

  private val _latestEntry = MutableStateFlow<ErrorDiagnosticEntry?>(null)
  val latestEntry: StateFlow<ErrorDiagnosticEntry?> = _latestEntry.asStateFlow()

  private val _inspectedEntry = MutableStateFlow<ErrorDiagnosticEntry?>(null)
  val inspectedEntry: StateFlow<ErrorDiagnosticEntry?> = _inspectedEntry.asStateFlow()

  fun record(
    source: String,
    summary: String,
    details: String = summary,
    repoFullName: String? = null,
    isFatalCrash: Boolean = false,
  ): ErrorDiagnosticEntry {
    val cleanSummary = summary.trim().ifBlank { "Unknown error" }
    val cleanDetails = details.trim().ifBlank { cleanSummary }
    val latest = _latestEntry.value
    if (
      latest != null &&
      latest.source == source &&
      latest.details == cleanDetails &&
      (System.currentTimeMillis() - latest.timestampMs) < 3_000L
    ) {
      return latest
    }

    val entry = ErrorDiagnosticEntry(
      source = source,
      summary = cleanSummary,
      details = cleanDetails,
      repoFullName = repoFullName?.takeIf { it.isNotBlank() },
      isFatalCrash = isFatalCrash,
    )
    _latestEntry.value = entry
    _entries.update { current ->
      (listOf(entry) + current).take(30)
    }
    return entry
  }

  fun recordThrowable(
    source: String,
    summary: String,
    throwable: Throwable,
    repoFullName: String? = null,
  ): ErrorDiagnosticEntry {
    val trace = Log.getStackTraceString(throwable).ifBlank {
      throwable.message ?: throwable::class.java.simpleName
    }
    return record(
      source = source,
      summary = summary.ifBlank { throwable.message ?: "Unexpected failure" },
      details = trace,
      repoFullName = repoFullName,
    )
  }

  fun openInspector(entry: ErrorDiagnosticEntry? = _latestEntry.value) {
    val target = entry ?: _entries.value.firstOrNull() ?: return
    _inspectedEntry.value = target
  }

  fun closeInspector() {
    _inspectedEntry.value = null
  }

  fun clearHistory() {
    _entries.value = emptyList()
    _latestEntry.value = null
    _inspectedEntry.value = null
  }

  fun formatReport(entry: ErrorDiagnosticEntry): String {
    val timeFormatted = SimpleDateFormat("yyyy-MM-dd HH:mm:ss z", Locale.US).format(Date(entry.timestampMs))
    return buildString {
      appendLine("=== GitHub Pro Error Report ===")
      appendLine("Time: $timeFormatted")
      appendLine("App: ${BuildConfig.APPLICATION_ID} v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
      appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE}, API ${Build.VERSION.SDK_INT})")
      appendLine("Source: ${entry.source}${if (entry.isFatalCrash) " [FATAL CRASH]" else ""}")
      entry.repoFullName?.let { appendLine("Repository: $it") }
      appendLine("Summary: ${entry.summary}")
      appendLine()
      appendLine("Error Details / Logs:")
      appendLine(entry.details.take(12_000))
      appendLine("===============================")
    }
  }

  fun installGlobalCrashHandler(context: Context) {
    val appContext = context.applicationContext
    if (!crashHandlerInstalled) {
      crashHandlerInstalled = true
      val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
      Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
        runCatching {
          val trace = Log.getStackTraceString(throwable).take(12_000)
          appContext.getSharedPreferences(CRASH_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_CRASH_TRACE, trace)
            .putLong(KEY_CRASH_TIME, System.currentTimeMillis())
            .putString(KEY_CRASH_THREAD, thread.name)
            .commit()
        }
        previousHandler?.uncaughtException(thread, throwable)
      }
    }

    loadPendingCrashReport(appContext)
  }

  private fun loadPendingCrashReport(appContext: Context) {
    val prefs = appContext.getSharedPreferences(CRASH_PREFS, Context.MODE_PRIVATE)
    val trace = prefs.getString(KEY_CRASH_TRACE, null)
    if (!trace.isNullOrBlank()) {
      val crashTime = prefs.getLong(KEY_CRASH_TIME, System.currentTimeMillis())
      val threadName = prefs.getString(KEY_CRASH_THREAD, "main").orEmpty()
      prefs.edit().clear().apply()
      val firstLine = trace.lineSequence().firstOrNull()?.take(140).orEmpty()
      val entry = ErrorDiagnosticEntry(
        timestampMs = crashTime,
        source = "App Crash ($threadName)",
        summary = firstLine.ifBlank { "Previous session crashed unexpectedly" },
        details = trace,
        isFatalCrash = true,
      )
      _latestEntry.value = entry
      _entries.update { current -> (listOf(entry) + current).take(30) }
    }
  }
}
