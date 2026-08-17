package com.example.data.repository

import android.content.Context
import android.graphics.Bitmap
import com.example.data.local.PhotoProjectDao
import com.example.data.model.PhotoProject
import com.example.utils.BitmapUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File

class PhotoRepository(
    private val context: Context,
    private val projectDao: PhotoProjectDao
) {
    val allProjects: Flow<List<PhotoProject>> = projectDao.getAllProjects()
    val recentProjects: Flow<List<PhotoProject>> = projectDao.getRecentProjects()

    suspend fun getProjectById(id: Long): PhotoProject? = projectDao.getProjectById(id)

    suspend fun saveProject(
        title: String,
        originalBitmap: Bitmap,
        editedBitmap: Bitmap,
        editType: String,
        filterApplied: String = "None",
        isAiProcessed: Boolean = false
    ): PhotoProject = withContext(Dispatchers.IO) {
        val origPath = BitmapUtils.saveBitmapToFile(context, originalBitmap, prefix = "orig_")
        val editedPath = BitmapUtils.saveBitmapToFile(context, editedBitmap, prefix = "edited_")

        val file = File(editedPath)
        val sizeInKb = (file.length() / 1024f)
        val sizeFormatted = if (sizeInKb > 1024) "%.1f MB".format(sizeInKb / 1024f) else "%.0f KB".format(sizeInKb)

        val project = PhotoProject(
            title = title.ifBlank { "Edit_${System.currentTimeMillis() % 10000}" },
            originalImagePath = origPath,
            editedImagePath = editedPath,
            editType = editType,
            filterApplied = filterApplied,
            width = editedBitmap.width,
            height = editedBitmap.height,
            fileSizeFormatted = sizeFormatted,
            createdAt = System.currentTimeMillis(),
            isAiProcessed = isAiProcessed
        )

        val insertedId = projectDao.insertProject(project)
        project.copy(id = insertedId)
    }

    suspend fun deleteProject(project: PhotoProject) = withContext(Dispatchers.IO) {
        try {
            File(project.originalImagePath).delete()
            File(project.editedImagePath).delete()
        } catch (e: Exception) {
            // Ignore file deletion error
        }
        projectDao.deleteProjectById(project.id)
    }

    suspend fun deleteAllProjects() = withContext(Dispatchers.IO) {
        projectDao.deleteAllProjects()
    }
}
