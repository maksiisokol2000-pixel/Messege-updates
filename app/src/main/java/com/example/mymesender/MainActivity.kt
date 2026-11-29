package com.example.mymesender
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.material3.TextButton
import androidx.compose.material3.AlertDialog
import com.example.mymesender.util.PushNotificationHelper

import android.os.Bundle
import com.google.firebase.FirebaseApp
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.mymesender.data.ChatRepository
import com.example.mymesender.data.SettingsManager
import com.example.mymesender.data.CloudMessengerApi
import com.example.mymesender.data.local.ChatEntity
import com.google.firebase.auth.FirebaseAuth
import com.example.mymesender.ui.screens.InitialPermissionsScreen
import com.example.mymesender.ui.screens.OnboardingPrefs
import com.example.mymesender.data.local.AppDatabase
import com.example.mymesender.ui.auth.PhoneAuthScreen
import com.example.mymesender.ui.chats.ChatsScreen
import com.example.mymesender.ui.components.FloatingBottomBar
import com.example.mymesender.ui.contacts.ContactsScreen
import com.example.mymesender.ui.conversation.ConversationScreen
import com.example.mymesender.ui.conversation.ConversationViewModel
import com.example.mymesender.ui.profile.ProfileScreen
import com.example.mymesender.ui.settings.SettingsScreen
import com.example.mymesender.ui.theme.MessegeTheme
import com.example.mymesender.ui.theme.getStrings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    companion object {
        val pendingNavChatId = androidx.compose.runtime.mutableStateOf("")
    }
    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val cid = intent.getStringExtra("open_chat_id").orEmpty()
        if (cid.isNotBlank()) {
            intent.removeExtra("open_chat_id")
            pendingNavChatId.value = cid
        }
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try { FirebaseApp.initializeApp(this) } catch (_: Exception) {}
        val db = AppDatabase.getDatabase(applicationContext)
        val repo = ChatRepository(db)
        val sm = SettingsManager(applicationContext)

        setContent {
            val st by sm.appSettings.collectAsState()
            val prof by sm.userProfile.collectAsState()
            val str = getStrings(st.language)

            MessegeTheme(st.themeStyle, st) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    val ctx = androidx.compose.ui.platform.LocalContext.current
                    var permsDone by remember { mutableStateOf(OnboardingPrefs.isCompleted(ctx)) }
                    LaunchedEffect(prof.isRegistered, prof.username, prof.name, prof.lastName) {
                        if (!prof.isRegistered) {
                            repo.clearLocalData()
                        } else {
                            val fbUser = FirebaseAuth.getInstance().currentUser
                            val uid = fbUser?.uid?.takeIf { it.isNotBlank() } ?: prof.id
                            if (uid.isNotBlank() && prof.username.isNotBlank()) {
                                val fullName = listOf(prof.name.ifBlank { "Пользователь" }, prof.lastName).filter { it.isNotBlank() }.joinToString(" ")
                                CloudMessengerApi.registerUser(uid, fbUser?.email ?: "", fullName, prof.username)
                            }
                        }
                    }; if (!permsDone) {
                        InitialPermissionsScreen(onFinished = { permsDone = true })
                    } else if (!prof.isRegistered) {
                        PhoneAuthScreen(settingsManager = sm, onAuthSuccess = {})
                    } else {
                        val nav = rememberNavController()
                        // === Баннер обновления при запуске ===
                        var showUpdateBanner by remember { mutableStateOf(false) }
                        var updateVersionName by remember { mutableStateOf("") }
                        var updateApkUrl by remember { mutableStateOf("") }
                        LaunchedEffect(Unit) {
                            try {
                                val rel = com.example.mymesender.data.CloudMessengerApi.fetchLatestRelease()
                                if (rel != null && rel.versionCode > com.example.mymesender.BuildConfig.VERSION_CODE) {
                                    updateVersionName = rel.versionName
                                    updateApkUrl = rel.apkUrl
                                    showUpdateBanner = true
                                }
                            } catch (_: Exception) {}
                        }
                        if (showUpdateBanner) {
                            AlertDialog(
                                onDismissRequest = { showUpdateBanner = false },
                                title = { Text("🚀 Доступно обновление") },
                                text = { Text("Версия ${updateVersionName}. Обновите приложение, чтобы получить новые функции.") },
                                confirmButton = {
                                    TextButton(onClick = {
                                        showUpdateBanner = false
                                        com.example.mymesender.util.UpdateHelper.downloadAndInstall(
                                            context = this@MainActivity,
                                            apkUrl = updateApkUrl,
                                            versionName = updateVersionName
                                        )
                                    }) { Text("Обновить") }
                                },
                                dismissButton = {
                                    TextButton(onClick = { showUpdateBanner = false }) { Text("Позже") }
                                }
                            )
                        }
                        LaunchedEffect(Unit) {
                            val targetChat = intent?.getStringExtra("open_chat_id").orEmpty()
                            if (targetChat.isNotBlank()) {
                                intent?.removeExtra("open_chat_id")
                                kotlinx.coroutines.delay(300)
                                nav.navigate("conversation/$targetChat") { launchSingleTop = true }
                            }
                        }
                        val back by nav.currentBackStackEntryAsState()
                        val route = back?.destination?.route; val openCid = if (route?.startsWith("conversation/") == true) back?.arguments?.getString("chatId") else null; SideEffect { com.example.mymesender.util.MessageSyncService.activeChatPeerId = openCid }
                        val chats by repo.getChats().collectAsState(emptyList())
                        val folders by sm.folders.collectAsState()
                        val nCfg = remember(route) { com.example.mymesender.util.NotificationFeedback.loadConfig(applicationContext) }; val unread = remember(chats, nCfg) { if (!nCfg.showBadge) 0 else if (nCfg.countMsgs) chats.sumOf { it.unreadCount } else chats.count { it.unreadCount > 0 } }
                        val scope = rememberCoroutineScope(); var isRefreshingChats by remember { mutableStateOf(false) }; var availableRelease by remember { mutableStateOf<com.example.mymesender.data.AppReleaseInfo?>(null) }; var incomingCall by remember { mutableStateOf<com.example.mymesender.data.CloudMessengerApi.ActiveCallSignal?>(null) }; LaunchedEffect(Unit) { while (true) { try { val me = FirebaseAuth.getInstance().currentUser?.uid.orEmpty(); if (me.isNotBlank()) incomingCall = CloudMessengerApi.pollIncomingCall(me) } catch (_: Exception) {}; kotlinx.coroutines.delay(2000) } }; LaunchedEffect(Unit) {
    while (true) {
        try {
            val rel = CloudMessengerApi.fetchLatestRelease()
            val remoteCode = rel?.versionCode ?: 0
            if (BuildConfig.VERSION_CODE > remoteCode && CloudMessengerApi.isCreatorAccount()) {
                val urlToUse = rel?.apkUrl?.takeIf { it.isNotBlank() } ?: BuildConfig.DEFAULT_APK_URL
                CloudMessengerApi.broadcastToAllUsers("🚀 Доступно обновление Messege v${BuildConfig.VERSION_NAME}", urlToUse, BuildConfig.VERSION_CODE, BuildConfig.VERSION_NAME)
            }
        } catch (_: Exception) {}
        kotlinx.coroutines.delay(30000)
    }
}

                        DisposableEffect(Unit) { com.example.mymesender.util.MessageSyncService.isAppInForeground = true; onDispose { com.example.mymesender.util.MessageSyncService.isAppInForeground = false } }; val authUidLive = FirebaseAuth.getInstance().currentUser?.uid?.takeIf { it.isNotBlank() } ?: prof.id; LaunchedEffect(authUidLive, route) { if (authUidLive.isNotBlank()) { getSharedPreferences("messege_prefs", android.content.Context.MODE_PRIVATE).edit().putString("user_id", authUidLive).apply(); com.example.mymesender.util.MessageSyncService.start(applicationContext) } }; LaunchedEffect(Unit) { repo.populateInitialData(); com.example.mymesender.util.MessageSyncService.start(applicationContext); com.example.mymesender.util.PushNotificationHelper.ensureChannel(applicationContext); if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) { requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 101) } }
                                            val notifiedTimestamps = remember { mutableStateMapOf<String, Long>() }
                    LaunchedEffect(authUidLive, route) {
                        while (true) {
                            try {
                                val uid = FirebaseAuth.getInstance().currentUser?.uid?.takeIf { it.isNotBlank() } ?: prof.id
                                if (uid.isNotBlank()) {
                                    CloudMessengerApi.updatePresence(uid); val locAv = getSharedPreferences("messege_prefs", android.content.Context.MODE_PRIVATE).getString("avatar_b64", "").orEmpty(); if (locAv.isNotBlank()) { val meCloud = CloudMessengerApi.fetchAllUsers().find { it.uid == uid }; if (meCloud != null && meCloud.avatarBase64.isBlank()) CloudMessengerApi.updateAvatarBase64(uid, locAv) }
                                    val remoteChats = CloudMessengerApi.fetchUserChats(uid); val usersMap = try { CloudMessengerApi.fetchAllUsers().associateBy { it.uid } } catch (_: Exception) { emptyMap() }
                                    if (remoteChats.isNotEmpty()) {
        remoteChats.forEach { rc ->
        val localExisting = chats.find { it.id == rc.peerUid }
        val prevKnownTs = maxOf(localExisting?.timestamp ?: 0L, notifiedTimestamps[rc.peerUid] ?: 0L)
        val isFromMe = rc.lastSenderUid.isNotBlank() && (rc.lastSenderUid == uid || rc.lastSenderUid == prof.id); val isChatOpen = route?.startsWith("conversation/") == true && back?.arguments?.getString("chatId") == rc.peerUid; if (isChatOpen && rc.unreadCount > 0) { CloudMessengerApi.markChatRead(uid, rc.peerUid); PushNotificationHelper.cancelChatPush(ctx, rc.peerUid) }; if (!isFromMe && !isChatOpen && rc.unreadCount > 0 && rc.timestamp > prevKnownTs) {
            notifiedTimestamps[rc.peerUid] = rc.timestamp
            // handled by MessageSyncService
            
        } else if (rc.timestamp > (notifiedTimestamps[rc.peerUid] ?: 0L)) {
            notifiedTimestamps[rc.peerUid] = rc.timestamp
        }
    }
    }
                                        val entities = remoteChats.map { rc ->
                                            val localExisting = chats.find { it.id == rc.peerUid }
                                            val isCurrentlyInThisChat = route?.startsWith("conversation/") == true && back?.arguments?.getString("chatId") == rc.peerUid; val keepUnread = if (isCurrentlyInThisChat) 0 else rc.unreadCount
                                            ChatEntity(
                                                id = rc.peerUid,
                                                title = rc.peerName.ifBlank { if (rc.peerUsername.isNotBlank()) "@${rc.peerUsername}" else "Собеседник" },
                                                avatarUrl = usersMap[rc.peerUid]?.avatarBase64?.takeIf { it.isNotBlank() } ?: localExisting?.avatarUrl,
                                                lastMessage = if (rc.lastMessage.startsWith("[VOICE")) "Голосовое сообщение" else if (rc.lastMessage.startsWith("[IMG_B64:")) "Голосовое сообщение" else if (rc.lastMessage.startsWith("[VID_B64:")) "Голосовое сообщение" else rc.lastMessage,
                                                timestamp = rc.timestamp,
                                                unreadCount = keepUnread
                                            )
                                        }
                                        val finalEntities = entities.toMutableList()
                                        val rel = try { CloudMessengerApi.fetchLatestRelease() } catch (_: Exception) { null }
                                        if (rel != null && rel.versionCode > 0) {
                                            val prefs = getSharedPreferences("messege_prefs", android.content.Context.MODE_PRIVATE)
                                            val isNewRel = prefs.getInt("bot_seen_ver", 0) < rel.versionCode
                                            if (isNewRel) {
                                                prefs.edit().putInt("bot_seen_ver", rel.versionCode).apply()
                                                CloudMessengerApi.sendCloudMessage("messege_official", uid, "[UPDATE_CARD:${rel.versionName}|${rel.apkUrl}]\n${rel.releaseNotes}", "Messege", "messege_bot", "", "")
                                                CloudMessengerApi.ensureBotChatPreview(uid, "СЂСџС™Р‚ Р С›Р В±Р Р…Р С•Р Р†Р В»Р ВµР Р…Р С‘Р Вµ Messege v${rel.versionName}")
                                                
                                            }
                                            if (finalEntities.none { it.id == "messege_official" }) {
                                                finalEntities.add(ChatEntity(id = "messege_official", title = "Messege", avatarUrl = null, lastMessage = "🚀 Обновление Messege v${rel.versionName}", timestamp = System.currentTimeMillis(), unreadCount = if (isNewRel) 1 else 0))
                                            }
                                        }
                                        db.chatDao().insertChats(finalEntities)
                                    }
                                } catch (_: Exception) {}
                            kotlinx.coroutines.delay(2500)
                        }
                    }
                    val showBar = route in listOf("chats", "contacts", "profile", "settings")

                        Box(Modifier.fillMaxSize()) {
                            NavHost(nav, "chats", Modifier.fillMaxSize()) {
                                composable("chats") {
                                    ChatsScreen(
                                        chats = chats,
                                        settings = st,
                                        folders = folders,
                                        onChatClick = { cid ->
                                            scope.launch(Dispatchers.IO) {
                                                chats.find { it.id == cid }?.let {
                                                    try { try { db.chatDao().insertChats(listOf(it.copy(unreadCount = 0))) } catch (_: Exception) {} } catch (_: Exception) {}
                                                }
                                            }
                                            nav.navigate("conversation/$cid")
                                        },
                                        onNewChatClick = { nav.navigate("contacts") },
                                        onProfileClick = { nav.navigate("profile") }, onToggleTheme = { sm.saveAppSettings(st.copy(themeStyle = if (st.themeStyle == "LIGHT") "DARK" else "LIGHT")) }, isRefreshing = isRefreshingChats, onRefresh = { scope.launch(Dispatchers.IO) { isRefreshingChats = true; try { val uid = FirebaseAuth.getInstance().currentUser?.uid?.takeIf { it.isNotBlank() } ?: prof.id; if (uid.isNotBlank()) { val remoteChats = CloudMessengerApi.fetchUserChats(uid); val usersMap = try { CloudMessengerApi.fetchAllUsers().associateBy { it.uid } } catch (_: Exception) { emptyMap() }; if (remoteChats.isNotEmpty()) { val entities = remoteChats.map { rc -> val loc = chats.find { it.id == rc.peerUid }; ChatEntity(id = rc.peerUid, title = rc.peerName.ifBlank { if (rc.peerUsername.isNotBlank()) "@${rc.peerUsername}" else "Собеседник" }, avatarUrl = usersMap[rc.peerUid]?.avatarBase64?.takeIf { it.isNotBlank() } ?: loc?.avatarUrl, lastMessage = if (rc.lastMessage.startsWith("[VOICE")) "Голосовое сообщение" else if (rc.lastMessage.startsWith("[IMG_B64:")) "Фотография" else if (rc.lastMessage.startsWith("[VID_B64:")) "Видеозапись" else rc.lastMessage, timestamp = rc.timestamp, unreadCount = rc.unreadCount) }; val finalEntities = entities.toMutableList()
                                        val rel = try { CloudMessengerApi.fetchLatestRelease() } catch (_: Exception) { null }
                                        if (rel != null && rel.versionCode > 0) {
                                            val prefs = getSharedPreferences("messege_prefs", android.content.Context.MODE_PRIVATE)
                                            val isNewRel = prefs.getInt("bot_seen_ver", 0) < rel.versionCode
                                            if (isNewRel) {
                                                prefs.edit().putInt("bot_seen_ver", rel.versionCode).apply()
                                                CloudMessengerApi.sendCloudMessage("messege_official", uid, "[UPDATE_CARD:${rel.versionName}|${rel.apkUrl}]\n${rel.releaseNotes}", "Messege", "messege_bot", "", "")
                                                CloudMessengerApi.ensureBotChatPreview(uid, "СЂСџС™Р‚ Р С›Р В±Р Р…Р С•Р Р†Р В»Р ВµР Р…Р С‘Р Вµ Messege v${rel.versionName}")
                                                
                                            }
                                            if (finalEntities.none { it.id == "messege_official" }) {
                                                finalEntities.add(ChatEntity(id = "messege_official", title = "Messege", avatarUrl = null, lastMessage = "🚀 Обновление Messege v${rel.versionName}", timestamp = System.currentTimeMillis(), unreadCount = if (isNewRel) 1 else 0))
                                            }
                                        }
                                        db.chatDao().insertChats(finalEntities) } } } catch (_: Exception) {}; kotlinx.coroutines.delay(450); isRefreshingChats = false } }
                                    )
                                }
                                composable("contacts") {
                                    ContactsScreen(str.contactsTitle, st, prof) { targetId, targetName ->
                                        scope.launch(Dispatchers.IO) {
                                            val ex = chats.find { it.id == targetId }
                                            if (ex == null) {
                                                db.chatDao().insertChats(
                                                    listOf(ChatEntity(targetId, targetName, null, "Новый диалог", System.currentTimeMillis(), 0))
                                                )
                                            }
                                            launch(Dispatchers.Main) { nav.navigate("conversation/$targetId") }
                                        }
                                    }
                                }
                                composable("profile") { ProfileScreen(sm) { nav.navigate("chats") } }
                                composable("settings") { SettingsScreen(sm) { nav.navigate("chats") } }
                                composable("conversation/{chatId}") { e ->
                                    val cid = e.arguments?.getString("chatId") ?: return@composable
                                    val title = chats.find { it.id == cid }?.title ?: "+$cid"
                                    val vm = remember(cid) { ConversationViewModel(cid, prof.id, repo) }
                                    ConversationScreen(vm, title, st) { nav.popBackStack() }
                                }
                            }
                                                                                    incomingCall?.let { inc ->
                                com.example.mymesender.ui.components.TelegramCallDialog(
                                    peerUid = inc.callerUid,
                                    peerName = inc.callerName,
                                    avatarB64 = inc.callerAv,
                                    initialVideo = inc.isVideo,
                                    incomingCallId = inc.callId,
                                    accent = com.example.mymesender.ui.settings.messegeAccents.getOrElse(st.accentColorIndex) { com.example.mymesender.ui.settings.messegeAccents.first() },
                                    onDismiss = { incomingCall = null }
                                )
                            }
                            if (showBar) {
                                Box(Modifier.align(Alignment.BottomCenter)) {
                                    FloatingBottomBar(route, unread, prof, st, str) { r ->
                                        nav.navigate(r) { launchSingleTop = true }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        setIntent(intent)
        // Уведомляем Compose о новом интенте
        val targetChat = intent?.getStringExtra("open_chat_id").orEmpty()
        if (targetChat.isNotBlank()) {
            intent?.removeExtra("open_chat_id")
            // Этот код сработает при следующем запуске LaunchedEffect, если использовать shared flow
            // Но проще: здесь можно напрямую навигировать через глобальный navController, если он доступен
        }
    }
}













