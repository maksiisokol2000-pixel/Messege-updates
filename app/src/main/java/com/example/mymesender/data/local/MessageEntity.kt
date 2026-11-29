package com.example.mymesender.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "messages")
data class MessageEntity (
    @PrimaryKey val id: String,
    val chatId: String,
    val text: String,
    val imageUrl: String?,
    val timestamp: Long,
    val isMine: Boolean,
    val status: String
)