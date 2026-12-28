package com.timeseek.app.domain.model

data class VideoItem(
    val id: Long,
    val contentUriString: String,
    val displayName: String,
    val durationMs: Long,
    val dateEffectiveMs: Long,
    val bucketName: String,
    val relativePath: String,
    val sizeBytes: Long,
    val mimeType: String,
    val width: Int = 0,
    val height: Int = 0
)

data class SearchResultItem(
    val video: VideoItem,
    val signedDiffMs: Long?,
    val absDiffMs: Long?
)
