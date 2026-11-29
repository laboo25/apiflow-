package com.example.core.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ApiDao {
    // Collections
    @Query(
        """
        SELECT c.id, c.name, c.description, COUNT(r.id) AS requestCount
        FROM collections c
        LEFT JOIN saved_requests r ON c.id = r.collectionId
        GROUP BY c.id
        ORDER BY c.createdAt ASC
        """,
    )
    fun observeCollectionsWithCount(): Flow<List<CollectionWithCountRow>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCollection(collection: CollectionEntity): Long

    @Query("UPDATE collections SET name = :name, description = :description WHERE id = :id")
    suspend fun updateCollection(id: Long, name: String, description: String)

    @Query("DELETE FROM collections WHERE id = :id")
    suspend fun deleteCollectionById(id: Long)

    // Saved Requests
    @Query("SELECT * FROM saved_requests ORDER BY updatedAt DESC")
    fun observeAllSavedRequests(): Flow<List<SavedRequestEntity>>

    @Query("SELECT * FROM saved_requests WHERE collectionId = :collectionId ORDER BY updatedAt DESC")
    fun observeRequestsForCollection(collectionId: Long): Flow<List<SavedRequestEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSavedRequest(request: SavedRequestEntity): Long

    @Update
    suspend fun updateSavedRequest(request: SavedRequestEntity)

    @Query("DELETE FROM saved_requests WHERE id = :id")
    suspend fun deleteSavedRequestById(id: Long)

    // Request History
    @Query(
        """
        SELECT id, name, method, displayPath, statusCode, durationMs, sizeBytes, executedAt
        FROM request_history
        ORDER BY executedAt DESC
        LIMIT 20
        """,
    )
    fun observeRecentHistorySummaries(): Flow<List<HistorySummaryRow>>

    @Query("SELECT * FROM request_history WHERE id = :id LIMIT 1")
    suspend fun getHistoryById(id: Long): RequestHistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHistory(history: RequestHistoryEntity): Long

    @Query("DELETE FROM request_history WHERE id = :id")
    suspend fun deleteHistoryById(id: Long)

    @Query("DELETE FROM request_history")
    suspend fun clearHistory()

    @Query(
        """
        DELETE FROM request_history
        WHERE id NOT IN (
            SELECT id FROM request_history ORDER BY executedAt DESC LIMIT :keepCount
        )
        """,
    )
    suspend fun pruneOldHistory(keepCount: Int = 50)

    // Environments & Variables
    @Query("SELECT * FROM environments ORDER BY createdAt ASC")
    fun observeEnvironments(): Flow<List<EnvironmentEntity>>

    @Query("SELECT * FROM env_variables ORDER BY id ASC")
    fun observeAllEnvVariables(): Flow<List<EnvVariableEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEnvironment(env: EnvironmentEntity): Long

    @Query("DELETE FROM environments WHERE id = :id")
    suspend fun deleteEnvironmentById(id: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEnvVariable(variable: EnvVariableEntity): Long

    @Update
    suspend fun updateEnvVariable(variable: EnvVariableEntity)

    @Query("DELETE FROM env_variables WHERE id = :id")
    suspend fun deleteEnvVariableById(id: Long)
}
