package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.example.data.model.AiUsageRecord
import kotlinx.coroutines.flow.Flow

@Dao
interface AiUsageDao {
    @Query("SELECT * FROM ai_usage_records ORDER BY timestamp DESC")
    fun getAllUsageRecords(): Flow<List<AiUsageRecord>>

    @Query("SELECT COUNT(*) FROM ai_usage_records")
    fun getTotalAiOperationsCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM ai_usage_records WHERE timestamp >= :sinceTimestamp")
    suspend fun getUsageCountSince(sinceTimestamp: Long): Int

    @Insert
    suspend fun insertRecord(record: AiUsageRecord): Long

    @Query("DELETE FROM ai_usage_records")
    suspend fun clearHistory()
}
