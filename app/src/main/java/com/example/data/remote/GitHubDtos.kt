package com.example.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class GitHubUser(
    val login: String,
    val name: String? = null,
    @Json(name = "avatar_url") val avatarUrl: String,
    val bio: String? = null,
    @Json(name = "public_repos") val publicRepos: Int = 0,
    @Json(name = "total_private_repos") val totalPrivateRepos: Int? = null,
    val followers: Int = 0,
    val following: Int = 0,
    @Json(name = "html_url") val htmlUrl: String = "",
)

@JsonClass(generateAdapter = true)
data class GitHubOwner(
    val login: String,
    @Json(name = "avatar_url") val avatarUrl: String = "",
)

@JsonClass(generateAdapter = true)
data class GitHubRepo(
    val id: Long,
    val name: String,
    @Json(name = "full_name") val fullName: String,
    val owner: GitHubOwner,
    val description: String? = null,
    @Json(name = "private") val isPrivate: Boolean = false,
    @Json(name = "default_branch") val defaultBranch: String = "main",
    val language: String? = null,
    @Json(name = "stargazers_count") val stargazersCount: Int = 0,
    @Json(name = "forks_count") val forksCount: Int = 0,
    @Json(name = "updated_at") val updatedAt: String = "",
    @Json(name = "html_url") val htmlUrl: String = "",
)

@JsonClass(generateAdapter = true)
data class GitHubBranchCommit(
    val sha: String,
)

@JsonClass(generateAdapter = true)
data class GitHubBranch(
    val name: String,
    val commit: GitHubBranchCommit,
    val protected: Boolean = false,
)

@JsonClass(generateAdapter = true)
data class GitHubCommitAuthorInfo(
    val name: String = "",
    val email: String = "",
    val date: String = "",
)

@JsonClass(generateAdapter = true)
data class GitHubCommitBody(
    val message: String,
    val author: GitHubCommitAuthorInfo? = null,
    val committer: GitHubCommitAuthorInfo? = null,
)

@JsonClass(generateAdapter = true)
data class GitHubCommitStats(
    val additions: Int = 0,
    val deletions: Int = 0,
    val total: Int = 0,
)

@JsonClass(generateAdapter = true)
data class GitHubCommitParent(
    val sha: String,
)

@JsonClass(generateAdapter = true)
data class GitHubCommitSummary(
    val sha: String,
    val commit: GitHubCommitBody,
    val author: GitHubOwner? = null,
    @Json(name = "html_url") val htmlUrl: String = "",
    val parents: List<GitHubCommitParent> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class GitHubCommitFile(
    val filename: String,
    val status: String,
    val additions: Int = 0,
    val deletions: Int = 0,
    val changes: Int = 0,
    val patch: String? = null,
)

@JsonClass(generateAdapter = true)
data class GitHubCommitDetail(
    val sha: String,
    val commit: GitHubCommitBody,
    val author: GitHubOwner? = null,
    @Json(name = "html_url") val htmlUrl: String = "",
    val stats: GitHubCommitStats? = null,
    val files: List<GitHubCommitFile> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class GitHubContentItem(
    val name: String,
    val path: String,
    val type: String, // "file" or "dir"
    val sha: String,
    val size: Long = 0,
    val content: String? = null,
    val encoding: String? = null,
)

@JsonClass(generateAdapter = true)
data class GitRefResponse(
    val ref: String,
    @Json(name = "object") val obj: GitRefObject,
)

@JsonClass(generateAdapter = true)
data class GitRefObject(
    val sha: String,
    val type: String = "commit",
)

@JsonClass(generateAdapter = true)
data class GitCommitObjectResponse(
    val sha: String,
    val tree: GitTreeRef,
)

@JsonClass(generateAdapter = true)
data class GitTreeRef(
    val sha: String,
)

@JsonClass(generateAdapter = true)
data class CreateBlobRequest(
    val content: String,
    val encoding: String = "utf-8",
)

@JsonClass(generateAdapter = true)
data class CreateBlobResponse(
    val sha: String,
)

@JsonClass(generateAdapter = true)
data class CreateTreeResponse(
    val sha: String,
)

@JsonClass(generateAdapter = true)
data class CreateCommitRequest(
    val message: String,
    val tree: String,
    val parents: List<String>,
)

@JsonClass(generateAdapter = true)
data class CreateCommitResponse(
    val sha: String,
    @Json(name = "html_url") val htmlUrl: String = "",
)

@JsonClass(generateAdapter = true)
data class UpdateRefRequest(
    val sha: String,
    val force: Boolean = false,
)

@JsonClass(generateAdapter = true)
data class CreateRefRequest(
    val ref: String,
    val sha: String,
)
