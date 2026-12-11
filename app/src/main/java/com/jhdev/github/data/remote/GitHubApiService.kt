package com.jhdev.github.data.remote

import com.jhdev.github.util.GitHubScopeCatalog
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.Field
import retrofit2.http.FormUrlEncoded
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Headers
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

interface GitHubApiService {

  @GET("user")
  suspend fun getAuthenticatedUser(): Response<GitHubUserDto>

  @GET("user")
  suspend fun getAuthenticatedUserWithHeader(
    @Header("Authorization") authorization: String,
  ): Response<GitHubUserDto>

  @GET("users/{username}")
  suspend fun getPublicUser(@Path("username") username: String): Response<GitHubUserDto>

  @GET("user/repos")
  suspend fun getAuthenticatedRepos(
    @Header("If-None-Match") ifNoneMatch: String? = null,
    @Query("per_page") perPage: Int = 100,
    @Query("page") page: Int = 1,
    @Query("sort") sort: String = "updated",
    @Query("affiliation") affiliation: String = "owner,collaborator,organization_member",
  ): Response<List<GitHubRepoDto>>

  @GET("users/{username}/repos")
  suspend fun getPublicUserRepos(
    @Path("username") username: String,
    @Header("If-None-Match") ifNoneMatch: String? = null,
    @Query("per_page") perPage: Int = 100,
    @Query("page") page: Int = 1,
    @Query("sort") sort: String = "updated",
  ): Response<List<GitHubRepoDto>>

  @GET("user/starred")
  suspend fun getStarredRepos(
    @Query("per_page") perPage: Int = 100,
  ): Response<List<GitHubRepoDto>>

  @GET("repos/{owner}/{repo}")
  suspend fun getRepository(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
  ): Response<GitHubRepoDto>

  @POST("user/repos")
  suspend fun createRepository(@Body request: CreateRepoRequest): Response<GitHubRepoDto>

  @PATCH("repos/{owner}/{repo}")
  suspend fun updateRepository(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Body request: UpdateRepoRequest,
  ): Response<GitHubRepoDto>

  @PUT("repos/{owner}/{repo}/topics")
  suspend fun replaceTopics(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Body request: TopicsRequest,
  ): Response<TopicsResponse>

  @DELETE("repos/{owner}/{repo}")
  suspend fun deleteRepository(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
  ): Response<Unit>

  @POST("repos/{owner}/{repo}/forks")
  suspend fun forkRepository(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
  ): Response<GitHubRepoDto>

  @GET("user/starred/{owner}/{repo}")
  suspend fun checkStarred(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
  ): Response<Unit>

  @PUT("user/starred/{owner}/{repo}")
  suspend fun starRepository(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
  ): Response<Unit>

  @DELETE("user/starred/{owner}/{repo}")
  suspend fun unstarRepository(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
  ): Response<Unit>

  @GET("repos/{owner}/{repo}/contents/{path}")
  suspend fun getContents(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Path("path", encoded = true) path: String = "",
    @Query("ref") ref: String? = null,
  ): Response<List<RepoContentDto>>

  @GET("repos/{owner}/{repo}/contents/{path}")
  suspend fun getFileContent(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Path("path", encoded = true) path: String,
    @Query("ref") ref: String? = null,
  ): Response<RepoContentDto>

  @GET("repos/{owner}/{repo}/readme")
  suspend fun getReadme(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Query("ref") ref: String? = null,
  ): Response<RepoContentDto>

  @PUT("repos/{owner}/{repo}/contents/{path}")
  suspend fun putFileContent(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Path("path", encoded = true) path: String,
    @Body request: PutFileRequest,
  ): Response<PutFileResponse>

  @retrofit2.http.HTTP(method = "DELETE", path = "repos/{owner}/{repo}/contents/{path}", hasBody = true)
  suspend fun deleteFileContent(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Path("path", encoded = true) path: String,
    @Body request: DeleteFileRequest,
  ): Response<Unit>

  @GET("repos/{owner}/{repo}/branches")
  suspend fun getBranches(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Query("per_page") perPage: Int = 100,
  ): Response<List<BranchDto>>

