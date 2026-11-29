package com.example.mymesender.util
import android.Manifest; import android.app.NotificationChannel; import android.app.NotificationManager; import android.app.PendingIntent
import android.content.Context; import android.content.Intent; import android.content.pm.PackageManager; import android.graphics.*
import android.os.Build; import android.util.Base64
import androidx.core.app.NotificationCompat; import androidx.core.app.NotificationManagerCompat; import androidx.core.app.Person; import androidx.core.content.ContextCompat; import androidx.core.graphics.drawable.IconCompat
import com.example.mymesender.MainActivity

object PushNotificationHelper {
    private const val CHANNEL_ID = "messege_telegram_push_v2"
    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val ch = NotificationChannel(CHANNEL_ID, "Сообщения Messege", NotificationManager.IMPORTANCE_HIGH).apply { description = "Входящие личные и групповые сообщения"; enableVibration(true); setShowBadge(true) }
            mgr.createNotificationChannel(ch)
        }
    }
    private fun buildCircleAvatar(b64: String, title: String): Bitmap {
        val size = 128; val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888); val canvas = Canvas(out); val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val raw = if (b64.isNotBlank()) try { val b = Base64.decode(b64, Base64.DEFAULT); BitmapFactory.decodeByteArray(b, 0, b.size) } catch (_: Exception) { null } else null
        if (raw != null) {
            val sc = maxOf(size.toFloat() / raw.width, size.toFloat() / raw.height)
            val scaled = Bitmap.createScaledBitmap(raw, (raw.width * sc).toInt().coerceAtLeast(1), (raw.height * sc).toInt().coerceAtLeast(1), true)
            val shader = BitmapShader(scaled, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
            val m = Matrix(); m.setTranslate((size - scaled.width) / 2f, (size - scaled.height) / 2f); shader.setLocalMatrix(m); paint.shader = shader
            canvas.drawCircle(size / 2f, size / 2f, size / 2f, paint)
        } else {
            paint.color = Color.parseColor("#3390EC"); canvas.drawCircle(size / 2f, size / 2f, size / 2f, paint)
            val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 54f; typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER }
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
        val displayBody = if (cfg.showText || isTest) body else "Новое сообщение"
        val notifId = peerUid.hashCode()
        val intent = Intent(context, MainActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP; putExtra("open_chat_id", peerUid) }
        val pi = PendingIntent.getActivity(context, notifId, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val circleBmp = buildCircleAvatar(avatarB64, title)
        val sender = Person.Builder().setName(title).setIcon(IconCompat.createWithBitmap(circleBmp)).build()
        val style = NotificationCompat.MessagingStyle(sender).addMessage(displayBody, System.currentTimeMillis(), sender)
        val sub = if (unreadCount > 1) "$unreadCount новых сообщений" else null
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.sym_action_chat).setLargeIcon(circleBmp).setContentTitle(title).setContentText(displayBody).setSubText(sub)
            .setStyle(style).setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setPriority(if (cfg.popupBanners || isTest) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .setDefaults(if (cfg.inAppSound || isTest) NotificationCompat.DEFAULT_ALL else NotificationCompat.DEFAULT_LIGHTS)
            .setAutoCancel(true).setContentIntent(pi)
        try { NotificationManagerCompat.from(context).notify(notifId, builder.build()) } catch (_: Exception) {}
    }
    fun cancelChatPush(context: Context, peerUid: String) { try { NotificationManagerCompat.from(context).cancel(peerUid.hashCode()) } catch (_: Exception) {} }
}