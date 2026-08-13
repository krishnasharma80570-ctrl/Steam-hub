package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.api.GeminiMovieService
import com.example.data.local.MovieDatabase
import com.example.data.model.Movie
import com.example.data.repository.MovieRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ChatMessage(
    val text: String,
    val isUser: Boolean,
    val timestamp: Long = System.currentTimeMillis()
)

class StreamViewModel(application: Application) : AndroidViewModel(application) {

    private val database = MovieDatabase.getDatabase(application)
    private val repository = MovieRepository(database.movieDao())
    private val geminiService = GeminiMovieService()

    // Movies data
    val allMovies = repository.getAllMovies()
    val trendingMovies = allMovies.filter { it.isTrending }
    val originalMovies = allMovies.filter { it.isOriginal }

    // Navigation and UI state
    private val _selectedProvider = MutableStateFlow<String?>("All")
    val selectedProvider: StateFlow<String?> = _selectedProvider.asStateFlow()

    private val _selectedCategory = MutableStateFlow<String?>("All")
    val selectedCategory: StateFlow<String?> = _selectedCategory.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedMovie = MutableStateFlow<Movie?>(null)
    val selectedMovie: StateFlow<Movie?> = _selectedMovie.asStateFlow()

    private val _nowPlayingMovie = MutableStateFlow<Movie?>(null)
    val nowPlayingMovie: StateFlow<Movie?> = _nowPlayingMovie.asStateFlow()

    // Observed Room Database flows
    val watchlist = repository.watchlistFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val watchHistory = repository.watchHistoryFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    // Chat AI State
    private val _chatMessages = MutableStateFlow<List<ChatMessage>>(
        listOf(
            ChatMessage(
                text = "Hello! I am your AI Cinema Assistant. Tell me what vibe or genre you are looking for, or ask for recommendations! I can search and load free streaming movies instantly for you.",
                isUser = false
            )
        )
    )
    val chatMessages: StateFlow<List<ChatMessage>> = _chatMessages.asStateFlow()

    private val _isChatLoading = MutableStateFlow(false)
    val isChatLoading: StateFlow<Boolean> = _isChatLoading.asStateFlow()

    private val _chatRecommendations = MutableStateFlow<List<Movie>>(emptyList())
    val chatRecommendations: StateFlow<List<Movie>> = _chatRecommendations.asStateFlow()

    private val _isApiKeyMissing = MutableStateFlow(false)
    val isApiKeyMissing: StateFlow<Boolean> = _isApiKeyMissing.asStateFlow()

    // Filtered Movies Flow based on Provider + Category + Search Query
    private val _filteredMovies = MutableStateFlow(allMovies)
    val filteredMovies: StateFlow<List<Movie>> = _filteredMovies.asStateFlow()

    init {
        updateFilteredMovies()
    }

    fun selectProvider(provider: String?) {
        _selectedProvider.value = provider
        updateFilteredMovies()
    }

    fun selectCategory(category: String?) {
        _selectedCategory.value = category
        updateFilteredMovies()
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
        updateFilteredMovies()
    }

    private fun updateFilteredMovies() {
        val provider = _selectedProvider.value
        val category = _selectedCategory.value
        val query = _searchQuery.value

        var list = allMovies

        if (!provider.isNullOrEmpty() && provider != "All") {
            list = list.filter { it.provider.equals(provider, ignoreCase = true) }
        }

        if (!category.isNullOrEmpty() && category != "All") {
            list = list.filter { it.category.equals(category, ignoreCase = true) }
        }

        if (query.isNotEmpty()) {
            list = list.filter {
                isSimilar(query, it.title) ||
                isSimilar(query, it.description) ||
                isSimilar(query, it.category)
            }
        }

        _filteredMovies.value = list
    }

    private fun isSimilar(query: String, target: String): Boolean {
        val q = query.trim().lowercase()
        val t = target.trim().lowercase()
        if (q.isEmpty()) return false

        // 1. Direct contains/substring check
        if (t.contains(q)) return true

        // 2. Word prefix check for short queries (smaller words like "av", "sp")
        if (q.length <= 2) {
            val targetWords = t.split(Regex("[\\s_\\-]+")).filter { it.isNotEmpty() }
            for (tw in targetWords) {
                if (tw.startsWith(q)) return true
            }
            return false
        }

        // 3. Multi-word search: split query and target into words to match similar/fuzzy spelling
        val queryWords = q.split(Regex("[\\s_\\-]+")).filter { it.length >= 2 }
        val targetWords = t.split(Regex("[\\s_\\-]+")).filter { it.length >= 2 }

        for (qw in queryWords) {
            // Direct containment in title / target
            if (t.contains(qw)) return true

            for (tw in targetWords) {
                if (tw.contains(qw) || qw.contains(tw)) return true

                // Levenshtein distance check for spelling typos / similar words (e.g., "avengrs" vs "avengers")
                val dist = getLevenshteinDistance(qw, tw)
                val maxLen = maxOf(qw.length, tw.length)

                val threshold = when {
                    maxLen <= 4 -> 1
                    maxLen <= 7 -> 2
                    else -> 3
                }
                if (dist <= threshold) {
                    return true
                }

                // Jaccard-like character set similarity for phonetic spelling overlaps (e.g., "smeler" vs "similar")
                val qChars = qw.toSet()
                val tChars = tw.toSet()
                val intersection = qChars.intersect(tChars).size
                val similarity = intersection.toFloat() / qChars.size
                if (similarity >= 0.75f && qw.length >= 4) {
                    return true
                }
            }
        }

        // 4. Character-by-character subsequence match (e.g., "vdsrc" -> "vidsrc")
        if (q.length >= 3 && isSubsequence(q, t)) {
            return true
        }

        return false
    }

