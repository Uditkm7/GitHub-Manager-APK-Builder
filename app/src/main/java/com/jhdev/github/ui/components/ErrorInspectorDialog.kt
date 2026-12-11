package com.jhdev.github.ui.components

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.jhdev.github.ui.theme.JetBrainsMonoFamily
import com.jhdev.github.util.ErrorDiagnosticEntry
import com.jhdev.github.util.ErrorDiagnosticsBus
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ErrorInspectorDialog(
  entry: ErrorDiagnosticEntry,
  history: List<ErrorDiagnosticEntry>,
  onSelectEntry: (ErrorDiagnosticEntry) -> Unit,
  onClearHistory: () -> Unit,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val clipboardManager = LocalClipboardManager.current
  val formattedReport = remember(entry) { ErrorDiagnosticsBus.formatReport(entry) }
  var justCopied by remember(entry.id) { mutableStateOf(false) }

  LaunchedEffect(justCopied) {
    if (justCopied) {
      kotlinx.coroutines.delay(2500)
      justCopied = false
    }
  }

  BackHandler(onBack = onDismiss)

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
  ) {
    Scaffold(
      modifier = Modifier
        .fillMaxSize()
        .windowInsetsPadding(WindowInsets.safeDrawing),
      topBar = {
        TopAppBar(
          navigationIcon = {
            IconButton(
              onClick = onDismiss,
              modifier = Modifier.testTag("close_error_inspector_button"),
            ) {
              Icon(Icons.Rounded.Close, contentDescription = "Close Error Inspector")
            }
          },
          title = {
            Column {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Text(
                  text = "Error & Crash Inspector",
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold,
                )
                if (entry.isFatalCrash) {
                  Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.error,
                  ) {
                    Text(
                      text = "CRASH",
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onError,
                      fontWeight = FontWeight.Bold,
                      modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                  }
                }
              }
              Text(
                text = "Copy and paste this report in chat to get an exact fix",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          },
          actions = {
            if (history.isNotEmpty()) {
              TextButton(
                onClick = onClearHistory,
                modifier = Modifier.testTag("clear_error_history_button"),
              ) {
                Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Clear")
              }
            }
          },
        )
      },
      bottomBar = {
        Surface(
          tonalElevation = 3.dp,
          color = MaterialTheme.colorScheme.surfaceContainerLow,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 16.dp, vertical = 12.dp),
          ) {
            Button(
              onClick = {
                clipboardManager.setText(AnnotatedString(formattedReport))
                justCopied = true
              },
              shape = RoundedCornerShape(50),
              colors = ButtonDefaults.buttonColors(
                containerColor = if (justCopied) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                contentColor = if (justCopied) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onError,
              ),
              contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
              modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("copy_full_error_button"),
            ) {
              Icon(
                imageVector = if (justCopied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(if (justCopied) "Copied! Ready to Paste" else "Copy Full Error")
            }

            FilledTonalButton(
              onClick = {
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                  type = "text/plain"
                  putExtra(Intent.EXTRA_SUBJECT, "GitHub Pro Error Report: ${entry.source}")
                  putExtra(Intent.EXTRA_TEXT, formattedReport)
                }
                context.startActivity(Intent.createChooser(shareIntent, "Share Error Report"))
              },
              shape = RoundedCornerShape(50),
              modifier = Modifier
                .height(48.dp)
                .testTag("share_error_report_button"),
            ) {
              Icon(Icons.Rounded.Share, contentDescription = "Share Error Report", modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Share")
            }
          }
        }
      },
    ) { innerPadding ->
      Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
          .fillMaxSize()
          .padding(innerPadding)
          .padding(horizontal = 16.dp, vertical = 12.dp),
      ) {
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
          modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f), RoundedCornerShape(18.dp)),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(14.dp),
          ) {
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.error.copy(alpha = 0.16f),
              modifier = Modifier.size(40.dp),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = Icons.Rounded.BugReport,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.error,
                  modifier = Modifier.size(20.dp),
                )
              }
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = entry.source,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onErrorContainer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              entry.repoFullName?.let { repo ->
                Text(
                  text = repo,
                  style = MaterialTheme.typography.labelSmall,
                  fontFamily = JetBrainsMonoFamily,
                  color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.85f),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              Spacer(modifier = Modifier.height(2.dp))
              ExpandableTextBlock(
                text = entry.summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
                collapsedLines = 2,
              )
            }
          }
        }

        if (history.size > 1) {
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
              text = "Recent Captured Errors (${history.size})",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            ) {
              val fmt = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }
              history.forEach { item ->
                FilterChip(
                  selected = item.id == entry.id,
                  onClick = { onSelectEntry(item) },
                  shape = RoundedCornerShape(50),
                  label = {
                    Text(
                      text = "${item.source.take(18)} • ${fmt.format(Date(item.timestampMs))} (${formatTimeAgo(item.timestampMs)})",
                      style = MaterialTheme.typography.labelSmall,
                      maxLines = 1,
                    )
                  },
                )
              }
            }
          }
        }

        Surface(
          shape = RoundedCornerShape(18.dp),
          color = MaterialTheme.colorScheme.surfaceContainerLowest,
          modifier = Modifier
            .fillMaxWidth()
            .weight(1f)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp)),
        ) {
          Box(
            modifier = Modifier
              .fillMaxSize()
              .verticalScroll(rememberScrollState())
              .horizontalScroll(rememberScrollState())
              .padding(14.dp),
          ) {
            SelectionContainer {
              Text(
                text = formattedReport,
                style = MaterialTheme.typography.bodySmall,
                fontFamily = JetBrainsMonoFamily,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
          }
        }
      }
    }
  }
}
