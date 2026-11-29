package com.example.mymesender.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ChatDao {
    @Query("SELECT * FROM chats")
    fun getAllChats(): Flow<List<ChatEntity>>

    @Insert
    fun insertChats(chats: List<ChatEntity>)

    @Query("UPDATE chats SET lastMessage = :text, timestamp = :time WHERE id = :chatId")
    fun updateLastMessage(chatId: String, text: String, time: Long)
}

@Dao
interface MessageDao {
    @Query("SELECT * FROM messages WHERE chatId = :chatId")
    fun getMessagesForChat(chatId: String): Flow<List<MessageEntity>>

    @Insert
    fun insertMessage(message: MessageEntity)
}