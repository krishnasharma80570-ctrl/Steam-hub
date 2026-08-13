package com.example.data.repository

import com.example.data.local.MovieDao
import com.example.data.local.WatchlistItem
import com.example.data.local.HistoryItem
import com.example.data.model.Movie
import kotlinx.coroutines.flow.Flow

class MovieRepository(private val movieDao: MovieDao) {

    // In-memory list of premium public domain movies / open-source streams
    private val movies = listOf(
        Movie(
            id = 1,
            title = "Sintel\'s Quest",
            description = "A beautiful and tragic fantasy tale of a lonely girl who rescues a baby dragon and embarks on a lifelong journey to find him after he is captured.",
            posterUrl = "https://images.unsplash.com/photo-1578632767115-351597cf2477?auto=format&fit=crop&w=800&q=80",
            videoUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/Sintel.mp4",
            duration = "14m 48s",
            category = "Fantasy",
            provider = "Netflix",
            rating = "PG-13",
            score = 8.8,
            releaseYear = 2021,
            isTrending = true,
            isOriginal = true
        ),
        Movie(
            id = 2,
            title = "Cyberpunk: Tears of Steel",
            description = "In a dystopian futuristic Tokyo, a group of rebel technicians try to stop a giant mechanical creature using deep neural hacking and cybernetic enhancements.",
            posterUrl = "https://images.unsplash.com/photo-1578301978693-85fa9c0320b9?auto=format&fit=crop&w=800&q=80",
            videoUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/TearsOfSteel.mp4",
            duration = "12m 14s",
            category = "Sci-Fi",
            provider = "Prime Video",
            rating = "TV-14",
            score = 8.5,
            releaseYear = 2022,
            isTrending = true,
            isOriginal = true
        ),
        Movie(
            id = 3,
            title = "Big Buck Bunny",
            description = "A comedy adventure featuring a giant fluffy rabbit who takes sweet revenge on three mischievous rodents who bullied him and destroyed his favorite forest flowers.",
            posterUrl = "https://images.unsplash.com/photo-1507679799987-c73779587ccf?auto=format&fit=crop&w=800&q=80",
            videoUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4",
            duration = "9m 56s",
            category = "Comedy",
            provider = "Disney+",
            rating = "G",
            score = 8.1,
            releaseYear = 2020,
            isTrending = false,
            isOriginal = false
        ),
        Movie(
            id = 4,
            title = "Elephants Dream",
            description = "A surreal, mind-bending fantasy journey where two men explore an infinite, fully automated mechanical computer universe governed by a mysterious engine.",
            posterUrl = "https://images.unsplash.com/photo-1509248961158-e54f6934749c?auto=format&fit=crop&w=800&q=80",
            videoUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ElephantsDream.mp4",
            duration = "10m 53s",
            category = "Fantasy",
            provider = "HBO Max",
            rating = "PG",
            score = 7.9,
            releaseYear = 2019,
            isTrending = false,
            isOriginal = false
        ),
        Movie(
            id = 5,
            title = "The Blue Abyss",
            description = "An immersive nature documentary exploring the deep ocean floor, coral ecosystems, and the majestic marine life inhabiting Earth's vast blue expanses.",
            posterUrl = "https://images.unsplash.com/photo-1500485035595-cbe6f645feb1?auto=format&fit=crop&w=800&q=80",
            videoUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerBlazes.mp4",
            duration = "15m 02s",
            category = "Documentary",
            provider = "Disney+",
            rating = "G",
            score = 9.2,
            releaseYear = 2023,
            isTrending = true,
            isOriginal = true
        ),
        Movie(
            id = 6,
            title = "Neon Tokyo: Reboot",
            description = "A high-octane anime cyberpunk thriller where a cyber-bike racer discovers an underground organization seeking to trigger a digital rebirth.",
            posterUrl = "https://images.unsplash.com/photo-1542751371-adc38448a05e?auto=format&fit=crop&w=800&q=80",
            videoUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/TearsOfSteel.mp4",
            duration = "12m 14s",
            category = "Anime",
            provider = "Crunchyroll",
            rating = "TV-MA",
            score = 8.9,
            releaseYear = 2024,
            isTrending = true,
            isOriginal = true
        ),
        Movie(
            id = 7,
            title = "Cosmos Laundromat",
            description = "A depressed sheep on an island is offered a chance to travel through colorful, abstract, and weird inter-dimensional portals by a enigmatic typewriter salesman.",
            posterUrl = "https://images.unsplash.com/photo-1451187580459-43490279c0fa?auto=format&fit=crop&w=800&q=80",
            videoUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/Sintel.mp4",
            duration = "10m 00s",
            category = "Sci-Fi",
            provider = "Hulu",
            rating = "PG-13",
            score = 8.3,
            releaseYear = 2022,
            isTrending = false,
            isOriginal = false
        ),
        Movie(
            id = 8,
            title = "Chasing Aurora",
            description = "A breathtaking travel documentary tracking deep-space solar winds colliding with Earth's atmosphere to produce beautiful green and purple northern lights.",
            posterUrl = "https://images.unsplash.com/photo-1531297484001-80022131f5a1?auto=format&fit=crop&w=800&q=80",
            videoUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerBlazes.mp4",
            duration = "8m 15s",
            category = "Documentary",
            provider = "Prime Video",
            rating = "G",
            score = 8.7,
            releaseYear = 2023,
            isTrending = false,
            isOriginal = false
        ),
        Movie(
            id = 9,
            title = "Blade of Legends",
            description = "A legendary wandering warrior fights to protect a village from an army of shadow constructs in this gorgeous high-fantasy action anime movie.",
            posterUrl = "https://images.unsplash.com/photo-1607604276583-eef5d076aa5f?auto=format&fit=crop&w=800&q=80",
            videoUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/Sintel.mp4",
            duration = "14m 48s",
            category = "Anime",
            provider = "Crunchyroll",
            rating = "TV-14",
            score = 8.6,
            releaseYear = 2023,
            isTrending = false,
            isOriginal = false
        ),
        Movie(
            id = 10,
            title = "Infinite Velocity",
            description = "A high-speed adrenaline documentary tracking extreme mountain racing, free-falls, and the ultimate thrill-seekers defying gravity.",
            posterUrl = "https://images.unsplash.com/photo-1536440136628-849c177e76a1?auto=format&fit=crop&w=800&q=80",
            videoUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4",
            duration = "9m 56s",
            category = "Action",
            provider = "Hulu",
            rating = "PG-13",
            score = 7.8,
            releaseYear = 2021,
            isTrending = false,
            isOriginal = false
        )
    )

