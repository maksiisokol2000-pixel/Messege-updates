package com.example.mymesender.ui.conversation;
import android.net.Uri;
import androidx.activity.compose.rememberLauncherForActivityResult;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.compose.foundation.*;
import androidx.compose.foundation.layout.*;
import androidx.compose.foundation.lazy.*;
import androidx.compose.foundation.shape.*;
import androidx.compose.material.icons.Icons;
import androidx.compose.material.icons.automirrored.rounded.ArrowBack;
import androidx.compose.material.icons.automirrored.rounded.Send;
import androidx.compose.material.icons.rounded.*;
import androidx.compose.material3.*;
import androidx.compose.runtime.*;
import kotlinx.coroutines.launch;
import androidx.compose.ui.*;
import androidx.compose.ui.draw.clip; import androidx.compose.ui.focus.focusRequester;
import androidx.compose.ui.draw.rotate;
import androidx.compose.ui.graphics.*;
import androidx.compose.foundation.ExperimentalFoundationApi;
import androidx.compose.foundation.combinedClickable;
import androidx.compose.foundation.interaction.MutableInteractionSource;
import androidx.compose.foundation.text.selection.SelectionContainer;
import androidx.activity.compose.BackHandler;
import androidx.compose.foundation.gestures.detectTapGestures;
import androidx.compose.ui.hapticfeedback.HapticFeedbackType;
import androidx.compose.ui.input.pointer.pointerInput;
import androidx.compose.ui.platform.LocalClipboardManager;
import androidx.compose.ui.platform.LocalHapticFeedback;
import androidx.compose.ui.platform.LocalContext;
import androidx.compose.ui.text.AnnotatedString;
import androidx.compose.ui.text.font.FontWeight;
import androidx.compose.ui.text.style.TextOverflow;
import androidx.compose.ui.unit.*;
import com.example.mymesender.data.AppSettings;
import com.example.mymesender.ui.components.LiquidGlassBox;
import com.example.mymesender.ui.components.MessageBubble;
import com.example.mymesender.ui.settings.messegeAccents;
import com.example.mymesender.ui.settings.messegeWallpapers;
import com.example.mymesender.util.NotificationFeedback;
import java.text.SimpleDateFormat;
import java.util.*;
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ConversationScreen(viewModel: ConversationViewModel, chatTitle: String, settings: AppSettings = AppSettings(), onBackClick: () -> Unit) { val messages by viewModel.messages.collectAsState();
val context = LocalContext.current;
var inputText by remember { mutableStateOf("") };
var isSecretTimer by remember { mutableStateOf(false) }; val myUidCur = remember { com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid.orEmpty() }; val isSavedChat = viewModel.peerKey == myUidCur && myUidCur.isNotBlank(); val isGroupChat = viewModel.peerKey.startsWith("group_"); var resolvedTitle by remember(chatTitle) { mutableStateOf(chatTitle) }; var peerStatusText by remember { mutableStateOf(if (isSavedChat) "облачное хранилище" else if (isGroupChat) "групповой чат" else "в сети") }; var peerUser by remember { mutableStateOf<com.example.mymesender.data.CloudUser?>(null) }; var allUsersMap by remember { mutableStateOf<Map<String, com.example.mymesender.data.CloudUser>>(emptyMap()) }; var groupAvatarB64 by remember { mutableStateOf("") }; var groupMembers by remember { mutableStateOf<List<String>>(emptyList()) }; var showPeerProfile by remember { mutableStateOf(false) }; LaunchedEffect(viewModel.peerKey) { try { val users = com.example.mymesender.data.CloudMessengerApi.fetchAllUsers(); allUsersMap = users.associateBy { it.uid }; if (isSavedChat) { resolvedTitle = "Избранное"; peerStatusText = "облачное хранилище" } else if (viewModel.peerKey == "messege_official") {
    resolvedTitle = "Messege"; peerStatusText = "официальный бот"
    val rel = try { com.example.mymesender.data.CloudMessengerApi.fetchLatestRelease() } catch (_: Exception) { null }
    val vNum = rel?.versionName?.ifBlank { com.example.mymesender.BuildConfig.VERSION_NAME } ?: com.example.mymesender.BuildConfig.VERSION_NAME
    val vNotes = rel?.releaseNotes?.ifBlank { com.example.mymesender.BuildConfig.RELEASE_NOTES } ?: com.example.mymesender.BuildConfig.RELEASE_NOTES
    val vLink = rel?.apkUrl.orEmpty()
    if (myUidCur.isNotBlank() && messages.none { it.text.contains("UPDATE_CARD:$vNum|") }) {
        com.example.mymesender.data.CloudMessengerApi.sendCloudMessage("messege_official", myUidCur, "[UPDATE_CARD:$vNum|$vLink]\n$vNotes", "Messege", "messege_bot", "", "")
    }
} else if (isGroupChat) { val gi = com.example.mymesender.data.CloudMessengerApi.fetchGroupInfo(viewModel.peerKey); resolvedTitle = gi.first; groupAvatarB64 = gi.second; groupMembers = gi.third; peerStatusText = "${gi.third.size} участн." } else { peerUser = users.find { it.uid == viewModel.peerKey } } } catch (_: Exception) {} }; var roomReactions by remember { mutableStateOf<Map<String, String>>(emptyMap()) }; LaunchedEffect(viewModel.peerKey) { while (true) { try { val me = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid.orEmpty(); if (me.isNotBlank() && !isSavedChat && !isGroupChat) { peerStatusText = com.example.mymesender.data.CloudMessengerApi.fetchPeerStatus(viewModel.peerKey, me); roomReactions = com.example.mymesender.data.CloudMessengerApi.fetchRoomReactions(me, viewModel.peerKey) } } catch (_: Exception) {}; kotlinx.coroutines.delay(1200) } }; var isRecordingVoice by remember { mutableStateOf(false) }; LaunchedEffect(inputText, isRecordingVoice) { val me = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid.orEmpty(); if (me.isNotBlank()) { val act = when { isRecordingVoice -> "recording"; inputText.isNotEmpty() -> "typing"; else -> "" }; if (act.isNotEmpty()) { while (true) { com.example.mymesender.data.CloudMessengerApi.updatePresence(me, viewModel.peerKey, act); kotlinx.coroutines.delay(3000) } } else { com.example.mymesender.data.CloudMessengerApi.updatePresence(me, "", "typing") } } }; var recordSeconds by remember { mutableIntStateOf(0) }; LaunchedEffect(isRecordingVoice) { if (isRecordingVoice) { recordSeconds = 0; while (isRecordingVoice) { kotlinx.coroutines.delay(1000); recordSeconds++ } } }; val micPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> if (granted) { if (com.example.mymesender.util.VoiceAudioHelper.startRecording(context)) isRecordingVoice = true } }; DisposableEffect(Unit) { onDispose { com.example.mymesender.util.VoiceAudioHelper.stopRecordingCancel(); com.example.mymesender.util.VoiceAudioHelper.stopPlayback() } };



