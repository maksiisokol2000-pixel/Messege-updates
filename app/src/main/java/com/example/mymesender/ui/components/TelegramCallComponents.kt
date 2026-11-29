package com.example.mymesender.ui.components
import android.content.Context; import androidx.compose.animation.core.*; import androidx.compose.foundation.*; import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*; import androidx.compose.foundation.shape.*; import androidx.compose.material.icons.Icons; import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp; import androidx.compose.material.icons.rounded.*; import androidx.compose.material3.*; import androidx.compose.runtime.*
import androidx.compose.ui.*; import androidx.compose.ui.draw.clip; import androidx.compose.ui.draw.scale; import androidx.compose.ui.graphics.*; import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext; import androidx.compose.ui.text.font.FontWeight; import androidx.compose.ui.unit.*; import androidx.compose.ui.window.Dialog; import androidx.compose.ui.window.DialogProperties
import com.example.mymesender.data.CloudUser; import com.example.mymesender.util.MediaChatHelper; import kotlinx.coroutines.delay; import kotlinx.coroutines.launch; import org.json.JSONArray; import org.json.JSONObject; import java.text.SimpleDateFormat; import java.util.*

data class CallLogEntry(val peerUid: String, val peerName: String, val avatarB64: String, val isVideo: Boolean, val durationSec: Int, val timestamp: Long)
fun saveCallRecord(ctx: Context, entry: CallLogEntry) {
    val prefs = ctx.getSharedPreferences("messege_prefs", Context.MODE_PRIVATE)
    val arr = try { JSONArray(prefs.getString("call_history", "[]")) } catch (_: Exception) { JSONArray() }
    val next = JSONArray().put(JSONObject().put("uid", entry.peerUid).put("name", entry.peerName).put("av", entry.avatarB64).put("vid", entry.isVideo).put("dur", entry.durationSec).put("ts", entry.timestamp))
    for (i in 0 until minOf(arr.length(), 25)) next.put(arr.getJSONObject(i))
    prefs.edit().putString("call_history", next.toString()).apply()
}
fun loadCallRecords(ctx: Context): List<CallLogEntry> {
    val prefs = ctx.getSharedPreferences("messege_prefs", Context.MODE_PRIVATE)
    val arr = try { JSONArray(prefs.getString("call_history", "[]")) } catch (_: Exception) { JSONArray() }
    return List(arr.length()) { i -> val o = arr.getJSONObject(i); CallLogEntry(o.optString("uid"), o.optString("name", "Собеседник"), o.optString("av"), o.optBoolean("vid"), o.optInt("dur"), o.optLong("ts")) }
}
@Composable fun TelegramCallDialog(peerUid: String, peerName: String, avatarB64: String, initialVideo: Boolean = false, incomingCallId: String? = null, accent: Color, onDismiss: () -> Unit) {
    val ctx = LocalContext.current; var seconds by remember { mutableIntStateOf(0) }; var connected by remember { mutableStateOf(false) }
    var isVideo by remember { mutableStateOf(initialVideo) }; var isMuted by remember { mutableStateOf(false) }; var isSpeaker by remember { mutableStateOf(initialVideo) }
    val pulse by rememberInfiniteTransition(label = "").animateFloat(1f, 1.18f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "")
        val scope = rememberCoroutineScope()
    val myUid = remember { com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid.orEmpty() }
    var activeCallId by remember { mutableStateOf(incomingCallId.orEmpty()) }
    var isIncomingRinging by remember { mutableStateOf(!incomingCallId.isNullOrBlank()) }
    LaunchedEffect(Unit) {
        if (incomingCallId.isNullOrBlank() && myUid.isNotBlank()) {
            val me = try { com.example.mymesender.data.CloudMessengerApi.fetchAllUsers().find { it.uid == myUid } } catch (_: Exception) { null }
            activeCallId = com.example.mymesender.data.CloudMessengerApi.startCallSignal(myUid, me?.name ?: "Пользователь", me?.avatarBase64.orEmpty(), peerUid, initialVideo)
        }
        while (true) {
            if (activeCallId.isNotBlank()) {
                val st = com.example.mymesender.data.CloudMessengerApi.fetchCallStatus(activeCallId)
                if (st == "active") { connected = true; isIncomingRinging = false }
                else if (st == "ended" || st == "declined") { onDismiss(); break }
            }
            if (connected) seconds++
            delay(1000)
        }
    }
    if (connected && activeCallId.isNotBlank() && myUid.isNotBlank()) {
        LiveVoiceCallBridge(callId = activeCallId, myUid = myUid, peerUid = peerUid, isMuted = isMuted, isSpeaker = isSpeaker)
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF0F172A), Color(0xFF1E1B4B), Color(0xFF090D16))))) {
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceBetween) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Lock, null, tint = Color.White.copy(0.7f), modifier = Modifier.size(15.dp)); Spacer(Modifier.width(6.dp))
                    Text("Сквозное шифрование · Messege Call", fontSize = 12.sp, color = Color.White.copy(0.75f))
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    val bmp = remember(avatarB64) { MediaChatHelper.decodeBitmap(avatarB64) }
                    Box(contentAlignment = Alignment.Center) {
                        if (!connected) Box(Modifier.size(134.dp).scale(pulse).clip(CircleShape).background(accent.copy(0.22f)))
                        Box(Modifier.size(112.dp).clip(CircleShape).background(accent.copy(0.3f)).border(2.dp, Color.White.copy(0.5f), CircleShape), contentAlignment = Alignment.Center) {
                            if (bmp != null) Image(bitmap = bmp, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                            else Text(peerName.ifBlank { "M" }.take(1).uppercase(), fontSize = 40.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                        }
                    }
                    Text(peerName, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                    val timerTxt = if (isIncomingRinging) "Входящий звонок..." else if (!connected) "Вызов..." else String.format(Locale.getDefault(), "%02d:%02d", seconds / 60, seconds % 60)
                    Text(timerTxt, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = if (connected) Color(0xFF4ADE80) else Color.White.copy(0.75f))
                    if (isVideo) LiquidGlassBox(Modifier.fillMaxWidth().height(150.dp), RoundedCornerShape(22.dp), accent) { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Column(horizontalAlignment = Alignment.CenterHorizontally) { Icon(Icons.Rounded.Videocam, null, tint = Color.White, modifier = Modifier.size(34.dp)); Text("Видеопоток активен", color = Color.White.copy(0.85f), fontSize = 13.sp) } } }
                }
                Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                    CallCircleBtn(if (isVideo) Icons.Rounded.Videocam else Icons.Rounded.VideocamOff, "Видео", isVideo) { isVideo = !isVideo }
                    CallCircleBtn(if (isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic, "Микрофон", isMuted) { isMuted = !isMuted }
                    CallCircleBtn(Icons.AutoMirrored.Rounded.VolumeUp, "Динамик", isSpeaker) { isSpeaker = !isSpeaker }
                                        if (isIncomingRinging) {
                        Box(Modifier.size(62.dp).clip(CircleShape).background(Color(0xFF22C55E)).clickable {
                            isIncomingRinging = false; connected = true
                            scope.launch { com.example.mymesender.data.CloudMessengerApi.updateCallStatus(activeCallId, myUid, "active") }
                        }, contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Call, null, tint = Color.White, modifier = Modifier.size(28.dp)) }
                    }
                    Box(Modifier.size(62.dp).clip(CircleShape).background(Color(0xFFEF4444)).clickable {
                        saveCallRecord(ctx, CallLogEntry(peerUid, peerName, avatarB64, isVideo, seconds, System.currentTimeMillis()))
                        val cid = activeCallId; val target = if (incomingCallId != null) myUid else peerUid
                        scope.launch { if (cid.isNotBlank()) com.example.mymesender.data.CloudMessengerApi.updateCallStatus(cid, target, if (isIncomingRinging) "declined" else "ended") }
                        onDismiss()
                    }, contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.CallEnd, null, tint = Color.White, modifier = Modifier.size(28.dp))
                    }
                }
            }
        }
    }
}
@Composable private fun CallCircleBtn(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, active: Boolean, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(54.dp).clip(CircleShape).background(if (active) Color.White else Color.White.copy(0.16f)).clickable(onClick = onClick), contentAlignment = Alignment.Center) { Icon(icon, null, tint = if (active) Color.Black else Color.White, modifier = Modifier.size(24.dp)) }
        Text(label, fontSize = 11.sp, color = Color.White.copy(0.8f))
    }
}
@Composable fun CallsHistoryDialog(users: List<CloudUser>, accent: Color, onDismiss: () -> Unit, onStartCall: (String, String, String, Boolean) -> Unit) {
    val ctx = LocalContext.current; val records = remember { loadCallRecords(ctx) }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onDismiss) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, null) }
                    Text("Звонки", fontSize = 21.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
                }
                if (records.isNotEmpty()) {
                    Text("НЕДАВНИЕ ВЫЗОВЫ", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = accent)
                    records.forEach { r ->
                        val dt = SimpleDateFormat("dd.MM HH:mm", Locale.getDefault()).format(Date(r.timestamp))
                        AppGlassCard(Modifier.fillMaxWidth().clickable { onStartCall(r.peerUid, r.peerName, r.avatarB64, r.isVideo) }) {
                            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Icon(if (r.isVideo) Icons.Rounded.Videocam else Icons.Rounded.Call, null, tint = accent)
                                Column(Modifier.weight(1f)) { Text(r.peerName, fontWeight = FontWeight.Bold); Text("$dt · ${r.durationSec} сек.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                                Icon(Icons.Rounded.Call, null, tint = Color(0xFF22C55E))
                            }
                        }
                    }
                }
                Text("БЫСТРЫЙ ВЫЗОВ КОНТАКТУ", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = accent)
                LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(users) { u ->
                        val bmp = remember(u.avatarBase64) { MediaChatHelper.decodeBitmap(u.avatarBase64) }
                        AppGlassCard(Modifier.fillMaxWidth()) {
                            Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Box(Modifier.size(42.dp).clip(CircleShape).background(accent.copy(0.2f)), contentAlignment = Alignment.Center) {
                                    if (bmp != null) Image(bitmap = bmp, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                    else Text(u.name.ifBlank { "U" }.take(1).uppercase(), fontWeight = FontWeight.Bold, color = accent)
                                }
                                Text(u.name.ifBlank { "@${u.username}" }, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                IconButton(onClick = { onStartCall(u.uid, u.name, u.avatarBase64, false) }) { Icon(Icons.Rounded.Call, null, tint = accent) }
                                IconButton(onClick = { onStartCall(u.uid, u.name, u.avatarBase64, true) }) { Icon(Icons.Rounded.Videocam, null, tint = accent) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable fun LiveVoiceCallBridge(callId: String, myUid: String, peerUid: String, isMuted: Boolean, isSpeaker: Boolean) {
    val ctx = LocalContext.current
    LaunchedEffect(isSpeaker) {
        try { val am = ctx.getSystemService(Context.AUDIO_SERVICE) as android.media.AudioManager; am.mode = android.media.AudioManager.MODE_IN_COMMUNICATION; am.isSpeakerphoneOn = isSpeaker } catch (_: Exception) {}
    }
    LaunchedEffect(callId, myUid, isMuted) {
        if (androidx.core.content.ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED) return@LaunchedEffect
        val rate = 8000; val minBuf = android.media.AudioRecord.getMinBufferSize(rate, android.media.AudioFormat.CHANNEL_IN_MONO, android.media.AudioFormat.ENCODING_PCM_16BIT).coerceAtLeast(3200)
        val rec = try { android.media.AudioRecord(android.media.MediaRecorder.AudioSource.VOICE_COMMUNICATION, rate, android.media.AudioFormat.CHANNEL_IN_MONO, android.media.AudioFormat.ENCODING_PCM_16BIT, minBuf) } catch (_: Exception) { null } ?: return@LaunchedEffect
        try {
            rec.startRecording(); val buf = ByteArray(3200)
            while (true) {
                val n = rec.read(buf, 0, buf.size)
                if (n > 0 && !isMuted) {
                    val b64 = android.util.Base64.encodeToString(buf.copyOf(n), android.util.Base64.NO_WRAP)
                    com.example.mymesender.data.CloudMessengerApi.pushVoiceChunk(callId, myUid, b64)
                }
                delay(220)
            }
        } catch (_: Exception) {} finally { try { rec.stop(); rec.release() } catch (_: Exception) {} }
    }
    LaunchedEffect(callId, peerUid) {
        val rate = 8000; val minBuf = android.media.AudioTrack.getMinBufferSize(rate, android.media.AudioFormat.CHANNEL_OUT_MONO, android.media.AudioFormat.ENCODING_PCM_16BIT).coerceAtLeast(3200)
        val track = try { android.media.AudioTrack(android.media.AudioManager.STREAM_VOICE_CALL, rate, android.media.AudioFormat.CHANNEL_OUT_MONO, android.media.AudioFormat.ENCODING_PCM_16BIT, minBuf, android.media.AudioTrack.MODE_STREAM) } catch (_: Exception) { null } ?: return@LaunchedEffect
        var lastTs = 0L
        try {
            track.play()
            while (true) {
                val chunk = com.example.mymesender.data.CloudMessengerApi.pullVoiceChunk(callId, peerUid)
                if (chunk != null && chunk.second > lastTs && chunk.first.isNotBlank()) {
                    lastTs = chunk.second
                    val raw = android.util.Base64.decode(chunk.first, android.util.Base64.DEFAULT)
                    track.write(raw, 0, raw.size)
                }
                delay(200)
            }
        } catch (_: Exception) {} finally { try { track.stop(); track.release() } catch (_: Exception) {} }
    }
}
