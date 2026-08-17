package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "photo_projects")
data class PhotoProject(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val title: String,
    val originalImagePath: String,
    val editedImagePath: String,
    val editType: String, // "AI Background", "AI Object Erase", "AI Enhance", "AI Replace BG", "Basic Edit"
    val filterApplied: String = "None",
    val width: Int = 1080,
    val height: Int = 1080,
    val fileSizeFormatted: String = "1.2 MB",
    val createdAt: Long = System.currentTimeMillis(),
    val isAiProcessed: Boolean = false
)