  @POST("repos/{owner}/{repo}/git/refs")
  suspend fun createRef(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Body request: CreateRefRequest,
  ): Response<ReferenceResponse>

  @GET("repos/{owner}/{repo}/git/ref/heads/{branch}")
  suspend fun getHeadRef(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Path("branch", encoded = true) branch: String,
  ): Response<ReferenceResponse>

  @PATCH("repos/{owner}/{repo}/git/refs/heads/{branch}")
  suspend fun updateHeadRef(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Path("branch", encoded = true) branch: String,
    @Body request: UpdateRefRequest,
  ): Response<ReferenceResponse>

  @POST("repos/{owner}/{repo}/git/blobs")
  suspend fun createBlob(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Body request: GitBlobRequest,
  ): Response<GitBlobResponse>

  @GET("repos/{owner}/{repo}/git/trees/{tree_sha}")
  suspend fun getGitTree(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Path("tree_sha") treeSha: String,
    @Query("recursive") recursive: Int = 1,
  ): Response<GitTreeListResponse>

  @POST("repos/{owner}/{repo}/git/trees")
  suspend fun createTree(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Body request: GitTreeRequest,
  ): Response<GitTreeResponse>

  @POST("repos/{owner}/{repo}/git/commits")
  suspend fun createGitCommit(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Body request: GitCommitRequest,
  ): Response<GitCommitCreateResponse>

  @DELETE("repos/{owner}/{repo}/git/refs/heads/{branch}")
  suspend fun deleteBranchRef(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Path("branch", encoded = true) branch: String,
  ): Response<Unit>

  @GET("repos/{owner}/{repo}/commits")
  suspend fun getCommits(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Query("sha") sha: String? = null,
    @Query("per_page") perPage: Int = 30,
  ): Response<List<CommitListItemDto>>

  @GET("repos/{owner}/{repo}/commits/{ref}")
  suspend fun getCommitDetail(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Path("ref", encoded = true) ref: String,
  ): Response<CommitDetailResponseDto>

  @GET("repos/{owner}/{repo}/issues")
  suspend fun getIssues(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Query("state") state: String = "open",
    @Query("per_page") perPage: Int = 50,
  ): Response<List<IssueDto>>

  @POST("repos/{owner}/{repo}/issues")
  suspend fun createIssue(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Body request: CreateIssueRequest,
  ): Response<IssueDto>

  @PATCH("repos/{owner}/{repo}/issues/{issue_number}")
  suspend fun updateIssue(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Path("issue_number") issueNumber: Int,
    @Body request: UpdateIssueRequest,
  ): Response<IssueDto>

  @GET("repos/{owner}/{repo}/pulls")
  suspend fun getPullRequests(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Query("state") state: String = "open",
    @Query("per_page") perPage: Int = 30,
  ): Response<List<PullRequestDto>>

  @POST("repos/{owner}/{repo}/pulls")
  suspend fun createPullRequest(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Body request: CreatePullRequestRequest,
  ): Response<PullRequestDto>

  @PUT("repos/{owner}/{repo}/pulls/{pull_number}/merge")
  suspend fun mergePullRequest(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Path("pull_number") pullNumber: Int,
    @Body request: MergePullRequestRequest,
  ): Response<MergePullRequestResponse>

  @GET("repos/{owner}/{repo}/actions/runs")
  suspend fun getWorkflowRuns(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Query("per_page") perPage: Int = 20,
  ): Response<WorkflowRunsResponse>

  @POST("repos/{owner}/{repo}/actions/runs/{run_id}/rerun")
  suspend fun rerunWorkflow(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Path("run_id") runId: Long,
  ): Response<Unit>

  @GET("repos/{owner}/{repo}/actions/workflows")
  suspend fun getWorkflows(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
  ): Response<WorkflowsResponse>

  @POST("repos/{owner}/{repo}/actions/workflows/{workflow_id}/dispatches")
  suspend fun dispatchWorkflow(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Path("workflow_id") workflowId: Long,
    @Body request: DispatchWorkflowRequest,
  ): Response<Unit>

