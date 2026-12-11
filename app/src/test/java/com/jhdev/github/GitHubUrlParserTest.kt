package com.jhdev.github

import com.jhdev.github.util.GitHubUrlParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class GitHubUrlParserTest {

  @Test
  fun parsesTreeBranchAndFolder() {
    val parsed = GitHubUrlParser.parse("https://github.com/octocat/Hello-World/tree/dev/src/main")
    assertNotNull(parsed)
    assertEquals("octocat", parsed!!.owner)
    assertEquals("Hello-World", parsed.repo)
    assertEquals("dev", parsed.branch)
    assertEquals("src/main", parsed.folderPath)
    assertNull(parsed.filePath)
    assertEquals(1, parsed.detailTab)
  }

  @Test
  fun parsesBlobBranchAndFile() {
    val parsed = GitHubUrlParser.parse("https://github.com/square/retrofit/blob/trunk/README.md")
    assertNotNull(parsed)
    assertEquals("square", parsed!!.owner)
    assertEquals("retrofit", parsed.repo)
    assertEquals("trunk", parsed.branch)
    assertEquals("README.md", parsed.filePath)
    assertNull(parsed.folderPath)
    assertEquals(1, parsed.detailTab)
  }

  @Test
  fun parsesNestedBlobFolderAndFile() {
    val parsed = GitHubUrlParser.parse("https://m.github.com/kotlin/kotlinx.coroutines/blob/master/core/build.gradle.kts")
    assertNotNull(parsed)
    assertEquals("kotlin", parsed!!.owner)
    assertEquals("kotlinx.coroutines", parsed.repo)
    assertEquals("master", parsed.branch)
    assertEquals("core", parsed.folderPath)
    assertEquals("core/build.gradle.kts", parsed.filePath)
    assertEquals(1, parsed.detailTab)
  }

  @Test
  fun parsesIssuesPullsActionsReleasesTabs() {
    assertEquals(3, GitHubUrlParser.parse("https://github.com/android/nowinandroid/issues")?.detailTab)
    assertEquals(3, GitHubUrlParser.parse("https://github.com/android/nowinandroid/pulls")?.detailTab)
    assertEquals(4, GitHubUrlParser.parse("https://github.com/android/nowinandroid/actions")?.detailTab)
    assertEquals(5, GitHubUrlParser.parse("https://github.com/android/nowinandroid/releases")?.detailTab)
    assertEquals(2, GitHubUrlParser.parse("https://github.com/android/nowinandroid/commits/main")?.detailTab)
  }

  @Test
  fun parsesRawGitHubAndGitCloneCommands() {
    val raw = GitHubUrlParser.parse("https://raw.githubusercontent.com/torvalds/linux/master/MAINTAINERS")
    assertNotNull(raw)
    assertEquals("torvalds", raw!!.owner)
    assertEquals("linux", raw.repo)
    assertEquals("master", raw.branch)
    assertEquals("MAINTAINERS", raw.filePath)
    assertEquals(1, raw.detailTab)

    val clone = GitHubUrlParser.extractFirstUrlOrRepoFromText("git clone https://github.com/google/gson.git")
    assertNotNull(clone)
    assertEquals("google", clone!!.owner)
    assertEquals("gson", clone.repo)

    val ssh = GitHubUrlParser.parse("git@github.com:androidx/androidx.git")
    assertNotNull(ssh)
    assertEquals("androidx", ssh!!.owner)
    assertEquals("androidx", ssh.repo)
  }

  @Test
  fun rejectsReservedGitHubPages() {
    assertNull(GitHubUrlParser.parse("https://github.com/settings/tokens"))
    assertNull(GitHubUrlParser.parse("https://github.com/explore"))
    assertNull(GitHubUrlParser.parse("https://github.com/gist/mine"))
  }
}
