package com.jhdev.github.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class GitHubUserDto(
  val id: Long,
  val login: String,
  val name: String? = null,
  @Json(name = "avatar_url") val avatarUrl: String? = null,
  val bio: String? = null,
  @Json(name = "public_repos") val publicRepos: Int = 0,
  @Json(name = "total_private_repos") val totalPrivateRepos: Int? = null,
  val followers: Int = 0,
  val following: Int = 0,
  @Json(name = "html_url") val htmlUrl: String? = null,
)

@JsonClass(generateAdapter = true)
data class RepoOwnerDto(
  val login: String,
  @Json(name = "avatar_url") val avatarUrl: String? = null,
)

@JsonClass(generateAdapter = true)
data class RepoPermissionsDto(
  val admin: Boolean = false,
  val maintain: Boolean = false,
  val push: Boolean = false,
  val triage: Boolean = false,
  val pull: Boolean = true,
)

@JsonClass(generateAdapter = true)
data class GitHubRepoDto(
  val id: Long,
  val name: String,
  @Json(name = "full_name") val fullName: String,
  val owner: RepoOwnerDto,
  val description: String? = null,
  @Json(name = "html_url") val htmlUrl: String,
  @Json(name = "clone_url") val cloneUrl: String? = null,
  @Json(name = "private") val isPrivate: Boolean = false,
  val fork: Boolean = false,
  val archived: Boolean = false,
  val disabled: Boolean = false,
  @Json(name = "default_branch") val defaultBranch: String = "main",
  val language: String? = null,
  @Json(name = "stargazers_count") val stargazersCount: Int = 0,
  @Json(name = "forks_count") val forksCount: Int = 0,
  @Json(name = "open_issues_count") val openIssuesCount: Int = 0,
  @Json(name = "watchers_count") val watchersCount: Int = 0,
  val topics: List<String> = emptyList(),
  val homepage: String? = null,
  @Json(name = "has_issues") val hasIssues: Boolean = true,
  @Json(name = "has_wiki") val hasWiki: Boolean = true,
  @Json(name = "has_projects") val hasProjects: Boolean = true,
  @Json(name = "updated_at") val updatedAt: String = "",
  @Json(name = "pushed_at") val pushedAt: String? = null,
  @Json(name = "created_at") val createdAt: String = "",
  val size: Int = 0,
  val permissions: RepoPermissionsDto? = null,
)

@JsonClass(generateAdapter = true)
data class CreateRepoRequest(
  val name: String,
  val description: String? = null,
  @Json(name = "private") val isPrivate: Boolean = false,
  @Json(name = "auto_init") val autoInit: Boolean = true,
  @Json(name = "gitignore_template") val gitignoreTemplate: String? = null,
  @Json(name = "license_template") val licenseTemplate: String? = null,
)

@JsonClass(generateAdapter = true)
data class UpdateRepoRequest(
  val name: String? = null,
  val description: String? = null,
  val homepage: String? = null,
  @Json(name = "private") val isPrivate: Boolean? = null,
  @Json(name = "default_branch") val defaultBranch: String? = null,
  val archived: Boolean? = null,
  @Json(name = "has_issues") val hasIssues: Boolean? = null,
  @Json(name = "has_wiki") val hasWiki: Boolean? = null,
  @Json(name = "has_projects") val hasProjects: Boolean? = null,
)

@JsonClass(generateAdapter = true)
data class TopicsRequest(
  val names: List<String>,
)

