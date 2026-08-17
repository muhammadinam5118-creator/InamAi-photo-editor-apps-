package com.example.data.model

data class User(
    val email: String = "creator@inam.ai",
    val displayName: String = "Muhammad Inam",
    val avatarInitial: String = "I",
    val isPro: Boolean = false,
    val dailyAiCreditsTotal: Int = 10,
    val dailyAiCreditsUsed: Int = 0,
    val memberSince: String = "Aug 2026"
) {
    val remainingCredits: Int
        get() = (dailyAiCreditsTotal - dailyAiCreditsUsed).coerceAtLeast(0)
}
