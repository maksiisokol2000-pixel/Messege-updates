package com.example.mymesender.ui.profile
import android.content.Context; import android.net.Uri; import android.widget.Toast
import androidx.activity.compose.BackHandler; import androidx.activity.compose.rememberLauncherForActivityResult; import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize; import androidx.compose.foundation.*; import androidx.compose.foundation.gestures.detectTapGestures; import androidx.compose.foundation.layout.*; import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons; import androidx.compose.material.icons.rounded.*; import androidx.compose.material3.*; import androidx.compose.runtime.*; import androidx.compose.ui.*
import androidx.compose.ui.draw.clip; import androidx.compose.ui.graphics.*; import androidx.compose.ui.graphics.vector.ImageVector; import androidx.compose.ui.input.pointer.pointerInput; import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager; import androidx.compose.ui.platform.LocalContext; import androidx.compose.ui.text.AnnotatedString; import androidx.compose.ui.text.font.FontWeight; import androidx.compose.ui.unit.*
import com.example.mymesender.data.CloudMessengerApi; import com.example.mymesender.data.SettingsManager
import com.example.mymesender.data.CloudStory; import com.example.mymesender.ui.components.CreateStoryDialog; import com.example.mymesender.ui.components.StoryViewerDialog; import com.example.mymesender.ui.components.LiquidGlassBox; import com.example.mymesender.ui.components.RealQrCodeBox
import com.example.mymesender.ui.settings.AccountScreen; import com.example.mymesender.ui.settings.messegeAccents; import com.example.mymesender.util.MediaChatHelper; import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers; import kotlinx.coroutines.launch; import kotlinx.coroutines.withContext; import org.json.JSONArray

