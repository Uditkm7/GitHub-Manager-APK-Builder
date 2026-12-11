package com.jhdev.github

import com.jhdev.github.data.remote.ArtifactDto
import com.jhdev.github.data.remote.ArtifactWorkflowRunDto
import com.jhdev.github.data.remote.WorkflowDto
import com.jhdev.github.data.remote.WorkflowRunDto
import com.jhdev.github.data.repository.DEFAULT_APK_WORKFLOW_YAML
import com.jhdev.github.util.ApkBuildFilterHelper
import com.jhdev.github.util.BuildTelemetryParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ApkBuildFilterHelperTest {

  @Test
  fun `identifies pages build and deployment workflow runs and workflows`() {
    val pagesRunByEvent = WorkflowRunDto(
      id = 1L,
      name = "pages build and deployment",
      displayTitle = "pages build and deployment",
      event = "dynamic",
      status = "completed",
      conclusion = "cancelled",
      workflowId = 99L,
    )
    val pagesRunByName = WorkflowRunDto(
      id = 2L,
      name = "pages-build-deployment",
      event = "push",
      status = "completed",
      conclusion = "success",
      workflowId = 100L,
    )
    val apkRun = WorkflowRunDto(
      id = 3L,
      name = "Build Debug APK",
      displayTitle = "Build Debug APK",
      event = "workflow_dispatch",
      status = "completed",
      conclusion = "success",
      workflowId = 200L,
    )

    assertTrue(ApkBuildFilterHelper.isPagesWorkflowRun(pagesRunByEvent))
    assertTrue(ApkBuildFilterHelper.isPagesWorkflowRun(pagesRunByName))
    assertFalse(ApkBuildFilterHelper.isPagesWorkflowRun(apkRun))

    val workflows = listOf(
      WorkflowDto(id = 99L, name = "pages build and deployment", path = "dynamic/pages/pages-build-deployment"),
      WorkflowDto(id = 200L, name = "Build Debug APK", path = ".github/workflows/build-apk.yml"),
    )
    val filtered = ApkBuildFilterHelper.filterApkWorkflows(workflows)
    assertEquals(1, filtered.size)
    assertEquals(200L, filtered.first().id)
  }

  @Test
  fun `isApkBuildWorkflowRun excludes pages runs and respects targetWorkflowId`() {
    val pagesRun = WorkflowRunDto(id = 10L, name = "pages build and deployment", event = "dynamic", workflowId = 99L)
    val otherWorkflowRun = WorkflowRunDto(id = 11L, name = "Lint", event = "push", workflowId = 150L)
    val apkRun = WorkflowRunDto(id = 12L, name = "Build Debug APK", event = "workflow_dispatch", workflowId = 200L)

    assertFalse(ApkBuildFilterHelper.isApkBuildWorkflowRun(pagesRun, targetWorkflowId = 200L))
    assertFalse(ApkBuildFilterHelper.isApkBuildWorkflowRun(otherWorkflowRun, targetWorkflowId = 200L))
    assertTrue(ApkBuildFilterHelper.isApkBuildWorkflowRun(apkRun, targetWorkflowId = 200L))
    assertTrue(ApkBuildFilterHelper.isApkBuildWorkflowRun(apkRun, targetWorkflowId = null))
  }

  @Test
  fun `isApkArtifact filters out github pages artifacts and pages run artifacts`() {
    val pagesRun = WorkflowRunDto(id = 48705081096L, name = "pages build and deployment", event = "dynamic", workflowId = 99L)
    val apkRun = WorkflowRunDto(id = 48705090000L, name = "Build Debug APK", event = "workflow_dispatch", workflowId = 200L)

    val pagesArtifact = ArtifactDto(id = 1L, name = "github-pages", sizeInBytes = 3_300_000L)
    val pagesLinkedArtifact = ArtifactDto(
      id = 2L,
      name = "site-bundle",
      workflowRun = ArtifactWorkflowRunDto(id = pagesRun.id),
    )
    val apkArtifact = ArtifactDto(
      id = 3L,
      name = "app-debug.apk",
      sizeInBytes = 23_200_000L,
      workflowRun = ArtifactWorkflowRunDto(id = apkRun.id),
    )

    assertFalse(ApkBuildFilterHelper.isApkArtifact(pagesArtifact, listOf(pagesRun, apkRun)))
    assertFalse(ApkBuildFilterHelper.isApkArtifact(pagesLinkedArtifact, listOf(pagesRun, apkRun)))
    assertTrue(ApkBuildFilterHelper.isApkArtifact(apkArtifact, listOf(pagesRun, apkRun)))
  }

  @Test
  fun `default workflow yaml is workflow_dispatch only without push trigger`() {
    assertFalse(ApkBuildFilterHelper.workflowYamlHasPushTrigger(DEFAULT_APK_WORKFLOW_YAML))
    val legacyYaml = """
      name: Build Debug APK
      on:
        push:
          branches: [ main ]
        workflow_dispatch:
      jobs:
        build:
          runs-on: ubuntu-latest
    """.trimIndent()
    assertTrue(ApkBuildFilterHelper.workflowYamlHasPushTrigger(legacyYaml))
  }

  @Test
  fun `formatUnavailableJobLogNote explains cancelled HTTP 404 clearly`() {
    val note = ApkBuildFilterHelper.formatUnavailableJobLogNote("cancelled", 404)
    assertTrue(note.contains("cancelled", ignoreCase = true))
    assertTrue(note.contains("404"))
  }

  @Test
  fun `buildTelemetry maps cancelled workflow run to Cancelled badge and headline`() {
    val cancelledRun = WorkflowRunDto(
      id = 48705081096L,
      name = "pages build and deployment",
      displayTitle = "pages build and deployment",
      headBranch = "main",
      status = "completed",
      conclusion = "cancelled",
      event = "dynamic",
      runNumber = 1,
    )
    val telemetry = BuildTelemetryParser.buildTelemetry(
      run = cancelledRun,
      jobs = emptyList(),
    )
    assertEquals("Cancelled", telemetry.statusBadge)
    assertEquals("Workflow run was cancelled", telemetry.headlineText)
  }

  @Test
  fun `findMatchingLocalApkForRun only matches succeeded run with exact artifact id`() {
    val art101 = java.io.File("/tmp/owner_repo_art101_app-debug.apk")
    val art202 = java.io.File("/tmp/owner_repo_art202_app-debug.apk")
    // Verify non-existent files return null safely
    assertEquals(
      null,
      ApkBuildFilterHelper.findMatchingLocalApkForRun(
        artifactId = 101L,
        statusBadge = "Succeeded",
        localApkFiles = listOf(art101, art202),
      ),
    )

    val tmpFile1 = java.io.File.createTempFile("owner_repo_art101_", ".apk")
    val tmpFile2 = java.io.File.createTempFile("owner_repo_art202_", ".apk")
    try {
      assertEquals(
        tmpFile2.absolutePath,
        ApkBuildFilterHelper.findMatchingLocalApkForRun(
          artifactId = 202L,
          statusBadge = "Succeeded",
          localApkFiles = listOf(tmpFile1, tmpFile2),
          pendingInstallApkFile = tmpFile1,
        )?.absolutePath,
      )
      assertEquals(
        null,
        ApkBuildFilterHelper.findMatchingLocalApkForRun(
          artifactId = 202L,
          statusBadge = "Failed",
          localApkFiles = listOf(tmpFile1, tmpFile2),
          pendingInstallApkFile = tmpFile2,
        ),
      )
      assertEquals(
        null,
        ApkBuildFilterHelper.findMatchingLocalApkForRun(
          artifactId = null,
          statusBadge = "Succeeded",
          localApkFiles = listOf(tmpFile1, tmpFile2),
          pendingInstallApkFile = tmpFile2,
        ),
      )
    } finally {
      tmpFile1.delete()
      tmpFile2.delete()
    }
  }

  @Test
  fun `cleanApkDisplayFileName and parseRepoHintFromApkFileName handle underscores and releases`() {
    assertEquals(
      "app-debug.apk",
      ApkBuildFilterHelper.cleanApkDisplayFileName("octocat_my_cool_app_art98765_app-debug.apk"),
    )
    assertEquals(
      "release-v1.apk",
      ApkBuildFilterHelper.cleanApkDisplayFileName("octocat_my_cool_app_rel123_release-v1.apk"),
    )
    assertEquals(
      "octocat" to "my_cool_app",
      ApkBuildFilterHelper.parseRepoHintFromApkFileName(
        "octocat_my_cool_app_art98765_app-debug.apk",
        knownRepos = listOf("octocat" to "my_cool_app"),
      ),
    )
    assertEquals(
      "octocat" to "demo_repo",
      ApkBuildFilterHelper.parseRepoHintFromApkFileName("octocat_demo_repo_rel123_demo.apk"),
    )
    assertTrue(DEFAULT_APK_WORKFLOW_YAML.contains("compression-level: 0"))
    assertTrue(DEFAULT_APK_WORKFLOW_YAML.contains("gradle/actions/setup-gradle@v4"))
    assertTrue(DEFAULT_APK_WORKFLOW_YAML.contains("--parallel"))
    assertTrue(DEFAULT_APK_WORKFLOW_YAML.contains("--build-cache"))
    assertTrue(DEFAULT_APK_WORKFLOW_YAML.contains("**/build/outputs/apk/debug/*.apk"))
  }
}
