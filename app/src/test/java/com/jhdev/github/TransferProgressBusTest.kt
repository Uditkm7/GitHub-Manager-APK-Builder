package com.jhdev.github

import com.jhdev.github.sync.ActiveTransferStatus
import com.jhdev.github.sync.TransferActionKind
import com.jhdev.github.sync.TransferDestination
import com.jhdev.github.sync.TransferDirection
import com.jhdev.github.sync.TransferProgressBus
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TransferProgressBusTest {

  @After
  fun tearDown() {
    TransferProgressBus.activeTransfers.value.forEach {
      TransferProgressBus.dismiss(it.id)
    }
  }

  @Test
  fun concurrentTransfersRemainIndependentUntilFinished() {
    val buildStatus = ActiveTransferStatus(
      id = "job-build-1",
      title = "Building APK",
      stageDetail = "Compiling...",
      progressPercent = 20,
      direction = TransferDirection.IMPORT,
      isRunning = true,
      sourceDestination = TransferDestination(targetTab = 0, owner = "octo", repo = "app", detailTab = 4),
      completionDestination = TransferDestination(targetTab = 0, owner = "octo", repo = "app", detailTab = 4),
      actionKind = TransferActionKind.MONITOR_APK_BUILD,
      actionKey = "monitor:octo/app",
    )
    val apkDownload = ActiveTransferStatus(
      id = "job-dl-2",
      title = "Downloading APK",
      stageDetail = "Fetching artifact...",
      progressPercent = 10,
      direction = TransferDirection.EXPORT,
      isRunning = true,
      sourceDestination = TransferDestination(targetTab = 0, owner = "octo", repo = "app", detailTab = 4),
      completionDestination = TransferDestination(targetTab = 0, owner = "octo", repo = "app", detailTab = 4),
      actionKind = TransferActionKind.DOWNLOAD_ARTIFACT_APK,
      actionKey = "art:42",
    )

    TransferProgressBus.start(buildStatus)
    TransferProgressBus.start(apkDownload)

    assertEquals(2, TransferProgressBus.activeTransfers.value.size)
    assertNotNull(TransferProgressBus.findRunningByActionKey("monitor:octo/app"))

    TransferProgressBus.complete(
      id = "job-dl-2",
      success = true,
      finalMessage = "APK downloaded",
      apkFilePath = "/tmp/app-debug.apk",
      completionNotifId = 4003,
    )

    // Completing job-dl-2 must keep job-build-1 running as the primary active transfer
    val primary = TransferProgressBus.activeTransfer.value
    assertNotNull(primary)
    assertEquals("job-build-1", primary?.id)
    assertTrue(primary?.isRunning == true)

    val completedDl = TransferProgressBus.getById("job-dl-2")
    assertEquals(false, completedDl?.isRunning)
    assertEquals("/tmp/app-debug.apk", completedDl?.apkFilePath)
    assertEquals(4003, completedDl?.completionNotifId)

    // Dismissing finished transfers preserves running build monitor
    TransferProgressBus.dismiss()
    assertNull(TransferProgressBus.getById("job-dl-2"))
    assertNotNull(TransferProgressBus.getById("job-build-1"))
    assertEquals(1, TransferProgressBus.activeTransfers.value.size)
  }
}
