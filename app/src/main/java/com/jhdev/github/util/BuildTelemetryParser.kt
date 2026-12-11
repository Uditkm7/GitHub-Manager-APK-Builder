package com.jhdev.github.util

import com.jhdev.github.data.remote.ArtifactDto
import com.jhdev.github.data.remote.JobStepDto
import com.jhdev.github.data.remote.WorkflowDto
import com.jhdev.github.data.remote.WorkflowJobDto
import com.jhdev.github.data.remote.WorkflowRunDto
import java.io.File
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object ApkBuildFilterHelper {

  fun isPagesWorkflowRun(run: WorkflowRunDto): Boolean {
    val name = run.name.orEmpty()
    val title = run.displayTitle.orEmpty()
    if (run.event.equals("dynamic", ignoreCase = true)) return true
    return name.contains("pages build and deployment", ignoreCase = true) ||
      name.contains("pages-build-deployment", ignoreCase = true) ||
      title.contains("pages build and deployment", ignoreCase = true) ||
      title.contains("pages-build-deployment", ignoreCase = true)
  }

  fun isPagesWorkflow(workflow: WorkflowDto): Boolean {
    return workflow.path.startsWith("dynamic/", ignoreCase = true) ||
      workflow.path.contains("pages-build-deployment", ignoreCase = true) ||
      workflow.name.contains("pages build and deployment", ignoreCase = true) ||
      workflow.name.contains("pages-build-deployment", ignoreCase = true)
  }

  fun filterApkWorkflows(workflows: List<WorkflowDto>): List<WorkflowDto> {
    return workflows.filterNot { isPagesWorkflow(it) }
  }

  fun isApkBuildWorkflowRun(run: WorkflowRunDto, targetWorkflowId: Long? = null): Boolean {
    if (isPagesWorkflowRun(run)) return false
    if (targetWorkflowId != null && run.workflowId != null) {
      return run.workflowId == targetWorkflowId
    }
    return targetWorkflowId == null
  }

  fun isApkArtifact(artifact: ArtifactDto, runs: List<WorkflowRunDto> = emptyList()): Boolean {
    val name = artifact.name.trim()
    if (name.equals("github-pages", ignoreCase = true)) return false
    if (name.contains("pages", ignoreCase = true) && !name.contains("apk", ignoreCase = true)) return false
    val linkedRunId = artifact.workflowRun?.id
    if (linkedRunId != null) {
      val linkedRun = runs.firstOrNull { it.id == linkedRunId }
      if (linkedRun != null && isPagesWorkflowRun(linkedRun)) return false
    }
    return true
  }

  fun workflowYamlHasPushTrigger(yamlContent: String): Boolean {
    if (yamlContent.isBlank()) return false
    val onBlock = Regex("""(?ms)^on\s*:(.*?)(?:^\S|\z)""").find(yamlContent)?.groupValues?.get(1) ?: yamlContent
    return Regex("""(?m)^\s*(?:-\s*)?push\s*:?""").containsMatchIn(onBlock)
  }

  fun formatUnavailableJobLogNote(conclusion: String?, httpCode: Int): String {
    val isCancelled = conclusion.equals("cancelled", ignoreCase = true)
    return when {
      isCancelled && (httpCode == 404 || httpCode == 410) ->
        "This run was cancelled before producing job logs (for example, auto-superseded by a newer commit on GitHub Pages/Actions), so GitHub returned HTTP $httpCode."
      httpCode == 404 || httpCode == 410 ->
        "Job logs are unavailable on GitHub (HTTP $httpCode — logs expired or no runnable steps were recorded)."
      else ->
        "Job log download returned HTTP $httpCode."
    }
  }

  fun isFileMatchingArtifact(filePathOrName: String, artifactId: Long?): Boolean {
    if (artifactId == null || artifactId <= 0L) return false
    return filePathOrName.contains("_art${artifactId}_")
  }

  fun findMatchingLocalApkForRun(
    artifactId: Long?,
    statusBadge: String,
    localApkFiles: List<File>,
    pendingInstallApkFile: File? = null,
  ): File? {
    if (!statusBadge.equals("Succeeded", ignoreCase = true)) return null
    if (artifactId == null || artifactId <= 0L) return null
    pendingInstallApkFile
      ?.takeIf { it.exists() && isFileMatchingArtifact(it.name, artifactId) }
      ?.let { return it }
    return localApkFiles.firstOrNull { it.exists() && isFileMatchingArtifact(it.name, artifactId) }
  }

  private val apkFilePrefixRegex = Regex("""^(.+?)_(?:art|rel)\d+_(.+)$""", RegexOption.IGNORE_CASE)

  fun cleanApkDisplayFileName(fileName: String): String {
    val match = apkFilePrefixRegex.matchEntire(fileName) ?: return fileName
    return match.groupValues[2].ifBlank { fileName }
  }

  fun parseRepoHintFromApkFileName(
    fileName: String,
    knownRepos: List<Pair<String, String>> = emptyList(),
  ): Pair<String, String>? {
    val prefix = apkFilePrefixRegex.matchEntire(fileName)?.groupValues?.get(1) ?: return null
    val exact = knownRepos.firstOrNull { (owner, repo) ->
      val expected = "${sanitizeSegmentForLookup(owner)}_${sanitizeSegmentForLookup(repo)}"
      expected.equals(prefix, ignoreCase = true)
    }
    if (exact != null) return exact
    val splitIdx = prefix.indexOf('_')
    if (splitIdx <= 0 || splitIdx >= prefix.lastIndex) return null
    return prefix.substring(0, splitIdx) to prefix.substring(splitIdx + 1)
  }

  private fun sanitizeSegmentForLookup(raw: String): String =
    raw.trim().replace(Regex("[^A-Za-z0-9._-]"), "_")
}

