package com.example.mymesender.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class SupportMsg(val text: String = "", val fromUser: Boolean = true, val time: Long = 0L)

private const val DB_BASE = "https://firebasedatabase.app"

@Composable
fun SupportHelpScreen(onBackClick: () -> Unit) {
    val uid = remember { FirebaseAuth.getInstance().currentUser?.uid ?: "guest" }
    val scope = rememberCoroutineScope()
    var inputText by remember { mutableStateOf("") }; var showPublishRelease by remember { mutableStateOf(false) }; var apkLinkInput by remember { mutableStateOf("") }; var broadcastText by remember { mutableStateOf("") }; var isCreator by remember { mutableStateOf(false) }; var remoteRel by remember { mutableStateOf<com.example.mymesender.data.AppReleaseInfo?>(null) }; LaunchedEffect(uid) { isCreator = com.example.mymesender.data.CloudMessengerApi.isCreatorAccount(); remoteRel = try { com.example.mymesender.data.CloudMessengerApi.fetchLatestRelease() } catch (_: Exception) { null } }; val ctx = androidx.compose.ui.platform.LocalContext.current
    var messages by remember {
        mutableStateOf(listOf(SupportMsg("Здравствуйте! Это служба поддержки Messege. Чем мы можем помочь?", false, 0L)))
    }

    LaunchedEffect(uid) {
        while (true) {
            val loaded = withContext(Dispatchers.IO) {
                try {
                    val conn = URL("$DB_BASE/support_chats/$uid.json").openConnection() as HttpURLConnection
                    conn.connectTimeout = 5000
                    conn.readTimeout = 5000
                    val raw = conn.inputStream.bufferedReader().readText()
                    val list = mutableListOf(SupportMsg("Здравствуйте! Это служба поддержки Messege. Чем мы можем помочь?", false, 0L))
                    if (raw != "null" && raw.startsWith("{")) {
                        val root = JSONObject(raw)
                        val keys = root.keys()
                        val temp = mutableListOf<SupportMsg>()
                        while (keys.hasNext()) {
                            val obj = root.optJSONObject(keys.next()) ?: continue
                            temp.add(SupportMsg(obj.optString("text"), obj.optBoolean("fromUser", true), obj.optLong("time")))
                        }
                        list.addAll(temp.sortedBy { it.time })
                    }
                    list
                } catch (_: Exception) { null }
            }
            if (loaded != null) messages = loaded
            delay(4000)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF0B0E17), Color(0xFF13192B))))
            .systemBarsPadding()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBackClick) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, tint = Color.White)
            }
            Text("Помощь и поддержка", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Color.White.copy(alpha = 0.05f))
                .border(1.dp, Color.White.copy(alpha = 0.09f), RoundedCornerShape(18.dp))
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(42.dp).clip(CircleShape).background(Color(0xFF7C69EF).copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Verified, contentDescription = null, tint = Color(0xFF9F8FFF))
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text("Messege · Версия ${com.example.mymesender.BuildConfig.VERSION_NAME} (#${com.example.mymesender.BuildConfig.VERSION_CODE})", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                                Text("Что нового: ${com.example.mymesender.BuildConfig.RELEASE_NOTES}", color = Color(0xFF949DB5), fontSize = 12.sp)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val hasUpdate = remoteRel != null && remoteRel!!.versionCode > com.example.mymesender.BuildConfig.VERSION_CODE
                    if (hasUpdate) {
                        Button(
                            onClick = { com.example.mymesender.util.AppUpdaterHelper.downloadAndInstall(ctx, remoteRel!!.apkUrl, remoteRel!!.versionName) },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444)),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("🔥 Обновить до v${remoteRel!!.versionName}", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                        }
                    } else {
                        TextButton(onClick = {
                            scope.launch {
                                val rel = com.example.mymesender.data.CloudMessengerApi.fetchLatestRelease()
                                remoteRel = rel
                                if (rel != null && rel.versionCode > com.example.mymesender.BuildConfig.VERSION_CODE) {
                                    com.example.mymesender.util.AppUpdaterHelper.downloadAndInstall(ctx, rel.apkUrl, rel.versionName)
                                } else {
                                    android.widget.Toast.makeText(ctx, "У вас установлена последняя версия", android.widget.Toast.LENGTH_SHORT).show()
                                }
                            }
                        }, contentPadding = PaddingValues(0.dp)) { Text("Проверить обновления", color = Color(0xFF9F8FFF), fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                    }
                    if (isCreator) { TextButton(onClick = { showPublishRelease = true }, contentPadding = PaddingValues(0.dp)) { Text("· Рассылка всем", color = Color(0xFF38BDF8), fontSize = 12.sp, fontWeight = FontWeight.Bold) } }
                }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 12.dp)
        ) {
            items(messages) { msg ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (msg.fromUser) Arrangement.End else Arrangement.Start
                ) {
                    Box(
                        modifier = Modifier
                            .widthIn(max = 280.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (msg.fromUser) Color(0xFF7C69EF) else Color.White.copy(alpha = 0.08f))
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Text(msg.text, color = Color.White, fontSize = 14.sp)
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 92.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = { Text("Написать в поддержку...", color = Color(0xFF8C95AD), fontSize = 14.sp) },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = Color(0xFF7C69EF),
                    unfocusedBorderColor = Color.White.copy(alpha = 0.15f)
                )
            )
            Spacer(modifier = Modifier.width(8.dp))
            IconButton(
                onClick = {
                    val clean = inputText.trim()
                    if (clean.isNotEmpty()) {
                        val now = System.currentTimeMillis()
                        messages = messages + SupportMsg(clean, true, now)
                        inputText = ""
                        scope.launch(Dispatchers.IO) {
                            try {
                                val conn = URL("$DB_BASE/support_chats/$uid.json").openConnection() as HttpURLConnection
                                conn.requestMethod = "POST"
                                conn.doOutput = true
                                conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                                val json = JSONObject().put("text", clean).put("fromUser", true).put("time", now).toString()
                                conn.outputStream.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                                conn.responseCode
                            } catch (_: Exception) {}
                        }
                    }
                },
                modifier = Modifier.size(48.dp).clip(CircleShape).background(Color(0xFF7C69EF))
            ) {
                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, tint = Color.White)
            }
        }
    }

    if (showPublishRelease) {
        AlertDialog(
            onDismissRequest = { showPublishRelease = false },
            title = { Text("Рассылка всем от бота Messege", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = broadcastText,
                        onValueChange = { broadcastText = it },
                        label = { Text("Текст обновления для пользователей") },
                        placeholder = { Text("Дорогие пользователи! Вышло новое обновление...") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = apkLinkInput,
                        onValueChange = { apkLinkInput = it },
                        label = { Text("Ссылка на APK (пусто = GitHub автоматически)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val msgToSend = broadcastText.trim().ifBlank { com.example.mymesender.BuildConfig.RELEASE_NOTES }
                    val urlToSend = apkLinkInput.trim().ifBlank { com.example.mymesender.BuildConfig.DEFAULT_APK_URL }
                    showPublishRelease = false
                    scope.launch {
                        val cnt = com.example.mymesender.data.CloudMessengerApi.broadcastToAllUsers(msgToSend, urlToSend, com.example.mymesender.BuildConfig.VERSION_CODE, com.example.mymesender.BuildConfig.VERSION_NAME)
                        android.widget.Toast.makeText(ctx, if (cnt > 0) "Отправлено через бота Messege ($cnt польз.)" else "Ошибка отправки рассылки", android.widget.Toast.LENGTH_LONG).show()
                    }
                }) { Text("Отправить всем") }
            },
            dismissButton = { TextButton(onClick = { showPublishRelease = false }) { Text("Отмена") } }
        )
    }
}