package com.jhdev.github

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.IntentCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.jhdev.github.data.local.AuthMode
import com.jhdev.github.data.local.CachedRepoEntity
import com.jhdev.github.sync.TransferDestination
import com.jhdev.github.sync.TransferForegroundService
import com.jhdev.github.sync.TransferProgressBus
import com.jhdev.github.ui.components.CreateRepoDialog
import com.jhdev.github.ui.components.ErrorInspectorDialog
import com.jhdev.github.ui.components.FloatingTransferCircleBubble
import com.jhdev.github.ui.components.IncomingZipActionDialog
import com.jhdev.github.ui.components.IncomingZipPayload
import com.jhdev.github.ui.components.OpenRepoByLinkDialog
import com.jhdev.github.ui.components.rememberNotificationPermissionRunner
import com.jhdev.github.ui.screens.AuthScreen
import com.jhdev.github.ui.screens.RepoDetailScreen
import com.jhdev.github.ui.screens.ReposDashboardScreen
import com.jhdev.github.ui.screens.SettingsAndWidgetsScreen
import com.jhdev.github.ui.screens.TransferHubScreen
import com.jhdev.github.ui.screens.WebDeployDialog
import com.jhdev.github.ui.state.AccessCenterUiState
import com.jhdev.github.ui.state.MainUiState
import com.jhdev.github.ui.state.MainViewModel
import com.jhdev.github.ui.state.ReadyApkItem
import com.jhdev.github.ui.theme.RepoPulseTheme
import com.jhdev.github.ui.theme.ThemePreference
import com.jhdev.github.util.ApkInstallOutcome
import com.jhdev.github.util.ApkInstallerHelper
import com.jhdev.github.util.ErrorDiagnosticsBus
import com.jhdev.github.util.GitHubUrlParser
import com.jhdev.github.util.ParsedGitHubRepo
import com.jhdev.github.widget.EXTRA_WIDGET_ACTION
import com.jhdev.github.widget.EXTRA_WIDGET_REPO_NAME
import com.jhdev.github.widget.EXTRA_WIDGET_REPO_OWNER
import com.jhdev.github.widget.WIDGET_ACTION_IMPORT_ZIP
import com.jhdev.github.widget.WIDGET_ACTION_NEW_REPO
import com.jhdev.github.widget.WIDGET_ACTION_OPEN_REPO
import kotlinx.coroutines.launch
import java.io.File

private object AppRoutes {
  const val HOME = "home"
  const val REPO_DETAIL =
    "repo_detail/{owner}/{repo}?tab={tab}&branch={branch}&path={path}&file={file}"

  fun repoDetail(
    owner: String,
    repo: String,
    detailTab: Int = 0,
    branch: String? = null,
    path: String? = null,
    file: String? = null,
  ): String {
    return buildString {
      append("repo_detail/")
      append(Uri.encode(owner))
      append("/")
      append(Uri.encode(repo))
      append("?tab=${detailTab.coerceIn(0, 6)}")
      append("&branch=${Uri.encode(branch.orEmpty())}")
      append("&path=${Uri.encode(path.orEmpty())}")
      append("&file=${Uri.encode(file.orEmpty())}")
    }
  }
}

data class WidgetLaunchDirective(
  val action: String,
  val owner: String? = null,
  val repo: String? = null,
  val nonce: Long = System.nanoTime(),
)

data class TransferNavDirective(
  val destination: TransferDestination,
  val dismissPopup: Boolean,
  val apkFilePath: String? = null,
  val installApkNow: Boolean = false,
  val nonce: Long = System.nanoTime(),
)

data class LinkOpenDirective(
  val parsed: ParsedGitHubRepo,
  val nonce: Long = System.nanoTime(),
)

class MainActivity : ComponentActivity() {
  private val pendingWidgetDirective = mutableStateOf<WidgetLaunchDirective?>(null)
  private val pendingTransferDirective = mutableStateOf<TransferNavDirective?>(null)
  private val pendingLinkDirective = mutableStateOf<LinkOpenDirective?>(null)
  private val pendingIncomingZip = mutableStateOf<IncomingZipPayload?>(null)
  private var pendingPermissionInstallApkFile: File? = null

  private val unknownSourcesLauncher = registerForActivityResult(
    ActivityResultContracts.StartActivityForResult(),
  ) {
    val apkFile = pendingPermissionInstallApkFile
    if (apkFile != null && apkFile.exists() && ApkInstallerHelper.canRequestPackageInstalls(this)) {
      pendingPermissionInstallApkFile = null
      launchApkInstallDirect(apkFile)
    } else if (apkFile != null) {
      Toast.makeText(
        this,
        "Enable 'Allow from this source' in Settings, then tap Install APK.",
        Toast.LENGTH_LONG,
      ).show()
    }
  }

