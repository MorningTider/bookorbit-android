package com.bookorbit.core.model

import kotlinx.serialization.Serializable

@Serializable
data class ServerVoice(
    val id: String,
    val name: String,
    val shortName: String = "",
    val language: String = "",
    val locale: String = "",
    val providerId: String,
    val providerName: String = "",
)

@Serializable
data class SpeechRequest(
    val text: String,
    val voiceId: String,
    val providerId: String,
    val speed: Float,
    val format: String = "mp3",
)

@Serializable data class VoicePreviewRequest(val providerId: String, val voiceId: String)

@Serializable data class ReadingCompletionMonth(val year: Int, val month: Int, val count: Int)

@Serializable
data class AchievementEntry(
    val key: String,
    val name: String,
    val description: String,
    val earned: Boolean,
    val awardedAt: String? = null,
    val currentProgress: Double? = null,
    val threshold: Double? = null,
)

@Serializable
data class AchievementCategory(
    val key: String,
    val label: String,
    val earnedCount: Int,
    val totalCount: Int,
    val achievements: List<AchievementEntry>,
)

@Serializable
data class AchievementCatalogue(
    val categories: List<AchievementCategory> = emptyList(),
    val totalEarned: Int = 0,
    val totalAvailable: Int = 0,
)
