package com.jhdev.github

import com.jhdev.github.util.GitHubScopeCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GitHubScopeCatalogTest {

  @Test
  fun fullAccessScopesContainsAll21ClassicTopLevelScopes() {
    val expected = listOf(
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
    assertEquals(21, GitHubScopeCatalog.FULL_ACCESS_SCOPES.size)
    assertEquals(expected.toSet(), GitHubScopeCatalog.FULL_ACCESS_SCOPES.toSet())
    assertEquals(
      GitHubScopeCatalog.FULL_ACCESS_SCOPES.toSet(),
      GitHubScopeCatalog.ALL_SCOPE_INFO.map { it.scope }.toSet(),
    )
    expected.forEach { scope ->
      assertTrue("Token URL missing $scope", GitHubScopeCatalog.FULL_ACCESS_TOKEN_URL.contains(scope))
      assertTrue("OAuth scope missing $scope", GitHubScopeCatalog.OAUTH_DEVICE_FULL_SCOPE.contains(scope))
    }
  }

  @Test
  fun parseAndInheritanceWorkCorrectly() {
    val granted = GitHubScopeCatalog.parseGrantedScopes("repo, user, admin:org, write:packages, codespace")
    assertTrue(GitHubScopeCatalog.isScopeGranted(granted, "public_repo"))
    assertTrue(GitHubScopeCatalog.isScopeGranted(granted, "user:email"))
    assertTrue(GitHubScopeCatalog.isScopeGranted(granted, "read:org"))
    assertTrue(GitHubScopeCatalog.isScopeGranted(granted, "read:packages"))
    assertTrue(GitHubScopeCatalog.isScopeGranted(granted, "codespace:secrets"))
    assertFalse(GitHubScopeCatalog.isScopeGranted(granted, "delete_repo"))
    assertEquals(5, GitHubScopeCatalog.countGrantedCatalogScopes("repo, user, admin:org, write:packages, codespace"))
  }

  @Test
  fun maskAndDetectTokenTypes() {
    assertEquals("Classic PAT", GitHubScopeCatalog.detectTokenTypeLabel("ghp_1234567890abcdef"))
    assertEquals("Fine-grained PAT", GitHubScopeCatalog.detectTokenTypeLabel("github_pat_1234567890"))
    assertEquals("OAuth Token", GitHubScopeCatalog.detectTokenTypeLabel("gho_1234567890"))
    val masked = GitHubScopeCatalog.maskToken("ghp_1234567890abcdef")
    assertTrue(masked.startsWith("ghp_12"))
    assertTrue(masked.endsWith("cdef"))
    assertFalse(masked.contains("7890ab"))
  }
}