@JsonClass(generateAdapter = true)
data class TopicsResponse(
  val names: List<String> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class RepoContentDto(
  val name: String,
  val path: String,
  val sha: String,
  val size: Long = 0L,
  val type: String, // "file", "dir", "symlink", "submodule"
  @Json(name = "download_url") val downloadUrl: String? = null,
  @Json(name = "html_url") val htmlUrl: String? = null,
  val content: String? = null,
  val encoding: String? = null,
)

@JsonClass(generateAdapter = true)
data class PutFileRequest(
  val message: String,
  val content: String, // Base64 encoded
  val sha: String? = null,
  val branch: String? = null,
)

@JsonClass(generateAdapter = true)
data class PutFileResponse(
  val content: RepoContentDto? = null,
  val commit: GitCommitSummaryDto? = null,
)

@JsonClass(generateAdapter = true)
data class DeleteFileRequest(
  val message: String,
  val sha: String,
  val branch: String? = null,
)

@JsonClass(generateAdapter = true)
data class GitCommitSummaryDto(
  val sha: String = "",
  val message: String = "",
)

@JsonClass(generateAdapter = true)
data class BranchCommitDto(
  val sha: String,
  val url: String? = null,
)

@JsonClass(generateAdapter = true)
data class BranchDto(
  val name: String,
  val commit: BranchCommitDto,
  val protected: Boolean = false,
)

@JsonClass(generateAdapter = true)
data class CreateRefRequest(
  val ref: String,
  val sha: String,
)

@JsonClass(generateAdapter = true)
data class ReferenceObjectDto(
  val sha: String,
  val type: String? = null,
)

@JsonClass(generateAdapter = true)
data class ReferenceResponse(
  val ref: String,
  @Json(name = "object") val refObject: ReferenceObjectDto,
)

@JsonClass(generateAdapter = true)
data class CommitAuthorDto(
  val name: String = "",
  val email: String = "",
  val date: String = "",
)

@JsonClass(generateAdapter = true)
data class CommitDetailDto(
  val message: String = "",
  val author: CommitAuthorDto? = null,
)

@JsonClass(generateAdapter = true)
data class CommitListItemDto(
  val sha: String,
  val commit: CommitDetailDto,
  val author: RepoOwnerDto? = null,
  @Json(name = "html_url") val htmlUrl: String? = null,
)

@JsonClass(generateAdapter = true)
data class IssueLabelDto(
  val name: String = "",
  val color: String = "",
)

@JsonClass(generateAdapter = true)
data class IssueDto(
  val id: Long,
  val number: Int,
  val title: String,
  val body: String? = null,
  val state: String,
  val user: RepoOwnerDto? = null,
  val labels: List<IssueLabelDto> = emptyList(),
  @Json(name = "created_at") val createdAt: String = "",
  @Json(name = "updated_at") val updatedAt: String = "",
  @Json(name = "html_url") val htmlUrl: String = "",
  @Json(name = "pull_request") val pullRequest: Map<String, Any>? = null,
)

@JsonClass(generateAdapter = true)
data class CreateIssueRequest(
  val title: String,
  val body: String? = null,
)

@JsonClass(generateAdapter = true)
data class UpdateIssueRequest(
  val title: String? = null,
  val body: String? = null,
  val state: String? = null,
)

@JsonClass(generateAdapter = true)
data class PullRequestBranchDto(
  val ref: String,
  val sha: String,
)

@JsonClass(generateAdapter = true)
data class PullRequestDto(
  val id: Long,
  val number: Int,
  val title: String,
  val body: String? = null,
  val state: String,
  val user: RepoOwnerDto? = null,
  val head: PullRequestBranchDto? = null,
  val base: PullRequestBranchDto? = null,
  val draft: Boolean = false,
  @Json(name = "created_at") val createdAt: String = "",
  @Json(name = "html_url") val htmlUrl: String = "",
)

@JsonClass(generateAdapter = true)
data class GitBlobRequest(
  val content: String,
  val encoding: String = "base64",
)

@JsonClass(generateAdapter = true)
data class GitBlobResponse(
  val sha: String,
)

@JsonClass(generateAdapter = true)
data class GitTreeItemRequest(
  val path: String,
  val mode: String = "100644",
  val type: String = "blob",
  val sha: String,
)

@JsonClass(generateAdapter = true)
data class GitTreeRequest(
  val tree: List<GitTreeItemRequest>,
  @Json(name = "base_tree") val baseTree: String? = null,
)

@JsonClass(generateAdapter = true)
data class GitTreeResponse(
  val sha: String,
)

@JsonClass(generateAdapter = true)
data class GitTreeListEntryDto(
  val path: String = "",
  val mode: String = "100644",
  val type: String = "blob",
  val sha: String = "",
  val size: Long? = null,
)

@JsonClass(generateAdapter = true)
data class GitTreeListResponse(
  val sha: String = "",
  val tree: List<GitTreeListEntryDto> = emptyList(),
  val truncated: Boolean = false,
)

@JsonClass(generateAdapter = true)
data class GitCommitRequest(
  val message: String,
  val tree: String,
  val parents: List<String> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class GitCommitCreateResponse(
  val sha: String,
)

@JsonClass(generateAdapter = true)
data class UpdateRefRequest(
  val sha: String,
  val force: Boolean = true,
)

@JsonClass(generateAdapter = true)
data class DeviceCodeResponse(
  @Json(name = "device_code") val deviceCode: String,
  @Json(name = "user_code") val userCode: String,
  @Json(name = "verification_uri") val verificationUri: String,
  @Json(name = "expires_in") val expiresIn: Int = 900,
  val interval: Int = 5,
)

@JsonClass(generateAdapter = true)
data class OAuthTokenResponse(
  @Json(name = "access_token") val accessToken: String? = null,
  @Json(name = "token_type") val tokenType: String? = null,
  val scope: String? = null,
  val error: String? = null,
  @Json(name = "error_description") val errorDescription: String? = null,
)

@JsonClass(generateAdapter = true)
data class CreatePullRequestRequest(
  val title: String,
  val head: String,
  val base: String,
  val body: String? = null,
)

@JsonClass(generateAdapter = true)
data class MergePullRequestRequest(
  @Json(name = "commit_title") val commitTitle: String? = null,
  @Json(name = "merge_method") val mergeMethod: String = "merge",
)

@JsonClass(generateAdapter = true)
data class MergePullRequestResponse(
  val sha: String? = null,
  val merged: Boolean = false,
  val message: String = "",
)

@JsonClass(generateAdapter = true)
data class WorkflowRunDto(
  val id: Long,
  val name: String? = null,
  @Json(name = "display_title") val displayTitle: String? = null,
  @Json(name = "head_branch") val headBranch: String? = null,
  val status: String = "",
  val conclusion: String? = null,
  val event: String = "",
  @Json(name = "run_number") val runNumber: Int = 0,
  @Json(name = "created_at") val createdAt: String = "",
  @Json(name = "updated_at") val updatedAt: String = "",
  @Json(name = "run_started_at") val runStartedAt: String? = null,
  @Json(name = "workflow_id") val workflowId: Long? = null,
  @Json(name = "html_url") val htmlUrl: String = "",
)

@JsonClass(generateAdapter = true)
data class WorkflowRunsResponse(
  @Json(name = "total_count") val totalCount: Int = 0,
  @Json(name = "workflow_runs") val workflowRuns: List<WorkflowRunDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class ReleaseAssetDto(
  val id: Long,
  val name: String = "",
  val size: Long = 0L,
  @Json(name = "content_type") val contentType: String = "",
  @Json(name = "browser_download_url") val browserDownloadUrl: String = "",
  val url: String = "",
)

@JsonClass(generateAdapter = true)
data class ReleaseDto(
  val id: Long,
  @Json(name = "tag_name") val tagName: String,
  val name: String? = null,
  val body: String? = null,
  val draft: Boolean = false,
  val prerelease: Boolean = false,
  @Json(name = "published_at") val publishedAt: String? = null,
  @Json(name = "html_url") val htmlUrl: String = "",
  val assets: List<ReleaseAssetDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class CreateReleaseRequest(
  @Json(name = "tag_name") val tagName: String,
  val name: String? = null,
  val body: String? = null,
  val draft: Boolean = false,
  val prerelease: Boolean = false,
)

@JsonClass(generateAdapter = true)
data class GistFileDto(
  val filename: String? = null,
  val type: String? = null,
  val language: String? = null,
  val size: Int = 0,
  val content: String? = null,
)

@JsonClass(generateAdapter = true)
data class GistDto(
  val id: String,
  val description: String? = null,
  @Json(name = "public") val isPublic: Boolean = true,
  val files: Map<String, GistFileDto> = emptyMap(),
  @Json(name = "updated_at") val updatedAt: String = "",
  @Json(name = "html_url") val htmlUrl: String = "",
)

@JsonClass(generateAdapter = true)
data class GistFileContentRequest(
  val content: String,
)

@JsonClass(generateAdapter = true)
data class CreateGistRequest(
  val description: String? = null,
  @Json(name = "public") val isPublic: Boolean = true,
  val files: Map<String, GistFileContentRequest>,
)

@JsonClass(generateAdapter = true)
data class NotificationSubjectDto(
  val title: String = "",
  val type: String = "",
  val url: String? = null,
)

@JsonClass(generateAdapter = true)
data class NotificationRepoDto(
  val name: String = "",
  @Json(name = "full_name") val fullName: String = "",
)

@JsonClass(generateAdapter = true)
data class NotificationDto(
  val id: String,
  val unread: Boolean = true,
  val reason: String = "",
  @Json(name = "updated_at") val updatedAt: String = "",
  val subject: NotificationSubjectDto = NotificationSubjectDto(),
  val repository: NotificationRepoDto = NotificationRepoDto(),
)

@JsonClass(generateAdapter = true)
data class EventRepoDto(
  val name: String = "",
)

@JsonClass(generateAdapter = true)
data class GitHubEventDto(
  val id: String,
  val type: String,
  val repo: EventRepoDto = EventRepoDto(),
  @Json(name = "created_at") val createdAt: String = "",
)

@JsonClass(generateAdapter = true)
data class GitHubOrgDto(
  val id: Long,
  val login: String,
  @Json(name = "avatar_url") val avatarUrl: String? = null,
  val description: String? = null,
)

@JsonClass(generateAdapter = true)
data class SearchReposResponse(
  @Json(name = "total_count") val totalCount: Int = 0,
  val items: List<GitHubRepoDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class CommitFileDto(
  val filename: String = "",
  val status: String = "modified",
  val additions: Int = 0,
  val deletions: Int = 0,
  val changes: Int = 0,
  val patch: String? = null,
)

@JsonClass(generateAdapter = true)
data class CommitStatsDto(
  val total: Int = 0,
  val additions: Int = 0,
  val deletions: Int = 0,
)

@JsonClass(generateAdapter = true)
data class CommitDetailResponseDto(
  val sha: String = "",
  val commit: CommitDetailDto = CommitDetailDto(),
  val author: RepoOwnerDto? = null,
  @Json(name = "html_url") val htmlUrl: String? = null,
  val stats: CommitStatsDto? = null,
  val files: List<CommitFileDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class GistUpdateFileRequest(
  val content: String? = null,
  val filename: String? = null,
)

@JsonClass(generateAdapter = true)
data class UpdateGistRequest(
  val description: String? = null,
  val files: Map<String, GistUpdateFileRequest?>,
)

@JsonClass(generateAdapter = true)
data class PagesSourceDto(
  val branch: String = "main",
  val path: String = "/",
)

@JsonClass(generateAdapter = true)
data class PagesDto(
  val url: String = "",
  val status: String? = null,
  val cname: String? = null,
  @Json(name = "html_url") val htmlUrl: String? = null,
  val source: PagesSourceDto? = null,
  val public: Boolean? = null,
)

@JsonClass(generateAdapter = true)
data class CreatePagesRequest(
  val source: PagesSourceDto,
)

@JsonClass(generateAdapter = true)
data class PagesBuildDto(
  val status: String? = null,
  val url: String? = null,
  @Json(name = "updated_at") val updatedAt: String? = null,
)

@JsonClass(generateAdapter = true)
data class WorkflowDto(
  val id: Long,
  val name: String = "",
  val path: String = "",
  val state: String = "active",
  @Json(name = "html_url") val htmlUrl: String = "",
)

@JsonClass(generateAdapter = true)
data class WorkflowsResponse(
  @Json(name = "total_count") val totalCount: Int = 0,
  val workflows: List<WorkflowDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class DispatchWorkflowRequest(
  val ref: String,
)

@JsonClass(generateAdapter = true)
data class ArtifactWorkflowRunDto(
  val id: Long = 0L,
  @Json(name = "head_branch") val headBranch: String? = null,
)

@JsonClass(generateAdapter = true)
data class ArtifactDto(
  val id: Long,
  val name: String = "",
  @Json(name = "size_in_bytes") val sizeInBytes: Long = 0L,
  val expired: Boolean = false,
  @Json(name = "created_at") val createdAt: String = "",
  @Json(name = "archive_download_url") val archiveDownloadUrl: String = "",
  @Json(name = "workflow_run") val workflowRun: ArtifactWorkflowRunDto? = null,
)

@JsonClass(generateAdapter = true)
data class ArtifactsResponse(
  @Json(name = "total_count") val totalCount: Int = 0,
  val artifacts: List<ArtifactDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class JobStepDto(
  val name: String = "",
  val status: String = "",
  val conclusion: String? = null,
  val number: Int = 0,
  @Json(name = "started_at") val startedAt: String? = null,
  @Json(name = "completed_at") val completedAt: String? = null,
)

@JsonClass(generateAdapter = true)
data class WorkflowJobDto(
  val id: Long,
  val name: String = "",
  val status: String = "",
  val conclusion: String? = null,
  val steps: List<JobStepDto> = emptyList(),
  @Json(name = "started_at") val startedAt: String? = null,
  @Json(name = "completed_at") val completedAt: String? = null,
  @Json(name = "html_url") val htmlUrl: String = "",
)

@JsonClass(generateAdapter = true)
data class WorkflowJobsResponse(
  @Json(name = "total_count") val totalCount: Int = 0,
  val jobs: List<WorkflowJobDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class UserEmailDto(
  val email: String = "",
  val primary: Boolean = false,
  val verified: Boolean = false,
  val visibility: String? = null,
)

@JsonClass(generateAdapter = true)
data class GitHubKeyDto(
  val id: Long,
  val key: String = "",
  val title: String = "",
  @Json(name = "created_at") val createdAt: String = "",
  val read_only: Boolean? = null,
)

@JsonClass(generateAdapter = true)
data class CreateKeyRequest(
  val title: String,
  val key: String,
)

@JsonClass(generateAdapter = true)
data class GpgKeyEmailDto(
  val email: String = "",
  val verified: Boolean = false,
)

@JsonClass(generateAdapter = true)
data class GitHubGpgKeyDto(
  val id: Long,
  @Json(name = "key_id") val keyId: String = "",
  val emails: List<GpgKeyEmailDto> = emptyList(),
  @Json(name = "can_sign") val canSign: Boolean = false,
  @Json(name = "can_encrypt_comms") val canEncryptComms: Boolean = false,
  @Json(name = "created_at") val createdAt: String = "",
)

@JsonClass(generateAdapter = true)
data class CodespaceRepoDto(
  val id: Long = 0L,
  val name: String = "",
  @Json(name = "full_name") val fullName: String = "",
)

@JsonClass(generateAdapter = true)
data class CodespaceMachineDto(
  val name: String = "",
  @Json(name = "display_name") val displayName: String = "",
)

@JsonClass(generateAdapter = true)
data class CodespaceDto(
  val id: Long = 0L,
  val name: String = "",
  @Json(name = "display_name") val displayName: String? = null,
  val state: String = "",
  val repository: CodespaceRepoDto? = null,
  val machine: CodespaceMachineDto? = null,
  @Json(name = "web_url") val webUrl: String = "",
  @Json(name = "last_used_at") val lastUsedAt: String? = null,
)

@JsonClass(generateAdapter = true)
data class CodespacesResponse(
  @Json(name = "total_count") val totalCount: Int = 0,
  val codespaces: List<CodespaceDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class GitHubPackageDto(
  val id: Long,
  val name: String = "",
  @Json(name = "package_type") val packageType: String = "",
  val visibility: String = "private",
  @Json(name = "html_url") val htmlUrl: String = "",
  @Json(name = "updated_at") val updatedAt: String = "",
)

@JsonClass(generateAdapter = true)
data class RepoHookConfigDto(
  val url: String = "",
  @Json(name = "content_type") val contentType: String = "json",
)

@JsonClass(generateAdapter = true)
data class RepoHookDto(
  val id: Long,
  val name: String = "web",
  val active: Boolean = true,
  val events: List<String> = emptyList(),
  val config: RepoHookConfigDto = RepoHookConfigDto(),
  @Json(name = "updated_at") val updatedAt: String = "",
)

@JsonClass(generateAdapter = true)
data class CreateRepoHookRequest(
  val name: String = "web",
  val active: Boolean = true,
  val events: List<String> = listOf("push", "pull_request"),
  val config: RepoHookConfigDto,
)