enum class CloudBuildStepStatus {
  PENDING,
  IN_PROGRESS,
  SUCCEEDED,
  FAILED,
}

data class CloudBuildStepItem(
  val title: String,
  val status: CloudBuildStepStatus,
  val detail: String = "",
)

data class CloudBuildTelemetry(
  val runId: Long = 0L,
  val runNumber: Int = 0,
  val workflowTitle: String = "",
  val branch: String = "",
  val status: String = "idle",
  val conclusion: String? = null,
  val statusBadge: String = "Idle",
  val headlineText: String = "",
  val durationText: String = "",
  val progressPercent: Int = 0,
  val steps: List<CloudBuildStepItem> = emptyList(),
  val logs: List<String> = emptyList(),
  val rawFullLog: String = "",
  val sha1: String = "",
  val sha256: String = "",
  val apkArtifactId: Long? = null,
)

object BuildTelemetryParser {

  private val TIME_FMT = DateTimeFormatter.ofPattern("HH:mm:ss", Locale.US)

  fun buildTelemetry(
    run: WorkflowRunDto,
    jobs: List<WorkflowJobDto>,
    rawJobLogs: String = "",
    matchedArtifact: ArtifactDto? = null,
    localApkSha1: String = "",
    localApkSha256: String = "",
  ): CloudBuildTelemetry {
    val primaryJob = jobs.firstOrNull {
      it.conclusion == "failure" || it.status == "in_progress" || it.name.contains("apk", ignoreCase = true)
    } ?: jobs.firstOrNull()

    val rawSteps = primaryJob?.steps.orEmpty()
      .filterNot { it.name.startsWith("Post ", ignoreCase = true) || it.name.startsWith("Complete job", ignoreCase = true) }

    val mappedSteps = mapWorkflowSteps(run, rawSteps)
    val durationText = formatRunDuration(
      createdAt = run.runStartedAt ?: primaryJob?.startedAt ?: run.createdAt,
      updatedAt = primaryJob?.completedAt ?: run.updatedAt,
      isCompleted = run.status == "completed",
    )

    val isCompleted = run.status.equals("completed", ignoreCase = true)
    val isSuccess = run.conclusion.equals("success", ignoreCase = true)
    val isCancelled = run.conclusion.equals("cancelled", ignoreCase = true)
    val isFailed = isCompleted && !isSuccess && !isCancelled

    val statusBadge = when {
      isSuccess -> "Succeeded"
      isCancelled -> "Cancelled"
      isFailed -> run.conclusion?.replaceFirstChar { it.uppercase(Locale.US) } ?: "Failed"
      run.status == "queued" || run.status == "waiting" || run.status == "requested" -> "Queued"
      run.status == "in_progress" -> "Building"
      else -> run.status.replaceFirstChar { it.uppercase(Locale.US) }
    }

    val totalCount = mappedSteps.size.coerceAtLeast(1)
    val doneCount = mappedSteps.count { it.status == CloudBuildStepStatus.SUCCEEDED }
    val activeCount = mappedSteps.count { it.status == CloudBuildStepStatus.IN_PROGRESS }

    val progressPercent = when {
      isSuccess -> 100
      isCancelled -> ((doneCount * 100) / totalCount).coerceIn(0, 95)
      isFailed -> ((doneCount * 100) / totalCount).coerceIn(10, 95)
      run.status == "queued" || run.status == "waiting" -> 8
      rawSteps.isNotEmpty() -> (((doneCount * 100) + (activeCount * 45)) / totalCount).coerceIn(12, 95)
      else -> 28
    }

    val activeStep = mappedSteps.firstOrNull { it.status == CloudBuildStepStatus.IN_PROGRESS }
    val failedStep = mappedSteps.firstOrNull { it.status == CloudBuildStepStatus.FAILED }
    val headlineText = when {
      isSuccess -> if (matchedArtifact != null) "APK compiled & ready to install" else "Build completed cleanly"
      isCancelled -> "Workflow run was cancelled"
      isFailed -> failedStep?.title?.let { "Failed during: $it" } ?: "Build ended with ${run.conclusion ?: "error"}"
      activeStep != null -> "${activeStep.title}..."
      run.status == "queued" || run.status == "waiting" -> "Waiting for GitHub Actions runner..."
      else -> "Running cloud Android build..."
    }

    val (parsedSha1, parsedSha256) = extractFingerprints(rawJobLogs)
    val resolvedSha1 = parsedSha1.ifBlank { localApkSha1 }
    val resolvedSha256 = parsedSha256.ifBlank { localApkSha256 }

    val terminalLines = buildTerminalLogLines(
      run = run,
      rawSteps = rawSteps,
      rawJobLogs = rawJobLogs,
      sha1 = resolvedSha1,
      sha256 = resolvedSha256,
    )

    return CloudBuildTelemetry(
      runId = run.id,
      runNumber = run.runNumber,
      workflowTitle = run.displayTitle ?: run.name ?: "Build #${run.runNumber}",
      branch = run.headBranch.orEmpty(),
      status = run.status,
      conclusion = run.conclusion,
      statusBadge = statusBadge,
      headlineText = headlineText,
      durationText = durationText,
      progressPercent = progressPercent,
      steps = mappedSteps,
      logs = terminalLines,
      rawFullLog = rawJobLogs.ifBlank { terminalLines.joinToString("\n") },
      sha1 = resolvedSha1,
      sha256 = resolvedSha256,
      apkArtifactId = matchedArtifact?.id,
    )
  }

