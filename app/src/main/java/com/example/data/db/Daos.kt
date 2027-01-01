package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface CustomTableDao {
    @Query("SELECT * FROM custom_tables ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<CustomTableEntity>>

    @Query("SELECT * FROM custom_tables WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): CustomTableEntity?

    @Query("SELECT * FROM custom_tables ORDER BY updatedAt DESC")
    suspend fun getAllSnapshot(): List<CustomTableEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: CustomTableEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<CustomTableEntity>)

    @Query("DELETE FROM custom_tables WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM custom_tables")
    suspend fun deleteAll()
}
