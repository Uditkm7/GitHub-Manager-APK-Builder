package com.jhdev.github.util

import java.util.Locale

data class ParsedGradleFields(
  val applicationId: String = "",
  val namespace: String = "",
  val versionName: String = "",
  val versionCode: String = "",
  val minSdk: String = "",
  val targetSdk: String = "",
  val compileSdk: String = "",
)

data class AndroidRepoProjectInfo(
  val isAndroidProject: Boolean = false,
  val modulePrefix: String = "app",
  val appName: String = "",
  val rootProjectName: String = "",
  val applicationId: String = "",
  val namespace: String = "",
  val versionName: String = "",
  val versionCode: String = "",
  val minSdk: String = "",
  val targetSdk: String = "",
  val compileSdk: String = "",
  val hasMetadataJson: Boolean = false,
  val hasGoogleServicesJson: Boolean = false,
  val stringsXmlPath: String? = null,
  val gradleBuildPath: String? = null,
  val settingsGradlePath: String? = null,
  val manifestPath: String? = null,
  val iconCandidatePaths: List<String> = emptyList(),
  val iconPreviewBytes: ByteArray? = null,
  val iconBackgroundHex: String = "#1D4ED8",
  val detectedIconPath: String? = null,
)

object AndroidProjectConfigPatcher {

  private val JAVA_KEYWORDS = setOf(
    "abstract", "assert", "boolean", "break", "byte", "case", "catch", "char",
    "class", "const", "continue", "default", "do", "double", "else", "enum",
    "extends", "final", "finally", "float", "for", "goto", "if", "implements",
    "import", "instanceof", "int", "interface", "long", "native", "new", "package",
    "private", "protected", "public", "return", "short", "static", "strictfp",
    "super", "switch", "synchronized", "this", "throw", "throws", "transient",
    "try", "void", "volatile", "while", "true", "false", "null",
  )

  private val SEGMENT_REGEX = Regex("^[a-zA-Z_][a-zA-Z0-9_]*$")

  fun packageNameValidationError(rawPackage: String): String? {
    val pkg = rawPackage.trim()
    if (pkg.isEmpty()) return "Package name cannot be empty."
    if (pkg.contains(' ')) return "Package name cannot contain spaces."
    if (pkg.startsWith('.') || pkg.endsWith('.') || pkg.contains("..")) {
      return "Remove leading, trailing, or double dots."
    }
    val parts = pkg.split('.')
    if (parts.size < 2) {
      return "Use at least two dot-separated segments (e.g. com.company.app)."
    }
    for (part in parts) {
      if (!SEGMENT_REGEX.matches(part)) {
        return "Segment '$part' must start with a letter or '_' and use letters/digits/'_'."
      }
      if (part in JAVA_KEYWORDS) {
        return "Segment '$part' is a reserved Java/Kotlin keyword."
      }
    }
    return null
  }

  fun isValidAndroidPackageName(rawPackage: String): Boolean =
    packageNameValidationError(rawPackage) == null

  fun parseAppNameFromStringsXml(xml: String): String? {
    val match = Regex(
      """<string\s+[^>]*name\s*=\s*["']app_name["'][^>]*>(.*?)</string>""",
      setOf(RegexOption.DOT_MATCHES_ALL),
    ).find(xml) ?: return null
    return unescapeAndroidXmlText(match.groupValues[1].trim()).takeIf { it.isNotBlank() }
  }

  fun parseRootProjectNameFromSettings(text: String): String? {
    val match = Regex(
      """rootProject\.name\s*=\s*["']([^"'\r\n]+)["']""",
    ).find(text) ?: return null
    return match.groupValues[1].trim().takeIf { it.isNotBlank() }
  }

  fun parseManifestPackage(manifestXml: String): String? {
    val match = Regex(
      """<manifest[^>]*\bpackage\s*=\s*["']([^"']+)["']""",
    ).find(manifestXml) ?: return null
    return match.groupValues[1].trim().takeIf { it.isNotBlank() }
  }