  @GET("repos/{owner}/{repo}/actions/runs/{run_id}/artifacts")
  suspend fun getRunArtifacts(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Path("run_id") runId: Long,
    @Query("per_page") perPage: Int = 20,
  ): Response<ArtifactsResponse>

  @GET("repos/{owner}/{repo}/actions/artifacts")
  suspend fun getRepoArtifacts(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Query("per_page") perPage: Int = 20,
  ): Response<ArtifactsResponse>

  @GET("repos/{owner}/{repo}/actions/runs/{run_id}/jobs")
  suspend fun getWorkflowRunJobs(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Path("run_id") runId: Long,
  ): Response<WorkflowJobsResponse>

  @GET("repos/{owner}/{repo}/releases")
  suspend fun getReleases(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Query("per_page") perPage: Int = 20,
  ): Response<List<ReleaseDto>>

  @POST("repos/{owner}/{repo}/releases")
  suspend fun createRelease(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Body request: CreateReleaseRequest,
  ): Response<ReleaseDto>

  @DELETE("repos/{owner}/{repo}/releases/{release_id}")
  suspend fun deleteRelease(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Path("release_id") releaseId: Long,
  ): Response<Unit>

  @GET("repos/{owner}/{repo}/languages")
  suspend fun getRepoLanguages(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
  ): Response<Map<String, Long>>

  @GET("repos/{owner}/{repo}/collaborators")
  suspend fun getCollaborators(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
  ): Response<List<RepoOwnerDto>>

  @GET("gists")
  suspend fun getMyGists(
    @Query("per_page") perPage: Int = 40,
  ): Response<List<GistDto>>

  @GET("users/{username}/gists")
  suspend fun getUserGists(
    @Path("username") username: String,
    @Query("per_page") perPage: Int = 30,
  ): Response<List<GistDto>>

  @GET("gists/{gist_id}")
  suspend fun getGist(
    @Path("gist_id") gistId: String,
  ): Response<GistDto>

  @POST("gists")
  suspend fun createGist(@Body request: CreateGistRequest): Response<GistDto>

  @PATCH("gists/{gist_id}")
  suspend fun updateGist(
    @Path("gist_id") gistId: String,
    @Body request: UpdateGistRequest,
  ): Response<GistDto>

  @DELETE("gists/{gist_id}")
  suspend fun deleteGist(@Path("gist_id") gistId: String): Response<Unit>

  @GET("notifications")
  suspend fun getNotifications(
    @Query("all") includeRead: Boolean = true,
    @Query("per_page") perPage: Int = 40,
  ): Response<List<NotificationDto>>

  @PATCH("notifications/threads/{thread_id}")
  suspend fun markNotificationRead(@Path("thread_id") threadId: String): Response<Unit>

  @PUT("notifications")
  suspend fun markAllNotificationsRead(): Response<Unit>

  @GET("users/{username}/events")
  suspend fun getUserEvents(
    @Path("username") username: String,
    @Query("per_page") perPage: Int = 100,
    @Query("page") page: Int = 1,
  ): Response<List<GitHubEventDto>>

  @GET("user/orgs")
  suspend fun getMyOrgs(): Response<List<GitHubOrgDto>>

  @GET("users/{username}/orgs")
  suspend fun getUserOrgs(@Path("username") username: String): Response<List<GitHubOrgDto>>

  @GET("search/repositories")
  suspend fun searchRepositories(
    @Query("q") query: String,
    @Query("sort") sort: String = "stars",
    @Query("per_page") perPage: Int = 25,
  ): Response<SearchReposResponse>

  @GET("repos/{owner}/{repo}/pages")
  suspend fun getPages(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
  ): Response<PagesDto>

  @POST("repos/{owner}/{repo}/pages")
  suspend fun createPages(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Body request: CreatePagesRequest,
  ): Response<PagesDto>

  @PUT("repos/{owner}/{repo}/pages")
  suspend fun updatePages(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Body request: CreatePagesRequest,
  ): Response<Unit>

