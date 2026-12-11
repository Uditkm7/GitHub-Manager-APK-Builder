package com.jhdev.github.util

data class GitHubScopeInfo(
  val scope: String,
  val title: String,
  val description: String,
  val appFeature: String,
)

object GitHubScopeCatalog {
  val FULL_ACCESS_SCOPES: List<String> = listOf(
    "repo",
    "workflow",
    "write:packages",
    "delete:packages",
    "admin:org",
    "admin:public_key",
    "admin:repo_hook",
    "admin:org_hook",
    "gist",
    "notifications",
    "user",
    "delete_repo",
    "write:discussion",
    "admin:enterprise",
    "audit_log",
    "codespace",
    "copilot",
    "write:network_configurations",
    "project",
    "admin:gpg_key",
    "admin:ssh_signing_key",
  )

  val FULL_ACCESS_TOKEN_URL: String =
    "https://github.com/settings/tokens/new?scopes=${FULL_ACCESS_SCOPES.joinToString(",")}&description=GitHub+Pro+Android"

  const val OAUTH_DEVICE_FULL_SCOPE: String =
    "repo workflow write:packages delete:packages admin:org admin:public_key admin:repo_hook admin:org_hook gist notifications user delete_repo write:discussion admin:enterprise audit_log codespace copilot write:network_configurations project admin:gpg_key admin:ssh_signing_key"

  val ALL_SCOPE_INFO: List<GitHubScopeInfo> = listOf(
    GitHubScopeInfo("repo", "Repositories (Full)", "Private & public repos, commits, branches, PRs, releases, security events", "Projects, Code Editor, ZIP Sync & Deploy"),
    GitHubScopeInfo("workflow", "GitHub Actions", "Create, update & dispatch GitHub Actions workflows & APK builds", "APK & CI Builder Tab"),
    GitHubScopeInfo("write:packages", "Packages Read/Write", "View & publish GitHub Package Registry artifacts", "Access Center -> Packages"),
    GitHubScopeInfo("delete:packages", "Delete Packages", "Remove package versions from GitHub Packages", "Access Center -> Packages"),
    GitHubScopeInfo("admin:org", "Organizations Admin", "Orgs, teams, org repos & runners management", "Org Explorer & Profile Orgs"),
    GitHubScopeInfo("admin:public_key", "SSH Public Keys", "Inspect, add & delete SSH public deploy/auth keys", "Access Center -> Security Keys"),
    GitHubScopeInfo("admin:repo_hook", "Repository Webhooks", "Create, ping/test & delete repository webhooks", "Repo Settings -> Webhooks"),
    GitHubScopeInfo("admin:org_hook", "Organization Webhooks", "Administer organization-level webhook integrations", "Org & Token Scope Audit"),
    GitHubScopeInfo("gist", "Gists & Snippets", "Create, edit & delete public or secret cloud Gists", "Gists Studio"),
    GitHubScopeInfo("notifications", "Notifications Inbox", "Read unread alerts, mentions & mark threads read", "Inbox & Alerts"),
    GitHubScopeInfo("user", "User Profile & Emails", "Read & update profile details, follow status & email addresses", "Profile, Account Switcher & Emails"),
    GitHubScopeInfo("delete_repo", "Delete Repositories", "Delete repositories permanently from mobile", "Repo Settings -> Danger Zone"),
    GitHubScopeInfo("write:discussion", "Team Discussions", "Read & post organization team discussions", "Scope Permissions Audit"),
    GitHubScopeInfo("admin:enterprise", "Enterprise Admin", "Enterprise settings, runners & billing visibility", "Scope Permissions Audit"),
    GitHubScopeInfo("audit_log", "Audit Log", "Read organization/enterprise security audit logs", "Scope Permissions Audit"),
    GitHubScopeInfo("codespace", "Codespaces Control", "List, start & stop cloud GitHub Codespaces", "Access Center -> Codespaces"),
    GitHubScopeInfo("copilot", "Copilot Management", "Manage Copilot seat & billing permissions", "Scope Permissions Audit"),
    GitHubScopeInfo("write:network_configurations", "Network Configs", "Manage org hosted compute network configurations", "Scope Permissions Audit"),
    GitHubScopeInfo("project", "GitHub Projects", "Full read & write access to GitHub Projects boards", "Scope Permissions Audit"),
    GitHubScopeInfo("admin:gpg_key", "GPG Keys", "View & remove GPG commit verification keys", "Access Center -> Security Keys"),
    GitHubScopeInfo("admin:ssh_signing_key", "SSH Signing Keys", "Add & delete SSH commit-signing keys", "Access Center -> Security Keys"),
  )