  fun parseManifestIconResource(manifestXml: String): Pair<String?, String?> {
    val icon = Regex("""android:icon\s*=\s*["']([^"']+)["']""").find(manifestXml)?.groupValues?.get(1)
    val roundIcon = Regex("""android:roundIcon\s*=\s*["']([^"']+)["']""").find(manifestXml)?.groupValues?.get(1)
    return icon to roundIcon
  }

  fun parseGradleFields(gradleText: String): ParsedGradleFields {
    fun firstMatch(vararg patterns: Regex): String {
      for (regex in patterns) {
        val m = regex.find(gradleText)
        if (m != null) return m.groupValues[1].trim()
      }
      return ""
    }

    val appId = firstMatch(
      Regex("""\bapplicationId\s*=\s*["']([^"']+)["']"""),
      Regex("""\bapplicationId\s+["']([^"']+)["']"""),
      Regex("""\bapplicationId\.set\(\s*["']([^"']+)["']\s*\)"""),
    )
    val namespace = firstMatch(
      Regex("""\bnamespace\s*=\s*["']([^"']+)["']"""),
      Regex("""\bnamespace\s+["']([^"']+)["']"""),
      Regex("""\bnamespace\.set\(\s*["']([^"']+)["']\s*\)"""),
    )
    val versionName = firstMatch(
      Regex("""\bversionName\s*=\s*["']([^"']+)["']"""),
      Regex("""\bversionName\s+["']([^"']+)["']"""),
    )
    val versionCode = firstMatch(
      Regex("""\bversionCode\s*=\s*(\d+)"""),
      Regex("""\bversionCode\s+(\d+)"""),
    )
    val minSdk = firstMatch(
      Regex("""\bminSdk(?:Version)?\s*=\s*(\d+)"""),
      Regex("""\bminSdk(?:Version)?\s+(\d+)"""),
    )
    val targetSdk = firstMatch(
      Regex("""\btargetSdk(?:Version)?\s*=\s*(\d+)"""),
      Regex("""\btargetSdk(?:Version)?\s+(\d+)"""),
    )
    val compileSdk = firstMatch(
      Regex("""\bcompileSdk(?:Version)?\s*=\s*(\d+)"""),
      Regex("""\bcompileSdk(?:Version)?\s+(\d+)"""),
    )
    return ParsedGradleFields(
      applicationId = appId,
      namespace = namespace,
      versionName = versionName,
      versionCode = versionCode,
      minSdk = minSdk,
      targetSdk = targetSdk,
      compileSdk = compileSdk,
    )
  }

  fun parseHexColorFromXml(xml: String): String? {
    val match = Regex("""#([0-9A-Fa-f]{6}|[0-9A-Fa-f]{8})""").find(xml) ?: return null
    val hex = match.groupValues[1]
    return if (hex.length == 8) "#${hex.substring(2).uppercase(Locale.US)}" else "#${hex.uppercase(Locale.US)}"
  }

  fun updateStringsXmlAppName(xml: String, newAppName: String): String {
    val escaped = escapeAndroidXmlText(newAppName.trim())
    val existing = Regex(
      """(<string\s+[^>]*name\s*=\s*["']app_name["'][^>]*>)(.*?)(</string>)""",
      setOf(RegexOption.DOT_MATCHES_ALL),
    )
    val firstMatch = existing.find(xml)
    return if (firstMatch != null) {
      xml.replaceRange(firstMatch.range, "${firstMatch.groupValues[1]}$escaped${firstMatch.groupValues[3]}")
    } else if (xml.contains("</resources>")) {
      xml.replace("</resources>", "    <string name=\"app_name\">$escaped</string>\n</resources>")
    } else {
      """<?xml version="1.0" encoding="utf-8"?>
<resources>
    <string name="app_name">$escaped</string>
</resources>
"""
    }
  }

