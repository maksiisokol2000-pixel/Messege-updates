package com.example.mymesender.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "chats")
data class ChatEntity (
    @PrimaryKey val id: String,
    val title: String,
    val avatarUrl: String?,
    val lastMessage: String,
    val timestamp: Long,
    val unreadCount: Int
)