package com.example.mymesender.util

import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File

object AppUpdaterHelper {
    const val GITHUB_DIRECT_APK = "https://github.com" + "maksiisokol2000-pixel/Messege-updates/releases/latest/download/app-release.apk"

    fun resolveApkUrl(rawUrl: String): String {
        val clean = rawUrl.trim()
        return if (clean.contains("releases/latest/download") || clean.endsWith(".apk", true)) clean else GITHUB_DIRECT_APK
    }

    fun downloadAndInstall(context: Context, rawUrl: String, versionName: String) {
        val finalUrl = resolveApkUrl(rawUrl)
        try {
            val fileName = "Messege_v${versionName.ifBlank { "update" }}.apk"
            val destFile = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), fileName)
            if (destFile.exists()) destFile.delete()

            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            val req = DownloadManager.Request(Uri.parse(finalUrl))
                .setTitle("Обновление Messege v$versionName")
                .setDescription("Загрузка новой версии приложения...")
                .setMimeType("application/vnd.android.package-archive")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)

            val downloadId = dm.enqueue(req)
            Toast.makeText(context, "Скачивание v$versionName началось...", Toast.LENGTH_LONG).show()

            val receiver = object : BroadcastReceiver() {
                override fun onReceive(ctx: Context, intent: Intent) {
                    val id = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L)
                    if (id == downloadId) {
                        try { ctx.applicationContext.unregisterReceiver(this) } catch (_: Exception) {}
                        installDownloadedApk(ctx, destFile)
                    }
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.applicationContext.registerReceiver(receiver, IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE), Context.RECEIVER_EXPORTED)
            } else {
                context.applicationContext.registerReceiver(receiver, IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE))
            }
        } catch (_: Exception) {
            try {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(finalUrl)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (_: Exception) {}
        }
    }

    private fun installDownloadedApk(context: Context, file: File) {
        try {
            if (!file.exists()) return
            val apkUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(installIntent)
        } catch (_: Exception) {
            Toast.makeText(context, "Файл скачан в Загрузки — нажмите на него в шторке для установки", Toast.LENGTH_LONG).show()
        }
    }
}