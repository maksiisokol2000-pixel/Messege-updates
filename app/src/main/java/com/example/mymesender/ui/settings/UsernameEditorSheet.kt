package com.example.mymesender.ui.settings

import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.mymesender.data.CloudMessengerApi
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UsernameEditorSheet(
    currentUsername: String,
    fullName: String,
    accent: Color,
    onDismiss: () -> Unit,
    onSaved: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    val myUid = remember { FirebaseAuth.getInstance().currentUser?.uid?.takeIf { it.isNotBlank() } ?: "usr_" + android.os.Build.MODEL.replace(" ", "_") + "_" + Math.abs(currentUsername.hashCode() + System.currentTimeMillis() / 100000) }
    val myEmail = remember { FirebaseAuth.getInstance().currentUser?.email.orEmpty() }

    var draft by remember { mutableStateOf(currentUsername.trim().trimStart('@').lowercase()) }
    var isChecking by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf("Только латинские буквы, цифры и _ (от 4 до 24 символов)") }
    var isAvailable by remember { mutableStateOf(true) }

    LaunchedEffect(draft) {
        val clean = draft.trim().lowercase()
        if (clean.length < 4) {
            isAvailable = false
            isChecking = false
            statusText = "Минимум 4 символа"
            return@LaunchedEffect
        }
        isChecking = true
        delay(350)
        val users = CloudMessengerApi.fetchAllUsers()
        val taken = users.any {
            it.uid != myUid && it.username.trim().trimStart('@').equals(clean, ignoreCase = true)
        }
        isChecking = false
        isAvailable = !taken
        statusText = if (taken) "Имя @$clean уже занято другим пользователем" else "Имя @$clean свободно и готово к поиску"
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF13192B),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Имя пользователя",
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "По этому тегу другие пользователи смогут найти вас во вкладке «Контакты» и начать диалог.",
                color = Color(0xFF949DB5),
                fontSize = 13.sp
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White.copy(alpha = 0.06f))
                    .border(
                        1.dp,
                        if (draft.length >= 4 && !isAvailable) Color(0xFFEF4444) else accent.copy(alpha = 0.55f),
                        RoundedCornerShape(16.dp)
                    )
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.AlternateEmail, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                BasicTextField(
                    value = draft,
                    onValueChange = { raw ->
                        val filtered = raw.lowercase().filter { it in 'a'..'z' || it in '0'..'9' || it == '_' }.take(24)
                        draft = filtered
                    },
                    singleLine = true,
                    cursorBrush = SolidColor(accent),
                    textStyle = LocalTextStyle.current.copy(color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
                    modifier = Modifier.weight(1f),
                    decorationBox = { inner ->
                        if (draft.isEmpty()) {
                            Text("sokol_nch", color = Color(0xFF6B748C), fontSize = 16.sp)
                        }
                        inner()
                    }
                )
                Text("${draft.length}/24", color = Color(0xFF8C95AD), fontSize = 12.sp)
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isChecking) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = accent)
                } else {
                    Icon(
                        imageVector = if (isAvailable && draft.length >= 4) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = if (isAvailable && draft.length >= 4) Color(0xFF34D399) else Color(0xFFF59E0B),
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isChecking) "Проверяем доступность в базе..." else statusText,
                    color = if (isAvailable && draft.length >= 4) Color(0xFF34D399) else Color(0xFFA0A8C0),
                    fontSize = 12.sp
                )
            }

            Button(
                onClick = {
                    val clean = draft.trim().lowercase()
                    if (clean.length >= 4 && isAvailable && !isSaving) {
                        isSaving = true
                        scope.launch {
                            if (true) {
                                val ok = CloudMessengerApi.registerUser(myUid, myEmail, fullName, clean)
                                Log.i("MessegeUsername", "Saved username=@$clean uid=$myUid cloudOk=$ok")
                            }
                            isSaving = false
                            onSaved(clean)
                        }
                    }
                },
                enabled = draft.length >= 4 && isAvailable && !isChecking && !isSaving,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = accent)
            ) {
                Text(
                    text = if (isSaving) "Сохраняем в каталог..." else "Сохранить и опубликовать",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
            }
        }
    }
}

