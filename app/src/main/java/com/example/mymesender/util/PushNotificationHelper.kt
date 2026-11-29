package com.example.mymesender.util

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.*
import android.media.RingtoneManager
import android.os.Build
import android.util.Base64
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.IconCompat
import com.example.mymesender.MainActivity

object PushNotificationHelper {
    private const val CHANNEL_ID = "messege_telegram_push_v3"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val existing = mgr.getNotificationChannel(CHANNEL_ID)
            if (existing == null) {
                val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                val ch = NotificationChannel(CHANNEL_ID, "Сообщения и обновления Messege", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "Мгновенные уведомления о новых сообщениях и обновлениях"
                    enableLights(true)
                    lightColor = Color.parseColor("#3390EC")
                    enableVibration(true)
                    vibrationPattern = longArrayOf(0L, 180L, 90L, 180L)
                    lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                    setShowBadge(true)
                    setSound(soundUri, Notification.AUDIO_ATTRIBUTES_DEFAULT)
                }
                mgr.createNotificationChannel(ch)
            }
        }
    }

    fun formatCleanPreview(rawText: String): String {
        val t = rawText.trim()
        return when {
            t.startsWith("[VOICE") -> "🎤 Голосовое сообщение"
            t.startsWith("[IMG_B64:") -> "🖼 Фотография"
            t.startsWith("[VID_B64:") -> "🎬 Видеозапись"
            t.startsWith("[FILE_B64:") -> "📎 Файл"
            t.startsWith("[UPDATE_CARD:") -> {
                val after = t.substringAfter('\n', "").trim()
                after.lineSequence().firstOrNull()?.take(90)?.ifBlank { "🚀 Доступно новое обновление Messege" } ?: "🚀 Доступно новое обновление Messege"
            }
            t.startsWith("[CALL_") -> "📞 Входящий звонок"
            t.isBlank() -> "Новое сообщение"
            else -> t
        }
    }

    private fun buildCircleAvatar(avatarB64: String, title: String): Bitmap {
        val size = 128
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val raw = avatarB64.substringAfter("base64,", avatarB64).trim()
        var decoded: Bitmap? = null
        if (raw.isNotBlank()) {
            try {
                val bytes = Base64.decode(raw, Base64.DEFAULT)
                decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            } catch (_: Exception) {}
        }
        if (decoded != null) {
            val shader = BitmapShader(Bitmap.createScaledBitmap(decoded, size, size, true), Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
            paint.shader = shader
            canvas.drawCircle(size / 2f, size / 2f, size / 2f, paint)
        } else {
            paint.color = Color.parseColor("#3390EC")
            canvas.drawCircle(size / 2f, size / 2f, size / 2f, paint)
            val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 54f
                typeface = Typeface.DEFAULT_BOLD
                textAlign = Paint.Align.CENTER
            }
            val yPos = size / 2f - (tp.descent() + tp.ascent()) / 2f
            canvas.drawText(title.ifBlank { "M" }.take(1).uppercase(), size / 2f, yPos, tp)
        }
        return out
    }

    fun showPush(context: Context, title: String, body: String, peerUid: String = title, unreadCount: Int = 1, isTest: Boolean = false, avatarB64: String = "") {
        ensureChannel(context)
        val cfg = NotificationFeedback.loadConfig(context)
        if (!isTest) {
            if (cfg.mode == "MUTE") return
            val isGroup = peerUid.startsWith("group_")
            if (isGroup && !cfg.groupsEnabled) return
            if (!isGroup && !cfg.dmEnabled) return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return

        val cleanBody = formatCleanPreview(body)
        val displayBody = if (cfg.showText || isTest) cleanBody else "Новое сообщение"
        val safeTitle = title.ifBlank { "Messege" }
        val notifId = peerUid.hashCode()

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra("open_chat_id", peerUid)
        }
        val pi = PendingIntent.getActivity(context, notifId, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val circleBmp = buildCircleAvatar(avatarB64, safeTitle)
        val sender = Person.Builder().setName(safeTitle).setIcon(IconCompat.createWithBitmap(circleBmp)).build()
        val style = NotificationCompat.MessagingStyle(sender).addMessage(displayBody, System.currentTimeMillis(), sender)
        val sub = if (unreadCount > 1) "$unreadCount новых сообщений" else null

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.sym_action_chat)
            .setLargeIcon(circleBmp)
            .setContentTitle(safeTitle)
            .setContentText(displayBody)
            .setSubText(sub)
            .setStyle(style)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setAutoCancel(true)
            .setContentIntent(pi)

        try {
            NotificationManagerCompat.from(context).notify(notifId, builder.build())
        } catch (_: Exception) {}
    }

    fun cancelChatPush(context: Context, peerUid: String) {
        try { NotificationManagerCompat.from(context).cancel(peerUid.hashCode()) } catch (_: Exception) {}
    }
}