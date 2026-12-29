package com.example.data.repository

import android.net.Uri
import android.util.Base64
import com.example.data.local.ChangeType
import com.example.data.local.PreferencesStore
import com.example.data.local.StagedChangeDao
import com.example.data.local.StagedChangeEntity
import com.example.data.remote.CreateBlobRequest
import com.example.data.remote.CreateCommitRequest
import com.example.data.remote.CreateCommitResponse
import com.example.data.remote.CreateRefRequest
import com.example.data.remote.GitHubApiService
import com.example.data.remote.GitHubBranch
import com.example.data.remote.GitHubCommitDetail
import com.example.data.remote.GitHubCommitSummary
import com.example.data.remote.GitHubContentItem
import com.example.data.remote.GitHubRepo
import com.example.data.remote.GitHubTokenHolder
import com.example.data.remote.GitHubUser
import com.example.data.remote.UpdateRefRequest
import com.example.util.FormatUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import retrofit2.HttpException
import java.io.IOException

class GitHubRepository(
    private val api: GitHubApiService,
    private val tokenHolder: GitHubTokenHolder,
    private val preferencesStore: PreferencesStore,
    private val stagedChangeDao: StagedChangeDao,
) {
    val preferencesFlow = preferencesStore.preferencesFlow

    fun observeStagedChanges(repoFullName: String, branch: String): Flow<List<StagedChangeEntity>> =
        stagedChangeDao.observeChanges(repoFullName, branch)

    suspend fun restoreSession(): Result<GitHubUser?> = withContext(Dispatchers.IO) {
        val savedToken = preferencesStore.readToken() ?: return@withContext Result.success(null)
        tokenHolder.token = savedToken
        runCatching {
            api.getCurrentUser()
        }.onFailure { err ->
            if (err is HttpException && (err.code() == 401 || err.code() == 403)) {
                tokenHolder.token = null
                preferencesStore.clearToken()
            }
        }
    }

    suspend fun signInWithToken(rawToken: String): Result<GitHubUser> = withContext(Dispatchers.IO) {
        val cleaned = rawToken.trim()
        if (cleaned.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Введите токен"))
        }
        val previous = tokenHolder.token
        tokenHolder.token = cleaned
        try {
            val user = api.getCurrentUser()
            preferencesStore.saveToken(cleaned)
            Result.success(user)
        } catch (t: Throwable) {
            tokenHolder.token = previous
            Result.failure(mapError(t))
        }
    }

    suspend fun signOut() = withContext(Dispatchers.IO) {
        tokenHolder.token = null
        preferencesStore.clearToken()
    }

    suspend fun loadRepos(): Result<List<GitHubRepo>> = withContext(Dispatchers.IO) {
        safeCall { api.getUserRepos() }
    }

    suspend fun loadBranches(owner: String, repo: String): Result<List<GitHubBranch>> =
        withContext(Dispatchers.IO) {
            safeCall { api.getBranches(owner, repo) }
        }

    suspend fun createBranch(
        owner: String,
        repo: String,
        newBranchName: String,
        baseBranchSha: String,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val trimmed = newBranchName.trim()
        if (!FormatUtils.isValidBranchName(trimmed)) {
            return@withContext Result.failure(
                IllegalArgumentException("Некорректное имя ветки. Используйте латиницу, цифры, -, _, /"),
            )
        }
        safeCall {
            api.createRef(
                owner = owner,
                repo = repo,
                request = CreateRefRequest(
                    ref = "refs/heads/$trimmed",
                    sha = baseBranchSha,
                ),
            )
            Unit
        }
    }

    suspend fun loadCommits(
        owner: String,
        repo: String,
        branch: String,
    ): Result<List<GitHubCommitSummary>> = withContext(Dispatchers.IO) {
        try {
            val commits = api.getCommits(owner, repo, sha = branch, perPage = 40)
            Result.success(commits)
        } catch (http: HttpException) {
            // GitHub returns 409 when a repository is completely empty
            if (http.code() == 409) {
                Result.success(emptyList())
            } else {
                Result.failure(mapError(http))
            }
        } catch (t: Throwable) {
            Result.failure(mapError(t))
        }
    }

    suspend fun loadCommitDetail(
        owner: String,
        repo: String,
        sha: String,
    ): Result<GitHubCommitDetail> = withContext(Dispatchers.IO) {
        safeCall { api.getCommitDetail(owner, repo, sha) }
    }

    suspend fun listDirectory(
        owner: String,
        repo: String,
        path: String,
        branch: String,
    ): Result<List<GitHubContentItem>> = withContext(Dispatchers.IO) {
        try {
            val encodedPath = encodePathSegments(path)
            val items = api.getDirectoryContents(owner, repo, encodedPath, branch)
            val sorted = items.sortedWith(
                compareByDescending<GitHubContentItem> { it.type == "dir" }
                    .thenBy { it.name.lowercase() },
            )
            Result.success(sorted)
        } catch (http: HttpException) {
            if (http.code() == 404 && path.isEmpty()) {
                Result.success(emptyList())
            } else {
                Result.failure(mapError(http))
            }
        } catch (t: Throwable) {
            Result.failure(mapError(t))
        }
    }

    suspend fun readFileUtf8(
        owner: String,
        repo: String,
        path: String,
        branch: String,
    ): Result<Pair<String, String>> = withContext(Dispatchers.IO) {
        safeCall {
            val encodedPath = encodePathSegments(path)
            val item = api.getFileContent(owner, repo, encodedPath, branch)
            val rawBase64 = item.content.orEmpty().replace("\n", "").replace("\r", "")
            val decoded = if (rawBase64.isEmpty()) {
                ""
            } else {
                val bytes = Base64.decode(rawBase64, Base64.DEFAULT)
                if (looksBinary(bytes)) {
                    throw IllegalStateException("Бинарный файл нельзя редактировать в текстовом редакторе")
                }
                String(bytes, Charsets.UTF_8)
            }
            decoded to item.sha
        }
    }

    suspend fun stageChange(
        repoFullName: String,
        branch: String,
        rawPath: String,
        changeType: ChangeType,
        originalContent: String,
        newContent: String,
        originalSha: String?,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val normalized = FormatUtils.normalizeRepoPath(rawPath)
        if (!FormatUtils.isValidRelativeFilePath(normalized)) {
            return@withContext Result.failure(
                IllegalArgumentException("Укажите корректный относительный путь к файлу"),
            )
        }
        val existing = stagedChangeDao.findByPath(repoFullName, branch, normalized)
        val effectiveType = when {
            existing?.changeType == ChangeType.ADD.name && changeType == ChangeType.MODIFY ->
                ChangeType.ADD

            else -> changeType
        }
        stagedChangeDao.upsert(
            StagedChangeEntity(
                id = existing?.id ?: 0,
                repoFullName = repoFullName,
                branch = branch,
                filePath = normalized,
                changeType = effectiveType.name,
                originalContent = existing?.originalContent ?: originalContent,
                newContent = newContent,
                originalSha = existing?.originalSha ?: originalSha,
                updatedAt = System.currentTimeMillis(),
            ),
        )
        Result.success(Unit)
    }

    suspend fun removeStagedChange(id: Long) = withContext(Dispatchers.IO) {
        stagedChangeDao.deleteById(id)
    }

    /**
     * Performs a real atomic multi-file commit & push via the GitHub Git Data API.
     */
    suspend fun commitAndPush(
        owner: String,
        repo: String,
        branch: String,
        title: String,
        description: String,
    ): Result<CreateCommitResponse> = withContext(Dispatchers.IO) {
        val fullName = "$owner/$repo"
        val staged = stagedChangeDao.getChanges(fullName, branch)
        if (staged.isEmpty()) {
            return@withContext Result.failure(IllegalStateException("Нет подготовленных файлов для коммита"))
        }
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Введите сообщение коммита"))
        }
        val fullMessage = buildString {
            append(cleanTitle)
            val body = description.trim()
            if (body.isNotEmpty()) {
                append("\n\n")
                append(body)
            }
        }

        safeCall {
            val encodedBranch = encodePathSegments(branch)
            val ref = api.getBranchRef(owner, repo, encodedBranch)
            val headSha = ref.obj.sha
            val headCommit = api.getGitCommit(owner, repo, headSha)
            val baseTreeSha = headCommit.tree.sha

            val treeArray = JSONArray()
            for (change in staged) {
                val entry = JSONObject().apply {
                    put("path", change.filePath)
                    put("mode", "100644")
                    put("type", "blob")
                    if (change.changeType == ChangeType.DELETE.name) {
                        put("sha", JSONObject.NULL)
                    } else {
                        val blob = api.createBlob(
                            owner = owner,
                            repo = repo,
                            request = CreateBlobRequest(content = change.newContent, encoding = "utf-8"),
                        )
                        put("sha", blob.sha)
                    }
                }
                treeArray.put(entry)
            }

            val treePayload = JSONObject().apply {
                put("base_tree", baseTreeSha)
                put("tree", treeArray)
            }.toString()

            val createdTree = api.createTree(
                owner = owner,
                repo = repo,
                body = treePayload.toRequestBody("application/json; charset=utf-8".toMediaType()),
            )

            val createdCommit = api.createCommit(
                owner = owner,
                repo = repo,
                request = CreateCommitRequest(
                    message = fullMessage,
                    tree = createdTree.sha,
                    parents = listOf(headSha),
                ),
            )

            api.updateBranchRef(
                owner = owner,
                repo = repo,
                branch = encodedBranch,
                request = UpdateRefRequest(sha = createdCommit.sha, force = false),
            )

            stagedChangeDao.clearForBranch(fullName, branch)
            createdCommit
        }
    }

    suspend fun setThemeMode(mode: com.example.data.local.ThemeMode) {
        preferencesStore.setThemeMode(mode)
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        preferencesStore.setDynamicColor(enabled)
    }

    suspend fun saveLastSelection(repoFullName: String, branchName: String) {
        preferencesStore.saveLastSelection(repoFullName, branchName)
    }

    private suspend fun <T> safeCall(block: suspend () -> T): Result<T> = try {
        Result.success(block())
    } catch (t: Throwable) {
        Result.failure(mapError(t))
    }

    private fun mapError(throwable: Throwable): Exception = when (throwable) {
        is HttpException -> {
            val message = when (throwable.code()) {
                401 -> "Недействительный токен GitHub или срок действия истёк"
                403 -> "Недостаточно прав токена (нужно repo / Contents write) или превышен лимит запросов"
                404 -> "Репозиторий, ветка или файл не найдены"
                409 -> "Конфликт ветки: обновите историю и повторите пуш"
                422 -> "GitHub отклонил запрос. Проверьте имя ветки, путь и права доступа"
                else -> "Ошибка GitHub API (${throwable.code()})"
            }
            IllegalStateException(message, throwable)
        }

        is IOException -> IllegalStateException("Ошибка сети. Проверьте подключение к интернету", throwable)
        is IllegalArgumentException -> throwable
        is IllegalStateException -> throwable
        else -> IllegalStateException(throwable.localizedMessage ?: "Неизвестная ошибка", throwable)
    }

    private fun encodePathSegments(rawPath: String): String {
        val cleaned = rawPath.trim('/')
        if (cleaned.isEmpty()) return ""
        return cleaned.split('/').joinToString("/") { segment -> Uri.encode(segment) }
    }

    private fun looksBinary(bytes: ByteArray): Boolean {
        val sample = bytes.take(1024)
        return sample.any { it == 0.toByte() }
    }
}
