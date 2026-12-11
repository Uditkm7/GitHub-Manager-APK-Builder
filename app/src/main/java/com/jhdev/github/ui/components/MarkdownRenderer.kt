package com.jhdev.github.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jhdev.github.ui.theme.JetBrainsMonoFamily
import com.jhdev.github.ui.theme.SyncActiveColor

private sealed interface MdBlock {
  data class Heading(val level: Int, val text: String) : MdBlock
  data class Paragraph(val text: String) : MdBlock
  data class CodeBlock(val language: String, val code: String) : MdBlock
  data class BlockQuote(val text: String) : MdBlock
  data class BulletItem(val text: String, val indent: Int = 0) : MdBlock
  data class NumberedItem(val number: String, val text: String) : MdBlock
  data class TaskItem(val checked: Boolean, val text: String) : MdBlock
  data class Table(val headers: List<String>, val rows: List<List<String>>) : MdBlock
  data object Divider : MdBlock
}

@Composable
fun StructuredMarkdownView(
  markdown: String,
  onOpenUrl: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val blocks = remember(markdown) { parseMarkdownBlocks(markdown) }
  val clipboardManager = LocalClipboardManager.current

  SelectionContainer(modifier = modifier.fillMaxWidth()) {
    Column(
      verticalArrangement = Arrangement.spacedBy(10.dp),
      modifier = Modifier.fillMaxWidth(),
    ) {
    blocks.forEach { block ->
      when (block) {
        is MdBlock.Heading -> {
          val (style, topPad) = when (block.level) {
            1 -> MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold) to 6.dp
            2 -> MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold) to 4.dp
            3 -> MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold) to 2.dp
            else -> MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold) to 0.dp
          }
          Column(modifier = Modifier.padding(top = topPad)) {
            InlineMarkdownText(
              raw = block.text,
              style = style.copy(color = MaterialTheme.colorScheme.onSurface),
              onOpenUrl = onOpenUrl,
            )
            if (block.level <= 2) {
              Spacer(modifier = Modifier.height(4.dp))
              HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            }
          }
        }

        is MdBlock.Paragraph -> {
          InlineMarkdownText(
            raw = block.text,
            style = MaterialTheme.typography.bodyMedium.copy(
              color = MaterialTheme.colorScheme.onSurface,
              lineHeight = 22.sp,
            ),
            onOpenUrl = onOpenUrl,
          )
        }

        is MdBlock.CodeBlock -> {
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier
              .fillMaxWidth()
              .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp)),
          ) {
            Column {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                  .fillMaxWidth()
                  .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                  .padding(horizontal = 12.dp, vertical = 4.dp),
              ) {
                Text(
                  text = block.language.ifBlank { "code" }.uppercase(),
                  style = MaterialTheme.typography.labelSmall,
                  fontFamily = JetBrainsMonoFamily,
                  color = MaterialTheme.colorScheme.primary,
                )
                IconButton(
                  onClick = { clipboardManager.setText(AnnotatedString(block.code)) },
                  modifier = Modifier.size(30.dp),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.ContentCopy,
                    contentDescription = "Copy code snippet",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(15.dp),
                  )
                }
              }
              Box(
                modifier = Modifier
                  .fillMaxWidth()
                  .horizontalScroll(rememberScrollState())
                  .padding(12.dp),
              ) {
                Text(
                  text = block.code,
                  fontFamily = JetBrainsMonoFamily,
                  fontSize = 12.5.sp,
                  lineHeight = 19.sp,
                  color = MaterialTheme.colorScheme.onSurface,
                )
              }
            }
          }
        }

        is MdBlock.BlockQuote -> {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(10.dp))
              .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f))
              .padding(vertical = 8.dp, horizontal = 10.dp),
          ) {
            Box(
              modifier = Modifier
                .width(4.dp)
                .height(22.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(MaterialTheme.colorScheme.primary),
            )
            Spacer(modifier = Modifier.width(10.dp))
            InlineMarkdownText(
              raw = block.text,
              style = MaterialTheme.typography.bodyMedium.copy(
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontStyle = FontStyle.Italic,
                lineHeight = 21.sp,
              ),
              onOpenUrl = onOpenUrl,
              modifier = Modifier.weight(1f),
            )
          }
        }

        is MdBlock.BulletItem -> {
          Row(
            verticalAlignment = Alignment.Top,
            modifier = Modifier
              .fillMaxWidth()
              .padding(start = (block.indent * 14).dp),
          ) {
            Text(
              text = "•",
              style = MaterialTheme.typography.bodyMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.primary,
              modifier = Modifier.padding(end = 8.dp, top = 1.dp),
            )
            InlineMarkdownText(
              raw = block.text,
              style = MaterialTheme.typography.bodyMedium.copy(
                color = MaterialTheme.colorScheme.onSurface,
                lineHeight = 21.sp,
              ),
              onOpenUrl = onOpenUrl,
              modifier = Modifier.weight(1f),
            )
          }
        }

        is MdBlock.NumberedItem -> {
          Row(
            verticalAlignment = Alignment.Top,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = "${block.number}.",
              style = MaterialTheme.typography.bodyMedium,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.primary,
              modifier = Modifier.padding(end = 8.dp, top = 1.dp),
            )
            InlineMarkdownText(
              raw = block.text,
              style = MaterialTheme.typography.bodyMedium.copy(
                color = MaterialTheme.colorScheme.onSurface,
                lineHeight = 21.sp,
              ),
              onOpenUrl = onOpenUrl,
              modifier = Modifier.weight(1f),
            )
          }
        }

        is MdBlock.TaskItem -> {
          Row(
            verticalAlignment = Alignment.Top,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Icon(
              imageVector = if (block.checked) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
              contentDescription = if (block.checked) "Completed" else "Pending",
              tint = if (block.checked) SyncActiveColor else MaterialTheme.colorScheme.outline,
              modifier = Modifier
                .padding(top = 2.dp, end = 8.dp)
                .size(18.dp),
            )
            InlineMarkdownText(
              raw = block.text,
              style = MaterialTheme.typography.bodyMedium.copy(
                color = if (block.checked) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                lineHeight = 21.sp,
              ),
              onOpenUrl = onOpenUrl,
              modifier = Modifier.weight(1f),
            )
          }
        }

        is MdBlock.Table -> {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier
              .fillMaxWidth()
              .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp)),
          ) {
            Column(modifier = Modifier.horizontalScroll(rememberScrollState())) {
              Row(
                modifier = Modifier
                  .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f))
                  .padding(vertical = 8.dp, horizontal = 6.dp),
              ) {
                block.headers.forEach { header ->
                  Text(
                    text = stripInlineSyntax(header),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier
                      .width(140.dp)
                      .padding(horizontal = 8.dp),
                  )
                }
              }
              block.rows.forEachIndexed { idx, row ->
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                Row(
                  modifier = Modifier
                    .background(
                      if (idx % 2 == 1) MaterialTheme.colorScheme.surfaceContainerLowest
                      else Color.Transparent
                    )
                    .padding(vertical = 7.dp, horizontal = 6.dp),
                ) {
                  block.headers.indices.forEach { colIdx ->
                    val cell = row.getOrNull(colIdx).orEmpty()
                    Text(
                      text = stripInlineSyntax(cell),
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurface,
                      modifier = Modifier
                        .width(140.dp)
                        .padding(horizontal = 8.dp),
                    )
                  }
                }
              }
            }
          }
        }

        MdBlock.Divider -> {
          HorizontalDivider(
            color = MaterialTheme.colorScheme.outlineVariant,
            modifier = Modifier.padding(vertical = 4.dp),
          )
        }
      }
    }
    }
  }
}

