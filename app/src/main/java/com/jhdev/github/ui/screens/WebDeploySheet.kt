package com.jhdev.github.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Html
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.jhdev.github.data.local.CachedRepoEntity
import com.jhdev.github.ui.components.rememberNotificationPermissionRunner
import com.jhdev.github.ui.state.WebDeployUiState
import com.jhdev.github.ui.theme.JetBrainsMonoFamily
import com.jhdev.github.ui.theme.SyncActiveColor
import com.jhdev.github.util.ErrorDiagnosticEntry
import com.jhdev.github.util.ErrorDiagnosticsBus
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val DEFAULT_HTML_TEMPLATE = """<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <title>My GitHub Pro Site</title>
  <style>
    body {
      font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", sans-serif;
      max-width: 720px;
      margin: 48px auto;
      padding: 0 20px;
      line-height: 1.6;
      color: #0f172a;
      background: #f8fafc;
    }
    .card {
      background: #ffffff;
      border-radius: 16px;
      padding: 28px;
      box-shadow: 0 8px 24px rgba(15, 23, 42, 0.08);
    }
    h1 { color: #0284c7; margin-top: 0; }
  </style>
</head>
<body>
  <div class="card">
    <h1>Hello from GitHub Pages!</h1>
    <p>Deployed directly from Android using GitHub Pro.</p>
  </div>
</body>
</html>"""

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WebDeployDialog(
  repos: List<CachedRepoEntity>,
  defaultRepo: CachedRepoEntity? = null,
  initialHtmlMode: Boolean = false,
  initialHtmlFileName: String = "index.html",
  initialHtmlContent: String = DEFAULT_HTML_TEMPLATE,
  initialWebsiteZipUri: Uri? = null,
  canWrite: Boolean,
  webDeployState: WebDeployUiState,
  onCheckPages: (owner: String, repo: String) -> Unit,
  onDeployExistingRepo: (owner: String, repo: String, branch: String, path: String) -> Unit,
  onMakePublicAndDeploy: (owner: String, repo: String, branch: String, path: String) -> Unit = { _, _, _, _ -> },
  onDeployWebsiteZip: (zipUri: Uri, repoName: String, description: String, branch: String) -> Unit,
  onDeployHtml: (existingOwner: String?, existingRepo: String?, newRepoName: String, branch: String, fileName: String, htmlContent: String) -> Unit,
  onPickHtmlUri: (uri: Uri, onLoaded: (String) -> Unit) -> Unit,
  onDisablePages: (owner: String, repo: String) -> Unit,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val clipboard = LocalClipboardManager.current
  val scope = rememberCoroutineScope()
  val requestNotifThen = rememberNotificationPermissionRunner()
  val publicRepos = remember(repos) { repos.filter { !it.isPrivate && it.canAdmin } }
  val allWritableRepos = remember(repos) { repos.filter { it.canAdmin } }
  val pickerRepos = if (publicRepos.isNotEmpty()) publicRepos else allWritableRepos

  val pagerState = rememberPagerState(initialPage = if (initialHtmlMode && initialWebsiteZipUri == null) 1 else 0) { 2 }
  val deployTab = pagerState.currentPage
  var isPullRefreshing by remember { mutableStateOf(false) }

  LaunchedEffect(isPullRefreshing, webDeployState.isCheckingPages, webDeployState.isDeploying) {
    if (isPullRefreshing && !webDeployState.isCheckingPages && !webDeployState.isDeploying) {
      delay(250)
      isPullRefreshing = false
    }
  }
  var selectedRepo by remember(defaultRepo?.fullName) {
    mutableStateOf(defaultRepo ?: pickerRepos.firstOrNull())
  }
  LaunchedEffect(pickerRepos) {
    if (selectedRepo == null && pickerRepos.isNotEmpty()) {
      selectedRepo = defaultRepo ?: pickerRepos.firstOrNull()
    }
  }
  var showRepoDropdown by remember { mutableStateOf(false) }

  // Full website sub-mode: 0 = existing repo, 1 = upload ZIP
  var websiteSourceMode by remember(initialWebsiteZipUri) {
    mutableIntStateOf(if (initialWebsiteZipUri != null) 1 else 0)
  }
  var pagesBranch by remember(selectedRepo?.fullName) { mutableStateOf(selectedRepo?.defaultBranch?.ifBlank { "main" } ?: "main") }
  var pagesPath by remember { mutableStateOf("/") }

  var zipUri by remember(initialWebsiteZipUri) { mutableStateOf(initialWebsiteZipUri) }
  var zipRepoName by remember { mutableStateOf(if (initialWebsiteZipUri != null) "my-web-site" else "") }
  var zipDesc by remember { mutableStateOf("Static website hosted on GitHub Pages") }

  // HTML deploy fields
  var htmlCreateNewRepo by remember(defaultRepo?.fullName) { mutableStateOf(defaultRepo == null && pickerRepos.isEmpty()) }
  var htmlNewRepoName by remember { mutableStateOf("my-html-site") }
  var htmlFileName by remember(initialHtmlFileName) { mutableStateOf(initialHtmlFileName) }
  var htmlContent by remember(initialHtmlContent) { mutableStateOf(initialHtmlContent.ifBlank { DEFAULT_HTML_TEMPLATE }) }

  LaunchedEffect(selectedRepo?.fullName, websiteSourceMode, deployTab) {
    val repo = selectedRepo ?: return@LaunchedEffect
    val isTargetingExisting = (deployTab == 0 && websiteSourceMode == 0) || (deployTab == 1 && !htmlCreateNewRepo)
    if (isTargetingExisting && !webDeployState.isDeploying && webDeployState.deployedUrl == null) {
      onCheckPages(repo.ownerLogin, repo.name)
    }
  }

  LaunchedEffect(webDeployState.errorMessage) {
    val err = webDeployState.errorMessage
    if (!err.isNullOrBlank()) {
      ErrorDiagnosticsBus.record(
        source = "Web / HTML Deploy",
        summary = err,
        details = err,
        repoFullName = selectedRepo?.fullName,
      )
    }
  }

  val zipPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument(),
  ) { uri ->
    if (uri != null) zipUri = uri
  }

  val htmlFilePickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument(),
  ) { uri ->
    if (uri != null) {
      onPickHtmlUri(uri) { text ->
        htmlContent = text
      }
    }
  }

  BackHandler { onDismiss() }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
  ) {
    Scaffold(
      modifier = Modifier
        .fillMaxSize()
        .windowInsetsPadding(WindowInsets.safeDrawing)
        .imePadding(),
      topBar = {
        TopAppBar(
          navigationIcon = {
            IconButton(onClick = onDismiss, modifier = Modifier.testTag("close_web_deploy_button")) {
              Icon(Icons.Rounded.Close, contentDescription = "Close Web Deploy")
            }
          },
          title = {
            Column {
              Text("Web & HTML Deployer", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
              Text(
                text = "Publish live websites & get your GitHub Pages URL",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          },
        )
      },
    ) { innerPadding ->
      PullToRefreshBox(
        isRefreshing = isPullRefreshing,
        onRefresh = {
          val target = selectedRepo
          if (target != null) {
            isPullRefreshing = true
            onCheckPages(target.ownerLogin, target.name)
          }
        },
        modifier = Modifier
          .fillMaxSize()
          .padding(innerPadding),
      ) {
        Column(
          verticalArrangement = Arrangement.spacedBy(12.dp),
          modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        ) {
        if (webDeployState.isDeploying || webDeployState.isCheckingPages) {
          LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        val bannerMsg = webDeployState.errorMessage ?: webDeployState.statusMessage
        if (!bannerMsg.isNullOrBlank()) {
          val isErr = webDeployState.errorMessage != null
          var copiedBannerErr by remember(bannerMsg) { mutableStateOf(false) }
          Surface(
            shape = RoundedCornerShape(16.dp),
            color = if (isErr) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier.padding(12.dp),
            ) {
              Text(
                text = bannerMsg,
                style = MaterialTheme.typography.bodySmall,
                color = if (isErr) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.weight(1f),
              )
              if (isErr) {
                TextButton(
                  onClick = {
                    val report = ErrorDiagnosticsBus.formatReport(
                      ErrorDiagnosticEntry(
                        source = "Web / HTML Deploy",
                        summary = bannerMsg,
                        details = bannerMsg,
                        repoFullName = selectedRepo?.fullName,
                      ),
                    )
                    clipboard.setText(AnnotatedString(report))
                    copiedBannerErr = true
                  },
                  contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                  modifier = Modifier.testTag("copy_web_deploy_error_button"),
                ) {
                  Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                  Spacer(modifier = Modifier.width(4.dp))
                  Text(if (copiedBannerErr) "Copied" else "Copy", style = MaterialTheme.typography.labelSmall)
                }
              }
            }
          }
        }

        webDeployState.deployedUrl?.let { liveUrl ->
          Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
            modifier = Modifier
              .fillMaxWidth()
              .border(1.5.dp, SyncActiveColor.copy(alpha = 0.7f), RoundedCornerShape(22.dp))
              .testTag("deployed_live_url_card"),
          ) {
            Column(
              verticalArrangement = Arrangement.spacedBy(10.dp),
              modifier = Modifier.padding(16.dp),
            ) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Language, contentDescription = null, tint = SyncActiveColor, modifier = Modifier.size(22.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                  text = "Live Website URL (${webDeployState.activePages?.status ?: "active"})",
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
              }
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth(),
              ) {
                SelectionContainer {
                  Text(
                    text = liveUrl,
                    style = MaterialTheme.typography.bodyMedium,
                    fontFamily = JetBrainsMonoFamily,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(12.dp),
                  )
                }
              }
              Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
              ) {
                FilledTonalButton(
                  onClick = { clipboard.setText(AnnotatedString(liveUrl)) },
                  shape = RoundedCornerShape(50),
                  contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                  modifier = Modifier.weight(1f),
                ) {
                  Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                  Spacer(modifier = Modifier.width(4.dp))
                  Text("Copy", style = MaterialTheme.typography.labelMedium)
                }
                Button(
                  onClick = {
                    runCatching {
                      context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(liveUrl)))
                    }
                  },
                  shape = RoundedCornerShape(50),
                  contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                  modifier = Modifier.weight(1f),
                ) {
                  Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp))
                  Spacer(modifier = Modifier.width(4.dp))
                  Text("Open", style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(
                  onClick = {
                    val share = Intent(Intent.ACTION_SEND).apply {
                      type = "text/plain"
                      putExtra(Intent.EXTRA_TEXT, liveUrl)
                    }
                    context.startActivity(Intent.createChooser(share, "Share Website URL"))
                  },
                  shape = RoundedCornerShape(50),
                  contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                  modifier = Modifier.weight(1f),
                ) {
                  Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(15.dp))
                  Spacer(modifier = Modifier.width(4.dp))
                  Text("Share", style = MaterialTheme.typography.labelMedium)
                }
              }

              selectedRepo?.let { target ->
                Row(
                  horizontalArrangement = Arrangement.SpaceBetween,
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  TextButton(onClick = { onCheckPages(target.ownerLogin, target.name) }) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Refresh Status")
                  }
                  if (canWrite) {
                    TextButton(
                      onClick = { onDisablePages(target.ownerLogin, target.name) },
                      colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    ) {
                      Text("Unpublish")
                    }
                  }
                }
              }
            }
          }
        }

        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          FilterChip(
            selected = deployTab == 0,
            onClick = { scope.launch { pagerState.animateScrollToPage(0) } },
            shape = RoundedCornerShape(50),
            leadingIcon = { Icon(Icons.Rounded.Public, contentDescription = null, modifier = Modifier.size(16.dp)) },
            label = { Text("Full Website") },
            modifier = Modifier
              .weight(1f)
              .testTag("deploy_mode_full_web"),
          )
          FilterChip(
            selected = deployTab == 1,
            onClick = { scope.launch { pagerState.animateScrollToPage(1) } },
            shape = RoundedCornerShape(50),
            leadingIcon = { Icon(Icons.Rounded.Html, contentDescription = null, modifier = Modifier.size(16.dp)) },
            label = { Text("Deploy HTML") },
            modifier = Modifier
              .weight(1f)
              .testTag("deploy_mode_html"),
          )
        }

        if (!canWrite) {
          Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.errorContainer,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = "Sign in with a GitHub Token to deploy websites or publish HTML pages.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onErrorContainer,
              modifier = Modifier.padding(14.dp),
            )
          }
        } else {
          HorizontalPager(
            state = pagerState,
            verticalAlignment = Alignment.Top,
            modifier = Modifier
              .fillMaxWidth()
              .animateContentSize()
              .testTag("web_deploy_pager"),
          ) { pageIdx ->
            Column(
              verticalArrangement = Arrangement.spacedBy(12.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              if (pageIdx == 0) {
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
              selected = websiteSourceMode == 0,
              onClick = { websiteSourceMode = 0 },
              shape = RoundedCornerShape(50),
              label = { Text("Existing Repo") },
            )
            FilterChip(
              selected = websiteSourceMode == 1,
              onClick = { websiteSourceMode = 1 },
              shape = RoundedCornerShape(50),
              label = { Text("Upload Website ZIP") },
            )
          }

          if (websiteSourceMode == 0) {
            Surface(
              shape = RoundedCornerShape(20.dp),
              color = MaterialTheme.colorScheme.surfaceContainerLowest,
              modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp)),
            ) {
              Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(16.dp),
              ) {
                Text("Publish Repository via GitHub Pages", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                  text = "Note: GitHub Free accounts require the repository to be Public for GitHub Pages.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Box {
                  Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                      .fillMaxWidth()
                      .clip(RoundedCornerShape(14.dp))
                      .clickable(enabled = pickerRepos.isNotEmpty()) { showRepoDropdown = true }
                      .padding(14.dp),
                  ) {
                    Text(
                      text = selectedRepo?.fullName ?: "No repository available",
                      fontFamily = JetBrainsMonoFamily,
                      style = MaterialTheme.typography.bodyMedium,
                    )
                  }
                  DropdownMenu(
                    expanded = showRepoDropdown,
                    onDismissRequest = { showRepoDropdown = false },
                  ) {
                    pickerRepos.forEach { r ->
                      DropdownMenuItem(
                        text = { Text("${r.fullName}${if (r.isPrivate) " (Private)" else ""}", fontFamily = JetBrainsMonoFamily) },
                        onClick = {
                          selectedRepo = r
                          pagesBranch = r.defaultBranch.ifBlank { "main" }
                          showRepoDropdown = false
                        },
                      )
                    }
                  }
                }

                OutlinedTextField(
                  value = pagesBranch,
                  onValueChange = { pagesBranch = it },
                  label = { Text("Source Branch") },
                  singleLine = true,
                  modifier = Modifier.fillMaxWidth(),
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  FilterChip(
                    selected = pagesPath == "/",
                    onClick = { pagesPath = "/" },
                    label = { Text("/ (root)") },
                  )
                  FilterChip(
                    selected = pagesPath == "/docs",
                    onClick = { pagesPath = "/docs" },
                    label = { Text("/docs") },
                  )
                }

                Button(
                  onClick = {
                    val target = selectedRepo ?: return@Button
                    requestNotifThen {
                      onDeployExistingRepo(target.ownerLogin, target.name, pagesBranch.ifBlank { "main" }, pagesPath)
                    }
                  },
                  enabled = selectedRepo != null && !webDeployState.isDeploying,
                  modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("deploy_existing_repo_pages_button"),
                ) {
                  Icon(Icons.Rounded.RocketLaunch, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(modifier = Modifier.width(8.dp))
                  Text("Deploy Website & Get URL")
                }

                val currentTarget = selectedRepo
                if (currentTarget != null && currentTarget.isPrivate) {
                  FilledTonalButton(
                    onClick = {
                      requestNotifThen {
                        onMakePublicAndDeploy(
                          currentTarget.ownerLogin,
                          currentTarget.name,
                          pagesBranch.ifBlank { "main" },
                          pagesPath,
                        )
                      }
                    },
                    enabled = !webDeployState.isDeploying,
                    modifier = Modifier
                      .fillMaxWidth()
                      .height(46.dp)
                      .testTag("make_public_and_deploy_button"),
                  ) {
                    Text("Make '${currentTarget.name}' Public & Deploy")
                  }
                }
              }
            }
          } else {
            Surface(
              shape = RoundedCornerShape(20.dp),
              color = MaterialTheme.colorScheme.surfaceContainerLowest,
              modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp)),
            ) {
              Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(16.dp),
              ) {
                Text("Upload Static Website (.zip) & Publish", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                  text = "Select a .zip containing index.html, CSS, JS, and assets. Creates a public repo and activates GitHub Pages.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedButton(
                  onClick = {
                    zipPickerLauncher.launch(
                      arrayOf(
                        "application/zip",
                        "application/x-zip-compressed",
                        "multipart/x-zip",
                        "application/octet-stream",
                      )
                    )
                  },
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Icon(Icons.Rounded.FolderZip, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(modifier = Modifier.width(8.dp))
                  Text(if (zipUri == null) "Select Website .zip Archive" else "Selected ZIP Ready ✓")
                }
                OutlinedTextField(
                  value = zipRepoName,
                  onValueChange = { zipRepoName = it.replace(" ", "-") },
                  label = { Text("Public Website Repo Name") },
                  placeholder = { Text("my-portfolio-site") },
                  singleLine = true,
                  modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                  value = zipDesc,
                  onValueChange = { zipDesc = it },
                  label = { Text("Description") },
                  singleLine = true,
                  modifier = Modifier.fillMaxWidth(),
                )
                Button(
                  onClick = {
                    val uri = zipUri ?: return@Button
                    requestNotifThen {
                      onDeployWebsiteZip(uri, zipRepoName, zipDesc, "main")
                    }
                  },
                  enabled = zipUri != null && zipRepoName.isNotBlank() && !webDeployState.isDeploying,
                  modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("deploy_zip_website_button"),
                ) {
                  Icon(Icons.Rounded.RocketLaunch, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(modifier = Modifier.width(8.dp))
                  Text("Upload ZIP & Get Live URL")
                }
              }
            }
          }
        } else {
          Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            modifier = Modifier
              .fillMaxWidth()
              .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp)),
          ) {
            Column(
              verticalArrangement = Arrangement.spacedBy(10.dp),
              modifier = Modifier.padding(16.dp),
            ) {
              Text("Instant HTML Page Deployer", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                  selected = !htmlCreateNewRepo && pickerRepos.isNotEmpty(),
                  onClick = { if (pickerRepos.isNotEmpty()) htmlCreateNewRepo = false },
                  enabled = pickerRepos.isNotEmpty(),
                  label = { Text("Existing Repo") },
                )
                FilterChip(
                  selected = htmlCreateNewRepo,
                  onClick = { htmlCreateNewRepo = true },
                  label = { Text("New Public Repo") },
                )
              }

              if (!htmlCreateNewRepo && pickerRepos.isNotEmpty()) {
                Box {
                  Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                      .fillMaxWidth()
                      .clip(RoundedCornerShape(14.dp))
                      .clickable { showRepoDropdown = true }
                      .padding(14.dp),
                  ) {
                    Text(
                      text = selectedRepo?.fullName ?: "Select repo",
                      fontFamily = JetBrainsMonoFamily,
                      style = MaterialTheme.typography.bodyMedium,
                    )
                  }
                  DropdownMenu(
                    expanded = showRepoDropdown,
                    onDismissRequest = { showRepoDropdown = false },
                  ) {
                    pickerRepos.forEach { r ->
                      DropdownMenuItem(
                        text = { Text(r.fullName, fontFamily = JetBrainsMonoFamily) },
                        onClick = {
                          selectedRepo = r
                          pagesBranch = r.defaultBranch.ifBlank { "main" }
                          showRepoDropdown = false
                        },
                      )
                    }
                  }
                }
              } else {
                OutlinedTextField(
                  value = htmlNewRepoName,
                  onValueChange = { htmlNewRepoName = it.replace(" ", "-") },
                  label = { Text("New Public Repo Name") },
                  singleLine = true,
                  modifier = Modifier.fillMaxWidth(),
                )
              }

              OutlinedTextField(
                value = htmlFileName,
                onValueChange = { htmlFileName = it },
                label = { Text("HTML Filename") },
                placeholder = { Text("index.html") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
              )

              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                  onClick = { htmlFilePickerLauncher.launch(arrayOf("text/html", "text/plain", "*/*")) },
                  shape = RoundedCornerShape(50),
                  modifier = Modifier.weight(1f),
                ) {
                  Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(modifier = Modifier.width(4.dp))
                  Text("Pick .html File", maxLines = 1)
                }
                FilledTonalButton(
                  onClick = { htmlContent = DEFAULT_HTML_TEMPLATE },
                  shape = RoundedCornerShape(50),
                  modifier = Modifier.weight(1f),
                ) {
                  Icon(Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(modifier = Modifier.width(4.dp))
                  Text("HTML5 Starter", maxLines = 1)
                }
              }

              OutlinedTextField(
                value = htmlContent,
                onValueChange = { htmlContent = it },
                label = { Text("HTML Source Code") },
                textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                minLines = 8,
                maxLines = 14,
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("html_deploy_source_input"),
              )

              Button(
                onClick = {
                  val target = if (htmlCreateNewRepo) null else selectedRepo
                  requestNotifThen {
                    onDeployHtml(
                      target?.ownerLogin,
                      target?.name,
                      htmlNewRepoName,
                      target?.defaultBranch?.ifBlank { "main" } ?: "main",
                      htmlFileName,
                      htmlContent,
                    )
                  }
                },
                enabled = htmlContent.isNotBlank() &&
                  (if (htmlCreateNewRepo) htmlNewRepoName.isNotBlank() else selectedRepo != null) &&
                  !webDeployState.isDeploying,
                modifier = Modifier
                  .fillMaxWidth()
                  .height(48.dp)
                  .testTag("deploy_html_submit_button"),
              ) {
                Icon(Icons.Rounded.RocketLaunch, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Deploy HTML & Get Live URL")
              }
            }
          }
              }
            }
          }
        }
      }
    }
  }
}
}
