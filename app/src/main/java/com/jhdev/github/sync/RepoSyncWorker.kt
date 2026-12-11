package com.jhdev.github.sync

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.jhdev.github.data.repository.GitHubRepository
import java.util.concurrent.TimeUnit

class RepoSyncWorker(
  appContext: Context,
  params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

  override suspend fun doWork(): Result {
    val repository = GitHubRepository.getInstance(applicationContext)
    val syncResult = repository.syncRepositories(forceRefresh = false)
    repository.notifyWidgets()
    return if (syncResult.isSuccess) Result.success() else Result.retry()
  }

  companion object {
    private const val PERIODIC_WORK_NAME = "repopulse_periodic_sync"

    fun schedulePeriodicSync(context: Context) {
      val constraints = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()

      val request = PeriodicWorkRequestBuilder<RepoSyncWorker>(15, TimeUnit.MINUTES)
        .setConstraints(constraints)
        .build()

      WorkManager.getInstance(context).enqueueUniquePeriodicWork(
        PERIODIC_WORK_NAME,
        ExistingPeriodicWorkPolicy.KEEP,
        request,
      )
    }
  }
}
