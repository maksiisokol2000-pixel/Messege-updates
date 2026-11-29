package com.example.mymesender.ui.components
import android.content.Context; import android.graphics.Bitmap; import android.graphics.BitmapFactory; import android.net.Uri; import android.util.Base64; import android.widget.Toast; import android.widget.VideoView
import androidx.activity.compose.rememberLauncherForActivityResult; import androidx.activity.result.PickVisualMediaRequest; import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*; import androidx.compose.foundation.gestures.detectDragGestures; import androidx.compose.foundation.gestures.detectTapGestures; import androidx.compose.foundation.layout.*; import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.BasicTextField; import androidx.compose.material.icons.Icons; import androidx.compose.material.icons.automirrored.rounded.ArrowForward; import androidx.compose.material.icons.automirrored.rounded.Send; import androidx.compose.material.icons.automirrored.rounded.Undo; import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*; import androidx.compose.runtime.*; import androidx.compose.ui.*; import androidx.compose.ui.draw.clip; import androidx.compose.ui.geometry.Offset; import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke; import androidx.compose.ui.input.pointer.pointerInput; import androidx.compose.ui.layout.ContentScale; import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight; import androidx.compose.ui.text.style.TextAlign; import androidx.compose.ui.unit.*; import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog; import androidx.compose.ui.window.DialogProperties; import com.example.mymesender.data.CloudStory; import com.example.mymesender.util.MediaChatHelper; import kotlinx.coroutines.delay; import java.io.ByteArrayOutputStream

