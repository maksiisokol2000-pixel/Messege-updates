package com.example.mymesender.util
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.Base64
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.ByteArrayOutputStream
import java.io.File
object MediaChatHelper { private val bmpCache = android.util.LruCache<Int, androidx.compose.ui.graphics.ImageBitmap>(64);
    fun isVideoUri(context: Context, uri: Uri): Boolean {
        val mime = try { context.contentResolver.getType(uri).orEmpty() } catch (_: Exception) { "" }
        return mime.startsWith("video/") || uri.toString().lowercase().contains("video")
    }
    fun encodePhoto(context: Context, uri: Uri): String = try {
        val s = context.contentResolver.openInputStream(uri)
        val orig = if (s != null) BitmapFactory.decodeStream(s) else null
        s?.close()
        if (orig == null) "" else {
            val sc = minOf(720f / orig.width, 720f / orig.height, 1f)
            val r = Bitmap.createScaledBitmap(orig, (orig.width * sc).toInt().coerceAtLeast(1), (orig.height * sc).toInt().coerceAtLeast(1), true)
            val out = ByteArrayOutputStream()
            r.compress(Bitmap.CompressFormat.JPEG, 70, out)
            Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        }
    } catch (_: Exception) { "" }
    fun encodeVideoWithThumb(context: Context, uri: Uri): Pair<String, String>? = try {
        val s = context.contentResolver.openInputStream(uri)
        val bytes = s?.readBytes()
        s?.close()
        if (bytes == null || bytes.isEmpty() || bytes.size > 1_250_000) null else {
            val mmr = MediaMetadataRetriever()
            mmr.setDataSource(context, uri)
            val frame = mmr.getFrameAtTime(0)
            mmr.release()
            val thumbB64 = if (frame != null) {
                val sc = minOf(480f / frame.width, 480f / frame.height, 1f)
                val r = Bitmap.createScaledBitmap(frame, (frame.width * sc).toInt().coerceAtLeast(1), (frame.height * sc).toInt().coerceAtLeast(1), true)
                val out = ByteArrayOutputStream()
                r.compress(Bitmap.CompressFormat.JPEG, 65, out)
                Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
            } else ""
            val vidB64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
            Pair(thumbB64, vidB64)
        }
    } catch (_: Exception) { null }
    fun decodeBitmap(b64: String): ImageBitmap? = if (b64.isBlank()) null else try {
        val b = Base64.decode(b64, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(b, 0, b.size)?.asImageBitmap()
    } catch (_: Exception) { null }
    fun writeTempVideo(context: Context, msgId: String, vidB64: String): File? = try {
        val f = File(context.cacheDir, "vid_${msgId.hashCode()}.mp4")
        f.writeBytes(Base64.decode(vidB64, Base64.DEFAULT))
        f
    } catch (_: Exception) { null }

    fun getVideoDurationSec(context: Context, uri: Uri): Int = try { val mmr = MediaMetadataRetriever(); mmr.setDataSource(context, uri); val ms = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L; mmr.release(); ((ms + 500L) / 1000L).toInt() } catch (_: Exception) { 0 }

    fun encodeAvatar(context: Context, uri: Uri): String = try { val s = context.contentResolver.openInputStream(uri); val orig = if (s != null) BitmapFactory.decodeStream(s) else null; s?.close(); if (orig == null) "" else { val sc = minOf(256f / orig.width, 256f / orig.height, 1f); val r = Bitmap.createScaledBitmap(orig, (orig.width * sc).toInt().coerceAtLeast(1), (orig.height * sc).toInt().coerceAtLeast(1), true); val out = ByteArrayOutputStream(); r.compress(Bitmap.CompressFormat.JPEG, 75, out); Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP) } } catch (_: Exception) { "" }
}