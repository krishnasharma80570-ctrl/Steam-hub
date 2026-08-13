package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "watchlist")
data class WatchlistItem(
    @PrimaryKey val movieId: Int,
    val title: String,
    val posterUrl: String,
    val provider: String,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "watch_history")
data class HistoryItem(
    @PrimaryKey val movieId: Int,
    val title: String,
    val posterUrl: String,
    val provider: String,
    val lastWatchedAt: Long = System.currentTimeMillis(),
    val playbackPosition: Long = 0L,
    val duration: Long = 0L
)
