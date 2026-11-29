package com.example.mymesender.util

import android.content.Context
import android.media.RingtoneManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.example.mymesender.data.NotificationConfig

object NotificationFeedback {
    fun loadConfig(context: Context): NotificationConfig {
        val p = context.getSharedPreferences("messege_notif_cfg", Context.MODE_PRIVATE)
        return NotificationConfig(
            mode = p.getString("mode", "ALL") ?: "ALL",
            allAccounts = p.getBoolean("allAccounts", true),
            dmEnabled = p.getBoolean("dmEnabled", true),
            groupsEnabled = p.getBoolean("groupsEnabled", true),
            feedsEnabled = p.getBoolean("feedsEnabled", true),
            storiesEnabled = p.getBoolean("storiesEnabled", false),
            reactionsEnabled = p.getBoolean("reactionsEnabled", true),
            callVibro = p.getString("callVibro", "По умолчанию") ?: "По умолчанию",
            ringtone = p.getString("ringtone", "Sapphire Chime") ?: "Sapphire Chime",
            showBadge = p.getBoolean("showBadge", true),
            includeMuted = p.getBoolean("includeMuted", false),
            countMsgs = p.getBoolean("countMsgs", true),
            inAppSound = p.getBoolean("inAppSound", true),
            inAppVibro = p.getBoolean("inAppVibro", true),
            showText = p.getBoolean("showText", true),
            inChatSound = p.getBoolean("inChatSound", true),
            popupBanners = p.getBoolean("popupBanners", true),
            contactJoined = p.getBoolean("contactJoined", true),
            pinnedEvents = p.getBoolean("pinnedEvents", true),
            autoRestart = p.getBoolean("autoRestart", true),
            persistentSync = p.getBoolean("persistentSync", true),
            repeatEvery = p.getString("repeatEvery", "1 час") ?: "1 час"
        )
    }

    fun saveConfig(context: Context, c: NotificationConfig) {
        context.getSharedPreferences("messege_notif_cfg", Context.MODE_PRIVATE).edit()
            .putString("mode", c.mode)
            .putBoolean("allAccounts", c.allAccounts)
            .putBoolean("dmEnabled", c.dmEnabled)
            .putBoolean("groupsEnabled", c.groupsEnabled)
            .putBoolean("feedsEnabled", c.feedsEnabled)
            .putBoolean("storiesEnabled", c.storiesEnabled)
            .putBoolean("reactionsEnabled", c.reactionsEnabled)
            .putString("callVibro", c.callVibro)
            .putString("ringtone", c.ringtone)
            .putBoolean("showBadge", c.showBadge)
            .putBoolean("includeMuted", c.includeMuted)
            .putBoolean("countMsgs", c.countMsgs)
            .putBoolean("inAppSound", c.inAppSound)
            .putBoolean("inAppVibro", c.inAppVibro)
            .putBoolean("showText", c.showText)
            .putBoolean("inChatSound", c.inChatSound)
            .putBoolean("popupBanners", c.popupBanners)
            .putBoolean("contactJoined", c.contactJoined)
            .putBoolean("pinnedEvents", c.pinnedEvents)
            .putBoolean("autoRestart", c.autoRestart)
            .putBoolean("persistentSync", c.persistentSync)
            .putString("repeatEvery", c.repeatEvery)
            .apply()
    }

    fun triggerSignal(context: Context, cfg: NotificationConfig, isCall: Boolean = false) {
        if (cfg.mode == "MUTE") return
        if (cfg.inAppSound && cfg.ringtone != "Без звука") {
            try {
                val type = if (isCall) RingtoneManager.TYPE_RINGTONE else RingtoneManager.TYPE_NOTIFICATION
                val uri = RingtoneManager.getDefaultUri(type)
                RingtoneManager.getRingtone(context, uri)?.play()
            } catch (_: Exception) {}
        }
        if (cfg.inAppVibro && cfg.callVibro != "Выкл.") {
            try {
                val ms = when (cfg.callVibro) {
                    "Короткий" -> 80L
                    "Длинный" -> 350L
                    else -> 160L
                }
                val vib = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
                } else {
                    @Suppress("DEPRECATION")
                    context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vib.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    @Suppress("DEPRECATION")
                    vib.vibrate(ms)
                }
            } catch (_: Exception) {}
        }
    }
}
