package com.example.data.model

data class Movie(
    val id: Int,
    val title: String,
    val description: String,
    val posterUrl: String,
    val videoUrl: String,
    val duration: String,
    val category: String,
    val provider: String, // Netflix, Prime Video, Disney+, Hulu, Crunchyroll, HBO Max
    val rating: String,
    val score: Double,
    val releaseYear: Int,
    val isTrending: Boolean = false,
    val isOriginal: Boolean = false
)
