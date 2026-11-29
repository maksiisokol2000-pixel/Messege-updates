package com.example.mymesender.ui.settings
import android.Manifest; import android.content.Intent; import android.content.pm.PackageManager; import android.os.Build; import android.provider.Settings; import android.widget.Toast
import androidx.compose.foundation.*; import androidx.compose.foundation.layout.*; import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons; import androidx.compose.material.icons.automirrored.rounded.ArrowBack; import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*; import androidx.compose.runtime.*; import androidx.compose.ui.*; import androidx.compose.ui.draw.clip; import androidx.compose.ui.graphics.Color; import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext; import androidx.compose.ui.text.font.FontWeight; import androidx.compose.ui.unit.*; import androidx.core.content.ContextCompat
import com.example.mymesender.data.NotificationConfig; import com.example.mymesender.data.SettingsManager; import com.example.mymesender.util.NotificationFeedback; import com.example.mymesender.util.PushNotificationHelper

@Composable fun NotificationsScreen(settingsManager: SettingsManager, onBackClick: () -> Unit) {
    val settings by settingsManager.appSettings.collectAsState(); val accent = messegeAccents.getOrElse(settings.accentColorIndex) { messegeAccents.first() }
    val context = LocalContext.current; var cfg by remember { mutableStateOf(NotificationFeedback.loadConfig(context)) }
    val hasPerm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED else true
    fun update(newCfg: NotificationConfig) {
        cfg = newCfg; NotificationFeedback.saveConfig(context, newCfg)
        settingsManager.saveAppSettings(settings.copy(notificationsEnabled = newCfg.mode != "MUTE" && (newCfg.dmEnabled || newCfg.groupsEnabled), soundEnabled = newCfg.inAppSound && newCfg.mode != "MUTE"))
    }
    Scaffold(topBar = {
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            com.example.mymesender.ui.components.AppGlassCard(modifier = Modifier.size(42.dp).clickable(onClick = onBackClick), shape = CircleShape, settings = settings, elevation = 6.dp) { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, null, modifier = Modifier.size(20.dp)) } }
            Text("Уведомления и звуки", fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            TextButton(onClick = { PushNotificationHelper.showPush(context, "Messege", "Проверка Push-уведомлений!", "test_push", 1, true); Toast.makeText(context, "Тестовое уведомление отправлено", Toast.LENGTH_SHORT).show() }) { Text("Тест", color = accent, fontWeight = FontWeight.Bold) }
        }
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (!hasPerm) {
                Surface(shape = RoundedCornerShape(18.dp), color = Color(0xFFEF4444).copy(0.14f), border = BorderStroke(1.dp, Color(0xFFEF4444).copy(0.4f)), modifier = Modifier.fillMaxWidth().clickable { val i = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName); context.startActivity(i) }) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.NotificationsOff, null, tint = Color(0xFFEF4444))
                        Column(Modifier.weight(1f)) { Text("Уведомления отключены в системе", fontWeight = FontWeight.Bold, fontSize = 14.sp); Text("Нажмите, чтобы разрешить показ уведомлений", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                }
            }
            TgNotifSection("УВЕДОМЛЕНИЯ ИЗ ЧАТОВ", accent) {
                TgNotifSwitch(Icons.Rounded.Person, Color(0xFF3B82F6), "Личные чаты", if (cfg.dmEnabled) "Вкл." else "Выкл.", cfg.dmEnabled, accent) { update(cfg.copy(dmEnabled = it, mode = if (it || cfg.groupsEnabled) "ALL" else "MUTE")) }
                HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                TgNotifSwitch(Icons.Rounded.Group, Color(0xFF10B981), "Группы", if (cfg.groupsEnabled) "Вкл." else "Выкл.", cfg.groupsEnabled, accent) { update(cfg.copy(groupsEnabled = it, mode = if (it || cfg.dmEnabled) "ALL" else "MUTE")) }
                HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                TgNotifSwitch(Icons.Rounded.AutoAwesome, Color(0xFFF59E0B), "Истории", if (cfg.storiesEnabled) "Вкл." else "Выкл.", cfg.storiesEnabled, accent) { update(cfg.copy(storiesEnabled = it)) }
            }
            TgNotifSection("В ПРИЛОЖЕНИИ", accent) {
                TgNotifSwitch(Icons.Rounded.VolumeUp, Color(0xFF8B5CF6), "Звуки в чате", "Звуковые сигналы при получении", cfg.inAppSound, accent) { update(cfg.copy(inAppSound = it)) }
                HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                TgNotifSwitch(Icons.Rounded.Vibration, Color(0xFF06B6D4), "Вибрация в приложении", "Тактильный отклик", cfg.inAppVibro, accent) { update(cfg.copy(inAppVibro = it)) }
                HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                TgNotifSwitch(Icons.Rounded.Visibility, Color(0xFFEC4899), "Показывать текст", "Текст сообщения в уведомлении", cfg.showText, accent) { update(cfg.copy(showText = it)) }
                HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                TgNotifSwitch(Icons.Rounded.NotificationsActive, Color(0xFF22C55E), "Всплывающие баннеры", "Показывать поверх экрана", cfg.popupBanners, accent) { update(cfg.copy(popupBanners = it)) }
            }
            TgNotifSection("СЧЁТЧИК СООБЩЕНИЙ", accent) {
                TgNotifSwitch(Icons.Rounded.MarkChatUnread, Color(0xFF6366F1), "Показывать счётчик", "Значок непрочитанных", cfg.showBadge, accent) { update(cfg.copy(showBadge = it)) }
                HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                TgNotifSwitch(Icons.Rounded.Forum, Color(0xFF14B8A6), "Считать сообщения", "Все сообщения вместо чатов", cfg.countMsgs, accent) { update(cfg.copy(countMsgs = it)) }
            }
            Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth().clickable { update(NotificationConfig()); Toast.makeText(context, "Настройки уведомлений сброшены", Toast.LENGTH_SHORT).show() }) {
                Box(Modifier.padding(16.dp), contentAlignment = Alignment.Center) { Text("Сбросить все настройки", color = Color(0xFFEF4444), fontWeight = FontWeight.SemiBold, fontSize = 15.sp) }
            }
            Spacer(Modifier.height(100.dp))
        }
    }
}
@Composable private fun TgNotifSection(title: String, accent: Color, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = accent, modifier = Modifier.padding(start = 12.dp))
        com.example.mymesender.ui.components.LiquidGlassBox(shape = RoundedCornerShape(20.dp), accent = accent, elevation = 6.dp) { Column(Modifier.padding(horizontal = 14.dp, vertical = 4.dp), content = content) }
    }
}
@Composable private fun TgNotifSwitch(icon: ImageVector, badgeColor: Color, title: String, subtitle: String, checked: Boolean, accent: Color, onCheckedChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onCheckedChange(!checked) }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(32.dp).clip(RoundedCornerShape(9.dp)).background(badgeColor), contentAlignment = Alignment.Center) { Icon(icon, null, tint = Color.White, modifier = Modifier.size(18.dp)) }
        Column(Modifier.weight(1f)) { Text(title, fontSize = 15.sp, fontWeight = FontWeight.Medium); Text(subtitle, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        Switch(checked = checked, onCheckedChange = onCheckedChange, colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = accent))
    }
}