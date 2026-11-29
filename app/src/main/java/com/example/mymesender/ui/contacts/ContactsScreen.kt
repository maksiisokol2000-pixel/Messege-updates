package com.example.mymesender.ui.contacts

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.mymesender.data.*
import com.example.mymesender.ui.components.LiquidGlassBox
import com.example.mymesender.ui.settings.messegeAccents
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun ContactsScreen(
    title: String,
    settings: AppSettings = AppSettings(),
    currentUser: UserProfile = UserProfile(),
    onStartChat: (targetUid: String, targetName: String) -> Unit
) {
    val accent = messegeAccents.getOrElse(settings.accentColorIndex) { messegeAccents.first() }
    val scope = rememberCoroutineScope()
    val myUid = remember(currentUser.id) {
        FirebaseAuth.getInstance().currentUser?.uid?.takeIf { it.isNotBlank() } ?: currentUser.id
    }
    var cloudUsers by remember { mutableStateOf<List<CloudUser>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }

    fun refreshUsers() {
        scope.launch {
            loading = true
            val all = CloudMessengerApi.fetchAllUsers()
            cloudUsers = all.filter { it.uid != myUid }
            loading = false
        }
    }

    LaunchedEffect(myUid) {
        while (true) {
            val all = CloudMessengerApi.fetchAllUsers()
            cloudUsers = all.filter { it.uid != myUid }
            delay(4000)
        }
    }

    LaunchedEffect(query) {
        val clean = query.trim().trimStart('@')
        if (clean.length >= 2) {
            delay(250)
            refreshUsers()
        }
    }

    Scaffold(
        topBar = {
            Column(
                modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(text = title, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
                    LiquidGlassBox(
                        modifier = Modifier.size(42.dp).clickable { refreshUsers() },
                        shape = CircleShape, accent = accent, enabled = settings.glassEnabled,
                        intensity = settings.glassIntensity, reflection = settings.glassReflection
                    ) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Refresh, null, tint = accent, modifier = Modifier.size(20.dp))
                        }
                    }
                }
                LiquidGlassBox(
                    modifier = Modifier.fillMaxWidth().height(46.dp),
                    shape = CircleShape, accent = accent, enabled = settings.glassEnabled,
                    intensity = settings.glassIntensity, reflection = settings.glassReflection
                ) {
                    Row(modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.AlternateEmail, null, tint = accent, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("@", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = accent)
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it.trimStart('@') },
                            singleLine = true,
                            textStyle = LocalTextStyle.current.copy(color = MaterialTheme.colorScheme.onSurface, fontSize = 15.sp),
                            modifier = Modifier.weight(1f),
                            decorationBox = { inner ->
                                if (query.isEmpty()) Text("username собеседника...", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                inner()
                            }
                        )
                        if (query.isNotEmpty()) {
                            Icon(Icons.Rounded.Close, null, Modifier.size(18.dp).clickable { query = "" })
                        }
                    }
                }
            }
        }
    ) { padding ->
        val cleanQuery = query.trim().trimStart('@').lowercase()
        val found = remember(cloudUsers, cleanQuery) {
            if (cleanQuery.length < 2) {
                cloudUsers.filter { it.username.isNotBlank() }
            } else {
                cloudUsers.filter {
                    val uName = it.username.trim().trimStart('@').lowercase()
                    val full = it.name.trim().lowercase()
                    uName == cleanQuery || uName.startsWith(cleanQuery) || uName.contains(cleanQuery) || full.contains(cleanQuery)
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 130.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                val statusLabel = when {
                    loading -> "Поиск по базе Messege..."
                    cleanQuery.length < 2 -> "Доступно в каталоге: ${found.size} польз. (введите @username)"
                    found.isEmpty() -> "Пользователь @$cleanQuery не найден (в базе всего: ${cloudUsers.size})"
                    else -> "Найдены пользователи (${found.size})"
                }
                Text(text = statusLabel, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = accent)
            }
            items(found, key = { it.uid }) { u ->
                val cleanTag = u.username.trim().trimStart('@')
                Surface(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).clickable { onStartChat(u.uid, "${u.name} (@$cleanTag)") },
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(0.7.dp, accent.copy(0.45f))
                ) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier.size(46.dp).clip(CircleShape).background(accent.copy(0.22f)).border(1.2.dp, accent, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            val avBmp = remember(u.avatarBase64) { com.example.mymesender.util.MediaChatHelper.decodeBitmap(u.avatarBase64) }; if (avBmp != null) { Image(bitmap = avBmp, contentDescription = null, contentScale = androidx.compose.ui.layout.ContentScale.Crop, modifier = Modifier.fillMaxSize()) } else { Text(text = u.name.take(1).uppercase(), fontWeight = FontWeight.ExtraBold, color = accent, fontSize = 18.sp) }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(u.name, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text("@$cleanTag", fontSize = 13.sp, color = accent, fontWeight = FontWeight.SemiBold)
                        }
                        Icon(Icons.Rounded.ChatBubbleOutline, null, tint = accent, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}
