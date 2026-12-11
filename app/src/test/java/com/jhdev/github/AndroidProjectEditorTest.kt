package com.jhdev.github

import com.jhdev.github.data.remote.ArtifactDto
import com.jhdev.github.data.remote.JobStepDto
import com.jhdev.github.data.remote.WorkflowJobDto
import com.jhdev.github.data.remote.WorkflowRunDto
import com.jhdev.github.util.AndroidProjectConfigPatcher
import com.jhdev.github.util.BuildTelemetryParser
import com.jhdev.github.util.CloudBuildStepStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AndroidProjectEditorTest {

  @Test
  fun packageNameValidation_acceptsValidAndRejectsInvalid() {
    assertNull(AndroidProjectConfigPatcher.packageNameValidationError("com.aistudio.githubpro"))
    assertNull(AndroidProjectConfigPatcher.packageNameValidationError("in.udit_dev.app2"))
    assertNotNull(AndroidProjectConfigPatcher.packageNameValidationError(""))
    assertNotNull(AndroidProjectConfigPatcher.packageNameValidationError("single"))
    assertNotNull(AndroidProjectConfigPatcher.packageNameValidationError("com.bad space.app"))
    assertNotNull(AndroidProjectConfigPatcher.packageNameValidationError("com..double.dot"))
    assertNotNull(AndroidProjectConfigPatcher.packageNameValidationError("com.class.app"))
  }

  @Test
  fun updateStringsXmlAndSettingsAndMetadata_updatesCleanly() {
    val stringsXml = """
      <resources>
          <string name="app_name">Old Name</string>
          <string name="other">Keep</string>
      </resources>
    """.trimIndent()
    val updatedStrings = AndroidProjectConfigPatcher.updateStringsXmlAppName(stringsXml, "GitHub & Pro's")
    assertTrue(updatedStrings.contains("GitHub &amp; Pro\\'s"))
    assertEquals("Keep", Regex("""<string name="other">(.*?)</string>""").find(updatedStrings)?.groupValues?.get(1))

    val settings = "rootProject.name = \"My Application\"\ninclude(\":app\")"
    val updatedSettings = AndroidProjectConfigPatcher.updateSettingsGradleRootName(settings, "GitHub Pro")
    assertTrue(updatedSettings.contains("rootProject.name = \"GitHub Pro\""))

    val meta = """{"name": "My App", "majorCapabilities": []}"""
    val updatedMeta = AndroidProjectConfigPatcher.updateMetadataJsonName(meta, "GitHub Pro")
    assertTrue(updatedMeta.contains("\"name\": \"GitHub Pro\""))
  }

  @Test
  fun updateGradlePackageIds_updatesAppIdAndOptionalNamespace() {
    val gradle = """
      android {
          namespace = "com.example"
          testNamespace = "com.example.test"
          defaultConfig {
              applicationId = "com.old.app"
              minSdk = 24
              targetSdk = 36
              versionCode = 3
              versionName = "1.2.0"
          }
      }
    """.trimIndent()

    val onlyAppId = AndroidProjectConfigPatcher.updateGradlePackageIds(gradle, "com.udit.pro", alsoUpdateNamespace = false)
    val parsedOnly = AndroidProjectConfigPatcher.parseGradleFields(onlyAppId)
    assertEquals("com.udit.pro", parsedOnly.applicationId)
    assertEquals("com.example", parsedOnly.namespace)

    val bothUpdated = AndroidProjectConfigPatcher.updateGradlePackageIds(gradle, "com.udit.pro", alsoUpdateNamespace = true)
    val parsedBoth = AndroidProjectConfigPatcher.parseGradleFields(bothUpdated)
    assertEquals("com.udit.pro", parsedBoth.applicationId)
    assertEquals("com.udit.pro", parsedBoth.namespace)
    assertTrue(bothUpdated.contains("""testNamespace = "com.udit.pro.test""""))
    assertEquals("24", parsedBoth.minSdk)
    assertEquals("36", parsedBoth.targetSdk)
    assertEquals("3", parsedBoth.versionCode)
    assertEquals("1.2.0", parsedBoth.versionName)
  }

  @Test
  fun updateManifestAndGoogleServices_updatesCorrectly() {
    val manifest = """
      <manifest package="com.example" xmlns:android="http://schemas.android.com/apk/res/android">
          <application android:name=".App">
              <activity android:name="com.example.ui.MainActivity"/>
              <provider android:authorities="com.old.pkg.provider" android:name="mycom.example.Keep"/>
          </application>
      </manifest>
    """.trimIndent()
    val updatedManifest = AndroidProjectConfigPatcher.updateManifestPackage(
      manifestXml = manifest,
      oldNamespace = "com.example",
      newNamespace = "com.custom.app",
      alsoRenameNamespace = true,
      oldApplicationId = "com.old.pkg",
    )
    assertEquals("com.custom.app", AndroidProjectConfigPatcher.parseManifestPackage(updatedManifest))
    assertTrue(updatedManifest.contains("com.custom.app.ui.MainActivity"))
    assertTrue(updatedManifest.contains("com.custom.app.provider"))
    assertTrue(updatedManifest.contains("mycom.example.Keep"))

    val gs = """{"client":[{"client_info":{"android_client_info":{"package_name":"com.old.pkg"}}}]}"""
    val updatedGs = AndroidProjectConfigPatcher.updateGoogleServicesPackageName(gs, "com.old.pkg", "com.custom.app")
    assertTrue(updatedGs.contains("\"package_name\":\"com.custom.app\""))
    assertFalse(updatedGs.contains("com.old.pkg"))
  }

  @Test
  fun refactorXmlAndProguard_updatesQualifiedReferencesSafely() {
    val layoutXml = """
      <LinearLayout xmlns:android="http://schemas.android.com/apk/res/android"
          xmlns:tools="http://schemas.android.com/tools"
          tools:context="com.example.MainActivity">
          <com.example.ui.BadgeView android:id="@+id/badge" />
          <fragment android:name="com.example.HomeFragment" />
          <View android:tag="mycom.example.Stay" />
      </LinearLayout>
    """.trimIndent()
    val updatedXml = AndroidProjectConfigPatcher.refactorXmlPackageReferences(layoutXml, "com.example", "dev.udit.gh")
    assertTrue(updatedXml.contains("""tools:context="dev.udit.gh.MainActivity""""))
    assertTrue(updatedXml.contains("<dev.udit.gh.ui.BadgeView"))
    assertTrue(updatedXml.contains("""android:name="dev.udit.gh.HomeFragment""""))
    assertTrue(updatedXml.contains("http://schemas.android.com/apk/res/android"))
    assertTrue(updatedXml.contains("mycom.example.Stay"))

    val proguard = """
      -keep class com.example.model.** { *; }
      -dontwarn com.example.MainActivity${'$'}Companion
      -keep class mycom.example.Other { *; }
    """.trimIndent()
    val updatedPro = AndroidProjectConfigPatcher.refactorProguardPackageReferences(proguard, "com.example", "dev.udit.gh")
    assertTrue(updatedPro.contains("-keep class dev.udit.gh.model.**"))
    assertTrue(updatedPro.contains("-dontwarn dev.udit.gh.MainActivity${'$'}Companion"))
    assertTrue(updatedPro.contains("mycom.example.Other"))
  }

  @Test
  fun refactorKotlinSourceAndPath_updatesPackageAndImports() {
    val src = """
      package com.example.ui.screens // screen pkg

      import com.example.R // generated R
      import com.example.util.Helper
      import com.example.data.local.AuthMode as LocalAuthMode
      import androidx.compose.runtime.Composable

      // comment mentions com.example.util.Helper
      private const val ACTION_FOO = "com.example.action.FOO"
      private const val RAW_LIT = ""${'"'}com.example.raw""${'"'}

      fun demo(x: Result<com.example.util.CloudBuildTelemetry>): Boolean {
        val url = com.example.util.GitHubScopeCatalog.FULL_ACCESS_TOKEN_URL
        val other = mycom.example.KeepIntact
        return x.isSuccess && url.isNotEmpty() && other != null
      }
    """.trimIndent()
    val refactored = AndroidProjectConfigPatcher.refactorKotlinOrJavaSource(src, "com.example", "dev.udit.gh")
    assertTrue(refactored.contains("package dev.udit.gh.ui.screens // screen pkg"))
    assertTrue(refactored.contains("import dev.udit.gh.R // generated R"))
    assertTrue(refactored.contains("import dev.udit.gh.util.Helper"))
    assertTrue(refactored.contains("import dev.udit.gh.data.local.AuthMode as LocalAuthMode"))
    assertTrue(refactored.contains("import androidx.compose.runtime.Composable"))
    assertTrue(refactored.contains("Result<dev.udit.gh.util.CloudBuildTelemetry>"))
    assertTrue(refactored.contains("val url = dev.udit.gh.util.GitHubScopeCatalog.FULL_ACCESS_TOKEN_URL"))
    // Preserves string literals, raw strings, comments, and non-matching prefixes
    assertTrue(refactored.contains(""""com.example.action.FOO""""))
    assertTrue(refactored.contains("com.example.raw"))
    assertTrue(refactored.contains("// comment mentions com.example.util.Helper"))
    assertTrue(refactored.contains("mycom.example.KeepIntact"))

    val rootPkgSrc = "package com.example // root\n\nimport com.example.R\n"
    val refactoredRoot = AndroidProjectConfigPatcher.refactorKotlinOrJavaSource(rootPkgSrc, "com.example", "dev.udit.gh")
    assertTrue(refactoredRoot.contains("package dev.udit.gh // root"))
    assertTrue(refactoredRoot.contains("import dev.udit.gh.R"))

    val newPath = AndroidProjectConfigPatcher.remapSourcePathForPackage(
      path = "app/src/main/java/com/example/ui/MainActivity.kt",
      oldPkg = "com.example",
      newPkg = "dev.udit.gh",
    )
    assertEquals("app/src/main/java/dev/udit/gh/ui/MainActivity.kt", newPath)
    assertEquals(
      "kotlin/dev/udit/gh/Helper.kt",
      AndroidProjectConfigPatcher.remapSourcePathForPackage("kotlin/com/example/Helper.kt", "com.example", "dev.udit.gh"),
    )
  }

  @Test
  fun telemetryParser_extractsFingerprintsAndBuildsStepsAndProgress() {
    val logWithColons = """
      2026-12-11T07:24:08.000Z Certificate fingerprints:
      2026-12-11T07:24:08.100Z SHA1: B6:BE:4C:BC:58:8A:D7:3B:F5:CD:61:CD:66:F4:13:C0:FE:4C:AB:7D
      2026-12-11T07:24:08.200Z SHA256: 3B:DF:F7:51:27:8A:F0:0F:5C:F7:90:4A:7D:AA:B5:93:DF:F7:EC:DC:B7:39:5A:CF:2E:37:43:DB:1A:17:81:62
      2026-12-11T07:24:09.000Z BUILD SUCCESSFUL in 4m 10s
    """.trimIndent()

    val (sha1, sha256) = BuildTelemetryParser.extractFingerprints(logWithColons)
    assertEquals("B6:BE:4C:BC:58:8A:D7:3B:F5:CD:61:CD:66:F4:13:C0:FE:4C:AB:7D", sha1)
    assertEquals("3B:DF:F7:51:27:8A:F0:0F:5C:F7:90:4A:7D:AA:B5:93:DF:F7:EC:DC:B7:39:5A:CF:2E:37:43:DB:1A:17:81:62", sha256)

    val logDigestFallback = """
      SHA-1 digest: b6be4cbc588ad73bf5cd61cd66f413c0fe4cab7d
      SHA-256 digest: 3bdff751278af00f5cf7904a7daab593dff7ecdcb7395acf2e3743db1a178162
    """.trimIndent()
    val (fallback1, fallback256) = BuildTelemetryParser.extractFingerprints(logDigestFallback)
    assertEquals(sha1, fallback1)
    assertEquals(sha256, fallback256)

    val run = WorkflowRunDto(
      id = 42L,
      runNumber = 7,
      name = "Build Debug APK",
      displayTitle = "Build Debug APK",
      status = "completed",
      conclusion = "success",
      headBranch = "main",
      createdAt = "2026-12-11T07:20:00Z",
      runStartedAt = "2026-12-11T07:20:00Z",
      updatedAt = "2026-12-11T07:24:22Z",
    )
    val job = WorkflowJobDto(
      id = 99L,
      name = "Assemble Debug APK",
      status = "completed",
      conclusion = "success",
      startedAt = "2026-12-11T07:20:00Z",
      completedAt = "2026-12-11T07:24:22Z",
      steps = listOf(
        JobStepDto(number = 1, name = "Checkout", status = "completed", conclusion = "success"),
        JobStepDto(number = 2, name = "Assemble APK", status = "completed", conclusion = "success"),
      ),
    )
    val telemetry = BuildTelemetryParser.buildTelemetry(
      run = run,
      jobs = listOf(job),
      rawJobLogs = logWithColons,
      matchedArtifact = ArtifactDto(id = 555L, name = "app-debug-apk"),
    )
    assertEquals("Succeeded", telemetry.statusBadge)
    assertEquals(100, telemetry.progressPercent)
    assertEquals("Finished in 4m 22s", telemetry.durationText)
    assertEquals(555L, telemetry.apkArtifactId)
    assertEquals(2, telemetry.steps.size)
    assertTrue(telemetry.steps.all { it.status == CloudBuildStepStatus.SUCCEEDED })
    assertTrue(telemetry.logs.any { it.contains("APK Signing SHA-1:") })
  }
}