  private fun launchApkInstallDirect(apkFile: File) {
    when (val outcome = ApkInstallerHelper.launchInstallApk(this, apkFile)) {
      is ApkInstallOutcome.Launched -> {
        pendingPermissionInstallApkFile = null
      }
      is ApkInstallOutcome.NeedsUnknownSourcesPermission -> {
        pendingPermissionInstallApkFile = apkFile
        unknownSourcesLauncher.launch(outcome.settingsIntent)
      }
      is ApkInstallOutcome.Failed -> {
        ErrorDiagnosticsBus.record("APK Installer", outcome.reason, outcome.reason)
        Toast.makeText(this, outcome.reason, Toast.LENGTH_LONG).show()
      }
    }
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    ErrorDiagnosticsBus.installGlobalCrashHandler(applicationContext)
    enableEdgeToEdge()
    consumeIncomingIntent(intent)

    setContent {
      val mainViewModel: MainViewModel = viewModel()
      val state by mainViewModel.uiState.collectAsStateWithLifecycle()
      val accessCenterState by mainViewModel.accessCenterState.collectAsStateWithLifecycle()
      val errorHistory by ErrorDiagnosticsBus.entries.collectAsStateWithLifecycle()
      val inspectedError by ErrorDiagnosticsBus.inspectedEntry.collectAsStateWithLifecycle()
      var handledStartupCrash by rememberSaveable { mutableStateOf(false) }

      LaunchedEffect(errorHistory) {
        if (!handledStartupCrash) {
          val crash = errorHistory.firstOrNull { it.isFatalCrash }
          if (crash != null) {
            handledStartupCrash = true
            ErrorDiagnosticsBus.openInspector(crash)
          }
        }
      }

      val isDarkActive = when (state.session.themePreference) {
        ThemePreference.SYSTEM -> isSystemInDarkTheme()
        ThemePreference.LIGHT -> false
        ThemePreference.DARK -> true
      }

      RepoPulseTheme(
        themePreference = state.session.themePreference,
        useDynamicColor = state.session.useDynamicColor,
        seedColorArgb = state.session.themeSeedColorArgb,
      ) {
        RepoPulseAppRoot(
          state = state,
          accessCenterState = accessCenterState,
          isDarkActive = isDarkActive,
          mainViewModel = mainViewModel,
          errorLogsCount = errorHistory.size,
          onOpenErrorLogs = { ErrorDiagnosticsBus.openInspector(errorHistory.firstOrNull()) },
          widgetDirective = pendingWidgetDirective.value,
          onClearWidgetDirective = { pendingWidgetDirective.value = null },
          transferDirective = pendingTransferDirective.value,
          onClearTransferDirective = { pendingTransferDirective.value = null },
          linkDirective = pendingLinkDirective.value,
          onClearLinkDirective = { pendingLinkDirective.value = null },
          incomingZipPayload = pendingIncomingZip.value,
          onClearIncomingZip = { pendingIncomingZip.value = null },
          onInstallReadyApk = ::launchApkInstallDirect,
        )

        inspectedError?.let { activeErr ->
          ErrorInspectorDialog(
            entry = activeErr,
            history = errorHistory,
            onSelectEntry = { ErrorDiagnosticsBus.openInspector(it) },
            onClearHistory = { ErrorDiagnosticsBus.clearHistory() },
            onDismiss = { ErrorDiagnosticsBus.closeInspector() },
          )
        }
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    consumeIncomingIntent(intent)
  }

  private fun consumeIncomingIntent(intent: Intent?) {
    if (intent == null) return

    val widgetAction = intent.getStringExtra(EXTRA_WIDGET_ACTION)
    if (!widgetAction.isNullOrBlank()) {
      val owner = intent.getStringExtra(EXTRA_WIDGET_REPO_OWNER)
      val repo = intent.getStringExtra(EXTRA_WIDGET_REPO_NAME)
      pendingWidgetDirective.value = WidgetLaunchDirective(widgetAction, owner, repo)
      intent.removeExtra(EXTRA_WIDGET_ACTION)
    }

    if (intent.hasExtra(TransferForegroundService.EXTRA_TRANSFER_NAV_TARGET_TAB)) {
      val targetTab = intent.getIntExtra(TransferForegroundService.EXTRA_TRANSFER_NAV_TARGET_TAB, 1)
      val owner = intent.getStringExtra(TransferForegroundService.EXTRA_TRANSFER_NAV_OWNER)
      val repo = intent.getStringExtra(TransferForegroundService.EXTRA_TRANSFER_NAV_REPO)
      val detailTab = intent.getIntExtra(TransferForegroundService.EXTRA_TRANSFER_NAV_DETAIL_TAB, 0)
      val dismissPopup = intent.getBooleanExtra(TransferForegroundService.EXTRA_TRANSFER_NAV_DISMISS_POPUP, false)
      val apkFilePath = intent.getStringExtra(TransferForegroundService.EXTRA_APK_FILE_PATH)
      val installApkNow = intent.getBooleanExtra(TransferForegroundService.EXTRA_INSTALL_APK_NOW, false)
      val notifId = intent.getIntExtra(
        TransferForegroundService.EXTRA_TRANSFER_NOTIF_ID,
        TransferForegroundService.NOTIFICATION_ID_COMPLETE,
      )

      if (dismissPopup) {
        NotificationManagerCompat.from(this).cancel(notifId)
        NotificationManagerCompat.from(this).cancel(TransferForegroundService.NOTIFICATION_ID_COMPLETE)
        TransferProgressBus.dismiss()
      }

      var launchedDirectly = false
      if (installApkNow && !apkFilePath.isNullOrBlank()) {
        val apkFile = File(apkFilePath)
        if (apkFile.exists()) {
          launchApkInstallDirect(apkFile)
          launchedDirectly = true
        }
      }

      pendingTransferDirective.value = TransferNavDirective(
        destination = TransferDestination(
          targetTab = targetTab,
          owner = owner,
          repo = repo,
          detailTab = detailTab,
        ),
        dismissPopup = dismissPopup,
        apkFilePath = apkFilePath,
        installApkNow = installApkNow && !launchedDirectly,
      )

      intent.removeExtra(TransferForegroundService.EXTRA_TRANSFER_NAV_TARGET_TAB)
      intent.removeExtra(TransferForegroundService.EXTRA_TRANSFER_NAV_OWNER)
      intent.removeExtra(TransferForegroundService.EXTRA_TRANSFER_NAV_REPO)
      intent.removeExtra(TransferForegroundService.EXTRA_TRANSFER_NAV_DETAIL_TAB)
      intent.removeExtra(TransferForegroundService.EXTRA_TRANSFER_NAV_DISMISS_POPUP)
      intent.removeExtra(TransferForegroundService.EXTRA_TRANSFER_NOTIF_ID)
      intent.removeExtra(TransferForegroundService.EXTRA_APK_FILE_PATH)
      intent.removeExtra(TransferForegroundService.EXTRA_INSTALL_APK_NOW)
      return
    }

    val incomingZipUri: Uri? = when (intent.action) {
      Intent.ACTION_VIEW -> {
        val data = intent.data
        val scheme = data?.scheme?.lowercase().orEmpty()
        val mime = intent.type?.lowercase().orEmpty()
        val name = if (data != null && (scheme == "content" || scheme == "file")) queryDisplayName(data) else ""
        if (data != null && (scheme == "content" || scheme == "file") &&
          (mime.contains("zip") || name.endsWith(".zip", ignoreCase = true))
        ) {
          data
        } else {
          null
        }
      }
      Intent.ACTION_SEND -> {
        val stream = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
        val mime = intent.type?.lowercase().orEmpty()
        val name = if (stream != null) queryDisplayName(stream) else ""
        if (stream != null && (mime.contains("zip") || mime.contains("octet-stream") || name.endsWith(".zip", ignoreCase = true))) {
          stream
        } else {
          null
        }
      }
      else -> null
    }

    if (incomingZipUri != null) {
      copyIncomingZipToCache(incomingZipUri)?.let { payload ->
        pendingIncomingZip.value = payload
      }
      intent.action = null
      intent.data = null
      intent.removeExtra(Intent.EXTRA_STREAM)
      return
    }

    val sharedOrViewedUrl = when (intent.action) {
      Intent.ACTION_VIEW -> intent.dataString
      Intent.ACTION_SEND -> intent.getStringExtra(Intent.EXTRA_TEXT)
      else -> null
    }
    val parsed = GitHubUrlParser.extractFirstUrlOrRepoFromText(sharedOrViewedUrl)
    if (parsed != null) {
      pendingLinkDirective.value = LinkOpenDirective(parsed)
      intent.action = null
      intent.data = null
      intent.removeExtra(Intent.EXTRA_TEXT)
    }
  }

  private fun queryDisplayName(uri: Uri): String {
    if (uri.scheme == "file") {
      return File(uri.path.orEmpty()).name.ifBlank { "archive.zip" }
    }
    runCatching {
      contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
          val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
          if (idx >= 0) {
            val raw = cursor.getString(idx)
            if (!raw.isNullOrBlank()) return raw
          }
        }
      }
    }
    return uri.lastPathSegment?.substringAfterLast('/')?.ifBlank { null } ?: "archive.zip"
  }

