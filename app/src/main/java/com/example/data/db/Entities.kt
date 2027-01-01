package com.example.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "custom_tables")
data class CustomTableEntity(
    @PrimaryKey val id: String,
    val title: String,
    val rowCount: Int,
    val colCount: Int,
    val updatedAt: Long,
    val payloadJson: String
)
