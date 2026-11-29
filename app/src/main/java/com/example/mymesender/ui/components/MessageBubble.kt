package com.example.mymesender.ui.components

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import com.example.mymesender.data.AppSettings
import com.example.mymesender.data.local.MessageEntity
import com.example.mymesender.ui.settings.messegeAccents
import android.widget.MediaController; import android.widget.VideoView; import androidx.compose.ui.layout.ContentScale; import androidx.compose.ui.viewinterop.AndroidView; import androidx.compose.ui.window.Dialog; import androidx.compose.ui.window.DialogProperties; import com.example.mymesender.util.MediaChatHelper; import com.example.mymesender.util.VoiceAudioHelper
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.*

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class) @Composable fun MessageBubble(message: MessageEntity, settings: AppSettings = AppSettings(), reaction: String = "", onToggleReaction: (String) -> Unit = {}, senderName: String = "", senderAvatarB64: String = "") {
    val context = LocalContext.current
    val accent = messegeAccents.getOrElse(settings.accentColorIndex) { messegeAccents.first() }
    val time = remember(message.timestamp) { SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(message.timestamp)) }

    val isUpdateCard = message.text.startsWith("[UPDATE_CARD:")
    val isVoiceB64 = message.text.startsWith("[VOICE_B64:")
    val isLegacyVoice = message.text.startsWith("[VOICE]")
    val isVoice = isVoiceB64 || isLegacyVoice; val isImage = message.text.startsWith("[IMG_B64:"); val isVideo = message.text.startsWith("[VID_B64:"); var openFullMedia by remember(message.id) { mutableStateOf(false) }

    var showTranscript by remember(message.id) { mutableStateOf(false) }; val voiceParts = remember(message.text) {
        if (isVoiceB64) {
            val raw = message.text.removePrefix("[VOICE_B64:").removeSuffix("]")
            val idx = raw.indexOf(':')
            if (idx > 0) {
                val sec = raw.substring(0, idx).toIntOrNull() ?: 1
                val b64 = raw.substring(idx + 1)
                val parts = raw.split(":"); if (parts.size >= 3) { val dec = try { String(android.util.Base64.decode(parts.getOrNull(1).orEmpty(), android.util.Base64.DEFAULT), Charsets.UTF_8) } catch (_: Exception) { "" }; Triple(sec, dec, parts.getOrNull(2).orEmpty()) } else Triple(sec, "", b64)
            } else Triple(1, "", "")
        } else Triple(0, "", "")
    }

    var isPlaying by remember(message.id) { mutableStateOf(false) }
    var progress by remember(message.id) { mutableStateOf(0f) }

    LaunchedEffect(isPlaying) {
        while (isPlaying) {
            if (VoiceAudioHelper.currentlyPlayingId != message.id) {
                isPlaying = false
                progress = 0f
                break
            }
            delay(100)
        }
    }

    val cleanText = message.text.removePrefix("[VOICE]").trim()
    val corner = settings.bubbleCornerRadius.coerceIn(10, 26).dp
    val shape = if (message.isMine) RoundedCornerShape(corner, corner, 6.dp, corner) else RoundedCornerShape(corner, corner, corner, 6.dp)

    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = if (message.isMine) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            shape = shape,
            color = if (message.isMine) accent else Color(0xFF182236).copy(alpha = 0.88f),
            border = BorderStroke(0.7.dp, if (message.isMine) Color.White.copy(0.35f) else Color.White.copy(0.14f)),
            modifier = Modifier.widthIn(max = 290.dp)
        ) {
            Column(Modifier.padding(horizontal = 13.dp, vertical = 8.dp)) {
                if (isImage) { val b64 = remember(message.text) { message.text.removePrefix("[IMG_B64:").removeSuffix("]") }; val bmp = remember(b64) { MediaChatHelper.decodeBitmap(b64) }; if (bmp != null) { Image(bitmap = bmp, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth().heightIn(min = 150.dp, max = 260.dp).clip(RoundedCornerShape(14.dp)).clickable { openFullMedia = true }) } else { Text("Фотография", color = Color.White) }; if (openFullMedia && bmp != null) { Dialog(onDismissRequest = { openFullMedia = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) { Box(Modifier.fillMaxSize().background(Color.Black).clickable { openFullMedia = false }, contentAlignment = Alignment.Center) { Image(bitmap = bmp, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize()); IconButton(onClick = { openFullMedia = false }, modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(16.dp)) { Icon(Icons.Rounded.Close, null, tint = Color.White, modifier = Modifier.size(30.dp)) } } } } } else if (isVideo) { val vParts = remember(message.text) { message.text.removePrefix("[VID_B64:").removeSuffix("]").split(":") }; val thumbBmp = remember(vParts) { MediaChatHelper.decodeBitmap(vParts.getOrNull(0).orEmpty()) }; val vidB64 = vParts.getOrNull(1).orEmpty(); Box(modifier = Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(14.dp)).background(Color.Black.copy(0.45f)).clickable { if (vidB64.isNotEmpty()) openFullMedia = true }, contentAlignment = Alignment.Center) { if (thumbBmp != null) Image(bitmap = thumbBmp, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()); Box(Modifier.size(48.dp).clip(CircleShape).background(Color.Black.copy(0.6f)), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(30.dp)) } }; if (openFullMedia && vidB64.isNotEmpty()) { val vidFile = remember(message.id) { MediaChatHelper.writeTempVideo(context, message.id, vidB64) }; Dialog(onDismissRequest = { openFullMedia = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) { Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) { if (vidFile != null) { AndroidView(factory = { ctx -> VideoView(ctx).apply { val mc = MediaController(ctx); mc.setAnchorView(this); setMediaController(mc); setVideoPath(vidFile.absolutePath); setOnPreparedListener { start() } } }, modifier = Modifier.fillMaxWidth()) }; IconButton(onClick = { openFullMedia = false }, modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(16.dp)) { Icon(Icons.Rounded.Close, null, tint = Color.White, modifier = Modifier.size(30.dp)) } } } } } else if (isUpdateCard) {
                    val body = message.text.removePrefix("[UPDATE_CARD:").substringBefore("]")
                    val parts = body.split("|")
                    val verName = parts.getOrNull(0).orEmpty()
                    val apkUrl = parts.getOrNull(1).orEmpty()
                    val notes = message.text.substringAfter("]", "").trim()
                    Column(Modifier.padding(4.dp)) {
                        Text("🚀 Доступно обновление", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Spacer(Modifier.height(4.dp))
                        Text("Версия $verName", color = Color.White.copy(0.85f), fontSize = 13.sp)
                        if (notes.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(notes, color = Color.White.copy(0.75f), fontSize = 12.sp)
                        }
                        Spacer(Modifier.height(10.dp))
                        val ctx = LocalContext.current
                        Button(
                            onClick = {
                                if (apkUrl.isNotBlank()) {
                                    com.example.mymesender.util.UpdateHelper.downloadAndInstall(ctx, apkUrl, verName)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = accent),
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Установить", color = Color.White, fontWeight = FontWeight.Bold) }
                    }
                } else if (isVoice) {
    val parts = remember(message.text) {
        if (isVoiceB64) message.text.removePrefix("[VOICE_B64:").removeSuffix("]").split(":") else emptyList()
    }
    val durSec = parts.getOrNull(0)?.toIntOrNull() ?: 3
    var liveTranscript by remember(message.id) { mutableStateOf("") }; val transcript = liveTranscript.ifBlank { remember(parts) {
        val tB64 = parts.getOrNull(1).orEmpty()
        if (tB64.isNotEmpty()) try { String(android.util.Base64.decode(tB64, android.util.Base64.DEFAULT), Charsets.UTF_8) } catch (_: Exception) { "" } else "" }
    }
    val audioB64 = parts.getOrNull(2).orEmpty()
    val bars = remember(message.id) {
        val seed = message.id.hashCode()
        List(30) { i ->
            val v = kotlin.math.abs((seed * (i + 7) * 31) % 100)
            (0.22f + (v / 100f) * 0.78f)
        }
    }
    val timeStr = remember(durSec) { String.format("%d:%02d", durSec / 60, durSec % 60) }
    Column(modifier = Modifier.widthIn(min = 215.dp, max = 265.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.22f))
                    .clickable {
                        if (audioB64.isNotEmpty()) {
                            VoiceAudioHelper.togglePlay(context, message.id, audioB64) { playing, prog ->
                                isPlaying = playing
                                progress = prog
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(26.dp)
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().height(24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    bars.forEachIndexed { idx, h ->
                        val frac = idx.toFloat() / bars.size.toFloat()
                        val active = isPlaying && frac <= progress
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(h)
                                .clip(CircleShape)
                                .background(if (active) Color.White else Color.White.copy(alpha = 0.42f))
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(timeStr, fontSize = 11.sp, color = Color.White.copy(alpha = 0.85f))
                    Box(Modifier.size(5.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.85f)))
                }
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.White.copy(alpha = if (showTranscript) 0.35f else 0.18f))
                    .clickable { showTranscript = !showTranscript; if (showTranscript && transcript.isBlank()) { liveTranscript = "Распознаём речь..."; VoiceAudioHelper.transcribeAudio(context, message.id, audioB64) { resTxt -> liveTranscript = resTxt } } }
                    .padding(horizontal = 7.dp, vertical = 5.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("→A", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }
        }
        if (showTranscript) {
            Text(
                text = if (transcript.isNotBlank()) transcript else "Не удалось распознать речь",
                fontSize = 13.sp,
                color = Color.White.copy(alpha = 0.92f),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.Black.copy(alpha = 0.22f))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
    }
} else {
                    Text(cleanText, fontSize = settings.chatFontSize.sp, color = Color.White)
                }

                Spacer(Modifier.height(3.dp))
                Row(
                    Modifier.align(Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (reaction.isNotEmpty()) { Box(Modifier.clip(CircleShape).background(Color.White.copy(0.18f)).clickable { val seq = listOf("❤️", "👍", "😂", "🔥", ""); val idx = seq.indexOf(reaction); onToggleReaction(seq.getOrElse(idx + 1) { "" }) }.padding(horizontal = 6.dp, vertical = 1.dp)) { Text(reaction, fontSize = 12.sp) } }; Text(time, fontSize = 10.sp, color = Color.White.copy(0.7f))
                    if (message.isMine) {
                        Icon(Icons.Rounded.DoneAll, null, tint = Color.White.copy(0.85f), modifier = Modifier.size(13.dp))
                    }
                }
            }
        }
    }
}
