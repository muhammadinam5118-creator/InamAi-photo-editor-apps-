package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "ai_usage_records")
data class AiUsageRecord(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val featureName: String,
    val timestamp: Long = System.currentTimeMillis(),
    val isCached: Boolean = false,
    val inputSize: String = "512x512",
    val status: String = "SUCCESS",
    val promptUsed: String? = null
)