  private fun mapWorkflowSteps(
    run: WorkflowRunDto,
    rawSteps: List<JobStepDto>,
  ): List<CloudBuildStepItem> {
    if (rawSteps.isNotEmpty()) {
      return rawSteps.map { step ->
        val st = when {
          step.conclusion == "success" || step.conclusion == "skipped" -> CloudBuildStepStatus.SUCCEEDED
          step.conclusion == "failure" || step.conclusion == "cancelled" || step.conclusion == "timed_out" -> CloudBuildStepStatus.FAILED
          step.status == "in_progress" -> CloudBuildStepStatus.IN_PROGRESS
          step.status == "completed" -> CloudBuildStepStatus.SUCCEEDED
          else -> CloudBuildStepStatus.PENDING
        }
        val duration = formatRunDuration(step.startedAt, step.completedAt, step.status == "completed")
        CloudBuildStepItem(
          title = step.name.ifBlank { "Step ${step.number}" },
          status = st,
          detail = duration,
        )
      }
    }

    val defaultStages = listOf(
      "Checkout repository & verify project",
      "Set up JDK 17 & Android SDK",
      "Configure signing keystore",
      "Resolve Gradle dependencies & compile",
      "Assemble & sign Debug APK",
      "Upload APK artifact",
    )
    return when {
      run.conclusion == "success" ->
        defaultStages.map { CloudBuildStepItem(it, CloudBuildStepStatus.SUCCEEDED) }
      run.status == "queued" || run.status == "waiting" ->
        defaultStages.mapIndexed { idx, name ->
          CloudBuildStepItem(name, if (idx == 0) CloudBuildStepStatus.IN_PROGRESS else CloudBuildStepStatus.PENDING)
        }
      run.status == "in_progress" ->
        defaultStages.mapIndexed { idx, name ->
          val st = when {
            idx < 2 -> CloudBuildStepStatus.SUCCEEDED
            idx == 2 -> CloudBuildStepStatus.IN_PROGRESS
            else -> CloudBuildStepStatus.PENDING
          }
          CloudBuildStepItem(name, st)
        }
      else ->
        defaultStages.mapIndexed { idx, name ->
          CloudBuildStepItem(name, if (idx == 3) CloudBuildStepStatus.FAILED else CloudBuildStepStatus.SUCCEEDED)
        }
    }
  }