    fun getAllMovies(): List<Movie> = movies

    fun getMovieById(id: Int): Movie? = movies.find { it.id == id }

    fun getMoviesByCategory(category: String): List<Movie> =
        movies.filter { it.category.equals(category, ignoreCase = true) }

    fun getMoviesByProvider(provider: String): List<Movie> =
        movies.filter { it.provider.equals(provider, ignoreCase = true) }

    fun searchMovies(query: String): List<Movie> {
        if (query.isBlank()) return emptyList()
        return movies.filter {
            it.title.contains(query, ignoreCase = true) ||
            it.description.contains(query, ignoreCase = true) ||
            it.category.contains(query, ignoreCase = true) ||
            it.provider.contains(query, ignoreCase = true)
        }
    }

    // Room Database connections
    val watchlistFlow: Flow<List<WatchlistItem>> = movieDao.getWatchlist()
    val watchHistoryFlow: Flow<List<HistoryItem>> = movieDao.getWatchHistory()

    suspend fun addToWatchlist(movie: Movie) {
        movieDao.addToWatchlist(
            WatchlistItem(
                movieId = movie.id,
                title = movie.title,
                posterUrl = movie.posterUrl,
                provider = movie.provider
            )
        )
    }

    suspend fun removeFromWatchlist(movieId: Int) {
        movieDao.removeFromWatchlist(movieId)
    }

    fun isInWatchlist(movieId: Int): Flow<Boolean> = movieDao.isInWatchlist(movieId)

    suspend fun addToHistory(movie: Movie, position: Long = 0L, duration: Long = 0L) {
        movieDao.addToHistory(
            HistoryItem(
                movieId = movie.id,
                title = movie.title,
                posterUrl = movie.posterUrl,
                provider = movie.provider,
                lastWatchedAt = System.currentTimeMillis(),
                playbackPosition = position,
                duration = duration
            )
        )
    }

    suspend fun removeFromHistory(movieId: Int) {
        movieDao.removeFromHistory(movieId)
    }

    suspend fun getHistoryItem(movieId: Int): HistoryItem? = movieDao.getHistoryItem(movieId)
}