  private val scopeParents: Map<String, Set<String>> = mapOf(
    "public_repo" to setOf("repo"),
    "repo:status" to setOf("repo"),
    "repo_deployment" to setOf("repo"),
    "repo:invite" to setOf("repo"),
    "security_events" to setOf("repo"),
    "read:packages" to setOf("write:packages"),
    "write:org" to setOf("admin:org"),
    "read:org" to setOf("admin:org", "write:org"),
    "manage_runners:org" to setOf("admin:org"),
    "write:public_key" to setOf("admin:public_key"),
    "read:public_key" to setOf("admin:public_key", "write:public_key"),
    "write:repo_hook" to setOf("admin:repo_hook"),
    "read:repo_hook" to setOf("admin:repo_hook", "write:repo_hook"),
    "read:user" to setOf("user"),
    "user:email" to setOf("user"),
    "user:follow" to setOf("user"),
    "read:discussion" to setOf("write:discussion"),
    "read:enterprise" to setOf("admin:enterprise"),
    "manage_runners:enterprise" to setOf("admin:enterprise"),
    "manage_billing:enterprise" to setOf("admin:enterprise"),
    "scim:enterprise" to setOf("admin:enterprise"),
    "read:audit_log" to setOf("audit_log"),
    "codespace:secrets" to setOf("codespace"),
    "manage_billing:copilot" to setOf("copilot"),
    "read:network_configurations" to setOf("write:network_configurations"),
    "read:project" to setOf("project"),
    "write:gpg_key" to setOf("admin:gpg_key"),
    "read:gpg_key" to setOf("admin:gpg_key", "write:gpg_key"),
    "write:ssh_signing_key" to setOf("admin:ssh_signing_key"),
    "read:ssh_signing_key" to setOf("admin:ssh_signing_key", "write:ssh_signing_key"),
  )

  fun parseGrantedScopes(rawHeader: String): Set<String> {
    if (rawHeader.isBlank()) return emptySet()
    return rawHeader.split(",", " ")
      .map { it.trim().lowercase() }
      .filter { it.isNotEmpty() && it != "public_read_only" }
      .toSet()
  }

  fun isScopeGranted(grantedScopes: Set<String>, targetScope: String): Boolean {
    val clean = targetScope.trim().lowercase()
    if (clean in grantedScopes) return true
    val parents = scopeParents[clean].orEmpty()
    return parents.any { it in grantedScopes }
  }

  fun countGrantedCatalogScopes(rawHeader: String): Int {
    val granted = parseGrantedScopes(rawHeader)
    return FULL_ACCESS_SCOPES.count { isScopeGranted(granted, it) }
  }

  fun maskToken(token: String): String {
    val clean = token.trim()
    if (clean.isEmpty()) return "Not connected"
    if (clean.length <= 10) return "•".repeat(clean.length.coerceAtLeast(6))
    val prefix = clean.take(6)
    val suffix = clean.takeLast(4)
    return "$prefix••••••••••••$suffix"
  }

  fun detectTokenTypeLabel(token: String): String {
    val clean = token.trim()
    return when {
      clean.startsWith("github_pat_") -> "Fine-grained PAT"
      clean.startsWith("ghp_") -> "Classic PAT"
      clean.startsWith("gho_") -> "OAuth Token"
      clean.startsWith("ghu_") || clean.startsWith("ghs_") -> "GitHub App Token"
      clean.isBlank() -> "No Token"
      else -> "GitHub Token"
    }
  }
}
