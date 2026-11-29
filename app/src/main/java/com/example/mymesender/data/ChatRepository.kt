package com.example.mymesender.data

import com.example.mymesender.data.local.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.withContext
import java.util.UUID

class ChatRepository(private val db: AppDatabase) {
    private val chatDao = db.chatDao()
    private val messageDao = db.messageDao()

    fun getChats(): Flow<List<ChatEntity>> = chatDao.getAllChats()

    fun getMessages(chatId: String): Flow<List<MessageEntity>> = messageDao.getMessagesForChat(chatId)

    suspend fun sendMessage(chatId: String, text: String) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        messageDao.insertMessage(
            MessageEntity(UUID.randomUUID().toString(), chatId, text, null, now, true, "READ")
        )
        chatDao.updateLastMessage(chatId, if (text.startsWith("[VOICE")) "Голосовое сообщение" else if (text.startsWith("[IMG_B64:")) "Фотография" else if (text.startsWith("[VID_B64:")) "Видеозапись" else text, now)
    }

    suspend fun populateInitialData() = withContext(Dispatchers.IO) {
        // Очищаем старые тестовые чаты с числовыми ID ("1", "2", "3"), если они оставались от демо-версии
        val current = chatDao.getAllChats().firstOrNull().orEmpty()
        val hasDemo = current.any { it.id == "1" || it.id == "2" || it.id == "3" }
        if (hasDemo) {
            db.clearAllTables()
        }
    }

    suspend fun clearLocalData() = withContext(Dispatchers.IO) {
        db.clearAllTables()
    }
}