  fun extractFingerprints(logText: String): Pair<String, String> {
    if (logText.isBlank()) return "" to ""
    val sha1 = Regex("""SHA-?1\s*[:=]\s*([0-9A-Fa-f]{2}(?::[0-9A-Fa-f]{2}){19})""")
      .find(logText)?.groupValues?.get(1)?.uppercase(Locale.US)
      ?: Regex("""SHA-?1 digest[^:]*:\s*([0-9A-Fa-f]{40})""", RegexOption.IGNORE_CASE)
        .find(logText)?.groupValues?.get(1)?.chunked(2)?.joinToString(":")?.uppercase(Locale.US)
      ?: ""

    val sha256 = Regex("""SHA-?256\s*[:=]\s*([0-9A-Fa-f]{2}(?::[0-9A-Fa-f]{2}){31})""")
      .find(logText)?.groupValues?.get(1)?.uppercase(Locale.US)
      ?: Regex("""SHA-?256 digest[^:]*:\s*([0-9A-Fa-f]{64})""", RegexOption.IGNORE_CASE)
        .find(logText)?.groupValues?.get(1)?.chunked(2)?.joinToString(":")?.uppercase(Locale.US)
      ?: ""

    return sha1 to sha256
  }

  private fun buildTerminalLogLines(
    run: WorkflowRunDto,
    rawSteps: List<JobStepDto>,
    rawJobLogs: String,
    sha1: String,
    sha256: String,
  ): List<String> {
    val lines = mutableListOf<String>()

    if (rawJobLogs.isNotBlank()) {
      val cleanLines = rawJobLogs.lines()
        .map { stripGitHubLogTimestampAndEscapes(it) }
        .filter { it.isNotBlank() }

      val interesting = cleanLines.filter { line ->
        line.contains("SHA-1", ignoreCase = true) ||
          line.contains("SHA-256", ignoreCase = true) ||
          line.contains("SHA1:", ignoreCase = true) ||
          line.contains("SHA256:", ignoreCase = true) ||
          line.contains("> Task :", ignoreCase = false) ||
          line.contains("BUILD SUCCESSFUL", ignoreCase = true) ||
          line.contains("BUILD FAILED", ignoreCase = true) ||
          line.contains("FAILURE:", ignoreCase = true) ||
          line.contains("What went wrong", ignoreCase = true) ||
          line.contains("Artifact ", ignoreCase = true) ||
          line.contains("##[group]", ignoreCase = true) ||
          line.contains("error:", ignoreCase = true)
      }

      if (sha1.isNotBlank()) {
        lines.add("[${formatIsoClock(run.updatedAt.ifBlank { run.createdAt })}] APK Signing SHA-1: $sha1")
      }
      if (sha256.isNotBlank()) {
        lines.add("[${formatIsoClock(run.updatedAt.ifBlank { run.createdAt })}] APK Signing SHA-256: $sha256")
      }

      val selected = (if (interesting.size >= 8) interesting else cleanLines).takeLast(70)
      selected.forEach { entry ->
        lines.add(entry.replace("##[group]", "▸ ").take(260))
      }
      return lines.distinct().takeLast(90)
    }

    val startClock = formatIsoClock(run.runStartedAt ?: run.createdAt)
    lines.add("[$startClock] Triggered workflow #${run.runNumber} (${run.displayTitle ?: run.name ?: "APK Build"})")
    rawSteps.forEach { step ->
      val clock = formatIsoClock(step.completedAt ?: step.startedAt ?: run.updatedAt.ifBlank { run.createdAt })
      val badge = when {
        step.conclusion == "success" -> "✓"
        step.conclusion == "failure" -> "✗"
        step.status == "in_progress" -> "▶"
        else -> "•"
      }
      val stateLabel = step.conclusion ?: step.status.ifBlank { "pending" }
      lines.add("[$clock] $badge ${step.name} ($stateLabel)")
    }
    if (sha1.isNotBlank()) {
      lines.add("[${formatIsoClock(run.updatedAt)}] APK Signing SHA-1: $sha1")
    }
    if (sha256.isNotBlank()) {
      lines.add("[${formatIsoClock(run.updatedAt)}] APK Signing SHA-256: $sha256")
    }
    if (run.status == "in_progress" || run.status == "queued") {
      lines.add("[${TIME_FMT.format(Instant.now().atZone(ZoneId.systemDefault()))}] Streaming live runner progress from GitHub Actions...")
    }
    return lines
  }

