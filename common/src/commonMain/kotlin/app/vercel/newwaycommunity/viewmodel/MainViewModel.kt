package app.vercel.newwaycommunity.viewmodel

import app.vercel.newwaycommunity.data.NwcRepository
import app.vercel.newwaycommunity.model.Game
import app.vercel.newwaycommunity.model.GithubReleaseInfo
import app.vercel.newwaycommunity.model.NwcConstants
import app.vercel.newwaycommunity.platform.PlatformSettings
import app.vercel.newwaycommunity.platform.observeConnectivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class CatalogViewMode {
    HOME,
    SECTION,
    FAVORITES
}

class MainViewModel {

    private val viewModelScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val repository = NwcRepository()

    private val _allGames = MutableStateFlow<List<Game>>(emptyList())
    val allGames: StateFlow<List<Game>> = _allGames.asStateFlow()

    private val _genreSuggestions = MutableStateFlow<List<String>>(emptyList())
    val genreSuggestions: StateFlow<List<String>> = _genreSuggestions.asStateFlow()

    private val _devSuggestions = MutableStateFlow<List<String>>(emptyList())
    val devSuggestions: StateFlow<List<String>> = _devSuggestions.asStateFlow()

    private val _portSuggestions = MutableStateFlow<List<String>>(emptyList())
    val portSuggestions: StateFlow<List<String>> = _portSuggestions.asStateFlow()

    private val _viewMode = MutableStateFlow(CatalogViewMode.HOME)
    val viewMode: StateFlow<CatalogViewMode> = _viewMode.asStateFlow()

    private val _currentSection = MutableStateFlow(NwcConstants.SECTIONS.first())
    val currentSection: StateFlow<String> = _currentSection.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedGenre = MutableStateFlow("Todos")
    val selectedGenre: StateFlow<String> = _selectedGenre.asStateFlow()

    private val _favorites = MutableStateFlow(PlatformSettings.getStringSet("favorite_ids"))
    val favorites: StateFlow<Set<String>> = _favorites.asStateFlow()

    private val _selectedThemeMode = MutableStateFlow(PlatformSettings.getInt("theme_mode", 1))
    val selectedThemeMode: StateFlow<Int> = _selectedThemeMode.asStateFlow()

    private val _monetEnabled = MutableStateFlow(PlatformSettings.getBoolean("monet_enabled", true))
    val monetEnabled: StateFlow<Boolean> = _monetEnabled.asStateFlow()

    private val _isOnline = MutableStateFlow(true)
    val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _isAdminActive = MutableStateFlow(false)
    val isAdminActive: StateFlow<Boolean> = _isAdminActive.asStateFlow()

    private val _gateTicket = MutableStateFlow<String?>(null)
    val gateTicket: StateFlow<String?> = _gateTicket.asStateFlow()

    private val _adminBusy = MutableStateFlow(false)
    val adminBusy: StateFlow<Boolean> = _adminBusy.asStateFlow()

    private val _adminError = MutableStateFlow<String?>(null)
    val adminError: StateFlow<String?> = _adminError.asStateFlow()

    private val _pendingDeepLinkId = MutableStateFlow<String?>(null)
    val pendingDeepLinkId: StateFlow<String?> = _pendingDeepLinkId.asStateFlow()