val storyGradients = listOf(listOf(Color(0xFF1D4ED8), Color(0xFF7C3AED)), listOf(Color(0xFF0F766E), Color(0xFF0284C7)), listOf(Color(0xFF9D174D), Color(0xFFD97706)), listOf(Color(0xFF1E293B), Color(0xFF334155)), listOf(Color(0xFF4F46E5), Color(0xFFEC4899)), listOf(Color(0xFF059669), Color(0xFF10B981)))
fun encodeStoryImage(context: Context, uri: Uri): String = try { val s = context.contentResolver.openInputStream(uri); val o = if (s != null) BitmapFactory.decodeStream(s) else null; s?.close(); if (o == null) "" else { val sc = minOf(720f / o.width, 720f / o.height, 1f); val r = Bitmap.createScaledBitmap(o, (o.width * sc).toInt().coerceAtLeast(1), (o.height * sc).toInt().coerceAtLeast(1), true); val out = ByteArrayOutputStream(); r.compress(Bitmap.CompressFormat.JPEG, 72, out); Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP) } } catch (_: Exception) { "" }
fun decodeStoryBitmap(b64: String): ImageBitmap? = if (b64.isBlank()) null else try { val b = Base64.decode(b64, Base64.DEFAULT); BitmapFactory.decodeByteArray(b, 0, b.size)?.asImageBitmap() } catch (_: Exception) { null }
@Composable fun CreateStoryDialog(accent: Color, onDismiss: () -> Unit, onPublish: (String, String, Int) -> Unit) {
    val ctx = LocalContext.current; var cap by remember { mutableStateOf("") }; var overlayText by remember { mutableStateOf("") }
    var textStyleMode by remember { mutableIntStateOf(1) }; var textColorIdx by remember { mutableIntStateOf(0) }
    var textOffset by remember { mutableStateOf(Offset.Zero) }; var showTextPanel by remember { mutableStateOf(false) }
    var drawMode by remember { mutableStateOf(false) }; val strokes = remember { mutableStateListOf<Pair<Color, List<Offset>>>() }
    var currentPts by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var img by remember { mutableStateOf("") }; var bg by remember { mutableIntStateOf(0) }; var modeIdx by remember { mutableIntStateOf(2) }
    var privacyIdx by remember { mutableIntStateOf(0) }; var showPrivacySheet by remember { mutableStateOf(false) }
    val paletteColors = listOf(Color.White, Color.Black, Color(0xFFEF4444), Color(0xFFFACC15), Color(0xFF22C55E), Color(0xFF38BDF8), Color(0xFFA855F7))
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { u ->
        if (u != null) {
            if (MediaChatHelper.isVideoUri(ctx, u)) {
                val sec = MediaChatHelper.getVideoDurationSec(ctx, u)
                if (sec > 15) Toast.makeText(ctx, "Макс. 15 сек (сейчас ${sec}с)", Toast.LENGTH_SHORT).show()
                else { val v = MediaChatHelper.encodeVideoWithThumb(ctx, u); if (v != null) { img = "VID:" + v.second; modeIdx = 1 } else Toast.makeText(ctx, "Слишком тяжёлое видео", Toast.LENGTH_SHORT).show() }
            } else { img = encodeStoryImage(ctx, u); modeIdx = 0 }
        }
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val isVidPrev = img.startsWith("VID:"); val bmp = remember(img) { if (isVidPrev) null else decodeStoryBitmap(img) }
        val prevVidFile = remember(img) { if (isVidPrev) MediaChatHelper.writeTempVideo(ctx, "prev_story", img.removePrefix("VID:")) else null }
        Column(Modifier.fillMaxSize().background(Color.Black).statusBarsPadding().navigationBarsPadding().imePadding()) {
            Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp).clip(RoundedCornerShape(24.dp)).background(Brush.verticalGradient(storyGradients.getOrElse(bg) { storyGradients.first() }))) {
                if (isVidPrev && prevVidFile != null) AndroidView(factory = { c2 -> VideoView(c2).apply { setVideoPath(prevVidFile.absolutePath); setOnPreparedListener { mp -> mp.isLooping = true; start() } } }, modifier = Modifier.fillMaxSize())
                else if (bmp != null) Image(bitmap = bmp, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                Canvas(Modifier.fillMaxSize().then(if (drawMode) Modifier.pointerInput(textColorIdx) {
                    detectDragGestures(onDragStart = { currentPts = listOf(it) }, onDragEnd = { if (currentPts.size > 1) strokes.add(paletteColors[textColorIdx] to currentPts); currentPts = emptyList() }) { change, _ -> change.consume(); currentPts = currentPts + change.position }
                } else Modifier)) {
                    strokes.forEach { (col, pts) -> if (pts.size > 1) { val p = Path().apply { moveTo(pts[0].x, pts[0].y); pts.drop(1).forEach { lineTo(it.x, it.y) } }; drawPath(p, col, style = Stroke(width = 8f, cap = StrokeCap.Round, join = StrokeJoin.Round)) } }
                    if (currentPts.size > 1) { val p = Path().apply { moveTo(currentPts[0].x, currentPts[0].y); currentPts.drop(1).forEach { lineTo(it.x, it.y) } }; drawPath(p, paletteColors[textColorIdx], style = Stroke(width = 8f, cap = StrokeCap.Round, join = StrokeJoin.Round)) }
                }
                Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(38.dp).clip(CircleShape).background(Color.Black.copy(0.45f)).clickable { onDismiss() }, contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Close, null, tint = Color.White, modifier = Modifier.size(20.dp)) }
                    Spacer(Modifier.weight(1f))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (drawMode && strokes.isNotEmpty()) Box(Modifier.size(38.dp).clip(CircleShape).background(Color.Black.copy(0.45f)).clickable { strokes.removeAt(strokes.lastIndex) }, contentAlignment = Alignment.Center) { Icon(Icons.AutoMirrored.Rounded.Undo, null, tint = Color.White, modifier = Modifier.size(19.dp)) }
                        Box(Modifier.size(38.dp).clip(CircleShape).background(if (drawMode) Color.White else Color.Black.copy(0.45f)).clickable { drawMode = !drawMode; if (drawMode) showTextPanel = false }, contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Brush, null, tint = if (drawMode) Color.Black else Color.White, modifier = Modifier.size(19.dp)) }
                        Box(Modifier.size(38.dp).clip(CircleShape).background(if (showTextPanel) Color.White else Color.Black.copy(0.45f)).clickable { showTextPanel = !showTextPanel; if (showTextPanel) drawMode = false }, contentAlignment = Alignment.Center) { Text("Aa", color = if (showTextPanel) Color.Black else Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp) }
                        Box(Modifier.size(38.dp).clip(CircleShape).background(Color.Black.copy(0.45f)).clickable { bg = (bg + 1) % storyGradients.size }, contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Palette, null, tint = Color.White, modifier = Modifier.size(19.dp)) }
                        Box(Modifier.size(38.dp).clip(CircleShape).background(Color.Black.copy(0.45f)).clickable { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) }, contentAlignment = Alignment.Center) { Icon(Icons.Rounded.PhotoLibrary, null, tint = Color.White, modifier = Modifier.size(19.dp)) }
                    }
                }
                if (showTextPanel || drawMode) {
                    Column(Modifier.align(Alignment.TopCenter).padding(top = 60.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.clip(CircleShape).background(Color.Black.copy(0.55f)).padding(horizontal = 10.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            paletteColors.forEachIndexed { idx, col -> Box(Modifier.size(22.dp).clip(CircleShape).background(col).border(if (textColorIdx == idx) 2.5.dp else 1.dp, if (textColorIdx == idx) Color(0xFF3390EC) else Color.White.copy(0.4f), CircleShape).clickable { textColorIdx = idx }) }
                            if (showTextPanel) Box(Modifier.clip(CircleShape).background(Color.White.copy(0.2f)).clickable { textStyleMode = (textStyleMode + 1) % 3 }.padding(horizontal = 8.dp, vertical = 2.dp)) { Text(listOf("Фон", "Тёмный", "Без фона")[textStyleMode], color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                        }
                    }
                }
                if (showTextPanel || overlayText.isNotBlank() || (bmp == null && !isVidPrev)) {
                    val boxBg = when (textStyleMode) { 0 -> Color.White; 1 -> Color.Black.copy(0.55f); else -> Color.Transparent }
                    val txtCol = if (textStyleMode == 0 && textColorIdx == 0) Color.Black else paletteColors[textColorIdx]
                    Box(Modifier.align(Alignment.Center).offset { IntOffset(textOffset.x.toInt(), textOffset.y.toInt()) }.pointerInput(Unit) { detectDragGestures { ch, drag -> ch.consume(); textOffset += drag } }.padding(horizontal = 24.dp).clip(RoundedCornerShape(16.dp)).background(boxBg).padding(horizontal = 16.dp, vertical = 10.dp), contentAlignment = Alignment.Center) {
                        BasicTextField(value = overlayText, onValueChange = { overlayText = it }, textStyle = LocalTextStyle.current.copy(color = txtCol, fontSize = 24.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center), modifier = Modifier.fillMaxWidth(), decorationBox = { inner -> if (overlayText.isEmpty()) Text("Введите текст...", color = Color.White.copy(0.75f), fontSize = 22.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()); inner() })
                    }
                }
                Box(Modifier.align(Alignment.BottomStart).padding(12.dp).clip(CircleShape).background(Color.Black.copy(0.45f)).clickable { showPrivacySheet = true }.padding(horizontal = 12.dp, vertical = 6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Icon(Icons.Rounded.Public, null, tint = Color.White, modifier = Modifier.size(14.dp))
                        Text(if (privacyIdx == 0) "Видят все" else "Только контакты", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            Column(Modifier.fillMaxWidth().background(Color.Black).padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(shape = CircleShape, color = Color(0xFF1F222A), modifier = Modifier.weight(1f).height(44.dp)) {
                        Row(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                            BasicTextField(value = cap, onValueChange = { cap = it }, singleLine = true, textStyle = LocalTextStyle.current.copy(color = Color.White, fontSize = 15.sp), modifier = Modifier.weight(1f), decorationBox = { inner -> if (cap.isEmpty()) Text("Добавить подпись...", color = Color.White.copy(0.55f), fontSize = 15.sp); inner() })
                        }
                    }
                    val finalText = listOf(overlayText.trim(), cap.trim()).filter { it.isNotBlank() }.joinToString("\n")
                    val canSend = img.isNotBlank() || finalText.isNotBlank()
                    Box(Modifier.size(44.dp).clip(CircleShape).background(if (canSend) Color(0xFF3390EC) else Color(0xFF2B2E38)).clickable(enabled = canSend) { onPublish(img, finalText, bg) }, contentAlignment = Alignment.Center) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, tint = Color.White, modifier = Modifier.size(22.dp))
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                    Row(Modifier.clip(CircleShape).background(Color(0xFF181A20)).padding(3.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf("ФОТО", "ВИДЕО", "ТЕКСТ").forEachIndexed { i, title ->
                            val sel = modeIdx == i
                            Box(Modifier.clip(CircleShape).background(if (sel) Color.White.copy(0.16f) else Color.Transparent).clickable { modeIdx = i; if (i == 0) pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) else if (i == 1) pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) else { img = ""; showTextPanel = true } }.padding(horizontal = 14.dp, vertical = 5.dp)) {
                                Text(title, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (sel) Color.White else Color.White.copy(0.55f))
                            }
                        }
                    }
                }
            }
        }
        if (showPrivacySheet) {
            AlertDialog(onDismissRequest = { showPrivacySheet = false }, title = { Text("Кто может видеть историю") }, text = {
                Column {
                    listOf("Все пользователи" to "История видна всем в Messege", "Только контакты" to "Только люди из ваших чатов").forEachIndexed { idx, (t, sub) ->
                        Row(Modifier.fillMaxWidth().clickable { privacyIdx = idx; showPrivacySheet = false }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = privacyIdx == idx, onClick = { privacyIdx = idx; showPrivacySheet = false }); Spacer(Modifier.width(8.dp))
                            Column { Text(t, fontWeight = FontWeight.Bold); Text(sub, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        }
                    }
                }
            }, confirmButton = { TextButton(onClick = { showPrivacySheet = false }) { Text("Готово") } })
        }
    }
}
@Composable fun StoryViewerDialog(stories: List<CloudStory>, initialIndex: Int = 0, onDismiss: () -> Unit, onMarkViewed: (String) -> Unit, onReplyToStory: (String, String) -> Unit) {
    if (stories.isEmpty()) { onDismiss(); return }
    val ctx = LocalContext.current; var idx by remember { mutableIntStateOf(initialIndex.coerceIn(0, stories.lastIndex)) }; var prog by remember { mutableFloatStateOf(0f) }; var reply by remember { mutableStateOf("") }
    val st = stories.getOrElse(idx) { stories.first() }; val isVidStory = st.imageBase64.startsWith("VID:"); val bmp = remember(st.id) { if (isVidStory) null else decodeStoryBitmap(st.imageBase64) }
    val vidFile = remember(st.id) { if (isVidStory) MediaChatHelper.writeTempVideo(ctx, st.id, st.imageBase64.removePrefix("VID:")) else null }
    LaunchedEffect(st.id) { onMarkViewed(st.id); prog = 0f }
    LaunchedEffect(idx, isVidStory) { val step = if (isVidStory) (50f / 15000f) else 0.01f; while (prog < 1f) { delay(50); if (reply.isEmpty()) prog += step }; if (idx < stories.lastIndex) idx++ else onDismiss() }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(storyGradients.getOrElse(st.bgIndex) { storyGradients.first() })).pointerInput(idx) { detectTapGestures { off -> if (off.x < size.width * 0.35f) { if (idx > 0) idx-- else prog = 0f } else { if (idx < stories.lastIndex) idx++ else onDismiss() } } }) {
            if (isVidStory && vidFile != null) { AndroidView(factory = { c2 -> VideoView(c2).apply { setVideoPath(vidFile.absolutePath); setOnPreparedListener { mp -> mp.isLooping = true; start() } } }, modifier = Modifier.fillMaxSize()) } else if (bmp != null) { Image(bitmap = bmp, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
            Column(Modifier.fillMaxWidth().statusBarsPadding().padding(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { stories.forEachIndexed { i, _ -> LinearProgressIndicator(progress = { if (i < idx) 1f else if (i == idx) prog else 0f }, color = Color.White, trackColor = Color.White.copy(0.3f), modifier = Modifier.weight(1f).height(3.dp)) } }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) { Text(st.authorName, color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f)); IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, null, tint = Color.White) } }
            }
            if (st.caption.isNotBlank()) { Text(st.caption, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.align(Alignment.Center).padding(horizontal = 24.dp).background(Color.Black.copy(0.45f), RoundedCornerShape(14.dp)).padding(horizontal = 16.dp, vertical = 10.dp)) }
            Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().imePadding().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(value = reply, onValueChange = { reply = it }, placeholder = { Text("Ответить...", color = Color.White.copy(0.7f)) }, singleLine = true, shape = CircleShape, textStyle = LocalTextStyle.current.copy(color = Color.White), modifier = Modifier.weight(1f))
                if (reply.isNotBlank()) { IconButton(onClick = { val t = reply.trim(); reply = ""; onReplyToStory(st.authorUid, "↪ Ответ на историю: $t"); onDismiss() }) { Icon(Icons.AutoMirrored.Rounded.Send, null, tint = Color.White) } }
            }
        }
    }
}