@Composable
private fun InlineMarkdownText(
  raw: String,
  style: TextStyle,
  onOpenUrl: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val primaryColor = MaterialTheme.colorScheme.primary
  val codeBg = MaterialTheme.colorScheme.surfaceContainerHigh
  val codeFg = MaterialTheme.colorScheme.onSurface
  val annotated = remember(raw, primaryColor, codeBg, codeFg, onOpenUrl) {
    buildInlineMarkdownAnnotatedString(raw, primaryColor, codeBg, codeFg, onOpenUrl)
  }

  Text(
    text = annotated,
    style = style,
    modifier = modifier,
  )
}

private fun parseMarkdownBlocks(rawMarkdown: String): List<MdBlock> {
  val sanitized = cleanHtmlTags(rawMarkdown)
  val lines = sanitized.replace("\r\n", "\n").split("\n")
  val blocks = mutableListOf<MdBlock>()
  var i = 0

  while (i < lines.size) {
    val line = lines[i]
    val trimmed = line.trim()

    if (trimmed.isEmpty()) {
      i++
      continue
    }

    // Fenced code block
    if (trimmed.startsWith("```") || trimmed.startsWith("~~~")) {
      val fence = trimmed.take(3)
      val lang = trimmed.drop(3).trim()
      val codeLines = mutableListOf<String>()
      i++
      while (i < lines.size && !lines[i].trim().startsWith(fence)) {
        codeLines.add(lines[i])
        i++
      }
      if (i < lines.size) i++
      blocks.add(MdBlock.CodeBlock(lang, codeLines.joinToString("\n")))
      continue
    }

    // Horizontal rule
    if (trimmed.matches(Regex("^([-*_])\\1{2,}$"))) {
      blocks.add(MdBlock.Divider)
      i++
      continue
    }

    // ATX Headings
    val headingMatch = Regex("^(#{1,6})\\s+(.*)$").find(trimmed)
    if (headingMatch != null) {
      val level = headingMatch.groupValues[1].length.coerceAtMost(4)
      val text = headingMatch.groupValues[2].trim().trimEnd('#').trim()
      blocks.add(MdBlock.Heading(level, text))
      i++
      continue
    }

    // Markdown table (header | pipe + separator |---|)
    if (trimmed.contains("|") && i + 1 < lines.size && isTableSeparator(lines[i + 1])) {
      val headers = splitTableRow(trimmed)
      i += 2
      val rows = mutableListOf<List<String>>()
      while (i < lines.size && lines[i].trim().contains("|") && lines[i].trim().isNotEmpty()) {
        rows.add(splitTableRow(lines[i].trim()))
        i++
      }
      blocks.add(MdBlock.Table(headers, rows))
      continue
    }

    // Blockquote
    if (trimmed.startsWith(">")) {
      val quoteLines = mutableListOf<String>()
      while (i < lines.size && lines[i].trim().startsWith(">")) {
        quoteLines.add(lines[i].trim().removePrefix(">").trimStart())
        i++
      }
      blocks.add(MdBlock.BlockQuote(quoteLines.joinToString(" ")))
      continue
    }

    // Task list item
    val taskMatch = Regex("^[-*+]\\s+\\[([ xX])]\\s+(.*)$").find(trimmed)
    if (taskMatch != null) {
      val checked = taskMatch.groupValues[1].equals("x", ignoreCase = true)
      blocks.add(MdBlock.TaskItem(checked, taskMatch.groupValues[2]))
      i++
      continue
    }

    // Bullet item
    val bulletMatch = Regex("^(\\s*)[-*+]\\s+(.*)$").find(line)
    if (bulletMatch != null) {
      val indent = (bulletMatch.groupValues[1].length / 2).coerceIn(0, 3)
      blocks.add(MdBlock.BulletItem(bulletMatch.groupValues[2], indent))
      i++
      continue
    }

    // Numbered item
    val numMatch = Regex("^\\s*(\\d+)[.)]\\s+(.*)$").find(line)
    if (numMatch != null) {
      blocks.add(MdBlock.NumberedItem(numMatch.groupValues[1], numMatch.groupValues[2]))
      i++
      continue
    }

    // Paragraph (merge consecutive plain text lines)
    val paraLines = mutableListOf<String>()
    while (i < lines.size) {
      val cur = lines[i]
      val curTrim = cur.trim()
      if (curTrim.isEmpty() ||
        curTrim.startsWith("#") ||
        curTrim.startsWith("```") ||
        curTrim.startsWith("~~~") ||
        curTrim.startsWith(">") ||
        curTrim.matches(Regex("^[-*+]\\s+.*")) ||
        curTrim.matches(Regex("^\\d+[.)]\\s+.*")) ||
        curTrim.matches(Regex("^([-*_])\\1{2,}$"))
      ) {
        break
      }
      // Setext underline check (=== or ---)
      if (i + 1 < lines.size && lines[i + 1].trim().matches(Regex("^={3,}$"))) {
        if (paraLines.isNotEmpty()) {
          blocks.add(MdBlock.Paragraph(paraLines.joinToString(" ")))
          paraLines.clear()
        }
        blocks.add(MdBlock.Heading(1, curTrim))
        i += 2
        break
      }
      paraLines.add(curTrim)
      i++
    }
    if (paraLines.isNotEmpty()) {
      blocks.add(MdBlock.Paragraph(paraLines.joinToString(" ")))
    }
  }

  return blocks
}

