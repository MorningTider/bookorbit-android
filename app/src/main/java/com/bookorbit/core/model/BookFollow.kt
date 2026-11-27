package com.bookorbit.core.model

import kotlinx.serialization.Serializable

@Serializable
data class BookFollowState(
    val id: Int,
    val bookId: Int,
    val fileId: Int,
    val provider: String,
    val sourceBookId: String,
    val sourceStatus: String,
    val statusOverride: String? = null,
    val effectiveStatus: String,
    val statusEvidence: String? = null,
    val autoEnabled: Boolean,
    val checkedAt: String? = null,
    val nextCheckAt: String? = null,
    val chapterCount: Int,
    val availableChapters: Int,
    val reviewReason: String? = null,
)

@Serializable data class FollowCandidate(val sourceBookId: String)
@Serializable data class FollowFile(val id: Int, val name: String)
@Serializable data class FollowJob(
    val id: Int, val status: String, val phase: String, val done: Int,
    val total: Int? = null, val error: String? = null,
)
@Serializable data class BookFollowResponse(
    val downloadEnabled: Boolean,
    val follow: BookFollowState? = null,
    val candidates: List<FollowCandidate> = emptyList(),
    val files: List<FollowFile> = emptyList(),
    val job: FollowJob? = null,
)
@Serializable data class BookFollowSettings(
    val fileId: Int,
    val sourceBookId: String,
    val autoEnabled: Boolean,
    val statusOverride: String? = null,
)
@Serializable data class BookFollowOperation(val operation: String)

val BookFollowResponse.followVisible: Boolean
    get() {
        if (follow == null && candidates.isEmpty()) return false
        val state = follow ?: return true
        return state.effectiveStatus != "completed" || job?.status in listOf("queued", "running") ||
            state.checkedAt == null || state.availableChapters > 0 || state.reviewReason != null
    }

@Serializable data class SerializationQuery(val bookIds: List<Int>)
@Serializable data class SerializationBadge(
    val viewerId: Int, val bookId: Int, val fileId: Int, val status: String,
    val revision: Int, val fileHash: String, val unreadUpdate: Boolean,
)
@Serializable data class SerializationRead(
    val viewerId: Int, val fileId: Int, val revision: Int, val fileHash: String,
)
