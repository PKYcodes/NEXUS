package com.nexus.attendance.core.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.nexus.attendance.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class AppUpdateInfo(
    val latestVersion: String,
    val releaseName: String,
    val releaseNotes: String,
    val apkDownloadUrl: String,
    val isUpdateAvailable: Boolean
)

/**
 * In-app OTA updater powered by GitHub Releases.
 * Downloads the signed APK into cache/updates/ and invokes Android's native Package Installer
 * so users update in-place without uninstalling or losing local data.
 */
class AppUpdateManager(private val context: Context) {

    companion object {
        const val DEFAULT_GITHUB_REPO = "PKYCODES/NEXUS"
    }

    fun canRequestPackageInstalls(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun openInstallUnknownAppsSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                val intent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                ).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            }
        }
    }

    suspend fun checkForUpdate(
        githubRepo: String = DEFAULT_GITHUB_REPO
    ): Result<AppUpdateInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanRepo = githubRepo.trim().removePrefix("https://github.com/").trim('/')
            val apiUrl = URL("https://api.github.com/repos/$cleanRepo/releases/latest")
            val conn = (apiUrl.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 10_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "NEXUS-Android/${BuildConfig.VERSION_NAME}")
            }

            val status = conn.responseCode
            if (status == 404) {
                throw IllegalStateException("No GitHub Release published yet for $cleanRepo. Create a Release with an .apk file first.")
            }
            if (status !in 200..299) {
                throw IllegalStateException("Update server returned HTTP $status.")
            }

            val body = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()

            val json = JSONObject(body)
            val tagName = json.optString("tag_name", "").trim()
            val releaseName = json.optString("name", tagName).ifBlank { tagName }
            val releaseNotes = json.optString("body", "").trim()
            val assets = json.optJSONArray("assets")

            var apkUrl = ""
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.getJSONObject(i)
                    val name = asset.optString("name", "")
                    if (name.endsWith(".apk", ignoreCase = true)) {
                        apkUrl = asset.optString("browser_download_url", "")
                        break
                    }
                }
            }

            if (apkUrl.isBlank()) {
                throw IllegalStateException("Latest release ($tagName) has no .apk attachment.")
            }

            val currentClean = BuildConfig.VERSION_NAME.substringBefore("-")
            val latestClean = tagName.removePrefix("v").removePrefix("V").substringBefore("-")
            val isNewer = isNewerVersion(latestClean, currentClean)

            AppUpdateInfo(
                latestVersion = latestClean,
                releaseName = releaseName,
                releaseNotes = releaseNotes.ifBlank { "Bug fixes and performance improvements." },
                apkDownloadUrl = apkUrl,
                isUpdateAvailable = isNewer
            )
        }
    }

    suspend fun downloadUpdateApk(
        downloadUrl: String,
        onProgress: (Float) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val updatesDir = File(context.cacheDir, "updates").apply { if (!exists()) mkdirs() }
            val apkFile = File(updatesDir, "nexus-update.apk")
            if (apkFile.exists()) apkFile.delete()

            val conn = (URL(downloadUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = 15_000
                readTimeout = 30_000
                setRequestProperty("User-Agent", "NEXUS-Android/${BuildConfig.VERSION_NAME}")
            }

            val status = conn.responseCode
            if (status !in 200..299) {
                throw IllegalStateException("APK download failed (HTTP $status).")
            }

            val totalBytes = conn.contentLengthLong.coerceAtLeast(1L)
            var downloaded = 0L
            conn.inputStream.use { input ->
                FileOutputStream(apkFile).use { output ->
                    val buffer = ByteArray(8192)
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        onProgress((downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f))
                    }
                }
            }
            conn.disconnect()
            onProgress(1f)
            apkFile
        }
    }

    fun installApk(apkFile: File): Result<Unit> = runCatching {
        if (!canRequestPackageInstalls()) {
            openInstallUnknownAppsSettings()
            throw IllegalStateException("Enable 'Allow from this source' for NEXUS, then tap Install Update again.")
        }
        val apkUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    internal fun isNewerVersion(latest: String, current: String): Boolean {
        val latestParts = latest.split(".").map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        val currentParts = current.split(".").map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        val maxLen = maxOf(latestParts.size, currentParts.size)
        for (i in 0 until maxLen) {
            val l = latestParts.getOrElse(i) { 0 }
            val c = currentParts.getOrElse(i) { 0 }
            if (l > c) return true
            if (l < c) return false
        }
        return false
    }
}