  @DELETE("repos/{owner}/{repo}/pages")
  suspend fun deletePages(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
  ): Response<Unit>

  @POST("repos/{owner}/{repo}/pages/builds")
  suspend fun requestPagesBuild(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
  ): Response<PagesBuildDto>

  @GET("user/emails")
  suspend fun getUserEmails(): Response<List<UserEmailDto>>

  @GET("user/keys")
  suspend fun getUserSshKeys(): Response<List<GitHubKeyDto>>

  @POST("user/keys")
  suspend fun createUserSshKey(@Body request: CreateKeyRequest): Response<GitHubKeyDto>

  @DELETE("user/keys/{key_id}")
  suspend fun deleteUserSshKey(@Path("key_id") keyId: Long): Response<Unit>

  @GET("user/ssh_signing_keys")
  suspend fun getUserSshSigningKeys(): Response<List<GitHubKeyDto>>

  @POST("user/ssh_signing_keys")
  suspend fun createUserSshSigningKey(@Body request: CreateKeyRequest): Response<GitHubKeyDto>

  @DELETE("user/ssh_signing_keys/{key_id}")
  suspend fun deleteUserSshSigningKey(@Path("key_id") keyId: Long): Response<Unit>

  @GET("user/gpg_keys")
  suspend fun getUserGpgKeys(): Response<List<GitHubGpgKeyDto>>

  @DELETE("user/gpg_keys/{gpg_key_id}")
  suspend fun deleteUserGpgKey(@Path("gpg_key_id") gpgKeyId: Long): Response<Unit>

  @GET("user/codespaces")
  suspend fun getUserCodespaces(): Response<CodespacesResponse>

  @POST("user/codespaces/{codespace_name}/start")
  suspend fun startCodespace(@Path("codespace_name") codespaceName: String): Response<CodespaceDto>

  @POST("user/codespaces/{codespace_name}/stop")
  suspend fun stopCodespace(@Path("codespace_name") codespaceName: String): Response<CodespaceDto>

  @GET("user/packages")
  suspend fun getUserPackages(
    @Query("package_type") packageType: String = "container",
    @Query("per_page") perPage: Int = 30,
  ): Response<List<GitHubPackageDto>>

  @DELETE("user/packages/{package_type}/{package_name}")
  suspend fun deleteUserPackage(
    @Path("package_type") packageType: String,
    @Path("package_name") packageName: String,
  ): Response<Unit>

  @GET("orgs/{org}/repos")
  suspend fun getOrgRepos(
    @Path("org") org: String,
    @Query("per_page") perPage: Int = 50,
    @Query("sort") sort: String = "updated",
  ): Response<List<GitHubRepoDto>>

  @GET("repos/{owner}/{repo}/hooks")
  suspend fun getRepoHooks(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
  ): Response<List<RepoHookDto>>

  @POST("repos/{owner}/{repo}/hooks")
  suspend fun createRepoHook(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Body request: CreateRepoHookRequest,
  ): Response<RepoHookDto>

  @POST("repos/{owner}/{repo}/hooks/{hook_id}/tests")
  suspend fun pingRepoHook(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Path("hook_id") hookId: Long,
  ): Response<Unit>

  @DELETE("repos/{owner}/{repo}/hooks/{hook_id}")
  suspend fun deleteRepoHook(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Path("hook_id") hookId: Long,
  ): Response<Unit>
}

interface GitHubOAuthService {
  @Headers("Accept: application/json")
  @FormUrlEncoded
  @POST("login/device/code")
  suspend fun requestDeviceCode(
    @Field("client_id") clientId: String,
    @Field("scope") scope: String = GitHubScopeCatalog.OAUTH_DEVICE_FULL_SCOPE,
  ): Response<DeviceCodeResponse>

  @Headers("Accept: application/json")
  @FormUrlEncoded
  @POST("login/oauth/access_token")
  suspend fun pollAccessToken(
    @Field("client_id") clientId: String,
    @Field("device_code") deviceCode: String,
    @Field("grant_type") grantType: String = "urn:ietf:params:oauth:grant-type:device_code",
  ): Response<OAuthTokenResponse>
}