  fun updateSettingsGradleRootName(text: String, newName: String): String {
    val sanitized = newName.trim().replace("\"", "\\\"").replace("'", "\\'")
    val regex = Regex("""(rootProject\.name\s*=\s*)(["'])([^"'\r\n]*)(["'])""")
    val match = regex.find(text)
    return if (match != null) {
      text.replaceRange(match.range, "${match.groupValues[1]}${match.groupValues[2]}$sanitized${match.groupValues[4]}")
    } else {
      text
    }
  }

  fun updateMetadataJsonName(jsonText: String, newName: String): String {
    val sanitized = newName.trim().replace("\\", "\\\\").replace("\"", "\\\"")
    val regex = Regex("""("name"\s*:\s*)"([^"]*)"""")
    val match = regex.find(jsonText)
    return if (match != null) {
      jsonText.replaceRange(match.range, "${match.groupValues[1]}\"$sanitized\"")
    } else {
      jsonText
    }
  }

  fun updateGradlePackageIds(
    gradleText: String,
    newApplicationId: String,
    alsoUpdateNamespace: Boolean,
  ): String {
    val cleanId = newApplicationId.trim()
    var updated = gradleText
    val appIdEqualsRegex = Regex("""(\bapplicationId\s*=\s*)(["'])([^"']+)(["'])""")
    val appIdSpaceRegex = Regex("""(\bapplicationId\s+)(["'])([^"']+)(["'])""")
    val appIdSetRegex = Regex("""(\bapplicationId\.set\(\s*)(["'])([^"']+)(["'])(\s*\))""")

    updated = when {
      appIdEqualsRegex.containsMatchIn(updated) ->
        appIdEqualsRegex.replace(updated) { "${it.groupValues[1]}${it.groupValues[2]}$cleanId${it.groupValues[4]}" }
      appIdSpaceRegex.containsMatchIn(updated) ->
        appIdSpaceRegex.replace(updated) { "${it.groupValues[1]}${it.groupValues[2]}$cleanId${it.groupValues[4]}" }
      appIdSetRegex.containsMatchIn(updated) ->
        appIdSetRegex.replace(updated) { "${it.groupValues[1]}${it.groupValues[2]}$cleanId${it.groupValues[4]}${it.groupValues[5]}" }
      else -> updated
    }

    if (alsoUpdateNamespace) {
      val nsEqualsRegex = Regex("""(\bnamespace\s*=\s*)(["'])([^"']+)(["'])""")
      val nsSpaceRegex = Regex("""(\bnamespace\s+)(["'])([^"']+)(["'])""")
      val nsSetRegex = Regex("""(\bnamespace\.set\(\s*)(["'])([^"']+)(["'])(\s*\))""")
      if (nsEqualsRegex.containsMatchIn(updated)) {
        updated = nsEqualsRegex.replace(updated) { "${it.groupValues[1]}${it.groupValues[2]}$cleanId${it.groupValues[4]}" }
      }
      if (nsSpaceRegex.containsMatchIn(updated)) {
        updated = nsSpaceRegex.replace(updated) { "${it.groupValues[1]}${it.groupValues[2]}$cleanId${it.groupValues[4]}" }
      }
      if (nsSetRegex.containsMatchIn(updated)) {
        updated = nsSetRegex.replace(updated) { "${it.groupValues[1]}${it.groupValues[2]}$cleanId${it.groupValues[4]}${it.groupValues[5]}" }
      }

      val testNsEqualsRegex = Regex("""(\btestNamespace\s*=\s*)(["'])([^"']+)(["'])""")
      val testNsSpaceRegex = Regex("""(\btestNamespace\s+)(["'])([^"']+)(["'])""")
      if (testNsEqualsRegex.containsMatchIn(updated)) {
        updated = testNsEqualsRegex.replace(updated) {
          val next = if (it.groupValues[3].endsWith(".test")) "$cleanId.test" else cleanId
          "${it.groupValues[1]}${it.groupValues[2]}$next${it.groupValues[4]}"
        }
      }
      if (testNsSpaceRegex.containsMatchIn(updated)) {
        updated = testNsSpaceRegex.replace(updated) {
          val next = if (it.groupValues[3].endsWith(".test")) "$cleanId.test" else cleanId
          "${it.groupValues[1]}${it.groupValues[2]}$next${it.groupValues[4]}"
        }
      }
    }
    return updated
  }

  fun updateGoogleServicesPackageName(
    jsonText: String,
    oldPackageId: String,
    newPackageId: String,
  ): String {
    val cleanNew = newPackageId.trim()
    val cleanOld = oldPackageId.trim()
    val exactRegex = if (cleanOld.isNotBlank()) {
      Regex("""("package_name"\s*:\s*")${Regex.escape(cleanOld)}(")""")
    } else {
      null
    }
    if (exactRegex != null && exactRegex.containsMatchIn(jsonText)) {
      return exactRegex.replace(jsonText) { "${it.groupValues[1]}$cleanNew${it.groupValues[2]}" }
    }
    return Regex("""("package_name"\s*:\s*")([^"]+)(")""").replace(jsonText) {
      "${it.groupValues[1]}$cleanNew${it.groupValues[3]}"
    }
  }

  fun updateManifestPackage(
    manifestXml: String,
    oldNamespace: String,
    newNamespace: String,
    alsoRenameNamespace: Boolean,
    oldApplicationId: String = "",
  ): String {
    var updated = manifestXml
    val cleanNew = newNamespace.trim()
    if (cleanNew.isBlank()) return updated
    if (alsoRenameNamespace) {
      val pkgAttrRegex = Regex("""(<manifest[^>]*\bpackage\s*=\s*)(["'])([^"']+)(["'])""")
      val pkgMatch = pkgAttrRegex.find(updated)
      if (pkgMatch != null) {
        updated = updated.replaceRange(
          pkgMatch.range,
          "${pkgMatch.groupValues[1]}${pkgMatch.groupValues[2]}$cleanNew${pkgMatch.groupValues[4]}",
        )
      }
      val cleanOldNs = oldNamespace.trim()
      if (cleanOldNs.isNotBlank() && cleanOldNs != cleanNew) {
        updated = replaceBoundedPackageTokensInXml(updated, cleanOldNs, cleanNew)
      }
    }
    val cleanOldAppId = oldApplicationId.trim()
    if (cleanOldAppId.isNotBlank() && cleanOldAppId != oldNamespace.trim() && cleanOldAppId != cleanNew) {
      updated = replaceBoundedPackageTokensInXml(updated, cleanOldAppId, cleanNew)
    }
    return updated
  }

  fun refactorXmlPackageReferences(
    xml: String,
    oldPkg: String,
    newPkg: String,
  ): String = replaceBoundedPackageTokensInXml(xml, oldPkg.trim(), newPkg.trim())

  fun refactorProguardPackageReferences(
    text: String,
    oldPkg: String,
    newPkg: String,
  ): String {
    val cleanOld = oldPkg.trim()
    val cleanNew = newPkg.trim()
    if (cleanOld.isBlank() || cleanNew.isBlank() || cleanOld == cleanNew || !text.contains(cleanOld)) {
      return text
    }
    val escapedOld = Regex.escape(cleanOld)
    val regex = Regex("""(^|[^a-zA-Z0-9_.])$escapedOld(?=\.[a-zA-Z0-9_*$])""", setOf(RegexOption.MULTILINE))
    return regex.replace(text) { "${it.groupValues[1]}$cleanNew" }
  }

  private fun replaceBoundedPackageTokensInXml(
    xml: String,
    oldPkg: String,
    newPkg: String,
  ): String {
    if (oldPkg.isBlank() || newPkg.isBlank() || oldPkg == newPkg || !xml.contains(oldPkg)) return xml
    val escapedOld = Regex.escape(oldPkg)
    var updated = xml
    // Qualified class/authority references such as com.old.MainActivity or <com.old.CustomView
    val qualifiedRegex = Regex("""(^|[^a-zA-Z0-9_./:-])$escapedOld(?=\.[a-zA-Z0-9_${'$'}])""")
    updated = qualifiedRegex.replace(updated) { "${it.groupValues[1]}$newPkg" }
    // Exact quoted attribute values such as android:targetPackage="com.old"
    val exactAttrRegex = Regex("""(=\s*)(["'])$escapedOld(["'])""")
    updated = exactAttrRegex.replace(updated) { "${it.groupValues[1]}${it.groupValues[2]}$newPkg${it.groupValues[3]}" }
    return updated
  }

  fun refactorKotlinOrJavaSource(
    source: String,
    oldPkg: String,
    newPkg: String,
  ): String {
    val cleanOld = oldPkg.trim()
    val cleanNew = newPkg.trim()
    if (cleanOld.isBlank() || cleanNew.isBlank() || cleanOld == cleanNew) return source

    val escapedOld = Regex.escape(cleanOld)
    val pkgDeclRegex = Regex(
      """^(\s*package\s+)$escapedOld(\.[a-zA-Z0-9_.`]+)?(\s*;?\s*(?:(?://|/\*).*)?)$""",
    )
    val importRegex = Regex(
      """^(\s*import\s+(?:static\s+)?)$escapedOld(\.[a-zA-Z0-9_.*`]+(?:\s+as\s+[a-zA-Z0-9_`]+)?\s*;?\s*(?:(?://|/\*).*)?)$""",
    )

    val firstPassLines = source.lines().map { line ->
      when {
        pkgDeclRegex.matches(line) -> {
          val m = pkgDeclRegex.find(line)!!
          "${m.groupValues[1]}$cleanNew${m.groupValues[2]}${m.groupValues[3]}"
        }
        importRegex.matches(line) -> {
          val m = importRegex.find(line)!!
          "${m.groupValues[1]}$cleanNew${m.groupValues[2]}"
        }
        else -> line
      }
    }
    val headerRewritten = firstPassLines.joinToString("\n").let { joined ->
      if (source.endsWith("\n") && !joined.endsWith("\n")) "$joined\n" else joined
    }
    return replaceQualifiedReferencesOutsideLiterals(
      source = headerRewritten,
      oldPkg = cleanOld,
      newPkg = cleanNew,
    )
  }

  private fun replaceQualifiedReferencesOutsideLiterals(
    source: String,
    oldPkg: String,
    newPkg: String,
  ): String {
    if (!source.contains("$oldPkg.")) return source
    val sb = StringBuilder(source.length)
    val n = source.length
    var i = 0

    fun isIdentOrDot(c: Char): Boolean =
      c.isLetterOrDigit() || c == '_' || c == '.' || c == '`'

    while (i < n) {
      val ch = source[i]
      // Line comment // ...
      if (ch == '/' && i + 1 < n && source[i + 1] == '/') {
        val end = source.indexOf('\n', i + 2).let { if (it < 0) n else it }
        sb.append(source, i, end)
        i = end
        continue
      }
      // Block comment /* ... */
      if (ch == '/' && i + 1 < n && source[i + 1] == '*') {
        var depth = 1
        val start = i
        i += 2
        while (i < n && depth > 0) {
          if (source[i] == '/' && i + 1 < n && source[i + 1] == '*') {
            depth++
            i += 2
          } else if (source[i] == '*' && i + 1 < n && source[i + 1] == '/') {
            depth--
            i += 2
          } else {
            i++
          }
        }
        sb.append(source, start, i)
        continue
      }
      // Triple-quoted raw string """ ... """
      if (ch == '"' && i + 2 < n && source[i + 1] == '"' && source[i + 2] == '"') {
        val start = i
        i += 3
        while (i < n) {
          if (source[i] == '"' && i + 2 < n && source[i + 1] == '"' && source[i + 2] == '"') {
            i += 3
            while (i < n && source[i] == '"') i++
            break
          }
          i++
        }
        sb.append(source, start, i)
        continue
      }
      // Double-quoted string "..."
      if (ch == '"') {
        val start = i
        i++
        while (i < n) {
          val c = source[i]
          if (c == '\\') {
            i = (i + 2).coerceAtMost(n)
          } else if (c == '"') {
            i++
            break
          } else if (c == '\n') {
            break
          } else {
            i++
          }
        }
        sb.append(source, start, i)
        continue
      }
      // Single-quoted char literal '...'
      if (ch == '\'') {
        val start = i
        i++
        while (i < n) {
          val c = source[i]
          if (c == '\\') {
            i = (i + 2).coerceAtMost(n)
          } else if (c == '\'') {
            i++
            break
          } else if (c == '\n') {
            break
          } else {
            i++
          }
        }
        sb.append(source, start, i)
        continue
      }

      // Match inline qualified reference: <oldPkg>.<Identifier...>
      if (source.startsWith(oldPkg, startIndex = i)) {
        val afterIdx = i + oldPkg.length
        val prevOk = i == 0 || !isIdentOrDot(source[i - 1])
        val nextIsQualifiedMember = afterIdx + 1 < n &&
          source[afterIdx] == '.' &&
          (source[afterIdx + 1].isLetter() || source[afterIdx + 1] == '_' || source[afterIdx + 1] == '`')
        if (prevOk && nextIsQualifiedMember) {
          sb.append(newPkg)
          i = afterIdx
          continue
        }
      }

      sb.append(ch)
      i++
    }
    return sb.toString()
  }

  fun remapSourcePathForPackage(
    path: String,
    oldPkg: String,
    newPkg: String,
  ): String? {
    if (oldPkg.isBlank() || newPkg.isBlank() || oldPkg == newPkg) return null
    val oldSlash = oldPkg.replace('.', '/')
    val newSlash = newPkg.replace('.', '/')
    val markers = listOf("/java/$oldSlash/", "/kotlin/$oldSlash/")
    for (marker in markers) {
      val idx = path.indexOf(marker)
      if (idx >= 0) {
        val langPrefix = marker.substringBefore(oldSlash)
        return path.substring(0, idx) + langPrefix + newSlash + "/" + path.substring(idx + marker.length)
      }
    }
    val rootPrefixes = listOf("java/$oldSlash/", "kotlin/$oldSlash/")
    for (prefix in rootPrefixes) {
      if (path.startsWith(prefix)) {
        val langPrefix = prefix.substringBefore(oldSlash)
        return langPrefix + newSlash + "/" + path.substring(prefix.length)
      }
    }
    return null
  }

  fun buildAdaptiveIconXml(
    backgroundRes: String = "@drawable/ic_launcher_background",
    foregroundRes: String = "@drawable/ic_launcher_foreground",
  ): String = """<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="$backgroundRes" />
    <foreground android:drawable="$foregroundRes" />
</adaptive-icon>
"""

  fun buildSolidColorBackgroundXml(argbInt: Int): String {
    val hex = String.format(Locale.US, "#%08X", argbInt)
    return """<?xml version="1.0" encoding="utf-8"?>
<shape xmlns:android="http://schemas.android.com/apk/res/android"
    android:shape="rectangle">
    <solid android:color="$hex" />
</shape>
"""
  }

  fun escapeAndroidXmlText(text: String): String = text
    .replace("&", "&amp;")
    .replace("<", "&lt;")
    .replace(">", "&gt;")
    .replace("\"", "\\\"")
    .replace("'", "\\'")

  fun unescapeAndroidXmlText(text: String): String = text
    .replace("&amp;", "&")
    .replace("&lt;", "<")
    .replace("&gt;", ">")
    .replace("\\\"", "\"")
    .replace("\\'", "'")
}
