package com.example.mymesender.ui.chats
import android.widget.Toast; import androidx.compose.foundation.*; import androidx.compose.foundation.layout.*; import androidx.compose.foundation.lazy.*; import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.BasicTextField; import androidx.compose.material.icons.Icons; import androidx.compose.material.icons.rounded.*; import androidx.compose.material3.*; import androidx.compose.material3.pulltorefresh.*
import androidx.compose.runtime.*; import androidx.compose.ui.*; import androidx.compose.ui.draw.*; import androidx.compose.ui.graphics.*; import androidx.compose.ui.graphics.vector.ImageVector; import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext; import androidx.compose.ui.text.font.FontWeight; import androidx.compose.ui.text.style.TextOverflow; import androidx.compose.ui.unit.*
import coil.compose.AsyncImage; import com.example.mymesender.data.*; import com.example.mymesender.data.local.ChatEntity
import com.example.mymesender.ui.components.*; import com.example.mymesender.ui.settings.messegeAccents; import com.example.mymesender.util.MediaChatHelper
import com.google.firebase.auth.FirebaseAuth; import kotlinx.coroutines.delay; import kotlinx.coroutines.launch; import java.text.SimpleDateFormat; import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun ChatsScreen(chats: List<ChatEntity>, settings: AppSettings = AppSettings(), folders: List<ChatFolder> = emptyList(), onChatClick: (String) -> Unit, onNewChatClick: () -> Unit = {}, onProfileClick: () -> Unit, onToggleTheme: () -> Unit = {}, isRefreshing: Boolean = false, onRefresh: () -> Unit = {}) {
    val context = LocalContext.current; val settingsMgr = remember { SettingsManager(context) }; val liveSettings by settingsMgr.appSettings.collectAsState()
    var query by remember { mutableStateOf("") }; var selectedTab by remember { mutableStateOf("ALL") }; var showTopMenu by remember { mutableStateOf(false) }
    var showGroupDialog by remember { mutableStateOf(false) }; var showCallsDialog by remember { mutableStateOf(false) }
    val storyScope = rememberCoroutineScope(); var stories by remember { mutableStateOf<List<CloudStory>>(emptyList()) }
    var cloudUsers by remember { mutableStateOf<Map<String, CloudUser>>(emptyMap()) }; var peerActions by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var showCreateStory by remember { mutableStateOf(false) }; var viewerStoryIndex by remember { mutableIntStateOf(-1) }
    val accent = messegeAccents.getOrElse(liveSettings.accentColorIndex) { messegeAccents.first() }
    val isDark = settings.themeStyle != "LIGHT"
    LaunchedEffect(Unit) { while (true) { try { val me = FirebaseAuth.getInstance().currentUser?.uid.orEmpty(); if (me.isNotBlank()) peerActions = CloudMessengerApi.fetchAllPeerActions(me) } catch (_: Exception) {}; delay(1500) } }
    LaunchedEffect(Unit) { try { stories = CloudMessengerApi.fetchActiveStories(); cloudUsers = CloudMessengerApi.fetchAllUsers().associateBy { it.uid } } catch (_: Exception) {} }
    val unreadChatsCount = remember(chats) { chats.count { it.unreadCount > 0 } }
    val botPinnedChat = remember(chats) {
        chats.find { it.id == "messege_official" } ?: ChatEntity(
            id = "messege_official",
            title = "Messege",
            avatarUrl = null,
            lastMessage = "🚀 Официальный бот обновлений · v${com.example.mymesender.BuildConfig.VERSION_NAME}",
            timestamp = System.currentTimeMillis(),
            unreadCount = 0
        )
    }
    val allWithBot = remember(chats, botPinnedChat) {
        chats.sortedWith(compareByDescending<ChatEntity> { it.timestamp })
    }
    val filtered = remember(allWithBot, query, selectedTab) {
        allWithBot.filter { c -> val msg = if (c.lastMessage.startsWith("[VOICE")) "Голосовое сообщение" else if (c.lastMessage.startsWith("[IMG_B64:")) "Фотография" else if (c.lastMessage.startsWith("[VID_B64:")) "Видеозапись" else c.lastMessage; val matchQ = query.isBlank() || c.title.contains(query, true) || msg.contains(query, true); val matchT = when (selectedTab) { "ALL" -> true; "PERSONAL" -> !c.title.contains("Команда", true) && !c.title.contains("Группа", true); "UNREAD" -> c.unreadCount > 0; else -> true }; matchQ && matchT } }
    Scaffold(
        floatingActionButton = {
            Column(modifier = Modifier.padding(bottom = 84.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(shape = CircleShape, color = if (isDark) Color(0xFF232733) else Color.White, shadowElevation = 6.dp, modifier = Modifier.size(44.dp).clickable { showCreateStory = true }) {
                    Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.PhotoCamera, null, tint = if (isDark) Color.White else Color(0xFF1E293B), modifier = Modifier.size(20.dp)) }
                }
                Box(Modifier.size(56.dp).shadow(14.dp, CircleShape, spotColor = accent).clip(CircleShape).background(Brush.linearGradient(listOf(accent, Color(0xFF6366F1)))).clickable(onClick = onNewChatClick), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Add, null, tint = Color.White, modifier = Modifier.size(28.dp))
                }
            }
        },
        topBar = {
            Column(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    val myUid = remember { FirebaseAuth.getInstance().currentUser?.uid.orEmpty() }; val myUser = cloudUsers[myUid]
                    val ringGradients = remember { listOf(listOf(Color(0xFF3B82F6), Color(0xFF06B6D4)), listOf(Color(0xFF8B5CF6), Color(0xFFEC4899)), listOf(Color(0xFF10B981), Color(0xFF3B82F6))) }
                    val localMyAv = remember { context.getSharedPreferences("messege_prefs", android.content.Context.MODE_PRIVATE).getString("avatar_b64", "").orEmpty() }
                    val myAvFinal = myUser?.avatarBase64?.takeIf { it.isNotBlank() } ?: localMyAv
                    val storySlots = remember(stories, cloudUsers, myUid, myAvFinal) {
                        val authorIds = stories.map { it.authorUid }.distinct()
                        val list = mutableListOf<Triple<String, String, Int>>()
                        val myStoryIdx = stories.indexOfFirst { it.authorUid == myUid }
                        val myLabel = (myUser?.name?.ifBlank { "Я" } ?: "Я").take(1).uppercase()
                        list.add(Triple(myLabel, myAvFinal, myStoryIdx))
                        authorIds.filter { it != myUid }.take(2).forEach { aid ->
                            val stIdx = stories.indexOfFirst { it.authorUid == aid }
                            val u = cloudUsers[aid]; val st = stories.getOrNull(stIdx)
                            val nm = u?.name?.ifBlank { st?.authorName ?: "U" } ?: st?.authorName ?: "U"
                            val av = u?.avatarBase64?.takeIf { it.isNotBlank() } ?: st?.imageBase64?.takeIf { !it.startsWith("VID:") }.orEmpty()
                            list.add(Triple(nm.take(1).uppercase(), av, stIdx))
                        }
                        list
                    }
                    val stackWidth = (38 + (storySlots.size - 1) * 18).dp
                    Box(Modifier.width(stackWidth).height(38.dp), contentAlignment = Alignment.CenterStart) {
                        storySlots.asReversed().forEachIndexed { revIdx, slot ->
                            val idx = storySlots.lastIndex - revIdx
                            val bmp = remember(slot.second) { MediaChatHelper.decodeBitmap(slot.second) }
                            val hasActive = slot.third >= 0
                            Box(Modifier.offset(x = (idx * 18).dp).size(36.dp).clip(CircleShape)
                                .background(if (hasActive) Brush.linearGradient(ringGradients[idx % 3]) else Brush.linearGradient(listOf(Color.White.copy(0.22f), Color.White.copy(0.22f))))
                                .padding(2.dp).clip(CircleShape).background(Color(0xFF0F172A)).padding(1.5.dp).clip(CircleShape).background(Color(0xFF1E293B))
                                .clickable { if (slot.third >= 0) viewerStoryIndex = slot.third else if (stories.isNotEmpty()) viewerStoryIndex = 0 else showCreateStory = true },
                                contentAlignment = Alignment.Center
                            ) {
                                if (bmp != null) Image(bitmap = bmp, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) else Text(slot.first, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                            }
                        }
                        Box(Modifier.offset(x = 22.dp, y = 11.dp).size(16.dp).clip(CircleShape).background(Color(0xFF3B82F6)).border(1.5.dp, Color(0xFF0F172A), CircleShape).clickable { showCreateStory = true }, contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Add, null, tint = Color.White, modifier = Modifier.size(12.dp)) }
                    }
                    Spacer(Modifier.width(8.dp)); Text("Messege", fontSize = 23.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
                    Box {
                        IconButton(onClick = { showTopMenu = true }, modifier = Modifier.size(38.dp)) { Icon(Icons.Rounded.MoreVert, null, modifier = Modifier.size(22.dp)) }
                        DropdownMenu(expanded = showTopMenu, onDismissRequest = { showTopMenu = false }, containerColor = if (isDark) Color(0xFF23262F) else Color.White, shape = RoundedCornerShape(18.dp)) {
                            TgTopMenuItem(if (isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode, if (isDark) "Дневной режим" else "Ночной режим") { showTopMenu = false; onToggleTheme() }
                            TgTopMenuItem(Icons.Rounded.PersonOutline, "Контакты") { showTopMenu = false; onNewChatClick() }
                            TgTopMenuItem(Icons.Rounded.Call, "Звонки") { showTopMenu = false; showCallsDialog = true }
                            TgTopMenuItem(Icons.Rounded.GroupAdd, "Создать группу") { showTopMenu = false; showGroupDialog = true }
                            TgTopMenuItem(Icons.Rounded.BookmarkBorder, "Избранное") { showTopMenu = false; val myUid = FirebaseAuth.getInstance().currentUser?.uid.orEmpty(); if (myUid.isNotBlank()) onChatClick(myUid) }
                        }
                    }
                }
                Surface(shape = CircleShape, color = if (isDark) Color(0xFF23262F) else Color(0xFFEFF2F7), modifier = Modifier.fillMaxWidth().height(42.dp)) {
                    Row(Modifier.fillMaxSize().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Search, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(19.dp)); Spacer(Modifier.width(10.dp))
                        BasicTextField(value = query, onValueChange = { query = it }, singleLine = true, textStyle = LocalTextStyle.current.copy(color = MaterialTheme.colorScheme.onSurface, fontSize = 15.sp), modifier = Modifier.weight(1f), decorationBox = { inner -> if (query.isEmpty()) Text("Поиск чатов", fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant); inner() })
                        if (query.isNotEmpty()) Icon(Icons.Rounded.Close, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp).clickable { query = "" })
                    }
                }
                val tabs = buildList { add(Triple("ALL", "Все чаты", unreadChatsCount)); add(Triple("PERSONAL", "Личные", 0)); add(Triple("UNREAD", "Новые", unreadChatsCount)); folders.forEach { add(Triple(it.id, it.name, it.includedChatIds.size)) } }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(tabs) { (id, label, count) ->
                        val sel = selectedTab == id
                        Surface(shape = CircleShape, color = if (sel) (if (isDark) Color(0xFF2B2D3A) else accent.copy(0.16f)) else Color.Transparent, modifier = Modifier.clip(CircleShape).clickable { selectedTab = id }) {
                            Row(Modifier.padding(horizontal = 13.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(label, fontSize = 13.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium, color = if (sel) (if (isDark) Color(0xFFA78BFA) else accent) else MaterialTheme.colorScheme.onSurfaceVariant)
                                if (count > 0) Box(Modifier.defaultMinSize(18.dp, 18.dp).clip(CircleShape).background(if (sel) Color(0xFF8B5CF6) else MaterialTheme.colorScheme.surfaceVariant).padding(horizontal = 5.dp), contentAlignment = Alignment.Center) { Text(count.toString(), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = if (sel) Color.White else MaterialTheme.colorScheme.onSurfaceVariant) }
                            }
                        }
                    }
                }
            }
        }
    ) { padding ->
        val ptrState = rememberPullToRefreshState()
        PullToRefreshBox(isRefreshing = isRefreshing, onRefresh = { storyScope.launch { try { stories = CloudMessengerApi.fetchActiveStories(); cloudUsers = CloudMessengerApi.fetchAllUsers().associateBy { it.uid } } catch (_: Exception) {} }; onRefresh() }, state = ptrState, modifier = Modifier.fillMaxSize().padding(padding), indicator = { PullToRefreshDefaults.Indicator(state = ptrState, isRefreshing = isRefreshing, modifier = Modifier.align(Alignment.TopCenter), containerColor = MaterialTheme.colorScheme.surfaceContainerHigh, color = accent) }) {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 140.dp)) {
                itemsIndexed(filtered, key = { _, c -> c.id }) { index, chat ->
                    val time = remember(chat.timestamp) { SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(chat.timestamp)) }
                    val isPinned = chat.title.contains("Избранное", true)
                    val liveStatus = peerActions[chat.id]
                    Column {
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).clickable { onChatClick(chat.id) }.padding(horizontal = 6.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                            val peerStoryIdx = remember(stories, chat.id) { stories.indexOfFirst { it.authorUid == chat.id } }; val hasStory = !isPinned && peerStoryIdx >= 0; val storyRing = Brush.linearGradient(listOf(Color(0xFF38BDF8), Color(0xFF3B82F6), Color(0xFF8B5CF6))); Box(Modifier.size(56.dp)) { Box(Modifier.fillMaxSize().clip(CircleShape).then(if (hasStory) Modifier.clickable { viewerStoryIndex = peerStoryIdx } else Modifier).then(if (hasStory) Modifier.border(2.2.dp, storyRing, CircleShape).padding(3.5.dp).clip(CircleShape) else Modifier).background(Brush.linearGradient(listOf(accent.copy(0.32f), accent.copy(0.10f)))), contentAlignment = Alignment.Center) {
                                
                                    if (isPinned) Icon(Icons.Rounded.Bookmark, null, tint = accent, modifier = Modifier.size(25.dp)) else if (chat.id == "messege_official") Icon(Icons.Rounded.SmartToy, null, tint = accent, modifier = Modifier.size(25.dp))
                                    else {
                                        val liveAv = cloudUsers[chat.id]?.avatarBase64?.takeIf { it.isNotBlank() } ?: chat.avatarUrl.orEmpty()
                                        val avBmp = remember(liveAv) { MediaChatHelper.decodeBitmap(liveAv) }
                                        if (avBmp != null) Image(bitmap = avBmp, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                        else if (!chat.avatarUrl.isNullOrBlank()) AsyncImage(model = chat.avatarUrl, contentDescription = null, modifier = Modifier.fillMaxSize())
                                        else Text(chat.title.take(1).uppercase(), fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = accent)
                                    }
                                }
                                val isPeerOnline = !isPinned && (((System.currentTimeMillis() - (cloudUsers[chat.id]?.lastSeen ?: 0L)) < 60000L) || (!liveStatus.isNullOrBlank() && !liveStatus!!.contains("был", ignoreCase = true))); if (isPeerOnline) Box(Modifier.align(Alignment.BottomEnd).offset(x = (-1).dp, y = (-1).dp).size(14.dp).clip(CircleShape).background(Color(0xFF22C55E)).border(2.2.dp, MaterialTheme.colorScheme.background, CircleShape))
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(chat.title, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                    if (chat.unreadCount == 0 && !isPinned) { Icon(Icons.Rounded.DoneAll, null, tint = Color(0xFF8B5CF6), modifier = Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)) }
                                    Text(time, fontSize = 12.sp, color = if (chat.unreadCount > 0) Color(0xFF8B5CF6) else MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Spacer(Modifier.height(4.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    val subText = when {
                                        liveStatus == "typing" -> "печатает..."
                                        liveStatus == "recording" -> "записывает голосовое..."
                                        chat.lastMessage.startsWith("[VOICE") -> "Голосовое сообщение"
                                        chat.lastMessage.startsWith("[IMG_B64:") -> "Фотография"
                                        chat.lastMessage.startsWith("[VID_B64:") -> "Видеозапись"
                                        else -> chat.lastMessage
                                    }
                                    val isHighlight = !liveStatus.isNullOrBlank() || chat.lastMessage.startsWith("[VOICE") || chat.lastMessage.startsWith("[IMG_B64:") || chat.lastMessage.startsWith("[VID_B64:")
                                    Text(
    text = subText,
    fontSize = 14.sp,
    color = if (chat.unreadCount > 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
    fontWeight = if (chat.unreadCount > 0) FontWeight.SemiBold else FontWeight.Normal,
    maxLines = 1,
    overflow = TextOverflow.Ellipsis,
    modifier = Modifier.weight(1f)
)
                                    if (chat.unreadCount > 0) {
    Spacer(Modifier.width(6.dp))
    Box(
        Modifier.defaultMinSize(22.dp, 22.dp)
            .clip(CircleShape)
            .background(accent) // Используем акцентный цвет приложения
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = if (chat.unreadCount > 99) "99+" else chat.unreadCount.toString(),
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
    }
}
                                    else if (isPinned) { Spacer(Modifier.width(8.dp)); Icon(Icons.Rounded.PushPin, null, tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(0.65f), modifier = Modifier.size(16.dp)) }
                                }
                            }
                        }
                        HorizontalDivider(thickness = 0.5.dp, color = Color.White.copy(0.06f), modifier = Modifier.padding(start = 72.dp))
                    }
                }
            }
        }
    }
        if (showGroupDialog) {
        var gName by remember { mutableStateOf("") }; var gSearch by remember { mutableStateOf("") }; var gAvB64 by remember { mutableStateOf("") }
        val selectedUids = remember { mutableStateListOf<String>() }; val myUid = FirebaseAuth.getInstance().currentUser?.uid.orEmpty()
        val peers = remember(cloudUsers, gSearch) { cloudUsers.values.filter { it.uid != myUid && (gSearch.isBlank() || it.name.contains(gSearch, true) || it.username.contains(gSearch, true)) } }
        val gPick = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.GetContent()) { u -> if (u != null) { val b = MediaChatHelper.encodeAvatar(context, u); if (b.isNotBlank()) gAvB64 = b } }
        androidx.compose.ui.window.Dialog(onDismissRequest = { showGroupDialog = false }, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                Box(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
                    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { showGroupDialog = false }) { Icon(Icons.Rounded.ArrowBack, null) }
                            Column(Modifier.weight(1f)) { Text("Новая группа", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold); Text("Выбрано участников: ${selectedUids.size}", fontSize = 12.sp, color = accent) }
                        }
                        Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, border = BorderStroke(0.8.dp, accent.copy(0.28f))) {
                            Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                val gBmp = remember(gAvB64) { MediaChatHelper.decodeBitmap(gAvB64) }
                                Box(Modifier.size(56.dp).clip(CircleShape).background(Brush.linearGradient(listOf(accent.copy(0.35f), accent.copy(0.12f)))).border(1.5.dp, accent, CircleShape).clickable { gPick.launch("image/*") }, contentAlignment = Alignment.Center) {
                                    if (gBmp != null) Image(bitmap = gBmp, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                    else Icon(Icons.Rounded.AddAPhoto, null, tint = accent, modifier = Modifier.size(22.dp))
                                }
                                BasicTextField(value = gName, onValueChange = { gName = it }, singleLine = true, textStyle = LocalTextStyle.current.copy(color = MaterialTheme.colorScheme.onSurface, fontSize = 17.sp, fontWeight = FontWeight.SemiBold), modifier = Modifier.weight(1f), decorationBox = { inner -> if (gName.isEmpty()) Text("Введите название группы...", fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant); inner() })
                            }
                        }
                        if (selectedUids.isNotEmpty()) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(selectedUids.toList()) { uid ->
                                    val u = cloudUsers[uid]
                                    Surface(shape = CircleShape, color = accent.copy(0.16f), border = BorderStroke(1.dp, accent.copy(0.45f)), modifier = Modifier.clickable { selectedUids.remove(uid) }) {
                                        Row(Modifier.padding(start = 10.dp, end = 8.dp, top = 5.dp, bottom = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(u?.name?.ifBlank { "@${u.username}" } ?: "Участник", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                            Icon(Icons.Rounded.Close, null, tint = accent, modifier = Modifier.size(14.dp))
                                        }
                                    }
                                }
                            }
                        }
                        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth().height(42.dp)) {
                            Row(Modifier.fillMaxSize().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Search, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(8.dp))
                                BasicTextField(value = gSearch, onValueChange = { gSearch = it }, singleLine = true, textStyle = LocalTextStyle.current.copy(color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp), modifier = Modifier.weight(1f), decorationBox = { inner -> if (gSearch.isEmpty()) Text("Кого добавить в группу?", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant); inner() })
                            }
                        }
                        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 88.dp)) {
                            items(peers, key = { it.uid }) { u ->
                                val chk = selectedUids.contains(u.uid); val uBmp = remember(u.avatarBase64) { MediaChatHelper.decodeBitmap(u.avatarBase64) }
                                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable { if (chk) selectedUids.remove(u.uid) else selectedUids.add(u.uid) }.padding(horizontal = 6.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(46.dp).clip(CircleShape).background(accent.copy(0.2f)), contentAlignment = Alignment.Center) {
                                        if (uBmp != null) Image(bitmap = uBmp, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) else Text(u.name.ifBlank { "U" }.take(1).uppercase(), fontWeight = FontWeight.Bold, color = accent)
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) { Text(u.name.ifBlank { "Пользователь" }, fontWeight = FontWeight.Bold, fontSize = 15.sp); if (u.username.isNotBlank()) Text("@${u.username}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                                    Box(Modifier.size(24.dp).clip(CircleShape).background(if (chk) accent else Color.Transparent).border(1.6.dp, if (chk) accent else MaterialTheme.colorScheme.onSurfaceVariant.copy(0.45f), CircleShape), contentAlignment = Alignment.Center) { if (chk) Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(16.dp)) }
                                }
                            }
                        }
                    }
                    val canCreate = gName.isNotBlank()
                    Box(Modifier.align(Alignment.BottomEnd).padding(20.dp).size(56.dp).shadow(12.dp, CircleShape).clip(CircleShape).background(if (canCreate) Brush.linearGradient(listOf(accent, Color(0xFF6366F1))) else Brush.linearGradient(listOf(Color.Gray.copy(0.4f), Color.Gray.copy(0.4f)))).clickable(enabled = canCreate) {
                        val title = gName.trim(); val mems = selectedUids.toList(); val av = gAvB64; showGroupDialog = false
                        storyScope.launch { val gid = CloudMessengerApi.createCloudGroup(myUid, title, mems, av); onRefresh(); onChatClick(gid) }
                    }, contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(28.dp)) }
                }
            }
        }
    }
    var activeCallData by remember { mutableStateOf<com.example.mymesender.ui.components.CallLogEntry?>(null) }; if (showCallsDialog) { val myU = FirebaseAuth.getInstance().currentUser?.uid.orEmpty(); com.example.mymesender.ui.components.CallsHistoryDialog(users = cloudUsers.values.filter { it.uid != myU }, accent = accent, onDismiss = { showCallsDialog = false }, onStartCall = { u, n, av, vid -> showCallsDialog = false; activeCallData = com.example.mymesender.ui.components.CallLogEntry(u, n, av, vid, 0, 0L) }) }; activeCallData?.let { cd -> com.example.mymesender.ui.components.TelegramCallDialog(peerUid = cd.peerUid, peerName = cd.peerName, avatarB64 = cd.avatarB64, initialVideo = cd.isVideo, accent = accent, onDismiss = { activeCallData = null }) }
    if (showCreateStory) { CreateStoryDialog(accent = accent, onDismiss = { showCreateStory = false }, onPublish = { img, cap, bg -> showCreateStory = false; storyScope.launch { val uid = FirebaseAuth.getInstance().currentUser?.uid.orEmpty(); val me = CloudMessengerApi.fetchAllUsers().find { it.uid == uid }; if (uid.isNotBlank()) { CloudMessengerApi.publishStory(uid, me?.name ?: "Пользователь", img, cap, bg); stories = CloudMessengerApi.fetchActiveStories(); cloudUsers = CloudMessengerApi.fetchAllUsers().associateBy { it.uid } } } }) }
    if (viewerStoryIndex >= 0 && stories.isNotEmpty()) { StoryViewerDialog(stories = stories, initialIndex = viewerStoryIndex, onDismiss = { viewerStoryIndex = -1 }, onMarkViewed = {}, onReplyToStory = { aUid, txt -> storyScope.launch { val uid = FirebaseAuth.getInstance().currentUser?.uid.orEmpty(); if (uid.isNotBlank() && aUid.isNotBlank()) CloudMessengerApi.sendCloudMessage(uid, aUid, txt) } }) }
}
@Composable private fun TgTopMenuItem(icon: ImageVector, title: String, onClick: () -> Unit) {
    DropdownMenuItem(text = { Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.padding(end = 12.dp)) { Icon(icon, null, modifier = Modifier.size(21.dp)); Text(title, fontSize = 15.sp, fontWeight = FontWeight.Medium) } }, onClick = onClick)
}