  private fun stripGitHubLogTimestampAndEscapes(raw: String): String {
    val withoutAnsi = raw.replace(Regex("\u001B\\[[;\\d]*m"), "")
    val isoMatch = Regex("""^(\d{4}-\d{2}-\d{2}T(\d{2}:\d{2}:\d{2})(?:\.\d+)?Z)\s+(.*)$""").find(withoutAnsi)
    return if (isoMatch != null) {
      val clock = formatIsoClock(isoMatch.groupValues[1], fallbackClock = isoMatch.groupValues[2])
      "[$clock] ${isoMatch.groupValues[3].trim()}"
    } else {
      withoutAnsi.trim()
    }
  }

  fun formatIsoClock(iso: String?, fallbackClock: String = "--:--:--"): String {
    if (iso.isNullOrBlank()) return fallbackClock
    return runCatching {
      val instant = Instant.parse(iso.trim())
      TIME_FMT.format(instant.atZone(ZoneId.systemDefault()))
    }.getOrDefault(fallbackClock)
  }

  fun formatRunDuration(
    createdAt: String?,
    updatedAt: String?,
    isCompleted: Boolean,
  ): String {
    if (createdAt.isNullOrBlank()) return ""
    return runCatching {
      val start = Instant.parse(createdAt.trim())
      val end = if (isCompleted && !updatedAt.isNullOrBlank()) {
        Instant.parse(updatedAt.trim())
      } else {
        Instant.now()
      }
      val secs = Duration.between(start, end).seconds.coerceAtLeast(0L)
      val mins = secs / 60L
      val remSecs = secs % 60L
      val verb = if (isCompleted) "Finished in" else "Elapsed"
      when {
        mins > 0L -> "$verb ${mins}m ${remSecs}s"
        else -> "$verb ${remSecs}s"
      }
    }.getOrDefault("")
  }
}
