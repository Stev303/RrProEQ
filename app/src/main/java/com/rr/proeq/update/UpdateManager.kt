package com.rr.proeq.update

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import androidx.core.content.FileProvider
import com.google.gson.Gson
import com.rr.proeq.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class RemoteReleaseInfo(
    val versionCode: Int = 1,
    val versionName: String = "1.0.0",
    val downloadUrl: String = "",
    val changelog: String = "",
    val mandatory: Boolean = false
)

sealed class UpdateCheckResult {
    data object UpToDate : UpdateCheckResult()
    data class UpdateAvailable(val release: RemoteReleaseInfo) : UpdateCheckResult()
    data class Error(val message: String) : UpdateCheckResult()
}

object UpdateManager {
    // Default GitHub raw / release manifest URL for Stev303/RrProEQ
    const val DEFAULT_MANIFEST_URL =
        "https://raw.githubusercontent.com/Stev303/RrProEQ/main/version.json"

    private val gson = Gson()

    suspend fun checkForUpdate(
        manifestUrl: String = DEFAULT_MANIFEST_URL,
        currentVersionCode: Int = BuildConfig.VERSION_CODE
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        try {
            val conn = (URL(manifestUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8_000
                readTimeout = 8_000
                setRequestProperty("Cache-Control", "no-cache")
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                conn.disconnect()
                return@withContext UpdateCheckResult.Error("Gagal memeriksa server update (HTTP $code).")
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()

            val remote = gson.fromJson(body, RemoteReleaseInfo::class.java)
                ?: return@withContext UpdateCheckResult.Error("Format data version.json tidak valid.")

            if (remote.versionCode > currentVersionCode && remote.downloadUrl.isNotBlank()) {
                UpdateCheckResult.UpdateAvailable(remote)
            } else {
                UpdateCheckResult.UpToDate
            }
        } catch (e: Exception) {
            UpdateCheckResult.Error(e.message ?: "Tidak dapat terhubung ke server update.")
        }
    }

    fun startApkDownloadOrOpen(context: Context, release: RemoteReleaseInfo) {
        val url = release.downloadUrl.trim()
        if (url.isBlank()) return
        try {
            val uri = Uri.parse(url)
            val fileName = "Rr-Pro-EQ-${release.versionName.ifBlank { "latest" }}.apk"
            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            val request = DownloadManager.Request(uri)
                .setTitle("Rr Pro EQ v${release.versionName}")
                .setDescription("Mengunduh pembaruan aplikasi...")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
                .setAllowedOverMetered(true)
                .setAllowedOverRoaming(true)
            dm.enqueue(request)
        } catch (_: Exception) {
            runCatching {
                val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(browserIntent)
            }
        }
    }

    fun installDownloadedApk(context: Context, apkFile: File): Boolean {
        return try {
            if (!apkFile.exists()) return false
            val authority = "${context.packageName}.fileprovider"
            val apkUri = FileProvider.getUriForFile(context, authority, apkFile)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }
}