@Composable fun ProfileScreen(settingsManager: SettingsManager, onBackToChats: () -> Unit) {
    val profile by settingsManager.userProfile.collectAsState(); val settings by settingsManager.appSettings.collectAsState(); val posts by settingsManager.profilePosts.collectAsState()
    val accent = messegeAccents.getOrElse(settings.accentColorIndex) { messegeAccents.first() }; val context = LocalContext.current; val clipboard = LocalClipboardManager.current; val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("messege_prefs", Context.MODE_PRIVATE) }
    val avatarHistory by settingsManager.avatarHistory.collectAsState(); var myStories by remember { mutableStateOf<List<CloudStory>>(emptyList()) }; var viewerStoryIdx by remember { mutableIntStateOf(-1) }
    var photoIndex by remember { mutableIntStateOf(0) }; var expandedHeader by remember { mutableStateOf(false) }; var showMenu by remember { mutableStateOf(false) }
    var showQrDialog by remember { mutableStateOf(false) }; var showEditDialog by remember { mutableStateOf(false) }; var showNewPostDialog by remember { mutableStateOf(false) }; var showCreateStory by remember { mutableStateOf(false) }; var tabIndex by remember { mutableIntStateOf(0) }
    fun syncHistory(newList: List<String>, updateCloud: Boolean = true) {
        settingsManager.saveAvatarHistory(newList); val trimmed = settingsManager.avatarHistory.value; val main = trimmed.firstOrNull().orEmpty()
        prefs.edit().putString("avatar_b64", main).putString("avatar_history", JSONArray(trimmed).toString()).apply()
        if (updateCloud) { val uid = FirebaseAuth.getInstance().currentUser?.uid.orEmpty(); if (uid.isNotBlank()) scope.launch(Dispatchers.IO) { CloudMessengerApi.updateAvatarBase64(uid, main); CloudMessengerApi.updateAvatarHistoryCloud(uid, trimmed) } }
    }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) scope.launch(Dispatchers.IO) {
            val b64 = MediaChatHelper.encodeAvatar(context, uri)
            if (b64.isNotEmpty()) withContext(Dispatchers.Main) { syncHistory(listOf(b64) + avatarHistory.filterNot { it == b64 }, true); photoIndex = 0; expandedHeader = true }
        }
    }
    LaunchedEffect(Unit) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid.orEmpty()
        if (uid.isNotBlank()) try { val cloudB64 = CloudMessengerApi.fetchAllUsers().find { it.uid == uid }?.avatarBase64.orEmpty(); if (cloudB64.isNotBlank() && !avatarHistory.contains(cloudB64)) syncHistory(listOf(cloudB64) + avatarHistory, false); myStories = CloudMessengerApi.fetchActiveStories().filter { it.authorUid == uid } } catch (_: Exception) {}
    }
    BackHandler(enabled = expandedHeader) { expandedHeader = false; photoIndex = 0 }
    BackHandler(enabled = showEditDialog) { showEditDialog = false }; if (showEditDialog) { AccountScreen(settingsManager = settingsManager, onBackClick = { showEditDialog = false }); return }
    val fullName = listOf(profile.name.ifBlank { "Пользователь" }, profile.lastName).filter { it.isNotBlank() }.joinToString(" ")
    val uname = profile.username.trimStart('@').ifBlank { "username" }
    val safeIdx = photoIndex.coerceIn(0, (avatarHistory.size - 1).coerceAtLeast(0))
    val currentB64 = if (expandedHeader) avatarHistory.getOrNull(safeIdx).orEmpty() else avatarHistory.firstOrNull().orEmpty()
    val currentBmp = remember(currentB64) { MediaChatHelper.decodeBitmap(currentB64) }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).verticalScroll(rememberScrollState())) {
        Box(Modifier.fillMaxWidth().animateContentSize()) {
            if (expandedHeader && currentBmp != null) {
                Box(Modifier.fillMaxWidth().height(445.dp)) {
                    Image(bitmap = currentBmp, contentDescription = null, contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize().pointerInput(avatarHistory.size, safeIdx) {
                            detectTapGestures { offset -> if (avatarHistory.size > 1) photoIndex = if (offset.x < size.width * 0.35f) (safeIdx - 1 + avatarHistory.size) % avatarHistory.size else (safeIdx + 1) % avatarHistory.size else expandedHeader = false }
                        })
                    Box(Modifier.fillMaxWidth().height(110.dp).align(Alignment.TopCenter).background(Brush.verticalGradient(listOf(Color.Black.copy(0.55f), Color.Transparent))))
                    Box(Modifier.fillMaxWidth().height(235.dp).align(Alignment.BottomCenter).background(Brush.verticalGradient(listOf(Color.Transparent, MaterialTheme.colorScheme.background.copy(0.75f), MaterialTheme.colorScheme.background))))
                    Column(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) { avatarHistory.indices.forEach { i -> Box(Modifier.weight(1f).height(2.5.dp).clip(CircleShape).background(if (i == safeIdx) Color.White else Color.White.copy(0.35f))) } }
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(38.dp).clip(CircleShape).background(Color.Black.copy(0.38f)).clickable { showQrDialog = true }, contentAlignment = Alignment.Center) { Icon(Icons.Rounded.QrCode2, null, tint = Color.White, modifier = Modifier.size(20.dp)) }
                            Spacer(Modifier.weight(1f))
                            Box {
                                Box(Modifier.size(38.dp).clip(CircleShape).background(Color.Black.copy(0.38f)).clickable { showMenu = true }, contentAlignment = Alignment.Center) { Icon(Icons.Rounded.MoreVert, null, tint = Color.White, modifier = Modifier.size(20.dp)) }
                                DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                                    if (safeIdx > 0) DropdownMenuItem(text = { Text("Сделать основным") }, onClick = { showMenu = false; val chosen = avatarHistory[safeIdx]; syncHistory(listOf(chosen) + avatarHistory.filterIndexed { idx, _ -> idx != safeIdx }, true); photoIndex = 0 })
                                    DropdownMenuItem(text = { Text("Удалить фото") }, onClick = { showMenu = false; val updated = avatarHistory.filterIndexed { idx, _ -> idx != safeIdx }; syncHistory(updated, true); if (updated.isEmpty()) expandedHeader = false else photoIndex = safeIdx.coerceAtMost(updated.size - 1) })
                                    DropdownMenuItem(text = { Text("Свернуть фото") }, onClick = { showMenu = false; expandedHeader = false; photoIndex = 0 })
                                }
                            }
                        }
                    }
                    Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) { Text(fullName, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = Color.White); Text("в сети", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = Color.White.copy(0.85f)) }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TgExpandedPhotoBtn(Modifier.weight(1f), Icons.Rounded.AddAPhoto, "Выбрать фото") { photoPicker.launch("image/*") }
                            TgExpandedPhotoBtn(Modifier.weight(1f), Icons.Rounded.Edit, "Изменить") { showEditDialog = true }
                            TgExpandedPhotoBtn(Modifier.weight(1f), Icons.Rounded.AutoAwesome, "История") { showCreateStory = true }
                        }
                    }
                }
            } else {
                Column(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(accent.copy(alpha = 0.22f), MaterialTheme.colorScheme.background))).statusBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        LiquidGlassBox(Modifier.size(40.dp).clickable { showQrDialog = true }, CircleShape, accent, settings.glassEnabled, settings.glassIntensity, settings.glassReflection, 6.dp) { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.QrCode2, null, tint = Color.White, modifier = Modifier.size(20.dp)) } }
                        Spacer(Modifier.weight(1f))
                        LiquidGlassBox(Modifier.size(40.dp).clickable { showEditDialog = true }, CircleShape, accent, settings.glassEnabled, settings.glassIntensity, settings.glassReflection, 6.dp) { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Edit, null, tint = Color.White, modifier = Modifier.size(19.dp)) } }
                    }
                    Box(Modifier.size(96.dp).clip(CircleShape).background(Brush.linearGradient(listOf(accent.copy(0.4f), Color(0xFF1E293B)))).border(2.dp, accent, CircleShape).clickable { if (avatarHistory.isNotEmpty()) { photoIndex = 0; expandedHeader = true } else photoPicker.launch("image/*") }, contentAlignment = Alignment.Center) {
                        if (currentBmp != null) Image(bitmap = currentBmp, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        else Text(fullName.take(1).uppercase(), fontSize = 36.sp, fontWeight = FontWeight.ExtraBold, color = accent)
                    }
                    Text(fullName, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onBackground); Text("в сети", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = accent)
                    Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TgProfileActionBtn(Modifier.weight(1f), Icons.Rounded.AddAPhoto, "Выбрать фото", accent) { photoPicker.launch("image/*") }
                        TgProfileActionBtn(Modifier.weight(1f), Icons.Rounded.Edit, "Изменить", accent) { showEditDialog = true }
                        TgProfileActionBtn(Modifier.weight(1f), Icons.Rounded.IosShare, "Поделиться", accent) { clipboard.setText(AnnotatedString("@$uname")); Toast.makeText(context, "Ссылка @$uname скопирована", Toast.LENGTH_SHORT).show() }
                    }
                }
            }
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            com.example.mymesender.ui.components.AppGlassCard(shape = RoundedCornerShape(20.dp), settings = settings, elevation = 8.dp) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    TgInfoRow("@$uname", "Имя пользователя", accent) { clipboard.setText(AnnotatedString("@$uname")); Toast.makeText(context, "Скопировано: @$uname", Toast.LENGTH_SHORT).show() }
                    if (profile.bio.isNotBlank()) { HorizontalDivider(thickness = 0.5.dp, color = Color.White.copy(0.07f)); TgInfoRow(profile.bio, "О себе", MaterialTheme.colorScheme.onSurface) {} }
                    if (profile.age.isNotBlank()) { HorizontalDivider(thickness = 0.5.dp, color = Color.White.copy(0.07f)); TgInfoRow(profile.age, "День рождения", MaterialTheme.colorScheme.onSurface) {} }
                }
            }
            com.example.mymesender.ui.components.AppGlassCard(shape = RoundedCornerShape(20.dp), settings = settings, elevation = 8.dp) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Row(Modifier.clip(CircleShape).background(Color.White.copy(0.06f)).padding(3.dp)) {
                            listOf("Публикации", "Истории").forEachIndexed { idx, label -> val sel = tabIndex == idx; Box(Modifier.clip(CircleShape).background(if (sel) accent else Color.Transparent).clickable { tabIndex = idx }.padding(horizontal = 14.dp, vertical = 6.dp)) { Text(label, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = if (sel) Color.White else Color.White.copy(0.7f)) } }
                        }
                        Spacer(Modifier.weight(1f))
                        Surface(shape = CircleShape, color = accent, modifier = Modifier.clickable { if (tabIndex == 0) showNewPostDialog = true else showCreateStory = true }) { Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) { Icon(Icons.Rounded.Add, null, tint = Color.White, modifier = Modifier.size(16.dp)); Text("Добавить", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White) } }
                    }
                    if (tabIndex == 0) {
                        if (posts.isEmpty()) Column(Modifier.fillMaxWidth().padding(vertical = 18.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) { Text("Публикаций пока нет", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White); Text("Добавьте заметку в свой профиль Telegram-стиля", fontSize = 12.sp, color = Color.White.copy(0.6f)) }
                        else posts.forEach { post -> Surface(shape = RoundedCornerShape(14.dp), color = Color.White.copy(0.05f), modifier = Modifier.fillMaxWidth()) { Text(post, color = Color.White, fontSize = 14.sp, modifier = Modifier.padding(12.dp)) } }
                    } else if (myStories.isEmpty()) Column(Modifier.fillMaxWidth().padding(vertical = 18.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) { Text("Активных историй нет", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface); Text("Нажмите «+ Добавить», чтобы выложить историю", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) } else myStories.forEachIndexed { sIdx, stItem -> Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth().clickable { viewerStoryIdx = sIdx }) { Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) { Icon(Icons.Rounded.AutoAwesome, null, tint = accent, modifier = Modifier.size(20.dp)); Text(stItem.caption.ifBlank { "История #${sIdx + 1}" }, color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp, modifier = Modifier.weight(1f)); Text("Смотреть", fontSize = 12.sp, color = accent, fontWeight = FontWeight.Bold) } } }
                }
            }
            Spacer(Modifier.height(90.dp))
        }
    }
    if (showQrDialog) { AlertDialog(onDismissRequest = { showQrDialog = false }, confirmButton = { TextButton(onClick = { showQrDialog = false }) { Text("Закрыть") } }, title = { Text("@$uname") }, text = { Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { RealQrCodeBox(payload = "https://messege.app", size = 200.dp, accent = accent) } }) }
    if (showNewPostDialog) { var pTxt by remember { mutableStateOf("") }; AlertDialog(onDismissRequest = { showNewPostDialog = false }, title = { Text("Новая публикация") }, text = { OutlinedTextField(value = pTxt, onValueChange = { pTxt = it }, placeholder = { Text("Что нового?") }, modifier = Modifier.fillMaxWidth()) }, confirmButton = { TextButton(onClick = { if (pTxt.isNotBlank()) { val uidPost = FirebaseAuth.getInstance().currentUser?.uid.orEmpty(); if (uidPost.isNotBlank()) scope.launch { CloudMessengerApi.publishUserPost(uidPost, pTxt.trim()) }; settingsManager.addProfilePost(pTxt.trim()); showNewPostDialog = false } }) { Text("Опубликовать") } }, dismissButton = { TextButton(onClick = { showNewPostDialog = false }) { Text("Отмена") } }) }
    if (viewerStoryIdx >= 0 && myStories.isNotEmpty()) { StoryViewerDialog(stories = myStories, initialIndex = viewerStoryIdx, onDismiss = { viewerStoryIdx = -1 }, onMarkViewed = {}, onReplyToStory = { _, _ -> }) }; if (showCreateStory) { CreateStoryDialog(accent = accent, onDismiss = { showCreateStory = false }, onPublish = { img, cap, bg -> showCreateStory = false; scope.launch { val uid = FirebaseAuth.getInstance().currentUser?.uid.orEmpty(); if (uid.isNotBlank()) { CloudMessengerApi.publishStory(uid, fullName, img, cap, bg); myStories = CloudMessengerApi.fetchActiveStories().filter { it.authorUid == uid }; Toast.makeText(context, "История опубликована", Toast.LENGTH_SHORT).show() } } }) }
}
@Composable private fun TgExpandedPhotoBtn(modifier: Modifier, icon: ImageVector, label: String, onClick: () -> Unit) { Column(modifier.clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.16f)).border(0.6.dp, Color.White.copy(0.2f), RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) { Icon(icon, null, tint = Color.White, modifier = Modifier.size(20.dp)); Text(label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Color.White, maxLines = 1) } }
@Composable private fun TgProfileActionBtn(modifier: Modifier, icon: ImageVector, label: String, accent: Color, onClick: () -> Unit) { LiquidGlassBox(modifier = modifier.clickable(onClick = onClick), shape = RoundedCornerShape(16.dp), accent = accent, elevation = 6.dp) { Column(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) { Icon(icon, null, tint = accent, modifier = Modifier.size(20.dp)); Text(label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface) } } }
@Composable private fun TgInfoRow(value: String, label: String, valueColor: Color, onClick: () -> Unit) { Column(Modifier.fillMaxWidth().clickable(onClick = onClick), verticalArrangement = Arrangement.spacedBy(2.dp)) { Text(value, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = valueColor); Text(label, fontSize = 12.sp, color = Color.White.copy(0.55f)) } }
