package com.example.mymesender.util
import android.app.NotificationChannel; import android.app.NotificationManager; import android.app.Service; import android.content.Context; import android.content.Intent; import android.os.Build; import android.os.IBinder
import androidx.core.app.NotificationCompat; import com.example.mymesender.data.CloudMessengerApi; import com.google.firebase.auth.FirebaseAuth; import kotlinx.coroutines.*

class MessageSyncService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    companion object {
        @Volatile var activeChatPeerId: String? = null
        @Volatile var isAppInForeground: Boolean = false
        fun start(context: Context) {
            try {
                val i = Intent(context, MessageSyncService::class.java)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) context.startForegroundService(i) else context.startService(i)
            } catch (_: Exception) {}
        }
    }
    override fun onBind(intent: Intent?): IBinder? = null
    override fun onCreate() {
        super.onCreate()
        startForegroundSilent()
        val prefs = getSharedPreferences("messege_prefs", Context.MODE_PRIVATE)
        scope.launch {
            while (isActive) {
                try {
                    val uid = FirebaseAuth.getInstance().currentUser?.uid?.takeIf { it.isNotBlank() } ?: prefs.getString("user_id", "").orEmpty()
                    if (uid.isNotBlank()) {
                        val chats = CloudMessengerApi.fetchUserChats(uid); val usersMap = try { CloudMessengerApi.fetchAllUsers().associateBy { it.uid } } catch (_: Exception) { emptyMap() }
                        for (rc in chats) {
                            val key = "last_pushed_${rc.peerUid}"
                            val prev = prefs.getLong(key, 0L)
                            val isFromMe = rc.lastSenderUid.isNotBlank() && rc.lastSenderUid == uid
                            val isOpenNow = isAppInForeground && activeChatPeerId == rc.peerUid
                            if (!isFromMe && !isOpenNow && rc.unreadCount > 0 && rc.timestamp > prev) {
                                prefs.edit().putLong(key, rc.timestamp).apply()
                                PushNotificationHelper.showPush(applicationContext, rc.peerName.ifBlank { "Новое сообщение" }, rc.lastMessage, rc.peerUid, rc.unreadCount, false, usersMap[rc.peerUid]?.avatarBase64.orEmpty())
                            } else if (rc.timestamp > prev) {
                                prefs.edit().putLong(key, rc.timestamp).apply()
                            }
                        }
                    }
                                    val nowMs = System.currentTimeMillis()
                    if (nowMs - prefs.getLong("last_rel_check", 0L) > 15000L) {
                        prefs.edit().putLong("last_rel_check", nowMs).apply()
                        val rel = CloudMessengerApi.fetchLatestRelease()
                        if (rel != null && rel.versionCode > 0 && prefs.getInt("bot_seen_ver", 0) < rel.versionCode) {
                            prefs.edit().putInt("bot_seen_ver", rel.versionCode).apply()
                            val msg = "[UPDATE_CARD:${rel.versionName}|${rel.apkUrl}]\n${rel.releaseNotes}"
                            CloudMessengerApi.sendCloudMessage("messege_official", uid, msg, "Messege", "messege_bot", "", ""); CloudMessengerApi.ensureBotChatPreview(uid, "🚀 Обновление Messege v${rel.versionName}"); try { androidx.room.Room.databaseBuilder(applicationContext, com.example.mymesender.data.local.AppDatabase::class.java, "messege_db").fallbackToDestructiveMigration().build().chatDao().insertChats(listOf(com.example.mymesender.data.local.ChatEntity(id = "messege_official", title = "Messege", avatarUrl = null, lastMessage = "🚀 Обновление Messege v${rel.versionName}", timestamp = System.currentTimeMillis(), unreadCount = 1))) } catch (_: Exception) {}
                            PushNotificationHelper.showPush(applicationContext, "Messege Bot", "Доступно обновление v${rel.versionName}", "messege_official", 1, false, "")
                        }
                    }
                } catch (_: Exception) {}
                delay(2500)
            }
        }
    }
    private fun startForegroundSilent() {
        val chId = "messege_bg_sync"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val ch = NotificationChannel(chId, "Фоновая доставка сообщений", NotificationManager.IMPORTANCE_MIN).apply { setShowBadge(false); enableLights(false); enableVibration(false) }
            mgr.createNotificationChannel(ch)
        }
        val notif = NotificationCompat.Builder(this, chId).setSmallIcon(android.R.drawable.sym_action_chat).setContentTitle("Messege").setContentText("Синхронизация сообщений").setPriority(NotificationCompat.PRIORITY_MIN).setOngoing(true).build()
        try { startForeground(7701, notif) } catch (_: Exception) {}
    }
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY
    override fun onDestroy() { scope.cancel(); super.onDestroy() }
}