var peerStatus by remember { mutableStateOf("был(а) недавно") };
LaunchedEffect(chatTitle) { while (true) { peerStatus = com.example.mymesender.data.CloudMessengerApi.fetchUserPresence(chatTitle);
kotlinx.coroutines.delay(5000) } };
val clipboard = LocalClipboardManager.current;
var selectedMsgText by remember { mutableStateOf<String?>(null) };
var selectWordText by remember { mutableStateOf<String?>(null) };
val haptic = LocalHapticFeedback.current;
var replyTarget by remember { mutableStateOf<String?>(null) }; val chatPrefs = remember { context.getSharedPreferences("messege_prefs", android.content.Context.MODE_PRIVATE) }; var pinnedMsgText by remember(viewModel.peerKey) { mutableStateOf(chatPrefs.getString("pin_${viewModel.peerKey}", null)) }; var forwardMsgText by remember { mutableStateOf<String?>(null) };
val scope = rememberCoroutineScope(); val inputFocusRequester = remember { androidx.compose.ui.focus.FocusRequester() };
val listState = rememberLazyListState();
var showScrollDown by remember { mutableStateOf(false) };
var prevIdx by remember { mutableIntStateOf(0) };
var prevOff by remember { mutableIntStateOf(0) };
LaunchedEffect(listState) { snapshotFlow { Triple(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset, listState.isScrollInProgress) }.collect { t -> val idx = t.first;
val off = t.second;
val scrolling = t.third;
val atBottom = idx == 0 && off <= 60;
if (atBottom) { showScrollDown = false } else if (scrolling) { val scrollingDownToNew = idx < prevIdx || (idx == prevIdx && off < prevOff - 10);
if (scrollingDownToNew) showScrollDown = true };
prevIdx = idx;
prevOff = off } };
LaunchedEffect(messages.size) { if (messages.isNotEmpty()) { try { listState.animateScrollToItem(0) } catch (_: Exception) {} } };
var showEmojiBar by remember { mutableStateOf(false) };
var showCallDialog by remember { mutableStateOf(false) };
var showMenu by remember { mutableStateOf(false) };
var isMuted by remember { mutableStateOf(false) };
val accent = messegeAccents.getOrElse(settings.accentColorIndex) { messegeAccents.first() };
val wpColors = messegeWallpapers.getOrElse(settings.chatWallpaperIndex) { messegeWallpapers.first() }.second;
val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? -> if (uri != null) { scope.launch(kotlinx.coroutines.Dispatchers.IO) { if (com.example.mymesender.util.MediaChatHelper.isVideoUri(context, uri)) { val res = com.example.mymesender.util.MediaChatHelper.encodeVideoWithThumb(context, uri); if (res != null) viewModel.sendMessage("[VID_B64:${res.first}:${res.second}]") else kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) { android.widget.Toast.makeText(context, "Видео слишком большое (макс. 3 МБ)", android.widget.Toast.LENGTH_SHORT).show() } } else { val b64 = com.example.mymesender.util.MediaChatHelper.encodePhoto(context, uri); if (b64.isNotEmpty()) viewModel.sendMessage("[IMG_B64:$b64]") } } } };
val todayLabel = remember { SimpleDateFormat("d MMMM", Locale.getDefault()).format(Date()) };
Box(Modifier.fillMaxSize().background(Brush.verticalGradient(wpColors))) { Scaffold(containerColor = Color.Transparent, floatingActionButtonPosition = FabPosition.End, floatingActionButton = { androidx.compose.animation.AnimatedVisibility(visible = showScrollDown, enter = androidx.compose.animation.fadeIn() + androidx.compose.animation.scaleIn(), exit = androidx.compose.animation.fadeOut() + androidx.compose.animation.scaleOut()) { LiquidGlassBox(modifier = Modifier.size(44.dp).clickable { scope.launch { try { listState.animateScrollToItem(0) } catch (_: Exception) {} } }, shape = CircleShape, accent = accent, enabled = settings.glassEnabled, intensity = settings.glassIntensity, reflection = settings.glassReflection) { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.KeyboardArrowDown, null, tint = Color.White, modifier = Modifier.size(24.dp)) } } } }, topBar = { Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) { LiquidGlassBox(Modifier.size(46.dp).clickable(onClick = onBackClick), CircleShape, accent, settings.glassEnabled, settings.glassIntensity, settings.glassReflection, 8.dp) { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, null, tint = Color.White, modifier = Modifier.size(21.dp)) } };
LiquidGlassBox(Modifier.weight(1f).height(46.dp).clickable { showPeerProfile = true }, CircleShape, accent, settings.glassEnabled, settings.glassIntensity, settings.glassReflection, 8.dp) { Row(Modifier.fillMaxSize().padding(start = 5.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) { val rawHeaderAv = if (isGroupChat) groupAvatarB64 else peerUser?.avatarBase64.orEmpty(); val peerAvBmp = remember(rawHeaderAv) { com.example.mymesender.util.MediaChatHelper.decodeBitmap(rawHeaderAv) }; Box(Modifier.size(36.dp).clip(CircleShape).background(accent.copy(alpha = 0.25f)).border(1.2.dp, accent, CircleShape), contentAlignment = Alignment.Center) { if (isSavedChat) Icon(Icons.Rounded.Bookmark, null, tint = accent, modifier = Modifier.size(20.dp)) else if (viewModel.peerKey == "messege_official") Icon(Icons.Rounded.SmartToy, null, tint = accent, modifier = Modifier.size(20.dp)) else if (peerAvBmp != null) androidx.compose.foundation.Image(bitmap = peerAvBmp, contentDescription = null, contentScale = androidx.compose.ui.layout.ContentScale.Crop, modifier = Modifier.fillMaxSize()) else Text(chatTitle.ifBlank { "M" }.take(1).uppercase(), fontWeight = FontWeight.Bold, color = accent, fontSize = 15.sp) };
Spacer(Modifier.width(9.dp));
Column(Modifier.weight(1f)) { Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) { Text((if (isSavedChat) "Избранное" else resolvedTitle).ifBlank { "Чат" }, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false)); if (!isSavedChat && com.example.mymesender.data.CloudMessengerApi.isVerifiedCreator(viewModel.peerKey, peerUser?.emailHash.orEmpty())) com.example.mymesender.ui.components.VerifiedCreatorBadge(16.dp) };
val isActiveState = peerStatusText == "в сети" || peerStatusText.contains("печатает") || peerStatusText.contains("записывает"); Text(if (isMuted) "без звука" else peerStatusText, fontSize = 11.sp, color = if (!isMuted && isActiveState) accent else Color.White.copy(0.65f), maxLines = 1) } } };
LiquidGlassBox(Modifier.height(46.dp), CircleShape, accent, settings.glassEnabled, settings.glassIntensity, settings.glassReflection, 8.dp) { Row(Modifier.fillMaxHeight().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) { IconButton(onClick = { showCallDialog = true }, modifier = Modifier.size(38.dp)) { Icon(Icons.Rounded.Call, null, tint = Color.White, modifier = Modifier.size(20.dp)) };
Box { IconButton(onClick = { showMenu = true }, modifier = Modifier.size(36.dp)) { Icon(Icons.Rounded.MoreVert, null, tint = Color.White, modifier = Modifier.size(20.dp)) };
DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) { DropdownMenuItem(text = { Text(if (isMuted) "Включить звук" else "Без звука") }, onClick = { isMuted = !isMuted;
showMenu = false }) } } } } } }, bottomBar = { Column(Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(horizontal = 10.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { if (replyTarget != null) { Surface(shape = RoundedCornerShape(14.dp), color = accent.copy(alpha = 0.16f), border = BorderStroke(0.6.dp, accent.copy(0.45f))) { Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Rounded.FormatQuote, null, tint = accent, modifier = Modifier.size(16.dp));
Spacer(Modifier.width(8.dp));
Text(replyTarget.orEmpty(), maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.sp, color = Color.White, modifier = Modifier.weight(1f));
Icon(Icons.Rounded.Close, null, tint = Color.White.copy(0.7f), modifier = Modifier.size(16.dp).clickable { replyTarget = null }) } } };
if (showEmojiBar) { LiquidGlassBox(Modifier.fillMaxWidth(), RoundedCornerShape(22.dp), accent, settings.glassEnabled, settings.glassIntensity, settings.glassReflection, 8.dp) { Row(Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.SpaceEvenly) { listOf("😀", "🔥", "❤️", "😎", "👍", "😂", "🚀", "✨").forEach { em -> Text(em, fontSize = 22.sp, modifier = Modifier.clickable { inputText += em }) } } } };
Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
    LiquidGlassBox(Modifier.weight(1f), CircleShape, accent, settings.glassEnabled, settings.glassIntensity, settings.glassReflection, 8.dp) {
        Row(Modifier.padding(start = 6.dp, end = 5.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { showEmojiBar = !showEmojiBar }, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Rounded.SentimentSatisfied, null, tint = if (showEmojiBar) accent else Color(0xFF9AA3BC), modifier = Modifier.size(24.dp))
            }
            androidx.compose.foundation.text.BasicTextField(
                value = inputText,
                onValueChange = { inputText = it },
                modifier = Modifier.weight(1f).focusRequester(inputFocusRequester).heightIn(min = 38.dp, max = 110.dp).padding(horizontal = 6.dp, vertical = 8.dp),
                textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 16.sp),
                cursorBrush = SolidColor(accent),
                maxLines = 4,
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Sentences),
                decorationBox = { innerTextField ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (isRecordingVoice) { Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) { Box(Modifier.size(9.dp).clip(CircleShape).background(Color(0xFFFF4B4B))); Text(String.format(Locale.getDefault(), "Запись %d:%02d", recordSeconds / 60, recordSeconds % 60), color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium); Spacer(Modifier.weight(1f)); Text("Отмена", color = Color(0xFFFF6B6B), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable { isRecordingVoice = false; com.example.mymesender.util.VoiceAudioHelper.stopRecordingCancel() }) } } else if (inputText.isEmpty()) {
                            Text(text = "Сообщение", color = Color(0xFF8E96AA), fontSize = 16.sp)
                        }
                        innerTextField()
                    }
                }
            )
            IconButton(onClick = { imagePicker.launch(androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) }, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Rounded.AttachFile, null, tint = Color(0xFF9AA3BC), modifier = Modifier.size(22.dp).rotate(45f))
            }
            Spacer(Modifier.width(4.dp))
            Box(
                modifier = Modifier.size(40.dp).clip(CircleShape).background(accent).clickable {
                    if (inputText.isNotBlank()) {
                        val rPrefix = replyTarget?.let { "↪ ${it.take(60)}\n" } ?: ""
                        val prefix = rPrefix + (if (isSecretTimer) "⏱ " else "")
                        replyTarget = null
                        viewModel.sendMessage(prefix + inputText.trim())
                        inputText = ""
                        isSecretTimer = false
                    } else if (isRecordingVoice) {
                        isRecordingVoice = false
                        val res = com.example.mymesender.util.VoiceAudioHelper.stopRecordingAndEncode()
                        if (res != null) {
                            viewModel.sendMessage("[VOICE_B64:${res.first}:${res.second}:${res.third}]")
                        }
                    } else {
                        val hasPerm = androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED
                        if (hasPerm) {
                            if (com.example.mymesender.util.VoiceAudioHelper.startRecording(context)) {
                                isRecordingVoice = true
                            }
                        } else {
                            micPermissionLauncher.launch(android.Manifest.permission.RECORD_AUDIO)
                        }
                    }
                },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (inputText.isNotBlank() || isRecordingVoice) Icons.AutoMirrored.Rounded.Send else Icons.Rounded.Mic,
                    null,
                    tint = Color.White,
                    modifier = Modifier.size(21.dp)
                )
            }
        }
    }
}
}
}) { padding ->
Box(Modifier.fillMaxSize().padding(padding)) { LazyColumn(state = listState, modifier = Modifier.fillMaxSize().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {  }, reverseLayout = true, contentPadding = PaddingValues(vertical = 8.dp)) { items(messages.asReversed(), key = { it.id }) { msg -> Box(modifier = Modifier.fillMaxWidth().combinedClickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = {  }, onLongClick = { if (msg.text.isNotBlank()) { haptic.performHapticFeedback(HapticFeedbackType.LongPress);
selectedMsgText = msg.text } })) { val senderU = if (isGroupChat && !msg.isMine) allUsersMap[msg.imageUrl.orEmpty()] else null; MessageBubble(message = msg, settings = settings, reaction = roomReactions[msg.id].orEmpty(), senderName = senderU?.name.orEmpty(), senderAvatarB64 = senderU?.avatarBase64.orEmpty(), onToggleReaction = { em -> val me = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid.orEmpty(); val next = if (roomReactions[msg.id] == em) "" else em; roomReactions = roomReactions + (msg.id to next); scope.launch { if (me.isNotBlank()) com.example.mymesender.data.CloudMessengerApi.setMessageReaction(me, viewModel.peerKey, msg.id, next) } }) } };
item { Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) { LiquidGlassBox(shape = CircleShape, accent = accent, enabled = settings.glassEnabled, intensity = settings.glassIntensity, reflection = settings.glassReflection, elevation = 4.dp) { Text(todayLabel, fontSize = 11.sp, color = Color.White.copy(0.9f), modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) } } } } } };
if (selectedMsgText != null) {
    AlertDialog(
        onDismissRequest = { selectedMsgText = null },
        containerColor = Color(0xFF13192B),
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = selectedMsgText.orEmpty(),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                fontSize = 13.sp,
                color = Color(0xFF9AA3BC)
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable {
                        replyTarget = selectedMsgText
                        selectedMsgText = null
                        try { inputFocusRequester.requestFocus() } catch (_: Exception) {}
                        
                    }.padding(vertical = 10.dp, horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.FormatQuote, null, tint = accent, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(12.dp))
                    Text("Ответить", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                }
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable {
                        clipboard.setText(AnnotatedString(selectedMsgText.orEmpty()))
                        android.widget.Toast.makeText(context, "Текст скопирован", android.widget.Toast.LENGTH_SHORT).show()
                        selectedMsgText = null
                    }.padding(vertical = 10.dp, horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.ContentCopy, null, tint = accent, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(12.dp))
                    Text("Копировать", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                }
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable {
                        val txt = selectedMsgText.orEmpty()
                        pinnedMsgText = txt
                        chatPrefs.edit().putString("pin_${viewModel.peerKey}", txt).apply()
                        selectedMsgText = null
                        android.widget.Toast.makeText(context, "Сообщение закреплено", android.widget.Toast.LENGTH_SHORT).show()
                    }.padding(vertical = 10.dp, horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.PushPin, null, tint = accent, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(12.dp))
                    Text("Закрепить", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                }
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable {
                        forwardMsgText = selectedMsgText
                        selectedMsgText = null
                    }.padding(vertical = 10.dp, horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Send, null, tint = accent, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(12.dp))
                    Text("Переслать", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                }
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable {
                        selectWordText = selectedMsgText
                        selectedMsgText = null
                    }.padding(vertical = 10.dp, horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.SelectAll, null, tint = accent, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(12.dp))
                    Text("Выделить слово / часть", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                }
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable {
                        inputText = "↪ Переслано:\n${selectedMsgText.orEmpty()}"
                        selectedMsgText = null
                        try { inputFocusRequester.requestFocus() } catch (_: Exception) {}
                        
                    }.padding(vertical = 10.dp, horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Share, null, tint = accent, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(12.dp))
                    Text("Переслать", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                }
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable {
                        android.widget.Toast.makeText(context, "Сообщение скрыто из чата", android.widget.Toast.LENGTH_SHORT).show()
                        selectedMsgText = null
                    }.padding(vertical = 10.dp, horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.DeleteOutline, null, tint = Color(0xFFEF4444), modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(12.dp))
                    Text("Удалить", color = Color(0xFFEF4444), fontSize = 15.sp, fontWeight = FontWeight.Medium)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { selectedMsgText = null }) { Text("Закрыть", color = accent) }
        }
    )
};
if (selectWordText != null) {
    AlertDialog(
        onDismissRequest = { selectWordText = null },
        containerColor = Color(0xFF13192B),
        shape = RoundedCornerShape(24.dp),
        title = { Text("Выделите нужное слово", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold) },
        text = {
            SelectionContainer {
                Text(selectWordText.orEmpty(), color = Color.White, fontSize = 16.sp)
            }
        },
        confirmButton = {
            TextButton(onClick = { selectWordText = null }) { Text("Готово", color = accent) }
        }
    )
};
    if (forwardMsgText != null) {
        val fwd = forwardMsgText.orEmpty()
        val targets = buildList {
            if (myUidCur.isNotBlank()) add(Triple(myUidCur, "Избранное", ""))
            allUsersMap.values.filter { it.uid != myUidCur }.forEach { u -> add(Triple(u.uid, u.name.ifBlank { "@${u.username}" }, u.username)) }
        }
        AlertDialog(
            onDismissRequest = { forwardMsgText = null },
            title = { Text("Переслать сообщение") },
            text = {
                Column(Modifier.heightIn(max = 260.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    targets.forEach { (tUid, tName, tUser) ->
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable {
                            forwardMsgText = null
                            scope.launch {
                                val me = allUsersMap[myUidCur]
                                com.example.mymesender.data.CloudMessengerApi.sendCloudMessage(
                                    fromUid = myUidCur, toUid = tUid, text = "↪ Переслано:\n$fwd",
                                    senderName = me?.name ?: "Пользователь", senderUsername = me?.username ?: "",
                                    receiverName = tName, receiverUsername = tUser
                                )
                                android.widget.Toast.makeText(context, "Переслано: $tName", android.widget.Toast.LENGTH_SHORT).show()
                            }
                        }.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(if (tUid == myUidCur) Icons.Rounded.Bookmark else Icons.Rounded.Person, null, tint = accent, modifier = Modifier.size(20.dp))
                            Text(tName, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { forwardMsgText = null }) { Text("Отмена") } }
        )
    }
    if (showCallDialog) { AlertDialog(onDismissRequest = { showCallDialog = false }, title = { Text("Звонок • $chatTitle") }, text = { Text("Установка защищённого голосового соединения Messege...") }, confirmButton = { TextButton(onClick = { showCallDialog = false }) { Text("Завершить", color = Color.Red) } })  }
}
; if (showPeerProfile) { com.example.mymesender.ui.components.PeerProfileDialog(peerName = chatTitle, peerUser = peerUser, statusText = peerStatusText, messages = messages, accent = accent, onDismiss = { showPeerProfile = false }) } }