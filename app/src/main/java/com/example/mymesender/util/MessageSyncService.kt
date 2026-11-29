package com.example.mymesender.util

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import com.example.mymesender.data.CloudMessengerApi
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.*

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
        PushNotificationHelper.ensureChannel(applicationContext)
        val prefs = getSharedPreferences("messege_prefs", Context.MODE_PRIVATE)
        scope.launch {
            while (isActive) {
                try {
                    val uid = FirebaseAuth.getInstance().currentUser?.uid?.takeIf { it.isNotBlank() } ?: prefs.getString("user_id", "").orEmpty()
                    if (uid.isNotBlank()) {
                        val chats = CloudMessengerApi.fetchUserChats(uid)
                        val usersMap = try { CloudMessengerApi.fetchAllUsers().associateBy { it.uid } } catch (_: Exception) { emptyMap() }
                        for (rc in chats) {
                            val key = "last_pushed_${rc.peerUid}"
                            val prev = prefs.getLong(key, 0L)
                            val isFromMe = rc.lastSenderUid.isNotBlank() && rc.lastSenderUid == uid
                            val isOpenNow = isAppInForeground && activeChatPeerId == rc.peerUid
                            if (isOpenNow && rc.unreadCount > 0) {
                                prefs.edit().putLong(key, rc.timestamp).apply()
                                PushNotificationHelper.cancelChatPush(applicationContext, rc.peerUid)
                            } else if (!isFromMe && !isOpenNow && rc.unreadCount > 0 && rc.timestamp > prev) {
                                prefs.edit().putLong(key, rc.timestamp).apply()
                                wakeAndNotify(
                                    rc.peerName.ifBlank { "Новое сообщение" },
                                    rc.lastMessage,
                                    rc.peerUid,
                                    rc.unreadCount,
                                    false,
                                    usersMap[rc.peerUid]?.avatarBase64.orEmpty()
                                )
                            } else if (rc.timestamp > prev) {
                                prefs.edit().putLong(key, rc.timestamp).apply()
                            }
                        }
                    }

                    val nowMs = System.currentTimeMillis()
                    if (nowMs - prefs.getLong("last_rel_check", 0L) > 8000L) {
                        prefs.edit().putLong("last_rel_check", nowMs).apply()
                        val latestGh = CloudMessengerApi.fetchGithubReleases().lastOrNull()
                        if (latestGh != null && latestGh.versionName.isNotBlank() && prefs.getString("last_gh_tag", "") != latestGh.versionName) {
                            prefs.edit().putString("last_gh_tag", latestGh.versionName).apply()
                            val preview = "Дорогие пользователи! Новое обновление Messege v${latestGh.versionName}"
                            wakeAndNotify("Messege", preview, "messege_official", 1, true, "")
                        }
                    }
                } catch (_: Exception) {}
                delay(2500)
            }
        }
    }

    private fun wakeAndNotify(title: String, body: String, peerUid: String, unread: Int, isTest: Boolean, avatarB64: String) {
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        val wl = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "messege:wake_push")
        try {
            wl.acquire(3000L)
            PushNotificationHelper.showPush(applicationContext, title, body, peerUid, unread, isTest, avatarB64)
        } finally {
            if (wl.isHeld) wl.release()
        }
    }

    private fun startForegroundSilent() {
        val chId = "messege_bg_sync"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val ch = NotificationChannel(chId, "Фоновая доставка сообщений", NotificationManager.IMPORTANCE_MIN).apply {
                setShowBadge(false)
                enableLights(false)
                enableVibration(false)
            }
            mgr.createNotificationChannel(ch)
        }
        val notif = NotificationCompat.Builder(this, chId)
            .setSmallIcon(android.R.drawable.sym_action_chat)
            .setContentTitle("Messege")
            .setContentText("На связи · мгновенные уведомления")
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setOngoing(true)
            .build()
        try { startForeground(7701, notif) } catch (_: Exception) {}
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onTaskRemoved(rootIntent: Intent?) {
        val restartIntent = Intent(applicationContext, MessageSyncService::class.java)
        val pi = PendingIntent.getService(applicationContext, 7702, restartIntent, PendingIntent.FLAG_ONE_SHOT or PendingIntent.FLAG_IMMUTABLE)
        val am = getSystemService(Context.ALARM_SERVICE) as AlarmManager
        am.set(AlarmManager.ELAPSED_REALTIME_WAKEUP, SystemClock.elapsedRealtime() + 1500L, pi)
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}