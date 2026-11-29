package com.example.mymesender.ui.conversation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.mymesender.data.ChatRepository
import com.example.mymesender.data.CloudMessengerApi
import com.example.mymesender.data.local.MessageEntity
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class ConversationViewModel(
    val peerKey: String,
    private val myKey: String,
    private val repository: ChatRepository
) : ViewModel() {

    private val _liveMessages = MutableStateFlow<List<MessageEntity>>(emptyList())
    val messages: StateFlow<List<MessageEntity>> = _liveMessages.asStateFlow()

    init {
        viewModelScope.launch {
            try {
                repository.getMessages(peerKey).collect { local ->
                    if (_liveMessages.value.isEmpty() && local.isNotEmpty()) {
                        _liveMessages.value = local
                    }
                }
            } catch (_: Exception) {}
        }

        viewModelScope.launch {
            while (isActive) {
                try {
                    val activeMyUid = FirebaseAuth.getInstance().currentUser?.uid?.takeIf { it.isNotBlank() } ?: myKey
                    CloudMessengerApi.markChatRead(activeMyUid, peerKey); val remote = CloudMessengerApi.fetchRoomMessages(activeMyUid, peerKey)
                    if (remote.isNotEmpty()) {
                        _liveMessages.value = remote.map { m ->
                            MessageEntity(
                                id = m.id,
                                chatId = peerKey,
                                text = m.text,
                                imageUrl = m.senderUid,
                                isMine = m.senderUid == activeMyUid,
                                timestamp = m.timestamp,
                                status = if (m.isRead) "READ" else "DELIVERED"
                            )
                        }
                    }
                } catch (_: Exception) {}
                delay(1200)
            }
        }
    }

    fun sendMessage(text: String) {
        if (text.isBlank()) return
        val clean = text.trim()
        val now = System.currentTimeMillis()
        val temp = MessageEntity(
            id = "tmp_$now",
            chatId = peerKey,
            text = clean,
            imageUrl = null,
            isMine = true,
            timestamp = now,
            status = "SENT"
        )
        _liveMessages.value = _liveMessages.value + temp

        viewModelScope.launch {
            try {
                repository.sendMessage(peerKey, clean)
            } catch (_: Exception) {}

            try {
                val activeMyUid = FirebaseAuth.getInstance().currentUser?.uid?.takeIf { it.isNotBlank() } ?: myKey
                val allUsers = CloudMessengerApi.fetchAllUsers()
                val me = allUsers.find { it.uid == activeMyUid }
                val peer = allUsers.find { it.uid == peerKey }
                val existingChat = repository.getChats().firstOrNull()?.find { it.id == peerKey }

                CloudMessengerApi.sendCloudMessage(
                    fromUid = activeMyUid,
                    toUid = peerKey,
                    text = clean,
                    senderName = me?.name?.ifBlank { "Пользователь" } ?: "Пользователь",
                    senderUsername = me?.username ?: "",
                    receiverName = peer?.name?.ifBlank { existingChat?.title ?: "Собеседник" } ?: (existingChat?.title ?: "Собеседник"),
                    receiverUsername = peer?.username ?: ""
                )
            } catch (_: Exception) {}
        }
    }
}

