package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.ChangeType
import com.example.data.local.StagedChangeEntity
import com.example.data.local.ThemeMode
import com.example.data.local.UserPreferences
import com.example.data.remote.GitHubBranch
import com.example.data.remote.GitHubCommitDetail
import com.example.data.remote.GitHubCommitSummary
import com.example.data.remote.GitHubContentItem
import com.example.data.remote.GitHubRepo
import com.example.data.remote.GitHubUser
import com.example.data.repository.GitHubRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class RepoFilter {
    ALL,
    PRIVATE,
    PUBLIC,
}

sealed interface AuthState {
    data object Checking : AuthState
    data object SignedOut : AuthState
    data class Authenticated(val user: GitHubUser) : AuthState
}

data class FileEditorState(
    val filePath: String = "",
    val originalContent: String = "",
    val currentContent: String = "",
    val originalSha: String? = null,
    val isNewFile: Boolean = false,
    val markDeleted: Boolean = false,
    val isLoading: Boolean = false,
    val error: String? = null,
)

data class RepoBrowserState(
    val currentPath: String = "",
    val items: List<GitHubContentItem> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null,
)

data class MainUiState(
    val authState: AuthState = AuthState.Checking,
    val isSigningIn: Boolean = false,
    val authError: String? = null,
    val repos: List<GitHubRepo> = emptyList(),
    val isLoadingRepos: Boolean = false,
    val reposError: String? = null,
    val repoSearchQuery: String = "",
    val repoFilter: RepoFilter = RepoFilter.ALL,
    val selectedRepo: GitHubRepo? = null,
    val branches: List<GitHubBranch> = emptyList(),
    val selectedBranch: String = "main",
    val isLoadingBranches: Boolean = false,
    val isCreatingBranch: Boolean = false,
    val commits: List<GitHubCommitSummary> = emptyList(),
    val isLoadingCommits: Boolean = false,
    val commitsError: String? = null,
    val commitSearchQuery: String = "",
    val selectedCommitDetail: GitHubCommitDetail? = null,
    val isLoadingCommitDetail: Boolean = false,
    val commitDetailError: String? = null,
    val commitTitle: String = "",
    val commitDescription: String = "",
    val isPushing: Boolean = false,
    val browserState: RepoBrowserState = RepoBrowserState(),
    val editorState: FileEditorState? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
class GitPulseViewModel(
    private val repository: GitHubRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    val preferences: StateFlow<UserPreferences> = repository.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserPreferences())

    val stagedChanges: StateFlow<List<StagedChangeEntity>> = _uiState
        .map { state ->
            val repoName = state.selectedRepo?.fullName
            if (repoName != null) repoName to state.selectedBranch else null
        }
        .distinctUntilChanged()
        .flatMapLatest { pair ->
            if (pair == null) {
                flowOf(emptyList())
            } else {
                repository.observeStagedChanges(pair.first, pair.second)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        restoreSession()
    }

    private fun restoreSession() {
        viewModelScope.launch {
            _uiState.update { it.copy(authState = AuthState.Checking) }
            repository.restoreSession()
                .onSuccess { user ->
                    if (user != null) {
                        _uiState.update { it.copy(authState = AuthState.Authenticated(user)) }
                        loadRepositories(restorePrevious = true)
                    } else {
                        _uiState.update { it.copy(authState = AuthState.SignedOut) }
                    }
                }
                .onFailure {
                    _uiState.update { it.copy(authState = AuthState.SignedOut) }
                }
        }
    }

    fun signIn(token: String) {
        if (token.isBlank()) {
            _uiState.update { it.copy(authError = "Введите персональный токен GitHub") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSigningIn = true, authError = null) }
            repository.signInWithToken(token)
                .onSuccess { user ->
                    _uiState.update {
                        it.copy(
                            authState = AuthState.Authenticated(user),
                            isSigningIn = false,
                            authError = null,
                        )
                    }
                    loadRepositories(restorePrevious = true)
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isSigningIn = false,
                            authError = err.message ?: "Не удалось выполнить вход",
                        )
                    }
                }
        }
    }

    fun clearAuthError() {
        _uiState.update { it.copy(authError = null) }
    }

    fun signOut() {
        viewModelScope.launch {
            repository.signOut()
            _uiState.value = MainUiState(authState = AuthState.SignedOut)
        }
    }

    fun loadRepositories(restorePrevious: Boolean = false) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingRepos = true, reposError = null) }
            repository.loadRepos()
                .onSuccess { repos ->
                    val prefs = preferences.value
                    val current = _uiState.value.selectedRepo
                    val targetRepo = when {
                        current != null -> repos.find { it.fullName == current.fullName } ?: current
                        restorePrevious && prefs.lastRepoFullName != null ->
                            repos.find { it.fullName == prefs.lastRepoFullName }
                        else -> repos.firstOrNull()
                    }
                    _uiState.update {
                        it.copy(
                            repos = repos,
                            isLoadingRepos = false,
                            reposError = null,
                        )
                    }
                    if (targetRepo != null && _uiState.value.selectedRepo?.fullName != targetRepo.fullName) {
                        val preferredBranch = if (
                            restorePrevious && prefs.lastRepoFullName == targetRepo.fullName
                        ) {
                            prefs.lastBranchName ?: targetRepo.defaultBranch
                        } else {
                            targetRepo.defaultBranch
                        }
                        selectRepository(targetRepo, preferredBranch)
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoadingRepos = false,
                            reposError = err.message ?: "Не удалось загрузить репозитории",
                        )
                    }
                }
        }
    }

    fun updateRepoSearch(query: String) {
        _uiState.update { it.copy(repoSearchQuery = query) }
    }

    fun updateRepoFilter(filter: RepoFilter) {
        _uiState.update { it.copy(repoFilter = filter) }
    }

    fun updateCommitSearch(query: String) {
        _uiState.update { it.copy(commitSearchQuery = query) }
    }

    fun selectRepository(repo: GitHubRepo, branchOverride: String? = null) {
        val branch = branchOverride ?: repo.defaultBranch
        _uiState.update {
            it.copy(
                selectedRepo = repo,
                selectedBranch = branch,
                branches = emptyList(),
                commits = emptyList(),
                selectedCommitDetail = null,
                commitSearchQuery = "",
                browserState = RepoBrowserState(),
            )
        }
        viewModelScope.launch {
            repository.saveLastSelection(repo.fullName, branch)
        }
        loadBranches(repo)
        loadCommits(repo, branch)
    }

    fun selectBranch(branchName: String) {
        val repo = _uiState.value.selectedRepo ?: return
        _uiState.update {
            it.copy(
                selectedBranch = branchName,
                selectedCommitDetail = null,
                browserState = RepoBrowserState(),
            )
        }
        viewModelScope.launch {
            repository.saveLastSelection(repo.fullName, branchName)
        }
        loadCommits(repo, branchName)
    }

    private fun loadBranches(repo: GitHubRepo) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingBranches = true) }
            repository.loadBranches(repo.owner.login, repo.name)
                .onSuccess { list ->
                    _uiState.update { it.copy(branches = list, isLoadingBranches = false) }
                }
                .onFailure {
                    _uiState.update { it.copy(isLoadingBranches = false) }
                }
        }
    }

    fun createBranch(newBranchName: String, onDone: (Boolean) -> Unit) {
        val state = _uiState.value
        val repo = state.selectedRepo ?: return
        val currentBranchObj = state.branches.find { it.name == state.selectedBranch }
            ?: state.branches.find { it.name == repo.defaultBranch }
            ?: state.branches.firstOrNull()
        val baseSha = currentBranchObj?.commit?.sha
        if (baseSha == null) {
            _snackbarEvents.tryEmit("Нельзя создать ветку: репозиторий пока пуст")
            onDone(false)
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isCreatingBranch = true) }
            repository.createBranch(repo.owner.login, repo.name, newBranchName, baseSha)
                .onSuccess {
                    val trimmed = newBranchName.trim()
                    _uiState.update { it.copy(isCreatingBranch = false) }
                    _snackbarEvents.tryEmit("Ветка «$trimmed» создана")
                    loadBranches(repo)
                    selectBranch(trimmed)
                    onDone(true)
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isCreatingBranch = false) }
                    _snackbarEvents.tryEmit(err.message ?: "Не удалось создать ветку")
                    onDone(false)
                }
        }
    }

    fun refreshCommits() {
        val state = _uiState.value
        val repo = state.selectedRepo ?: return
        loadCommits(repo, state.selectedBranch)
    }

    private fun loadCommits(repo: GitHubRepo, branch: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingCommits = true, commitsError = null) }
            repository.loadCommits(repo.owner.login, repo.name, branch)
                .onSuccess { commits ->
                    _uiState.update {
                        it.copy(
                            commits = commits,
                            isLoadingCommits = false,
                            commitsError = null,
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoadingCommits = false,
                            commitsError = err.message ?: "Не удалось загрузить историю",
                        )
                    }
                }
        }
    }

    fun loadCommitDetail(sha: String) {
        val repo = _uiState.value.selectedRepo ?: return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoadingCommitDetail = true,
                    commitDetailError = null,
                    selectedCommitDetail = null,
                )
            }
            repository.loadCommitDetail(repo.owner.login, repo.name, sha)
                .onSuccess { detail ->
                    _uiState.update {
                        it.copy(
                            selectedCommitDetail = detail,
                            isLoadingCommitDetail = false,
                            commitDetailError = null,
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoadingCommitDetail = false,
                            commitDetailError = err.message ?: "Не удалось загрузить детали коммита",
                        )
                    }
                }
        }
    }

    fun clearCommitDetail() {
        _uiState.update { it.copy(selectedCommitDetail = null, commitDetailError = null) }
    }

    fun browseDirectory(path: String) {
        val state = _uiState.value
        val repo = state.selectedRepo ?: return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    browserState = RepoBrowserState(
                        currentPath = path,
                        isLoading = true,
                    ),
                )
            }
            repository.listDirectory(repo.owner.login, repo.name, path, state.selectedBranch)
                .onSuccess { items ->
                    _uiState.update {
                        it.copy(
                            browserState = RepoBrowserState(
                                currentPath = path,
                                items = items,
                                isLoading = false,
                            ),
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            browserState = RepoBrowserState(
                                currentPath = path,
                                isLoading = false,
                                error = err.message ?: "Не удалось загрузить список файлов",
                            ),
                        )
                    }
                }
        }
    }

    fun openNewFileEditor(suggestedDir: String = "") {
        val prefix = if (suggestedDir.isNotBlank()) "${suggestedDir.trimEnd('/')}/" else ""
        _uiState.update {
            it.copy(
                editorState = FileEditorState(
                    filePath = prefix,
                    originalContent = "",
                    currentContent = "",
                    isNewFile = true,
                ),
            )
        }
    }

    fun openRepoFileEditor(path: String) {
        val state = _uiState.value
        val repo = state.selectedRepo ?: return
        val existingStaged = stagedChanges.value.find { it.filePath == path }
        if (existingStaged != null) {
            openStagedFileEditor(existingStaged)
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    editorState = FileEditorState(
                        filePath = path,
                        isNewFile = false,
                        isLoading = true,
                    ),
                )
            }
            repository.readFileUtf8(repo.owner.login, repo.name, path, state.selectedBranch)
                .onSuccess { (content, sha) ->
                    _uiState.update {
                        it.copy(
                            editorState = FileEditorState(
                                filePath = path,
                                originalContent = content,
                                currentContent = content,
                                originalSha = sha,
                                isNewFile = false,
                                isLoading = false,
                            ),
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            editorState = FileEditorState(
                                filePath = path,
                                isLoading = false,
                                error = err.message ?: "Не удалось открыть файл",
                            ),
                        )
                    }
                }
        }
    }

    fun openStagedFileEditor(change: StagedChangeEntity) {
        _uiState.update {
            it.copy(
                editorState = FileEditorState(
                    filePath = change.filePath,
                    originalContent = change.originalContent,
                    currentContent = change.newContent,
                    originalSha = change.originalSha,
                    isNewFile = change.changeType == ChangeType.ADD.name,
                    markDeleted = change.changeType == ChangeType.DELETE.name,
                ),
            )
        }
    }

    fun updateEditorPath(path: String) {
        _uiState.update { st ->
            st.copy(editorState = st.editorState?.copy(filePath = path, error = null))
        }
    }

    fun updateEditorContent(content: String) {
        _uiState.update { st ->
            st.copy(editorState = st.editorState?.copy(currentContent = content, error = null))
        }
    }

    fun toggleEditorDelete(delete: Boolean) {
        _uiState.update { st ->
            st.copy(editorState = st.editorState?.copy(markDeleted = delete, error = null))
        }
    }

    fun dismissEditor() {
        _uiState.update { it.copy(editorState = null) }
    }

    fun saveEditorToStage(onSaved: () -> Unit) {
        val state = _uiState.value
        val repo = state.selectedRepo ?: return
        val editor = state.editorState ?: return
        val changeType = when {
            editor.markDeleted && !editor.isNewFile -> ChangeType.DELETE
            editor.isNewFile -> ChangeType.ADD
            else -> ChangeType.MODIFY
        }
        viewModelScope.launch {
            repository.stageChange(
                repoFullName = repo.fullName,
                branch = state.selectedBranch,
                rawPath = editor.filePath,
                changeType = changeType,
                originalContent = editor.originalContent,
                newContent = editor.currentContent,
                originalSha = editor.originalSha,
            ).onSuccess {
                _uiState.update { it.copy(editorState = null) }
                _snackbarEvents.tryEmit("Файл добавлен в коммит")
                onSaved()
            }.onFailure { err ->
                _uiState.update { st ->
                    st.copy(editorState = st.editorState?.copy(error = err.message))
                }
            }
        }
    }

    fun removeStagedChange(id: Long) {
        viewModelScope.launch {
            repository.removeStagedChange(id)
        }
    }

    fun updateCommitTitle(title: String) {
        _uiState.update { it.copy(commitTitle = title) }
    }

    fun updateCommitDescription(desc: String) {
        _uiState.update { it.copy(commitDescription = desc) }
    }

    fun appendCommitPrefix(prefix: String) {
        _uiState.update { state ->
            val current = state.commitTitle.trimStart()
            val cleaned = current.replace(Regex("^(feat|fix|docs|refactor|chore|style):\\s*"), "")
            state.copy(commitTitle = "$prefix $cleaned")
        }
    }

    fun commitAndPush() {
        val state = _uiState.value
        val repo = state.selectedRepo ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isPushing = true) }
            repository.commitAndPush(
                owner = repo.owner.login,
                repo = repo.name,
                branch = state.selectedBranch,
                title = state.commitTitle,
                description = state.commitDescription,
            ).onSuccess { response ->
                val short = response.sha.take(7)
                _uiState.update {
                    it.copy(
                        isPushing = false,
                        commitTitle = "",
                        commitDescription = "",
                    )
                }
                _snackbarEvents.tryEmit("Успешно отправлено в ${state.selectedBranch} ($short)")
                loadBranches(repo)
                loadCommits(repo, state.selectedBranch)
            }.onFailure { err ->
                _uiState.update { it.copy(isPushing = false) }
                _snackbarEvents.tryEmit(err.message ?: "Не удалось выполнить push")
            }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { repository.setThemeMode(mode) }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch { repository.setDynamicColor(enabled) }
    }

    class Factory(private val repository: GitHubRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return GitPulseViewModel(repository) as T
        }
    }
}
