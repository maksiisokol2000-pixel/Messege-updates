package com.example.mymesender.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.core.content.FileProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

object AppUpdaterHelper {
    const val GITHUB_DIRECT_APK = "https://github.com/" + "maksiisokol2000-pixel/Messege-updates/releases/latest/download/app-release.apk"

    fun resolveApkUrl(rawUrl: String): String {
        val clean = rawUrl.trim()
        return if (clean.contains("github.com/maksiisokol2000-pixel") && clean.endsWith(".apk", true)) clean else GITHUB_DIRECT_APK
    }

    fun downloadAndInstall(context: Context, rawUrl: String, versionName: String) {
        val finalUrl = resolveApkUrl(rawUrl)
        Toast.makeText(context, "Загрузка обновления v$versionName (подождите ~5 сек)...", Toast.LENGTH_LONG).show()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                var currentUrl = finalUrl
                var conn: HttpURLConnection? = null
                for (i in 0..6) {
                    val c = URL(currentUrl).openConnection() as HttpURLConnection
                    c.instanceFollowRedirects = false
                    c.connectTimeout = 15000
                    c.readTimeout = 30000
                    c.setRequestProperty("User-Agent", "MessegeAndroidUpdater")
                    val code = c.responseCode
                    if (code in 300..399) {
                        val loc = c.getHeaderField("Location") ?: break
                        currentUrl = if (loc.startsWith("http")) loc else URL(URL(currentUrl), loc).toString()
                        c.disconnect()
                    } else {
                        conn = c
                        break
                    }
                }
                val activeConn = conn ?: throw Exception("Ошибка соединения")
                if (activeConn.responseCode != 200) throw Exception("Сервер вернул код ${activeConn.responseCode}")

                val outFile = File(context.cacheDir, "messege_update.apk")
                if (outFile.exists()) outFile.delete()
                activeConn.inputStream.use { input ->
                    FileOutputStream(outFile).use { output ->
                        input.copyTo(output, 16384)
                    }
                }
                activeConn.disconnect()

                if (!outFile.exists() || outFile.length() < 1_000_000L) {
                    throw Exception("Файл скачался не полностью (${outFile.length()} байт)")
                }

                withContext(Dispatchers.Main) {
                    val apkUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
                    val installIntent = Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(apkUri, "application/vnd.android.package-archive")
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(installIntent)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(context, "Не удалось скачать: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }
}