package com.example.mymesender.ui.components

import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*

private val ruRows = listOf(
    listOf("й","ц","у","к","е","н","г","ш","щ","з","х"),
    listOf("ф","ы","в","а","п","р","о","л","д","ж","э"),
    listOf("я","ч","с","м","и","т","ь","б","ю")
)
private val enRows = listOf(
    listOf("q","w","e","r","t","y","u","i","o","p"),
    listOf("a","s","d","f","g","h","j","k","l"),
    listOf("z","x","c","v","b","n","m")
)
private val numRows = listOf(
    listOf("1","2","3","4","5","6","7","8","9","0"),
    listOf("@","#","$","_","&","-","+","(",")","/"),
    listOf("*","\"","'",":",";","!","?","~","%")
)
private val quickEmojis = listOf(
    "😀","😂","🥰","😎","🤔","😭","🔥","❤️","👍","👎","👏","🙌","🎉","✨","💯","🙏",
    "😅","😉","😍","🥳","🤯","😴","🤝","🚀","💬","⚡","🌟","🎵","📸","🎮","☕","🌙"
)

@Composable
fun MessegeTelegramKeyboard(
    visible: Boolean,
    externalMode: String = "ABC",
    onModeChange: (String) -> Unit = {},
    accent: Color,
    onInsertText: (String) -> Unit,
    onBackspace: () -> Unit,
    onSend: () -> Unit,
    onDismiss: () -> Unit = {}
) {
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var isRu by remember { mutableStateOf(true) }
    var isUpper by remember { mutableStateOf(true) }
    var mode by remember(externalMode) { mutableStateOf(externalMode) }

    AnimatedVisibility(visible = visible, enter = expandVertically(expandFrom = Alignment.Bottom), exit = shrinkVertically(shrinkTowards = Alignment.Bottom)) {
        Column(
            modifier = Modifier.fillMaxWidth().background(Color(0xFF0E1322)).border(0.6.dp, Color.White.copy(0.08f)).navigationBarsPadding().padding(horizontal = 4.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("ABC" to (if (isRu) "РУС" else "ENG"), "NUM" to "123", "EMOJI" to "😊").forEach { (id, label) ->
                    val active = mode == id
                    Box(
                        modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(if (active) accent.copy(0.24f) else Color.White.copy(0.05f)).clickable { mode = id; onModeChange(id) }.padding(horizontal = 12.dp, vertical = 5.dp),
                        contentAlignment = Alignment.Center
                    ) { Text(label, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (active) accent else Color(0xFF9AA3BC)) }
                }
                Spacer(Modifier.weight(1f))
                Text(if (isRu) "RU" else "EN", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = accent, modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { isRu = !isRu; mode = "ABC" }.padding(horizontal = 8.dp, vertical = 4.dp)); Icon(Icons.Rounded.KeyboardArrowDown, null, tint = Color(0xFF9AA3BC), modifier = Modifier.size(22.dp).clip(RoundedCornerShape(8.dp)).clickable { onDismiss() }.padding(2.dp))
            }
            if (mode == "EMOJI") {
                LazyVerticalGrid(columns = GridCells.Fixed(8), modifier = Modifier.fillMaxWidth().height(190.dp).padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(quickEmojis) { emo ->
                        Box(modifier = Modifier.height(40.dp).clip(RoundedCornerShape(10.dp)).clickable { onInsertText(emo) }, contentAlignment = Alignment.Center) { Text(emo, fontSize = 22.sp) }
                    }
                }
            } else {
                val rows = when { mode == "NUM" -> numRows; isRu -> ruRows; else -> enRows }
                rows.forEachIndexed { rowIndex, keys ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (rowIndex == 2 && mode == "ABC") {
                            KeyButton(Modifier.width(42.dp), if (isUpper) accent.copy(0.35f) else Color(0xFF1B2338), { isUpper = !isUpper }) {
                                Icon(Icons.Rounded.KeyboardCapslock, null, tint = if (isUpper) accent else Color.White, modifier = Modifier.size(18.dp))
                            }
                        }
                        keys.forEach { rawKey ->
                            val ch = if (mode == "ABC" && isUpper) rawKey.uppercase() else rawKey
                            KeyButton(Modifier.weight(1f), Color(0xFF1A2236), { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onInsertText(ch); if (mode == "ABC" && isUpper) isUpper = false }) {
                                Text(ch, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                        if (rowIndex == 2) {
                            Box(
                                modifier = Modifier.width(44.dp).height(42.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFF232C44)).pointerInput(Unit) {
                                    detectTapGestures(onTap = { onBackspace() }, onLongPress = { scope.launch { repeat(25) { onBackspace(); delay(55) } } })
                                },
                                contentAlignment = Alignment.Center
                            ) { Icon(Icons.AutoMirrored.Rounded.Backspace, null, tint = Color.White, modifier = Modifier.size(18.dp)) }
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                    KeyButton(Modifier.width(52.dp), Color(0xFF232C44), { mode = if (mode == "NUM") "ABC" else "NUM" }) { Text(if (mode == "NUM") (if (isRu) "АБВ" else "ABC") else "?123", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
                    KeyButton(Modifier.width(44.dp), Color(0xFF232C44), { isRu = !isRu; mode = "ABC" }) { Icon(Icons.Rounded.Language, null, tint = accent, modifier = Modifier.size(19.dp)) }
                    KeyButton(Modifier.weight(1f), Color(0xFF1A2236), { onInsertText(" ") }) { Text(if (isRu) "Пробел" else "Space", color = Color(0xFF9AA3BC), fontSize = 13.sp) }
                    KeyButton(Modifier.width(40.dp), Color(0xFF1A2236), { onInsertText(".") }) { Text(".", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold) }
                    KeyButton(Modifier.width(54.dp), accent, { onSend() }) { Icon(Icons.AutoMirrored.Rounded.Send, null, tint = Color.White, modifier = Modifier.size(19.dp)) }
                }
            }
        }
    }
}

@Composable
private fun KeyButton(modifier: Modifier = Modifier, bg: Color, onClick: () -> Unit, content: @Composable BoxScope.() -> Unit) {
    Box(modifier = modifier.height(42.dp).clip(RoundedCornerShape(10.dp)).background(bg).border(0.5.dp, Color.White.copy(0.06f), RoundedCornerShape(10.dp)).clickable { onClick() }, contentAlignment = Alignment.Center, content = content)
}