    val sectionGames: StateFlow<List<Game>> = combine(
        _allGames,
        _currentSection,
        _viewMode,
        _favorites
    ) { all, section, mode, favIds ->
        when (mode) {
            CatalogViewMode.FAVORITES -> all.filter { it.id in favIds }
            CatalogViewMode.SECTION -> all.filter { it.category.equals(section, ignoreCase = true) }
            CatalogViewMode.HOME -> all
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val sectionGenres: StateFlow<List<String>> = sectionGames.combine(_currentSection) { list, _ ->
        val genres = list.mapNotNull { it.genre.trim().takeIf { g -> g.isNotEmpty() } }
            .distinct()
            .sorted()
        listOf("Todos") + genres
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), listOf("Todos"))

    val filteredGames: StateFlow<List<Game>> = combine(
        _allGames,
        sectionGames,
        _searchQuery,
        _selectedGenre,
        _viewMode
    ) { all, secList, query, genre, mode ->
        val base = if (query.isNotBlank() && mode != CatalogViewMode.FAVORITES) {
            all
        } else {
            secList
        }
        var filtered = base
        if (genre != "Todos" && query.isBlank()) {
            filtered = filtered.filter { it.genre.equals(genre, ignoreCase = true) }
        }
        if (query.isNotBlank()) {
            val q = query.trim()
            filtered = filtered.filter { it.name.contains(q, ignoreCase = true) }
        }
        filtered
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val liveUnsubscribers = mutableListOf<() -> Unit>()

    init {
        viewModelScope.launch {
            if (repository.verifyAdminSession()) {
                _isAdminActive.value = true
                startLiveListeners()
            }
        }

        viewModelScope.launch {
            observeConnectivity().distinctUntilChanged().collect { online ->
                val wasOffline = !_isOnline.value
                _isOnline.value = online
                if (online && (wasOffline || _allGames.value.isEmpty())) {
                    refreshCatalog()
                } else if (!online) {
                    _isLoading.value = false
                }
            }
        }
    }

    fun refreshCatalog(force: Boolean = false) {
        if (!_isOnline.value) {
            _isLoading.value = false
            return
        }
        if (!force && _isAdminActive.value && liveUnsubscribers.isNotEmpty()) {
            _isLoading.value = false
            return
        }
        viewModelScope.launch {
            _isLoading.value = true
            val apiResult = repository.fetchCatalogFromApi()
            val payload = if (apiResult.isSuccess) {
                apiResult.getOrNull()
            } else {
                repository.fetchCatalogFromFirestore().getOrNull()
            }
            if (payload != null) {
                _allGames.value = payload.games
                _genreSuggestions.value = payload.genres
                _devSuggestions.value = payload.devs
                _portSuggestions.value = payload.ports
            }
            _isLoading.value = false
        }
    }

    private fun startLiveListeners() {
        stopLiveListeners()
        liveUnsubscribers.add(
            repository.observeFirestoreGames { games ->
                _allGames.value = games
                _isLoading.value = false
            }
        )
        liveUnsubscribers.add(
            repository.observeSuggestionCollection("genres") { _genreSuggestions.value = it }
        )
        liveUnsubscribers.add(
            repository.observeSuggestionCollection("devs") { _devSuggestions.value = it }
        )
        liveUnsubscribers.add(
            repository.observeSuggestionCollection("ports") { _portSuggestions.value = it }
        )
    }

    private fun stopLiveListeners() {
        liveUnsubscribers.forEach { it() }
        liveUnsubscribers.clear()
    }

    fun clear() {
        stopLiveListeners()
        viewModelScope.cancel()
    }

    fun setPendingDeepLinkId(id: String?) {
        _pendingDeepLinkId.value = id
    }

    fun selectHome() {
        _viewMode.value = CatalogViewMode.HOME
        _selectedGenre.value = "Todos"
        _searchQuery.value = ""
    }

    fun selectSection(section: String) {
        _viewMode.value = CatalogViewMode.SECTION
        _currentSection.value = section
        _selectedGenre.value = "Todos"
    }

    fun selectFavorites() {
        if (_viewMode.value == CatalogViewMode.FAVORITES) {
            _viewMode.value = CatalogViewMode.HOME
        } else {
            _viewMode.value = CatalogViewMode.FAVORITES
        }
        _selectedGenre.value = "Todos"
    }

    fun trySecretAdminSearch(query: String, onGateUnlocked: () -> Unit) {
        val raw = query.trim()
        if (raw.length < 6 || raw.length > 200) return
        val hasMatch = _allGames.value.any { it.name.contains(raw, ignoreCase = true) }
        if (hasMatch) return
        viewModelScope.launch {
            val res = repository.requestAdminGate(raw)
            res.onSuccess { ticket ->
                _gateTicket.value = ticket
                _searchQuery.value = ""
                onGateUnlocked()
            }
        }
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setSelectedGenre(genre: String) {
        _selectedGenre.value = genre
    }

    fun toggleFavorite(gameId: String) {
        val current = _favorites.value.toMutableSet()
        if (!current.add(gameId)) {
            current.remove(gameId)
        }
        _favorites.value = current
        PlatformSettings.putStringSet("favorite_ids", current)
    }

    fun setThemeMode(mode: Int) {
        _selectedThemeMode.value = mode
        PlatformSettings.putInt("theme_mode", mode)
    }

    fun setMonetEnabled(enabled: Boolean) {
        _monetEnabled.value = enabled
        PlatformSettings.putBoolean("monet_enabled", enabled)
    }

    // ===== Admin Auth Actions =====

    fun clearAdminError() {
        _adminError.value = null
    }

    fun resetGateTicket() {
        _gateTicket.value = null
        _adminError.value = null
    }

    fun submitAdminKeyword(keyword: String) {
        if (keyword.isBlank()) {
            _adminError.value = "Digite a palavra-chave."
            return
        }
        viewModelScope.launch {
            _adminBusy.value = true
            _adminError.value = null
            val res = repository.requestAdminGate(keyword.trim())
            res.onSuccess { ticket ->
                _gateTicket.value = ticket
            }.onFailure { err ->
                _adminError.value = err.message ?: "Palavra-chave incorreta."
            }
            _adminBusy.value = false
        }
    }

    fun signInAdmin(email: String, password: String, onSuccess: () -> Unit) {
        val ticket = _gateTicket.value
        if (ticket.isNullOrBlank()) {
            _adminError.value = "Valide a palavra-chave primeiro."
            return
        }
        if (email.isBlank() || password.isBlank()) {
            _adminError.value = "Preencha e-mail e senha."
            return
        }
        viewModelScope.launch {
            _adminBusy.value = true
            _adminError.value = null
            val res = repository.signInAndUnlockAdmin(email, password, ticket)
            res.onSuccess {
                _gateTicket.value = null
                _isAdminActive.value = true
                startLiveListeners()
                onSuccess()
            }.onFailure { err ->
                _gateTicket.value = null
                _adminError.value = err.message ?: "Erro ao autenticar."
            }
            _adminBusy.value = false
        }
    }

    fun logoutAdmin() {
        viewModelScope.launch {
            repository.logoutAdmin()
            stopLiveListeners()
            _isAdminActive.value = false
            _gateTicket.value = null
            refreshCatalog()
        }
    }

    // ===== Admin CRUD Actions =====

    fun saveGame(game: Game, existing: Game?, onResult: (Boolean, String?) -> Unit) {
        viewModelScope.launch {
            val res = repository.saveGame(game, existing)
            res.onSuccess {
                onResult(true, null)
            }.onFailure { err ->
                onResult(false, err.message ?: "Erro ao salvar.")
            }
        }
    }

    fun togglePin(game: Game, onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val res = repository.togglePin(game)
            onResult(res.isSuccess)
        }
    }

    fun deleteGame(gameId: String, onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val res = repository.deleteGame(gameId)
            onResult(res.isSuccess)
        }
    }

    fun resendSocial(game: Game, onResult: (String) -> Unit) {
        viewModelScope.launch {
            val discordRes = repository.postToDiscord(game)
            repository.postToTelegram(game)
            onResult(discordRes)
        }
    }

    fun sendDirectDiscord(game: Game, onResult: (String) -> Unit) {
        viewModelScope.launch {
            val res = repository.postToDiscordDireto(game)
            onResult(res)
        }
    }

    fun fetchGithubRelease(url: String, onResult: (GithubReleaseInfo?) -> Unit) {
        viewModelScope.launch {
            onResult(repository.fetchGithubReleaseInfo(url))
        }
    }
}