    private fun getLevenshteinDistance(s1: String, s2: String): Int {
        val dp = IntArray(s2.length + 1) { it }
        for (i in 1..s1.length) {
            var prev = dp[0]
            dp[0] = i
            for (j in 1..s2.length) {
                val temp = dp[j]
                if (s1[i - 1] == s2[j - 1]) {
                    dp[j] = prev
                } else {
                    dp[j] = minOf(dp[j] + 1, dp[j - 1] + 1, prev + 1)
                }
                prev = temp
            }
        }
        return dp[s2.length]
    }

    private fun isSubsequence(query: String, target: String): Boolean {
        var qIndex = 0
        var tIndex = 0
        while (qIndex < query.length && tIndex < target.length) {
            if (query[qIndex] == target[tIndex]) {
                qIndex++
            }
            tIndex++
        }
        return qIndex == query.length
    }

    fun selectMovie(movie: Movie?) {
        _selectedMovie.value = movie
    }

    fun startPlaying(movie: Movie) {
        _nowPlayingMovie.value = movie
        // Add to watch history
        viewModelScope.launch {
            repository.addToHistory(movie)
        }
    }

    fun stopPlaying() {
        _nowPlayingMovie.value = null
    }

    fun toggleWatchlist(movie: Movie, isFav: Boolean) {
        viewModelScope.launch {
            if (isFav) {
                repository.removeFromWatchlist(movie.id)
            } else {
                repository.addToWatchlist(movie)
            }
        }
    }

    fun isInWatchlist(movieId: Int): Flow<Boolean> {
        return repository.isInWatchlist(movieId)
    }

    fun clearHistory() {
        viewModelScope.launch {
            allMovies.forEach {
                repository.removeFromHistory(it.id)
            }
        }
    }

    // AI Recommendation Chat
    fun sendChatMessage(text: String) {
        if (text.isBlank()) return

        val userMsg = ChatMessage(text = text, isUser = true)
        _chatMessages.value = _chatMessages.value + userMsg
        _isChatLoading.value = true
        _chatRecommendations.value = emptyList()

        // Prepare system instruction listing our movie names to help the model select
        val movieContext = allMovies.joinToString("\n") {
            "- Movie ID: ${it.id}, Title: \"${it.title}\", Genre: ${it.category}, Platform: ${it.provider}, Description: ${it.description}"
        }
        val systemInstruction = """
            You are a cinematic specialist for an all-in-one free streaming aggregator app.
            The user can stream the following movies directly inside our app:
            $movieContext
            
            When recommending movies:
            1. Suggest 1 to 3 of our movies that fit the user's description.
            2. ALWAYS include the exact movie title in double quotes (e.g., "Sintel's Quest" or "Big Buck Bunny").
            3. Do not make up titles that are not on our list, but you can explain how these available films match what they want.
            4. Keep responses warm, professional, engaging, and brief (under 120 words).
        """.trimIndent()

        viewModelScope.launch {
            val reply = geminiService.generateResponse(prompt = text, systemInstruction = systemInstruction)
            _isChatLoading.value = false

            if (reply == "API_KEY_MISSING") {
                _isApiKeyMissing.value = true
                _chatMessages.value = _chatMessages.value + ChatMessage(
                    text = "It looks like the Gemini API Key is missing! You can configure your API key in the 'Secrets' panel in Google AI Studio to unlock personalized AI streaming suggestions. In the meantime, I've listed below some movie recommendations for your query!",
                    isUser = false
                )
                // Fallback offline recommendation matching
                matchLocalRecommendations(text)
            } else {
                _isApiKeyMissing.value = false
                _chatMessages.value = _chatMessages.value + ChatMessage(text = reply, isUser = false)
                // Match movies mentioned in the AI response
                matchRecommendationsFromText(reply)
            }
        }
    }

    private fun matchLocalRecommendations(query: String) {
        // Fallback offline matchmaking if API key is missing
        val matched = allMovies.filter {
            it.title.contains(query, ignoreCase = true) ||
            it.category.contains(query, ignoreCase = true) ||
            it.description.contains(query, ignoreCase = true)
        }.take(3)
        _chatRecommendations.value = matched.ifEmpty { allMovies.take(2) }
    }

    private fun matchRecommendationsFromText(replyText: String) {
        val matched = mutableListOf<Movie>()
        allMovies.forEach { movie ->
            if (replyText.contains(movie.title, ignoreCase = true) ||
                replyText.contains(movie.title.replace("'s", ""), ignoreCase = true)) {
                matched.add(movie)
            }
        }
        _chatRecommendations.value = matched
    }
}
