package com.example.mymesender.ui.components
import android.content.Context; import android.graphics.*; import android.net.Uri; import android.util.Base64
import androidx.compose.foundation.*; import androidx.compose.foundation.gestures.detectTransformGestures; import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape; import androidx.compose.material.icons.Icons; import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*; import androidx.compose.runtime.*; import androidx.compose.ui.*; import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset; import androidx.compose.ui.geometry.Rect; import androidx.compose.ui.graphics.Color; import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType; import androidx.compose.ui.graphics.asImageBitmap; import androidx.compose.ui.graphics.drawscope.Stroke; import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput; import androidx.compose.ui.layout.ContentScale; import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext; import androidx.compose.ui.text.font.FontWeight; import androidx.compose.ui.unit.*; import androidx.compose.ui.window.Dialog; import androidx.compose.ui.window.DialogProperties
import java.io.ByteArrayOutputStream

private fun loadRotatedBitmap(ctx: Context, uri: Uri, rotDeg: Float): Bitmap? = try {
    val s = ctx.contentResolver.openInputStream(uri); val raw = if (s != null) BitmapFactory.decodeStream(s) else null; s?.close()
    if (raw == null) null else if (rotDeg % 360f == 0f) raw else {
        val m = Matrix().apply { postRotate(rotDeg) }
        Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, m, true)
    }
} catch (_: Exception) { null }

private fun cropCircleToBase64(bmp: Bitmap, boxW: Float, boxH: Float, circleD: Float, scale: Float, offset: Offset): String {
    val fitScale = maxOf(circleD / bmp.width, circleD / bmp.height)
    val totalScale = fitScale * scale
    val dispW = bmp.width * totalScale; val dispH = bmp.height * totalScale
    val imgLeft = (boxW - dispW) / 2f + offset.x; val imgTop = (boxH - dispH) / 2f + offset.y
    val cLeft = (boxW - circleD) / 2f; val cTop = (boxH - circleD) / 2f
    val srcX = ((cLeft - imgLeft) / totalScale).toInt().coerceIn(0, bmp.width - 1)
    val srcY = ((cTop - imgTop) / totalScale).toInt().coerceIn(0, bmp.height - 1)
    val srcSize = (circleD / totalScale).toInt().coerceIn(1, minOf(bmp.width - srcX, bmp.height - srcY))
    val cropped = Bitmap.createBitmap(bmp, srcX, srcY, srcSize, srcSize)
    val finalBmp = Bitmap.createScaledBitmap(cropped, 200, 200, true)
    val out = ByteArrayOutputStream(); finalBmp.compress(Bitmap.CompressFormat.JPEG, 72, out)
    return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
}
@Composable fun AvatarCropDialog(uri: Uri, accent: Color, onDismiss: () -> Unit, onCropped: (String) -> Unit) {
    val ctx = LocalContext.current; var rot by remember { mutableFloatStateOf(0f) }
    var scale by remember { mutableFloatStateOf(1f) }; var offset by remember { mutableStateOf(Offset.Zero) }
    var boxSize by remember { mutableStateOf(IntSize.Zero) }
    val bmp = remember(uri, rot) { loadRotatedBitmap(ctx, uri, rot) }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Column(Modifier.fillMaxSize().background(Color.Black).statusBarsPadding().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, null, tint = Color.White) }
                Text("Фото профиля", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                TextButton(onClick = { scale = 1f; offset = Offset.Zero; rot = 0f }) { Text("Сброс", color = accent, fontWeight = FontWeight.Bold) }
            }
            Box(Modifier.weight(1f).fillMaxWidth().onSizeChanged { boxSize = it }.pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ -> scale = (scale * zoom).coerceIn(1f, 4.5f); offset += pan }
            }, contentAlignment = Alignment.Center) {
                val circleDp = 290.dp
                if (bmp != null) {
                    val aspect = bmp.width.toFloat() / bmp.height.toFloat()
                    val imgMod = if (aspect >= 1f) Modifier.height(circleDp).aspectRatio(aspect) else Modifier.width(circleDp).aspectRatio(aspect)
                    Image(bitmap = bmp.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, modifier = imgMod.graphicsLayer(scaleX = scale, scaleY = scale, translationX = offset.x, translationY = offset.y))
                }
                Canvas(Modifier.fillMaxSize()) {
                    val r = circleDp.toPx() / 2f
                    val path = Path().apply { fillType = PathFillType.EvenOdd; addRect(Rect(0f, 0f, size.width, size.height)); addOval(Rect(center.x - r, center.y - r, center.x + r, center.y + r)) }
                    drawPath(path, Color.Black.copy(alpha = 0.68f))
                    drawCircle(Color.White.copy(alpha = 0.85f), radius = r, style = Stroke(width = 2.dp.toPx()))
                }
                Text("Перетащите и масштабируйте фото", color = Color.White.copy(0.75f), fontSize = 12.sp, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 18.dp))
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(48.dp).clip(CircleShape).background(Color.White.copy(0.14f)).clickable { rot = (rot + 90f) % 360f; offset = Offset.Zero }, contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.RotateRight, null, tint = Color.White, modifier = Modifier.size(24.dp))
                }
                Box(Modifier.size(58.dp).clip(CircleShape).background(Color(0xFF3390EC)).clickable(enabled = bmp != null && boxSize.width > 0) {
                    if (bmp != null) {
                        val dPx = with(ctx.resources.displayMetrics) { 290f * density }
                        val b64 = cropCircleToBase64(bmp, boxSize.width.toFloat(), boxSize.height.toFloat(), dPx, scale, offset)
                        if (b64.isNotEmpty()) onCropped(b64)
                    }
                }, contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(30.dp))
                }
            }
        }
    }
}
