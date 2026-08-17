package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.model.PhotoProject
import kotlinx.coroutines.flow.Flow

@Dao
interface PhotoProjectDao {
    @Query("SELECT * FROM photo_projects ORDER BY createdAt DESC")
    fun getAllProjects(): Flow<List<PhotoProject>>

    @Query("SELECT * FROM photo_projects ORDER BY createdAt DESC LIMIT 5")
    fun getRecentProjects(): Flow<List<PhotoProject>>

    @Query("SELECT * FROM photo_projects WHERE id = :id")
    suspend fun getProjectById(id: Long): PhotoProject?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProject(project: PhotoProject): Long

    @Query("DELETE FROM photo_projects WHERE id = :id")
    suspend fun deleteProjectById(id: Long)

    @Query("DELETE FROM photo_projects")
    suspend fun deleteAllProjects()
}