  private fun copyIncomingZipToCache(uri: Uri): IncomingZipPayload? {
    return runCatching {
      val rawName = queryDisplayName(uri)
      val safeName = rawName.replace(Regex("[^A-Za-z0-9._-]"), "_").let {
        if (it.endsWith(".zip", ignoreCase = true)) it else "$it.zip"
      }
      val cacheDir = File(cacheDir, "incoming_zips").apply {
        mkdirs()
        listFiles()?.sortedByDescending { it.lastModified() }?.drop(8)?.forEach { it.delete() }
      }
      val destFile = File(cacheDir, "${System.currentTimeMillis()}_$safeName")
      contentResolver.openInputStream(uri)?.use { input ->
        destFile.outputStream().use { output ->
          input.copyTo(output)
        }
      } ?: error("Cannot read shared ZIP file")
      IncomingZipPayload(
        uri = Uri.fromFile(destFile),
        displayName = rawName,
        sizeBytes = destFile.length(),
      )
    }.onFailure { err ->
      ErrorDiagnosticsBus.record(
        source = "Incoming ZIP",
        summary = err.message ?: "Failed to read shared ZIP file",
        details = err.stackTraceToString(),
      )
    }.getOrNull()
  }
}

@Composable
private fun RepoPulseAppRoot(
  state: MainUiState,
  accessCenterState: AccessCenterUiState,
  isDarkActive: Boolean,
  mainViewModel: MainViewModel,
  errorLogsCount: Int,
  onOpenErrorLogs: () -> Unit,
  widgetDirective: WidgetLaunchDirective?,
  onClearWidgetDirective: () -> Unit,
  transferDirective: TransferNavDirective?,
  onClearTransferDirective: () -> Unit,
  linkDirective: LinkOpenDirective?,
  onClearLinkDirective: () -> Unit,
  incomingZipPayload: IncomingZipPayload?,
  onClearIncomingZip: () -> Unit,
  onInstallReadyApk: (File) -> Unit,
) {
  if (state.isHydratingSession) {
    Box(
      contentAlignment = Alignment.Center,
      modifier = Modifier
        .fillMaxSize()
        .background(MaterialTheme.colorScheme.background),
    ) {
      CircularProgressIndicator()
    }
    return
  }

  var passedStartupGate by rememberSaveable { mutableStateOf(false) }
  var showOpenRepoLinkDialog by remember { mutableStateOf(false) }
  var guestLinkRepoTarget by remember { mutableStateOf<ParsedGitHubRepo?>(null) }
  var waitingSignInForZip by rememberSaveable { mutableStateOf(false) }
  var pendingLinkZipDownload by remember { mutableStateOf<ParsedGitHubRepo?>(null) }
  var showWebDeployDialog by remember { mutableStateOf(false) }
  var webDeployDefaultRepo by remember { mutableStateOf<CachedRepoEntity?>(null) }
  var webDeployInitialHtmlMode by remember { mutableStateOf(false) }
  var webDeployHtmlFileName by remember { mutableStateOf("index.html") }
  var webDeployHtmlContent by remember { mutableStateOf("") }
  var webDeployWebsiteZipUri by remember { mutableStateOf<Uri?>(null) }
  val requestNotifThen = rememberNotificationPermissionRunner()
  val canWrite = state.session.authMode == AuthMode.TOKEN

  fun openWebDeploy(
    repo: CachedRepoEntity? = null,
    htmlMode: Boolean = false,
    fileName: String = "index.html",
    content: String = "",
    websiteZipUri: Uri? = null,
  ) {
    mainViewModel.clearWebDeployState()
    webDeployDefaultRepo = repo
    webDeployInitialHtmlMode = htmlMode
    webDeployHtmlFileName = fileName
    webDeployHtmlContent = content
    webDeployWebsiteZipUri = websiteZipUri
    showWebDeployDialog = true
  }

  val linkZipExportLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.CreateDocument("application/zip"),
  ) { uri ->
    val target = pendingLinkZipDownload
    pendingLinkZipDownload = null
    if (uri != null && target != null) {
      mainViewModel.exportRepoZipToUri(
        owner = target.owner,
        repo = target.repo,
        branch = target.branch ?: "HEAD",
        uri = uri,
      )
    }
  }

  LaunchedEffect(state.session.authMode) {
    if (state.session.authMode == AuthMode.TOKEN) {
      waitingSignInForZip = false
    }
  }

  val showAuthScreen = state.session.authMode == AuthMode.NONE ||
    state.isAddingAccount ||
    (!state.session.directHomeOnLaunch && !passedStartupGate)

  LaunchedEffect(linkDirective, showAuthScreen) {
    val directive = linkDirective ?: return@LaunchedEffect
    if (showAuthScreen && state.session.authMode == AuthMode.NONE) {
      guestLinkRepoTarget = directive.parsed
      onClearLinkDirective()
    } else if (showAuthScreen && state.session.authMode != AuthMode.NONE) {
      passedStartupGate = true
    }
  }

  LaunchedEffect(transferDirective, showAuthScreen) {
    if (transferDirective != null && showAuthScreen && state.session.authMode != AuthMode.NONE) {
      passedStartupGate = true
    }
  }

  if (showAuthScreen) {
    val activeGuestTarget = guestLinkRepoTarget
    if (activeGuestTarget != null) {
      RepoDetailScreen(
        owner = activeGuestTarget.owner,
        repoName = activeGuestTarget.repo,
        canWrite = state.session.authMode == AuthMode.TOKEN,
        isPinnedToWidget = activeGuestTarget.fullName in state.session.pinnedRepos,
        directDeleteEnabled = state.session.directDeleteEnabled,
        initialDetailTab = activeGuestTarget.detailTab,
        initialBranch = activeGuestTarget.branch,
        initialPath = activeGuestTarget.folderPath,
        initialFilePath = activeGuestTarget.filePath,
        onTogglePinWidget = { mainViewModel.togglePinForWidget(it) },
        onNavigateBack = { guestLinkRepoTarget = null },
      )
    } else {
      val hasSavedAccount = state.session.authMode != AuthMode.NONE
      AuthScreen(
        isLoading = state.isLoading,
        isAddingAnotherAccount = hasSavedAccount,
        activeAccountHandle = if (!state.isAddingAccount && hasSavedAccount) state.session.userLogin else null,
        oauthPrompt = state.oauthPrompt,
        errorMessage = state.errorMessage,
        onSignInWithToken = {
          passedStartupGate = true
          mainViewModel.signInWithToken(it)
        },
        onStartOAuthDevice = { mainViewModel.startOAuthDeviceFlow(it) },
        onCancelOAuthDevice = { mainViewModel.cancelOAuthDeviceFlow() },
        onExplorePublicUser = {
          passedStartupGate = true
          mainViewModel.signInPublicExplorer(it)
        },
        onOpenRepoByLink = { showOpenRepoLinkDialog = true },
        onCancelAddAccount = {
          if (state.isAddingAccount) {
            mainViewModel.cancelAddAccount()
          } else {
            passedStartupGate = true
          }
        },
        savedTokenAccounts = state.session.savedAccounts,
        onUpdateAccountToken = { accountKey, newToken, onDone ->
          mainViewModel.updateAccountToken(accountKey, newToken, onDone)
        },
      )
    }

    if (showOpenRepoLinkDialog) {
      OpenRepoByLinkDialog(
        onOpenParsedRepo = { parsed -> guestLinkRepoTarget = parsed },
        onDownloadZip = { parsed ->
          pendingLinkZipDownload = parsed
          requestNotifThen {
            linkZipExportLauncher.launch("${parsed.repo}_${parsed.branch ?: "HEAD"}.zip")
          }
        },
        onDismiss = { showOpenRepoLinkDialog = false },
      )
    }

    if (incomingZipPayload != null && !waitingSignInForZip) {
      IncomingZipActionDialog(
        payload = incomingZipPayload,
        repos = state.repos,
        canWrite = canWrite,
        onRequireSignIn = { waitingSignInForZip = true },
        onCreateNewRepoFromZip = { uri, name, desc, priv, msg ->
          passedStartupGate = true
          onClearIncomingZip()
          requestNotifThen {
            mainViewModel.importZipToNewRepository(uri, name, desc, priv, msg)
          }
        },
        onMergeZipIntoExistingRepo = { uri, owner, repo, branch, msg ->
          passedStartupGate = true
          onClearIncomingZip()
          requestNotifThen {
            mainViewModel.importZipIntoExistingRepo(uri, owner, repo, branch, msg)
          }
        },
        onDeployZipAsWebsite = { uri ->
          passedStartupGate = true
          onClearIncomingZip()
          openWebDeploy(websiteZipUri = uri)
        },
        onDismiss = onClearIncomingZip,
      )
    }
    return
  }

  val navController = rememberNavController()
  val navBackStackEntry by navController.currentBackStackEntryAsState()
  val currentRoute = navBackStackEntry?.destination?.route
  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()

  var selectedHomeTab by rememberSaveable { mutableIntStateOf(0) }
  var showWidgetNewRepoDialog by remember { mutableStateOf(false) }

  BackHandler(enabled = currentRoute == AppRoutes.HOME && selectedHomeTab != 0) {
    selectedHomeTab = 0
  }

  fun openParsedRepo(target: ParsedGitHubRepo) {
    navController.navigate(
      AppRoutes.repoDetail(
        owner = target.owner,
        repo = target.repo,
        detailTab = target.detailTab,
        branch = target.branch,
        path = target.folderPath,
        file = target.filePath,
      ),
    ) {
      launchSingleTop = true
    }
  }

  fun navigateToTransferDestination(dest: TransferDestination) {
    selectedHomeTab = dest.targetTab.coerceIn(0, 2)
    navController.popBackStack(AppRoutes.HOME, inclusive = false)
    val owner = dest.owner
    val repo = dest.repo
    if (!owner.isNullOrBlank() && !repo.isNullOrBlank()) {
      navController.navigate(AppRoutes.repoDetail(owner, repo, dest.detailTab)) {
        launchSingleTop = true
      }
    }
  }

  LaunchedEffect(state.activeTransfer) {
    val transfer = state.activeTransfer
    if (transfer != null && !transfer.isRunning && transfer.isSuccess == false) {
      ErrorDiagnosticsBus.record(
        source = "Transfer (${transfer.title})",
        summary = transfer.stageDetail,
        details = "${transfer.title}\n${transfer.stageDetail}",
      )
    }
  }

  LaunchedEffect(state.statusMessage, state.errorMessage) {
    val err = state.errorMessage
    val status = state.statusMessage
    if (!err.isNullOrBlank()) {
      val entry = ErrorDiagnosticsBus.record(
        source = "GitHub Pro",
        summary = err,
        details = err,
      )
      mainViewModel.clearMessages()
      val result = snackbarHostState.showSnackbar(
        message = err,
        actionLabel = "Copy Error",
        withDismissAction = true,
        duration = SnackbarDuration.Long,
      )
      if (result == SnackbarResult.ActionPerformed) {
        ErrorDiagnosticsBus.openInspector(entry)
      }
    } else if (!status.isNullOrBlank()) {
      mainViewModel.clearMessages()
      snackbarHostState.showSnackbar(status)
    }
  }

  LaunchedEffect(widgetDirective) {
    val directive = widgetDirective ?: return@LaunchedEffect
    when (directive.action) {
      WIDGET_ACTION_NEW_REPO -> {
        selectedHomeTab = 0
        navController.popBackStack(AppRoutes.HOME, inclusive = false)
        showWidgetNewRepoDialog = true
      }
      WIDGET_ACTION_IMPORT_ZIP -> {
        selectedHomeTab = 1
        navController.popBackStack(AppRoutes.HOME, inclusive = false)
      }
      WIDGET_ACTION_OPEN_REPO -> {
        val owner = directive.owner
        val repo = directive.repo
        if (!owner.isNullOrBlank() && !repo.isNullOrBlank()) {
          navController.navigate(AppRoutes.repoDetail(owner, repo)) {
            launchSingleTop = true
          }
        }
      }
    }
    onClearWidgetDirective()
  }

  var pendingApkInstallDirective by remember { mutableStateOf<TransferNavDirective?>(null) }

  LaunchedEffect(transferDirective) {
    val directive = transferDirective ?: return@LaunchedEffect
    if (!directive.apkFilePath.isNullOrBlank()) {
      pendingApkInstallDirective = directive
    }
    navigateToTransferDestination(directive.destination)
    onClearTransferDirective()
  }

  LaunchedEffect(linkDirective) {
    val directive = linkDirective ?: return@LaunchedEffect
    openParsedRepo(directive.parsed)
    onClearLinkDirective()
  }

  val navItems = listOf(
    Triple("Projects", Icons.Rounded.FolderCopy, Icons.Outlined.FolderCopy),
    Triple("Transfer", Icons.Rounded.SwapHoriz, Icons.Outlined.SwapHoriz),
    Triple("Widgets", Icons.Rounded.Settings, Icons.Outlined.Settings),
  )

  val showMainNav = currentRoute == AppRoutes.HOME

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useNavRail = maxWidth >= 600.dp

    Scaffold(
      snackbarHost = { SnackbarHost(snackbarHostState) },
      contentWindowInsets = WindowInsets(0, 0, 0, 0),
      bottomBar = {
        if (showMainNav && !useNavRail) {
          NavigationBar(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            tonalElevation = 0.dp,
          ) {
            navItems.forEachIndexed { index, (label, filledIcon, outlinedIcon) ->
              NavigationBarItem(
                selected = selectedHomeTab == index,
                onClick = { selectedHomeTab = index },
                colors = NavigationBarItemDefaults.colors(
                  indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                  selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                  selectedTextColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
                icon = {
                  Icon(
                    imageVector = if (selectedHomeTab == index) filledIcon else outlinedIcon,
                    contentDescription = label,
                  )
                },
                label = { Text(label) },
                modifier = Modifier.testTag("nav_tab_${label.lowercase()}"),
              )
            }
          }
        }
      },
    ) { innerPadding ->
      Row(
        modifier = Modifier
          .fillMaxSize()
          .padding(innerPadding),
      ) {
        if (showMainNav && useNavRail) {
          NavigationRail {
            navItems.forEachIndexed { index, (label, filledIcon, outlinedIcon) ->
              NavigationRailItem(
                selected = selectedHomeTab == index,
                onClick = { selectedHomeTab = index },
                icon = {
                  Icon(
                    imageVector = if (selectedHomeTab == index) filledIcon else outlinedIcon,
                    contentDescription = label,
                  )
                },
                label = { Text(label) },
              )
            }
          }
        }

        Box(modifier = Modifier.weight(1f)) {
          NavHost(
            navController = navController,
            startDestination = AppRoutes.HOME,
            modifier = Modifier.fillMaxSize(),
          ) {
            composable(AppRoutes.HOME) {
              AnimatedContent(
                targetState = selectedHomeTab,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "home_tab_switch",
              ) { tab ->
                when (tab) {
                  0 -> ReposDashboardScreen(
                    state = state,
                    isDarkThemeActive = isDarkActive,
                    onSearchChange = { mainViewModel.onSearchQueryChange(it) },
                    onFilterSelect = { mainViewModel.onFilterSelected(it) },
                    onSortSelect = { mainViewModel.onSortSelected(it) },
                    onSyncNow = { mainViewModel.syncNow() },
                    onToggleThemeQuick = { mainViewModel.setThemePreference(it) },
                    onOpenRepo = { owner, repo ->
                      navController.navigate(AppRoutes.repoDetail(owner, repo))
                    },
                    onOpenRepoWithTarget = ::openParsedRepo,
                    onOpenLinkDialog = { showOpenRepoLinkDialog = true },
                    onToggleStar = { mainViewModel.toggleStar(it) },
                    onTogglePinWidget = { mainViewModel.togglePinForWidget(it) },
                    onCreateRepo = { name, desc, priv, init, gitignore, license ->
                      mainViewModel.createRepository(name, desc, priv, init, gitignore, license) { full ->
                        val parts = full.split("/")
                        if (parts.size == 2) {
                          navController.navigate(AppRoutes.repoDetail(parts[0], parts[1]))
                        }
                      }
                    },
                    onDeleteRepo = { owner, repo -> mainViewModel.deleteRepository(owner, repo) },
                    onSwitchAccount = { mainViewModel.switchAccount(it) },
                    onRemoveAccount = { mainViewModel.removeAccount(it) },
                    onAddAccount = { mainViewModel.beginAddAccount() },
                    onRefreshEcosystem = { mainViewModel.refreshEcosystemData() },
                    onMarkNotificationRead = { mainViewModel.markNotificationRead(it) },
                    onMarkAllNotificationsRead = { mainViewModel.markAllNotificationsRead() },
                    onLoadGistDetail = { id, onLoaded -> mainViewModel.loadGistDetail(id, onLoaded) },
                    onCreateGist = { desc, files, pub -> mainViewModel.createGist(desc, files, pub) },
                    onUpdateGist = { id, desc, orig, updated -> mainViewModel.updateGist(id, desc, orig, updated) },
                    onDeleteGist = { mainViewModel.deleteGist(it) },
                    onClearGistMessages = { mainViewModel.clearGistMessages() },
                    onSearchGlobal = { mainViewModel.searchGlobalGitHub(it) },
                    onForkGlobalRepo = { owner, repo ->
                      mainViewModel.forkGlobalRepo(owner, repo) { forkedOwner, forkedRepo ->
                        navController.navigate(AppRoutes.repoDetail(forkedOwner, forkedRepo))
                      }
                    },
                    onDownloadRepoZip = { owner, repo, branch, uri ->
                      mainViewModel.exportRepoZipToUri(owner, repo, branch, uri)
                    },
                    onOpenWebDeploy = { htmlMode -> openWebDeploy(htmlMode = htmlMode) },
                    onUpdateAccountToken = { accountKey, newToken, onDone ->
                      mainViewModel.updateAccountToken(accountKey, newToken, onDone)
                    },
                    onInstallReadyApk = onInstallReadyApk,
                    onDismissReadyApk = { mainViewModel.dismissReadyApk(it) },
                    onOpenRepoApkBuilder = { owner, repo ->
                      navController.navigate(AppRoutes.repoDetail(owner, repo, detailTab = 4))
                    },
                    onBuildAndInstallRepo = { owner, repo, branch ->
                      mainViewModel.oneTapBuildAndInstallApk(owner, repo, branch)
                    },
                  )

                  1 -> TransferHubScreen(
                    state = state,
                    onSyncNow = { mainViewModel.syncNow() },
                    onImportZipAsNewRepo = { uri, name, desc, priv, msg ->
                      mainViewModel.importZipToNewRepository(uri, name, desc, priv, msg) { full ->
                        val parts = full.split("/")
                        if (parts.size == 2) {
                          navController.navigate(AppRoutes.repoDetail(parts[0], parts[1], detailTab = 1))
                        }
                      }
                    },
                    onExportRepoZip = { owner, repo, branch, uri ->
                      mainViewModel.exportRepoZipToUri(owner, repo, branch, uri)
                    },
                    onExportPortfolioJson = { mainViewModel.exportPortfolioBackup(it) },
                    onImportPortfolioJson = { mainViewModel.importPortfolioBackup(it) },
                    onOpenTransferDestination = ::navigateToTransferDestination,
                    onDismissTransfer = { mainViewModel.dismissTransferBanner() },
                    onDismissTransferId = { id -> mainViewModel.dismissTransferBanner(id) },
                    onStopTask = { task -> mainViewModel.stopBackgroundTask(task) },
                    onShowFloatingBubble = { mainViewModel.setTransferBubbleHidden(false) },
                    onOpenWebDeploy = { htmlMode -> openWebDeploy(htmlMode = htmlMode) },
                    onOpenRepoApkBuilder = { owner, repo ->
                      navController.navigate(AppRoutes.repoDetail(owner, repo, detailTab = 4))
                    },
                    onOpenLinkDialog = { showOpenRepoLinkDialog = true },
                  )

                  else -> SettingsAndWidgetsScreen(
                    state = state,
                    onThemeChange = { mainViewModel.setThemePreference(it) },
                    onDynamicColorChange = { mainViewModel.setUseDynamicColor(it) },
                    onThemeSeedColorChange = { mainViewModel.setThemeSeedColor(it) },
                    onSyncIntervalChange = { mainViewModel.setSyncInterval(it) },
                    onDirectDeleteChange = { mainViewModel.setDirectDeleteEnabled(it) },
                    onDirectHomeOnLaunchChange = { mainViewModel.setDirectHomeOnLaunch(it) },
                    onTogglePinWidgetRepo = { mainViewModel.togglePinForWidget(it) },
                    onOpenRepo = { owner, repo ->
                      navController.navigate(AppRoutes.repoDetail(owner, repo))
                    },
                    onSwitchAccount = { mainViewModel.switchAccount(it) },
                    onRemoveAccount = { mainViewModel.removeAccount(it) },
                    onAddAccount = { mainViewModel.beginAddAccount() },
                    onSignOut = {
                      passedStartupGate = false
                      mainViewModel.signOut()
                    },
                    onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
                    errorLogsCount = errorLogsCount,
                    onOpenErrorLogs = onOpenErrorLogs,
                    accessState = accessCenterState,
                    onUpdateAccountToken = { accountKey, newToken, onDone ->
                      mainViewModel.updateAccountToken(accountKey, newToken, onDone)
                    },
                    onLoadAccessData = { mainViewModel.loadAccessCenterData() },
                    onAddSshKey = { title, key -> mainViewModel.addSshKey(title, key) },
                    onDeleteSshKey = { mainViewModel.deleteSshKey(it) },
                    onAddSshSigningKey = { title, key -> mainViewModel.addSshSigningKey(title, key) },
                    onDeleteSshSigningKey = { mainViewModel.deleteSshSigningKey(it) },
                    onDeleteGpgKey = { mainViewModel.deleteGpgKey(it) },
                    onStartCodespace = { mainViewModel.startCodespace(it) },
                    onStopCodespace = { mainViewModel.stopCodespace(it) },
                    onLoadPackages = { mainViewModel.loadPackagesByType(it) },
                    onDeletePackage = { type, name -> mainViewModel.deletePackage(type, name) },
                    onLoadOrgRepos = { mainViewModel.loadOrgRepos(it) },
                    onClearAccessMessages = { mainViewModel.clearAccessCenterMessages() },
                    onRefreshSettings = { mainViewModel.refreshSettingsDashboard() },
                    onRefreshOfflineCache = { mainViewModel.refreshOfflineCacheSummary() },
                    onDeleteRepoOfflineCache = { mainViewModel.deleteOfflineCacheForRepo(it) },
                    onClearOfflineContentCache = { mainViewModel.clearOfflineContentCache() },
                    onClearDiskTempAndApkCache = { mainViewModel.clearDiskTempAndApkCache() },
                    onResetAllCache = { mainViewModel.resetAllCache() },
                  )
                }
              }
            }

            composable(
              route = AppRoutes.REPO_DETAIL,
              arguments = listOf(
                navArgument("owner") { type = NavType.StringType },
                navArgument("repo") { type = NavType.StringType },
                navArgument("tab") {
                  type = NavType.IntType
                  defaultValue = 0
                },
                navArgument("branch") {
                  type = NavType.StringType
                  defaultValue = ""
                },
                navArgument("path") {
                  type = NavType.StringType
                  defaultValue = ""
                },
                navArgument("file") {
                  type = NavType.StringType
                  defaultValue = ""
                },
              ),
            ) { entry ->
              val owner = Uri.decode(entry.arguments?.getString("owner").orEmpty())
              val repo = Uri.decode(entry.arguments?.getString("repo").orEmpty())
              val initialTab = entry.arguments?.getInt("tab") ?: 0
              val initialBranch = Uri.decode(entry.arguments?.getString("branch").orEmpty()).ifBlank { null }
              val initialPath = Uri.decode(entry.arguments?.getString("path").orEmpty()).ifBlank { null }
              val initialFile = Uri.decode(entry.arguments?.getString("file").orEmpty()).ifBlank { null }
              val fullName = "$owner/$repo"
              val notifApkDirective = pendingApkInstallDirective?.takeIf { dir ->
                dir.destination.owner.equals(owner, ignoreCase = true) &&
                  dir.destination.repo.equals(repo, ignoreCase = true)
              }
              RepoDetailScreen(
                owner = owner,
                repoName = repo,
                canWrite = canWrite,
                isPinnedToWidget = fullName in state.session.pinnedRepos,
                directDeleteEnabled = state.session.directDeleteEnabled,
                initialDetailTab = initialTab,
                initialBranch = initialBranch,
                initialPath = initialPath,
                initialFilePath = initialFile,
                notificationApkPath = notifApkDirective?.apkFilePath,
                notificationInstallNow = notifApkDirective?.installApkNow == true,
                notificationApkNonce = notifApkDirective?.nonce ?: 0L,
                onConsumeNotificationApk = { pendingApkInstallDirective = null },
                onTogglePinWidget = { mainViewModel.togglePinForWidget(it) },
                onOpenWebDeploy = { targetRepo, htmlMode, fileName, content ->
                  openWebDeploy(targetRepo, htmlMode, fileName, content)
                },
                onOpenForkedRepo = { forkedOwner, forkedRepo ->
                  navController.navigate(AppRoutes.repoDetail(forkedOwner, forkedRepo)) {
                    launchSingleTop = true
                  }
                },
                onNavigateBack = { navController.popBackStack() },
              )
            }
          }
        }
      }
    }

    if (!state.isTransferBubbleHidden) {
      val fallbackPrimary = state.activeTransfer ?: state.activeTransfers.lastOrNull()
      fallbackPrimary?.let { transfer ->
        FloatingTransferCircleBubble(
          status = transfer,
          allTransfers = state.activeTransfers,
          onOpenTarget = ::navigateToTransferDestination,
          onHide = { mainViewModel.setTransferBubbleHidden(true) },
          onDismiss = { mainViewModel.dismissTransferBanner() },
          onDismissTask = { id -> mainViewModel.dismissTransferBanner(id) },
          onStopTask = { task -> mainViewModel.stopBackgroundTask(task) },
        )
      }
    }
  }

  if (showOpenRepoLinkDialog) {
    OpenRepoByLinkDialog(
      onOpenParsedRepo = ::openParsedRepo,
      onDownloadZip = { parsed ->
        pendingLinkZipDownload = parsed
        requestNotifThen {
          linkZipExportLauncher.launch("${parsed.repo}_${parsed.branch ?: "HEAD"}.zip")
        }
      },
      onDismiss = { showOpenRepoLinkDialog = false },
    )
  }

  if (incomingZipPayload != null && !waitingSignInForZip) {
    IncomingZipActionDialog(
      payload = incomingZipPayload,
      repos = state.repos,
      canWrite = canWrite,
      onRequireSignIn = {
        waitingSignInForZip = true
        mainViewModel.beginAddAccount()
      },
      onCreateNewRepoFromZip = { uri, name, desc, priv, msg ->
        onClearIncomingZip()
        requestNotifThen {
          mainViewModel.importZipToNewRepository(uri, name, desc, priv, msg)
        }
      },
      onMergeZipIntoExistingRepo = { uri, owner, repo, branch, msg ->
        onClearIncomingZip()
        requestNotifThen {
          mainViewModel.importZipIntoExistingRepo(uri, owner, repo, branch, msg)
        }
      },
      onDeployZipAsWebsite = { uri ->
        onClearIncomingZip()
        openWebDeploy(websiteZipUri = uri)
      },
      onDismiss = onClearIncomingZip,
    )
  }

  if (showWidgetNewRepoDialog && canWrite) {
    CreateRepoDialog(
      onDismiss = { showWidgetNewRepoDialog = false },
      onCreate = { name, desc, priv, init, gitignore, license ->
        showWidgetNewRepoDialog = false
        mainViewModel.createRepository(name, desc, priv, init, gitignore, license) { full ->
          val parts = full.split("/")
          if (parts.size == 2) {
            navController.navigate(AppRoutes.repoDetail(parts[0], parts[1]))
          }
        }
      },
    )
  }

  if (showWebDeployDialog) {
    WebDeployDialog(
      repos = state.repos,
      defaultRepo = webDeployDefaultRepo,
      initialHtmlMode = webDeployInitialHtmlMode,
      initialHtmlFileName = webDeployHtmlFileName,
      initialHtmlContent = webDeployHtmlContent,
      initialWebsiteZipUri = webDeployWebsiteZipUri,
      canWrite = canWrite,
      webDeployState = state.webDeploy,
      onCheckPages = { owner, repo -> mainViewModel.checkGitHubPages(owner, repo) },
      onDeployExistingRepo = { owner, repo, branch, path ->
        mainViewModel.deployExistingRepoToPages(owner, repo, branch, path)
      },
      onMakePublicAndDeploy = { owner, repo, branch, path ->
        mainViewModel.makeRepoPublicAndDeployPages(owner, repo, branch, path)
      },
      onDeployWebsiteZip = { uri, name, desc, branch ->
        mainViewModel.deployWebsiteZipToPages(uri, name, desc, branch)
      },
      onDeployHtml = { existingOwner, existingRepo, newRepo, branch, fileName, htmlContent ->
        mainViewModel.deployHtmlToPages(existingOwner, existingRepo, newRepo, branch, fileName, htmlContent)
      },
      onPickHtmlUri = { uri, onLoaded ->
        mainViewModel.readHtmlFromUri(uri, onLoaded)
      },
      onDisablePages = { owner, repo -> mainViewModel.disableGitHubPages(owner, repo) },
      onDismiss = {
        showWebDeployDialog = false
        webDeployWebsiteZipUri = null
      },
    )
  }
}