private fun isTableSeparator(line: String): Boolean {
  val t = line.trim()
  return t.contains("|") && t.replace("|", "").replace("-", "").replace(":", "").isBlank() && t.contains("-")
}

private fun splitTableRow(row: String): List<String> {
  return row.trim().trim('|').split("|").map { it.trim() }
}

private fun cleanHtmlTags(input: String): String {
  var text = input
  // Convert HTML links <a href="url">label</a> -> [label](url)
  text = text.replace(Regex("""<a\s+[^>]*href=["']([^"']+)["'][^>]*>(.*?)</a>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))) { m ->
    val url = m.groupValues[1].trim()
    val label = m.groupValues[2].replace(Regex("<[^>]+>"), "").trim().ifBlank { url }
    "[$label]($url)"
  }
  // Convert <img ... alt="Label" ...> -> badge text
  text = text.replace(Regex("""<img\s+[^>]*alt=["']([^"']+)["'][^>]*/?>""", RegexOption.IGNORE_CASE)) { m ->
    "[${m.groupValues[1]}]"
  }
  text = text.replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
  text = text.replace(Regex("<h[1-3][^>]*>(.*?)</h[1-3]>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))) { m ->
    "\n## ${m.groupValues[1].replace(Regex("<[^>]+>"), "").trim()}\n"
  }
  // Strip remaining common layout tags (<p>, <div>, <align>, </...>, <!-- comments -->)
  text = text.replace(Regex("<!--.*?-->", RegexOption.DOT_MATCHES_ALL), "")
  text = text.replace(Regex("</?(?:p|div|span|center|align|sub|sup|details|summary|table|tr|td|th|thead|tbody|strong|b|em|i|code|img)[^>]*>", RegexOption.IGNORE_CASE), " ")
  return text
}

private fun stripInlineSyntax(input: String): String {
  return input
    .replace(Regex("!\\[([^\\]]*)]\\([^)]*\\)"), "$1")
    .replace(Regex("\\[([^\\]]+)]\\([^)]+\\)"), "$1")
    .replace("**", "")
    .replace("__", "")
    .replace("`", "")
    .replace("~~", "")
    .trim()
}

private fun buildInlineMarkdownAnnotatedString(
  raw: String,
  linkColor: Color,
  codeBg: Color,
  codeFg: Color,
  onOpenUrl: (String) -> Unit,
): AnnotatedString {
  // Handle markdown images ![alt](url) cleanly as [alt]
  val normalized = raw.replace(Regex("!\\[([^\\]]*)]\\(([^)]+)\\)")) { m ->
    val alt = m.groupValues[1].ifBlank { "Image" }
    "[$alt](${m.groupValues[2]})"
  }

  val tokenRegex = Regex(
    """(\[([^\]]+)]\(([^)]+)\)|`([^`]+)`|\*\*([^*]+)\*\*|__([^_]+)__|~~([^~]+)~~|\*([^*\n]+)\*)"""
  )

  return buildAnnotatedString {
    var cursor = 0
    for (match in tokenRegex.findAll(normalized)) {
      if (match.range.first > cursor) {
        append(normalized.substring(cursor, match.range.first))
      }
      when {
        // [label](url)
        match.groupValues[2].isNotEmpty() -> {
          val label = match.groupValues[2]
          val url = match.groupValues[3]
          pushLink(
            LinkAnnotation.Clickable(
              tag = "URL",
              styles = TextLinkStyles(
                style = SpanStyle(
                  color = linkColor,
                  textDecoration = TextDecoration.Underline,
                  fontWeight = FontWeight.Medium,
                ),
              ),
              linkInteractionListener = { onOpenUrl(url) },
            )
          )
          append(label)
          pop()
        }
        // `inline code`
        match.groupValues[4].isNotEmpty() -> {
          pushStyle(SpanStyle(fontFamily = FontFamily.Monospace, background = codeBg, color = codeFg))
          append(" ${match.groupValues[4]} ")
          pop()
        }
        // **bold** or __bold__
        match.groupValues[5].isNotEmpty() || match.groupValues[6].isNotEmpty() -> {
          val boldText = match.groupValues[5].ifEmpty { match.groupValues[6] }
          pushStyle(SpanStyle(fontWeight = FontWeight.Bold))
          append(boldText)
          pop()
        }
        // ~~strikethrough~~
        match.groupValues[7].isNotEmpty() -> {
          pushStyle(SpanStyle(textDecoration = TextDecoration.LineThrough))
          append(match.groupValues[7])
          pop()
        }
        // *italic*
        match.groupValues[8].isNotEmpty() -> {
          pushStyle(SpanStyle(fontStyle = FontStyle.Italic))
          append(match.groupValues[8])
          pop()
        }
      }
      cursor = match.range.last + 1
    }
    if (cursor < normalized.length) {
      append(normalized.substring(cursor))
    }
  }
}
