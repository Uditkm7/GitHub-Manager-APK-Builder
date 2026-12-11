package com.jhdev.github.data.repository

import android.content.Context
import com.jhdev.github.data.local.CachedRepoEntity
import com.jhdev.github.data.remote.CodespaceDto
import com.jhdev.github.data.remote.CreateKeyRequest
import com.jhdev.github.data.remote.CreateRepoHookRequest
import com.jhdev.github.data.remote.GitHubGpgKeyDto
import com.jhdev.github.data.remote.GitHubKeyDto
import com.jhdev.github.data.remote.GitHubPackageDto
import com.jhdev.github.data.remote.RepoHookConfigDto
import com.jhdev.github.data.remote.RepoHookDto
import com.jhdev.github.data.remote.UserEmailDto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class GitHubAccessRepository(private val context: Context) {
  private val baseRepo by lazy { GitHubRepository.getInstance(context) }
  private val api get() = baseRepo.api

  private fun scopeErrorMessage(action: String, code: Int, scopeHint: String, rawErr: String): String {
    return if (code == 403 || code == 404 || code == 401) {
      "$action blocked ($code): Ensure your token includes '$scopeHint' scope."
    } else {
      "$action failed ($code): ${rawErr.ifBlank { "HTTP $code" }}"
    }
  }

  suspend fun fetchUserEmails(): Result<List<UserEmailDto>> = withContext(Dispatchers.IO) {
    runCatching {
      val resp = api.getUserEmails()
      if (!resp.isSuccessful) {
        val err = resp.errorBody()?.string().orEmpty()
        throw IllegalStateException(scopeErrorMessage("Emails", resp.code(), "user / user:email", err))
      }
      resp.body().orEmpty()
    }
  }

  suspend fun fetchSshKeys(): Result<List<GitHubKeyDto>> = withContext(Dispatchers.IO) {
    runCatching {
      val resp = api.getUserSshKeys()
      if (!resp.isSuccessful) {
        val err = resp.errorBody()?.string().orEmpty()
        throw IllegalStateException(scopeErrorMessage("SSH Keys", resp.code(), "admin:public_key", err))
      }
      resp.body().orEmpty()
    }
  }

  suspend fun addSshKey(title: String, key: String): Result<GitHubKeyDto> = withContext(Dispatchers.IO) {
    runCatching {
      val cleanTitle = title.trim()
      val cleanKey = key.trim()
      require(cleanTitle.isNotEmpty() && cleanKey.isNotEmpty()) { "Title and SSH public key are required." }
      val resp = api.createUserSshKey(CreateKeyRequest(title = cleanTitle, key = cleanKey))
      if (!resp.isSuccessful || resp.body() == null) {
        val err = resp.errorBody()?.string().orEmpty()
        throw IllegalStateException(scopeErrorMessage("Add SSH Key", resp.code(), "admin:public_key", err))
      }
      baseRepo.recordSyncEvent("SSH Key Added", cleanTitle, "CREATE")
      resp.body()!!
    }
  }

  suspend fun deleteSshKey(keyId: Long): Result<Unit> = withContext(Dispatchers.IO) {
    runCatching {
      val resp = api.deleteUserSshKey(keyId)
      if (!resp.isSuccessful) {
        val err = resp.errorBody()?.string().orEmpty()
        throw IllegalStateException(scopeErrorMessage("Delete SSH Key", resp.code(), "admin:public_key", err))
      }
      baseRepo.recordSyncEvent("SSH Key Removed", "#$keyId", "DELETE")
    }
  }

  suspend fun fetchSshSigningKeys(): Result<List<GitHubKeyDto>> = withContext(Dispatchers.IO) {
    runCatching {
      val resp = api.getUserSshSigningKeys()
      if (!resp.isSuccessful) {
        val err = resp.errorBody()?.string().orEmpty()
        throw IllegalStateException(scopeErrorMessage("SSH Signing Keys", resp.code(), "admin:ssh_signing_key", err))
      }
      resp.body().orEmpty()
    }
  }

  suspend fun addSshSigningKey(title: String, key: String): Result<GitHubKeyDto> = withContext(Dispatchers.IO) {
    runCatching {
      val cleanTitle = title.trim()
      val cleanKey = key.trim()
      require(cleanTitle.isNotEmpty() && cleanKey.isNotEmpty()) { "Title and SSH signing key are required." }
      val resp = api.createUserSshSigningKey(CreateKeyRequest(title = cleanTitle, key = cleanKey))
      if (!resp.isSuccessful || resp.body() == null) {
        val err = resp.errorBody()?.string().orEmpty()
        throw IllegalStateException(scopeErrorMessage("Add Signing Key", resp.code(), "admin:ssh_signing_key", err))
      }
      baseRepo.recordSyncEvent("Signing Key Added", cleanTitle, "CREATE")
      resp.body()!!
    }
  }

  suspend fun deleteSshSigningKey(keyId: Long): Result<Unit> = withContext(Dispatchers.IO) {
    runCatching {
      val resp = api.deleteUserSshSigningKey(keyId)
      if (!resp.isSuccessful) {
        val err = resp.errorBody()?.string().orEmpty()
        throw IllegalStateException(scopeErrorMessage("Delete Signing Key", resp.code(), "admin:ssh_signing_key", err))
      }
      baseRepo.recordSyncEvent("Signing Key Removed", "#$keyId", "DELETE")
    }
  }

  suspend fun fetchGpgKeys(): Result<List<GitHubGpgKeyDto>> = withContext(Dispatchers.IO) {
    runCatching {
      val resp = api.getUserGpgKeys()
      if (!resp.isSuccessful) {
        val err = resp.errorBody()?.string().orEmpty()
        throw IllegalStateException(scopeErrorMessage("GPG Keys", resp.code(), "admin:gpg_key", err))
      }
      resp.body().orEmpty()
    }
  }

  suspend fun deleteGpgKey(gpgKeyId: Long): Result<Unit> = withContext(Dispatchers.IO) {
    runCatching {
      val resp = api.deleteUserGpgKey(gpgKeyId)
      if (!resp.isSuccessful) {
        val err = resp.errorBody()?.string().orEmpty()
        throw IllegalStateException(scopeErrorMessage("Delete GPG Key", resp.code(), "admin:gpg_key", err))
      }
      baseRepo.recordSyncEvent("GPG Key Removed", "#$gpgKeyId", "DELETE")
    }
  }

  suspend fun fetchCodespaces(): Result<List<CodespaceDto>> = withContext(Dispatchers.IO) {
    runCatching {
      val resp = api.getUserCodespaces()
      if (!resp.isSuccessful) {
        val err = resp.errorBody()?.string().orEmpty()
        throw IllegalStateException(scopeErrorMessage("Codespaces", resp.code(), "codespace", err))
      }
      resp.body()?.codespaces.orEmpty()
    }
  }

  suspend fun startCodespace(name: String): Result<CodespaceDto> = withContext(Dispatchers.IO) {
    runCatching {
      val resp = api.startCodespace(name)
      if (!resp.isSuccessful || resp.body() == null) {
        val err = resp.errorBody()?.string().orEmpty()
        throw IllegalStateException(scopeErrorMessage("Start Codespace", resp.code(), "codespace", err))
      }
      baseRepo.recordSyncEvent("Codespace Started", name, "EDIT")
      resp.body()!!
    }
  }

  suspend fun stopCodespace(name: String): Result<CodespaceDto> = withContext(Dispatchers.IO) {
    runCatching {
      val resp = api.stopCodespace(name)
      if (!resp.isSuccessful || resp.body() == null) {
        val err = resp.errorBody()?.string().orEmpty()
        throw IllegalStateException(scopeErrorMessage("Stop Codespace", resp.code(), "codespace", err))
      }
      baseRepo.recordSyncEvent("Codespace Stopped", name, "EDIT")
      resp.body()!!
    }
  }

  suspend fun fetchPackages(packageType: String): Result<List<GitHubPackageDto>> = withContext(Dispatchers.IO) {
    runCatching {
      val resp = api.getUserPackages(packageType = packageType)
      if (!resp.isSuccessful) {
        val err = resp.errorBody()?.string().orEmpty()
        throw IllegalStateException(scopeErrorMessage("Packages", resp.code(), "read:packages / write:packages", err))
      }
      resp.body().orEmpty()
    }
  }

  suspend fun deletePackage(packageType: String, packageName: String): Result<Unit> = withContext(Dispatchers.IO) {
    runCatching {
      val resp = api.deleteUserPackage(packageType, packageName)
      if (!resp.isSuccessful) {
        val err = resp.errorBody()?.string().orEmpty()
        throw IllegalStateException(scopeErrorMessage("Delete Package", resp.code(), "delete:packages", err))
      }
      baseRepo.recordSyncEvent("Package Deleted", "$packageType/$packageName", "DELETE")
    }
  }

  suspend fun fetchOrgRepos(org: String): Result<List<CachedRepoEntity>> = withContext(Dispatchers.IO) {
    runCatching {
      val resp = api.getOrgRepos(org = org)
      if (!resp.isSuccessful) {
        val err = resp.errorBody()?.string().orEmpty()
        throw IllegalStateException(scopeErrorMessage("Org Repos", resp.code(), "admin:org / read:org", err))
      }
      resp.body().orEmpty().map { baseRepo.mapSearchRepoToEntity(it) }
    }
  }

  suspend fun fetchRepoHooks(owner: String, repo: String): Result<List<RepoHookDto>> = withContext(Dispatchers.IO) {
    runCatching {
      val resp = api.getRepoHooks(owner, repo)
      if (!resp.isSuccessful) {
        val err = resp.errorBody()?.string().orEmpty()
        throw IllegalStateException(scopeErrorMessage("Webhooks", resp.code(), "admin:repo_hook", err))
      }
      resp.body().orEmpty()
    }
  }

  suspend fun createRepoHook(
    owner: String,
    repo: String,
    payloadUrl: String,
    events: List<String>,
  ): Result<RepoHookDto> = withContext(Dispatchers.IO) {
    runCatching {
      val cleanUrl = payloadUrl.trim()
      require(cleanUrl.startsWith("http://") || cleanUrl.startsWith("https://")) {
        "Webhook URL must start with http:// or https://"
      }
      val cleanEvents = events.ifEmpty { listOf("push") }
      val resp = api.createRepoHook(
        owner = owner,
        repo = repo,
        request = CreateRepoHookRequest(
          name = "web",
          active = true,
          events = cleanEvents,
          config = RepoHookConfigDto(url = cleanUrl, contentType = "json"),
        ),
      )
      if (!resp.isSuccessful || resp.body() == null) {
        val err = resp.errorBody()?.string().orEmpty()
        throw IllegalStateException(scopeErrorMessage("Add Webhook", resp.code(), "admin:repo_hook", err))
      }
      baseRepo.recordSyncEvent("Webhook Created", "$owner/$repo", "CREATE")
      resp.body()!!
    }
  }

  suspend fun pingRepoHook(owner: String, repo: String, hookId: Long): Result<Unit> = withContext(Dispatchers.IO) {
    runCatching {
      val resp = api.pingRepoHook(owner, repo, hookId)
      if (!resp.isSuccessful) {
        val err = resp.errorBody()?.string().orEmpty()
        throw IllegalStateException(scopeErrorMessage("Ping Webhook", resp.code(), "admin:repo_hook", err))
      }
    }
  }

  suspend fun deleteRepoHook(owner: String, repo: String, hookId: Long): Result<Unit> = withContext(Dispatchers.IO) {
    runCatching {
      val resp = api.deleteRepoHook(owner, repo, hookId)
      if (!resp.isSuccessful) {
        val err = resp.errorBody()?.string().orEmpty()
        throw IllegalStateException(scopeErrorMessage("Delete Webhook", resp.code(), "admin:repo_hook", err))
      }
      baseRepo.recordSyncEvent("Webhook Deleted", "$owner/$repo (#$hookId)", "DELETE")
    }
  }
}
