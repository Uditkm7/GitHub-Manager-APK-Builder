package com.jhdev.github.util

data class ParsedGitHubRepo(
  val owner: String,
  val repo: String,
  val branch: String? = null,
  val folderPath: String? = null,
  val filePath: String? = null,
  val detailTab: Int = 0,
) {
  val fullName: String get() = "$owner/$repo"
}

object GitHubUrlParser {
  private val validSegment = Regex("^[A-Za-z0-9._-]+$")
  private val sshRegex = Regex("^git@github\\.com:([A-Za-z0-9._-]+)/([A-Za-z0-9._-]+?)(?:\\.git)?/?$", RegexOption.IGNORE_CASE)
  private val rawUrlRegex = Regex(
    "^(?:https?://)?raw\\.githubusercontent\\.com/([A-Za-z0-9._-]+)/([A-Za-z0-9._-]+?)/([^/?#]+)(?:/([^?#]+))?(?:[?#].*)?$",
    RegexOption.IGNORE_CASE,
  )
  private val fullUrlRegex = Regex(
    "^(?:(?:https?|git)://)?(?:www\\.|m\\.)?github\\.com/([A-Za-z0-9._-]+)/([A-Za-z0-9._-]+?)(?:\\.git)?(?:/([^?#]*))?(?:[?#].*)?$",
    RegexOption.IGNORE_CASE,
  )
  private val apiUrlRegex = Regex(
    "^(?:https?://)?api\\.github\\.com/repos/([A-Za-z0-9._-]+)/([A-Za-z0-9._-]+?)(?:/([^?#]*))?(?:[/?#].*)?$",
    RegexOption.IGNORE_CASE,
  )
  private val slugRegex = Regex("^([A-Za-z0-9._-]+)/([A-Za-z0-9._-]+?)(?:\\.git)?$")

  private val reservedOwners = setOf(
    "settings", "explore", "topics", "trending", "collections", "events",
    "marketplace", "sponsors", "notifications", "issues", "pulls", "login",
    "signup", "join", "features", "enterprise", "pricing", "orgs", "users", "search",
    "gist", "gists", "codespaces", "copilot", "sponsors",
  )

  fun parse(rawInput: String?): ParsedGitHubRepo? {
    val trimmed = rawInput?.trim()?.trimEnd('/') ?: return null
    if (trimmed.isBlank() || trimmed.contains(' ') || trimmed.contains('\n')) return null

    sshRegex.matchEntire(trimmed)?.let { m ->
      return sanitize(m.groupValues[1], m.groupValues[2])
    }

    rawUrlRegex.matchEntire(trimmed)?.let { m ->
      val branch = m.groupValues[3].takeIf { it.isNotBlank() && it != "refs" }
      val file = m.groupValues[4].trim('/').takeIf { it.isNotBlank() }
      return sanitize(
        ownerRaw = m.groupValues[1],
        repoRaw = m.groupValues[2],
        branch = branch,
        filePath = file,
        detailTab = if (file != null) 1 else 0,
      )
    }

    apiUrlRegex.matchEntire(trimmed)?.let { m ->
      val subpath = m.groupValues[3].trim('/')
      return parseWithSubpath(m.groupValues[1], m.groupValues[2], subpath)
    }

    fullUrlRegex.matchEntire(trimmed)?.let { m ->
      val subpath = m.groupValues[3].trim('/')
      return parseWithSubpath(m.groupValues[1], m.groupValues[2], subpath)
    }

    slugRegex.matchEntire(trimmed)?.let { m ->
      return sanitize(m.groupValues[1], m.groupValues[2])
    }

    return null
  }

  private fun parseWithSubpath(owner: String, repo: String, subpath: String): ParsedGitHubRepo? {
    if (subpath.isBlank()) {
      return sanitize(owner, repo)
    }
    val segments = subpath.split('/').filter { it.isNotBlank() }
    val head = segments.firstOrNull()?.lowercase().orEmpty()
    return when (head) {
      "tree" -> {
        val branch = segments.getOrNull(1)
        val folder = segments.drop(2).joinToString("/").takeIf { it.isNotBlank() }
        sanitize(owner, repo, branch = branch, folderPath = folder, detailTab = 1)
      }
      "blob" -> {
        val branch = segments.getOrNull(1)
        val file = segments.drop(2).joinToString("/").takeIf { it.isNotBlank() }
        val folder = file?.substringBeforeLast('/', "")?.takeIf { it.isNotBlank() }
        sanitize(owner, repo, branch = branch, folderPath = folder, filePath = file, detailTab = 1)
      }
      "commits", "commit", "compare" -> {
        val branch = if (head == "commits") segments.getOrNull(1) else null
        sanitize(owner, repo, branch = branch, detailTab = 2)
      }
      "issues", "pulls", "pull" -> {
        sanitize(owner, repo, detailTab = 3)
      }
      "actions" -> {
        sanitize(owner, repo, detailTab = 4)
      }
      "releases" -> {
        sanitize(owner, repo, detailTab = 5)
      }
      "settings" -> {
        sanitize(owner, repo, detailTab = 6)
      }
      else -> sanitize(owner, repo)
    }
  }

  fun extractFirstUrlOrRepoFromText(text: String?): ParsedGitHubRepo? {
    if (text.isNullOrBlank()) return null
    val tokens = text.split(Regex("\\s+"))
    for (token in tokens) {
      val cleaned = token.trim(',', '.', ';', ')', '(', '[', ']', '<', '>', '"', '\'')
      if (cleaned.endsWith(".git")) {
        parse(cleaned)?.let { return it }
      }
      if (cleaned.contains("github.com", ignoreCase = true) ||
        cleaned.contains("raw.githubusercontent.com", ignoreCase = true) ||
        cleaned.startsWith("git@", ignoreCase = true)
      ) {
        parse(cleaned)?.let { return it }
      }
    }
    for (token in tokens) {
      val cleaned = token.trim(',', '.', ';', ')', '(', '[', ']', '<', '>', '"', '\'')
      parse(cleaned)?.let { return it }
    }
    return null
  }

  private fun sanitize(
    ownerRaw: String,
    repoRaw: String,
    branch: String? = null,
    folderPath: String? = null,
    filePath: String? = null,
    detailTab: Int = 0,
  ): ParsedGitHubRepo? {
    val owner = ownerRaw.trim()
    val repo = repoRaw.trim().removeSuffix(".git")
    if (owner.isBlank() || repo.isBlank()) return null
    if (owner.lowercase() in reservedOwners) return null
    if (!validSegment.matches(owner) || !validSegment.matches(repo)) return null
    return ParsedGitHubRepo(
      owner = owner,
      repo = repo,
      branch = branch,
      folderPath = folderPath,
      filePath = filePath,
      detailTab = detailTab,
    )
  }
}
