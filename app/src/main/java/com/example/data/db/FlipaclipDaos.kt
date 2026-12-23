package com.example.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.AiProviderEntity
import com.example.data.model.ChatMessageEntity
import com.example.data.model.ChatThreadEntity
import com.example.data.model.FrameEntity
import com.example.data.model.LayerEntity
import com.example.data.model.ProjectEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ProjectDao {
    @Query("SELECT * FROM projects ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects WHERE id = :id LIMIT 1")
    fun observeById(id: String): Flow<ProjectEntity?>

    @Query("SELECT * FROM projects WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ProjectEntity?

    @Query("SELECT COUNT(*) FROM projects")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(project: ProjectEntity)

    @Update
    suspend fun update(project: ProjectEntity)

    @Query("DELETE FROM projects WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("UPDATE projects SET updatedAt = :timestamp, frameCount = :frameCount, thumbnailPath = :thumbnailPath WHERE id = :id")
    suspend fun updateSummary(id: String, frameCount: Int, thumbnailPath: String?, timestamp: Long = System.currentTimeMillis())

    @Query("UPDATE projects SET status = :status, updatedAt = :timestamp WHERE id = :id")
    suspend fun updateStatus(id: String, status: String, timestamp: Long = System.currentTimeMillis())
}

@Dao
interface FrameDao {
    @Query("SELECT * FROM frames WHERE projectId = :projectId ORDER BY orderIndex ASC")
    fun observeByProject(projectId: String): Flow<List<FrameEntity>>

    @Query("SELECT * FROM frames WHERE projectId = :projectId ORDER BY orderIndex ASC")
    suspend fun getByProject(projectId: String): List<FrameEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(frame: FrameEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(frames: List<FrameEntity>)

    @Update
    suspend fun update(frame: FrameEntity)

    @Query("UPDATE frames SET orderIndex = :orderIndex WHERE id = :id")
    suspend fun updateOrder(id: String, orderIndex: Int)

    @Query("UPDATE frames SET holdCount = :holdCount WHERE id = :id")
    suspend fun updateHold(id: String, holdCount: Int)

    @Query("UPDATE frames SET thumbnailPath = :thumbnailPath WHERE id = :id")
    suspend fun updateThumbnail(id: String, thumbnailPath: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(frame: FrameEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(frames: List<FrameEntity>)

    @Delete
    suspend fun delete(frame: FrameEntity)

    @Query("DELETE FROM frames WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface LayerDao {
    @Query("SELECT * FROM layers WHERE projectId = :projectId ORDER BY orderIndex ASC")
    fun observeByProject(projectId: String): Flow<List<LayerEntity>>

    @Query("SELECT * FROM layers WHERE frameId = :frameId ORDER BY orderIndex ASC")
    fun observeByFrame(frameId: String): Flow<List<LayerEntity>>

    @Query("SELECT * FROM layers WHERE frameId = :frameId ORDER BY orderIndex ASC")
    suspend fun getByFrame(frameId: String): List<LayerEntity>

    @Query("SELECT * FROM layers WHERE projectId = :projectId ORDER BY orderIndex ASC")
    suspend fun getByProject(projectId: String): List<LayerEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(layer: LayerEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(layers: List<LayerEntity>)

    @Query("DELETE FROM layers WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface AiProviderDao {
    @Query("SELECT * FROM ai_providers ORDER BY isCustom ASC, rowid ASC")
    fun observeAll(): Flow<List<AiProviderEntity>>

    @Query("SELECT * FROM ai_providers ORDER BY isCustom ASC, rowid ASC")
    suspend fun getAll(): List<AiProviderEntity>

    @Query("SELECT * FROM ai_providers WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): AiProviderEntity?

    @Query("SELECT * FROM ai_providers WHERE isSelected = 1 LIMIT 1")
    fun observeSelected(): Flow<AiProviderEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(provider: AiProviderEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIfMissing(providers: List<AiProviderEntity>)

    @Query("UPDATE ai_providers SET isSelected = CASE WHEN id = :providerId THEN 1 ELSE 0 END")
    suspend fun selectProvider(providerId: String)

    @Query("DELETE FROM ai_providers WHERE id = :id AND isCustom = 1")
    suspend fun deleteCustom(id: String)

    @Query("UPDATE ai_providers SET verificationStatus = 'UNCONFIGURED', lastError = NULL WHERE requiresApiKey = 1")
    suspend fun resetKeyRequiredStatuses()
}

@Dao
interface ChatDao {
    @Query("SELECT * FROM chat_threads ORDER BY updatedAt DESC")
    fun observeThreads(): Flow<List<ChatThreadEntity>>

    @Query("SELECT * FROM chat_threads WHERE id = :threadId LIMIT 1")
    suspend fun getThread(threadId: String): ChatThreadEntity?

    @Query("SELECT * FROM chat_messages WHERE threadId = :threadId ORDER BY createdAt ASC")
    fun observeMessages(threadId: String): Flow<List<ChatMessageEntity>>

    @Query("SELECT * FROM chat_messages WHERE threadId = :threadId ORDER BY createdAt ASC")
    suspend fun getMessages(threadId: String): List<ChatMessageEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertThread(thread: ChatThreadEntity)

    @Query("UPDATE chat_threads SET title = :title, updatedAt = :updatedAt WHERE id = :threadId")
    suspend fun updateThreadMeta(threadId: String, title: String, updatedAt: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertThread(thread: ChatThreadEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMessage(message: ChatMessageEntity)

    @Query("DELETE FROM chat_threads WHERE id = :threadId")
    suspend fun deleteThread(threadId: String)

    @Query("DELETE FROM chat_threads")
    suspend fun clearAllThreads()
}
