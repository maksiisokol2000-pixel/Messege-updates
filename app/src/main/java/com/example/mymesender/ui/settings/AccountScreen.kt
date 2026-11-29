package com.example.mymesender.ui.settings

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.mymesender.data.CloudMessengerApi
import com.example.mymesender.data.SettingsManager

import com.example.mymesender.ui.components.AppleDatePickerSheet
import com.example.mymesender.ui.components.LiquidGlassBox
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch

private val localAccents = listOf(Color(0xFF3B82F6), Color(0xFF06B6D4), Color(0xFF10B981), Color(0xFF8B5CF6), Color(0xFFF59E0B))

@Composable
fun AccountScreen(settingsManager: SettingsManager, onBackClick: () -> Unit) {
    val profile by settingsManager.userProfile.collectAsState()
    val settings by settingsManager.appSettings.collectAsState()
    val posts by settingsManager.profilePosts.collectAsState()
    val accent = localAccents.getOrElse(settings.accentColorIndex) { localAccents.first() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var firstName by remember(profile.name) { mutableStateOf(profile.name) }
    var lastName by remember(profile.lastName) { mutableStateOf(profile.lastName) }
    var bio by remember(profile.bio) { mutableStateOf(profile.bio) }
    var username by remember(profile.username) { mutableStateOf(profile.username) }
    var age by remember(profile.age) { mutableStateOf(profile.age) }

    var showNewPost by remember { mutableStateOf(false) }
    var showLogout by remember { mutableStateOf(false) }
    var showAiBotDialog by remember { mutableStateOf(false) }
    var aiAutoReplyEnabled by remember { mutableStateOf(false) }
    var showMultiAccToast by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showUsernameSheet by remember { mutableStateOf(false) }

    fun saveAll() {
        val cleanUser = username.trim().trimStart('@').lowercase()
        val cleanName = firstName.trim()
        val cleanLast = lastName.trim()
        settingsManager.saveUserProfile(
            profile.copy(id = (FirebaseAuth.getInstance().currentUser?.uid?.takeIf { it.isNotBlank() } ?: profile.id.takeIf { it.isNotBlank() } ?: "usr_$cleanUser"), name = cleanName, lastName = cleanLast, bio = bio.take(70).trim(), username = cleanUser, age = age.trim(), isRegistered = true)
        )
        val fbUser = FirebaseAuth.getInstance().currentUser
        val uid = fbUser?.uid?.takeIf { it.isNotBlank() } ?: profile.id.takeIf { it.isNotBlank() } ?: "usr_${cleanUser}"
        if (uid.isNotBlank() && cleanUser.isNotBlank()) {
            val fullName = listOf(cleanName.ifBlank { "Пользователь" }, cleanLast).filter { it.isNotBlank() }.joinToString(" ")
            scope.launch { CloudMessengerApi.registerUser(uid, fbUser?.email ?: "", fullName, cleanUser); CloudMessengerApi.updateUserBioAndBirthday(uid, bio.take(70).trim(), age.trim()) }
        }
    }

    Scaffold(
        topBar = {
            Row(
                modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LiquidGlassBox(
                    modifier = Modifier.size(44.dp).clickable { saveAll(); onBackClick() },
                    shape = CircleShape, accent = accent, enabled = settings.glassEnabled,
                    intensity = settings.glassIntensity, reflection = settings.glassReflection
                ) { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, null, modifier = Modifier.size(20.dp)) } }
                Spacer(Modifier.width(12.dp))
                Text("Аккаунт", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
                LiquidGlassBox(
                    modifier = Modifier.size(44.dp).clickable { saveAll(); Toast.makeText(context, "Сохранено", Toast.LENGTH_SHORT).show(); onBackClick() },
                    shape = CircleShape, accent = accent, enabled = settings.glassEnabled,
                    intensity = settings.glassIntensity, reflection = settings.glassReflection
                ) { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Check, null, tint = accent, modifier = Modifier.size(22.dp)) } }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, border = BorderStroke(0.6.dp, Color.White.copy(0.08f))) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    BasicTextField(value = firstName, onValueChange = { firstName = it }, singleLine = true, textStyle = LocalTextStyle.current.copy(color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp), modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), decorationBox = { inner -> if (firstName.isEmpty()) Text("Имя", color = MaterialTheme.colorScheme.onSurfaceVariant); inner() })
                    HorizontalDivider(thickness = 0.5.dp, color = Color.White.copy(0.08f))
                    BasicTextField(value = lastName, onValueChange = { lastName = it }, singleLine = true, textStyle = LocalTextStyle.current.copy(color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp), modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), decorationBox = { inner -> if (lastName.isEmpty()) Text("Фамилия", color = MaterialTheme.colorScheme.onSurfaceVariant); inner() })
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, border = BorderStroke(0.6.dp, Color.White.copy(0.08f))) {
                    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        BasicTextField(value = bio, onValueChange = { if (it.length <= 70) bio = it }, textStyle = LocalTextStyle.current.copy(color = MaterialTheme.colorScheme.onSurface, fontSize = 15.sp), modifier = Modifier.weight(1f), decorationBox = { inner -> if (bio.isEmpty()) Text("О себе", color = MaterialTheme.colorScheme.onSurfaceVariant); inner() })
                        Text("${70 - bio.length}", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Text("Напишите немного о себе. Ваш технический ID надёжно скрыт.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 8.dp))
            }
            Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, border = BorderStroke(0.6.dp, Color.White.copy(0.08f))) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Информация о Вас", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = accent)
                    Row(Modifier.fillMaxWidth().clickable { showUsernameSheet = true }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFFF59E0B)), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.AlternateEmail, null, tint = Color.White, modifier = Modifier.size(20.dp)) }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(if (username.isBlank()) "Указать @username" else "@" + username.trimStart('@'), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                            Text("Имя пользователя для поиска (@username)", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    HorizontalDivider(thickness = 0.5.dp, color = Color.White.copy(0.07f), modifier = Modifier.padding(start = 50.dp))
                    Row(Modifier.fillMaxWidth().clickable { showDatePicker = true }, verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(accent), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Cake, null, tint = Color.White, modifier = Modifier.size(20.dp)) }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(age.ifBlank { "Указать дату рождения" }, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = if (age.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
                            Text("День рождения", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, border = BorderStroke(0.6.dp, Color.White.copy(0.08f))) {
                Column {
                    Row(Modifier.fillMaxWidth().clickable { showNewPost = true }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFFF97316)), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Campaign, null, tint = Color.White, modifier = Modifier.size(21.dp)) }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Личный канал", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                            if (posts.isNotEmpty()) Text("Записей: ${posts.size}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text("Добавить", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = accent)
                    }
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), thickness = 0.5.dp, color = Color.White.copy(0.07f))
                    Row(Modifier.fillMaxWidth().clickable { showAiBotDialog = true }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(accent.copy(0.22f)), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.AutoAwesome, null, tint = accent, modifier = Modifier.size(21.dp)) }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("ИИ-ассистент чатов", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                                Spacer(Modifier.width(8.dp))
                                Surface(shape = RoundedCornerShape(6.dp), color = accent) { Text("AI", modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp), fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = Color.White) }
                            }
                            Text(if (aiAutoReplyEnabled) "Активен в ваше отсутствие" else "Автоответы по заданному сценарию", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Text("Подключите умного помощника Messege AI, который вежливо ответит собеседникам, пока вы заняты.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 8.dp))
            Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, border = BorderStroke(0.6.dp, Color.White.copy(0.08f))) {
                Column {
                    Row(Modifier.fillMaxWidth().clickable { showMultiAccToast = true }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(accent.copy(0.16f)), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.PersonAddAlt1, null, tint = accent, modifier = Modifier.size(21.dp)) }
                        Spacer(Modifier.width(12.dp))
                        Text("Добавить профиль", fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = accent)
                    }
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), thickness = 0.5.dp, color = Color.White.copy(0.07f))
                    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(38.dp).clip(RoundedCornerShape(19.dp)).background(accent.copy(0.25f)), contentAlignment = Alignment.Center) { Text((profile.name.firstOrNull() ?: 'M').uppercase(), fontWeight = FontWeight.Bold, color = accent) }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(listOf(profile.name.ifBlank { "Пользователь" }, profile.lastName).filter { it.isNotBlank() }.joinToString(" "), fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                            Text("@" + profile.username.ifBlank { "username" }, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(Icons.Rounded.CheckCircle, null, tint = accent, modifier = Modifier.size(20.dp))
                    }
                }
            }
            Text("Доступен 1 дополнительный профиль. С подпиской Messege Plus можно подключить до 3 профилей.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 8.dp))
            Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, border = BorderStroke(0.6.dp, Color(0xFFEF4444).copy(0.25f))) {
                Row(Modifier.fillMaxWidth().clickable { showLogout = true }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, null, tint = Color(0xFFEF4444), modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(12.dp))
                    Text("Выход", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color(0xFFEF4444))
                }
            }
            Spacer(Modifier.height(140.dp))
        }
    }
    if (showUsernameSheet) {
        UsernameEditorSheet(
            currentUsername = username,
            fullName = listOf(firstName.ifBlank { "Пользователь" }, lastName).filter { it.isNotBlank() }.joinToString(" "),
            accent = accent,
            onDismiss = { showUsernameSheet = false },
            onSaved = { newUser ->
                username = newUser
                settingsManager.saveUserProfile(profile.copy(id = profile.id.ifBlank { "usr_$newUser" }, name = firstName.trim(), lastName = lastName.trim(), bio = bio.take(70).trim(), username = newUser, age = age.trim(), isRegistered = true))
                showUsernameSheet = false
                Toast.makeText(context, "Имя @$newUser опубликовано для поиска", Toast.LENGTH_SHORT).show()
            }
        )
    }
    if (showDatePicker) { AppleDatePickerSheet(accent = accent, onSave = { age = it; showDatePicker = false }, onDelete = { age = ""; showDatePicker = false }, onDismiss = { showDatePicker = false }) }
    if (showMultiAccToast) { LaunchedEffect(Unit) { Toast.makeText(context, "Добавление второго профиля доступно в следующем обновлении Messege", Toast.LENGTH_SHORT).show(); showMultiAccToast = false } }
    if (showAiBotDialog) { AlertDialog(onDismissRequest = { showAiBotDialog = false }, title = { Text("ИИ-ассистент Messege") }, text = { Row(verticalAlignment = Alignment.CenterVertically) { Text("Автоматический ответ при статусе «Не в сети»", modifier = Modifier.weight(1f)); Switch(checked = aiAutoReplyEnabled, onCheckedChange = { aiAutoReplyEnabled = it }) } }, confirmButton = { TextButton(onClick = { showAiBotDialog = false }) { Text("Готово") } }) }
    if (showLogout) { AlertDialog(onDismissRequest = { showLogout = false }, title = { Text("Выйти из аккаунта?") }, text = { Text("Вы всегда сможете войти снова по вашей почте и паролю.") }, confirmButton = { TextButton(onClick = { try { FirebaseAuth.getInstance().signOut() } catch (_: Exception) {}; settingsManager.saveUserProfile(profile.copy(isRegistered = false)); showLogout = false; onBackClick() }) { Text("Выйти", color = Color(0xFFEF4444)) } }, dismissButton = { TextButton(onClick = { showLogout = false }) { Text("Отмена") } }) }
}





