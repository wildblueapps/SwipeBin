package com.local.swipedelete

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import kotlin.coroutines.coroutineContext

data class AvailableUpdate(
    val assetId: Long,
    val updatedAtIso: String,
    val updatedAtMs: Long,
    val downloadUrl: String,
    val tagName: String,
    val sizeBytes: Long
)

object UpdateChecker {
    private const val RELEASES_API_URL =
        "https://api.github.com/repos/wildblueapps/SwipeBin/releases/latest"
    private const val TARGET_ASSET_NAME = "SwipeBin.apk"
    private const val UPDATE_APK_FILENAME = "SwipeBin-update.apk"

    private const val CONNECT_TIMEOUT_MS = 8_000
    private const val READ_TIMEOUT_MS = 12_000
    private const val MAX_REDIRECTS = 5

    /**
     * Checks GitHub Releases for a newer SwipeBin.apk asset by comparing
     * the release tag build number (e.g. v1.0.21 -> 21) against the installed versionCode.
     */
    suspend fun checkForUpdate(context: Context): AvailableUpdate? = withContext(Dispatchers.IO) {
        runCatching {
            val installedVersionCode = getInstalledVersionCode(context)

            val connection = openHttpsConnection(RELEASES_API_URL)
            try {
                connection.setRequestProperty("Accept", "application/vnd.github+json")
                if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                    return@runCatching null
                }

                val body = connection.inputStream.bufferedReader().use { it.readText() }
                val releaseJson = JSONObject(body)
                val tagName = releaseJson.optString("tag_name", "")
                val remoteVersionCode = parseBuildNumberFromTag(tagName) ?: return@runCatching null

                if (remoteVersionCode <= installedVersionCode) {
                    return@runCatching null
                }

                val assets = releaseJson.optJSONArray("assets") ?: return@runCatching null
                var matchedAsset: JSONObject? = null
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    if (asset.optString("name", "").equals(TARGET_ASSET_NAME, ignoreCase = true)) {
                        matchedAsset = asset
                        break
                    }
                }

                val asset = matchedAsset ?: return@runCatching null
                val assetId = asset.optLong("id", 0L)
                val updatedAtIso = asset.optString("updated_at", "")
                val downloadUrl = asset.optString("browser_download_url", "")
                val sizeBytes = asset.optLong("size", 0L).coerceAtLeast(0L)

                if (updatedAtIso.isBlank() || !downloadUrl.startsWith("https://")) {
                    return@runCatching null
                }

                AvailableUpdate(
                    assetId = assetId,
                    updatedAtIso = updatedAtIso,
                    updatedAtMs = runCatching { Instant.parse(updatedAtIso).toEpochMilli() }.getOrDefault(0L),
                    downloadUrl = downloadUrl,
                    tagName = tagName,
                    sizeBytes = sizeBytes
                )
            } finally {
                connection.disconnect()
            }
        }.getOrNull()
    }

    /**
     * Downloads the APK to cacheDir/SwipeBin-update.apk, invoking [onProgress] with null (indeterminate)
     * or a float in [0f, 1f].
     */
    suspend fun downloadApk(
        context: Context,
        update: AvailableUpdate,
        onProgress: (Float?) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            require(update.downloadUrl.startsWith("https://")) { "Invalid download URL" }

            val targetFile = File(context.cacheDir, UPDATE_APK_FILENAME)
            val tempFile = File(context.cacheDir, "$UPDATE_APK_FILENAME.tmp")
            if (tempFile.exists()) tempFile.delete()
            if (targetFile.exists()) targetFile.delete()

            val connection = openHttpsConnectionWithRedirects(update.downloadUrl)
            try {
                if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                    error("Download failed (HTTP ${connection.responseCode})")
                }

                val totalBytes = connection.contentLengthLong.takeIf { it > 0L }
                    ?: update.sizeBytes.takeIf { it > 0L }
                    ?: -1L

                withContext(Dispatchers.Main) {
                    onProgress(if (totalBytes > 0L) 0f else null)
                }

                connection.inputStream.use { input ->
                    FileOutputStream(tempFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        var downloaded = 0L
                        var lastEmittedPercent = -1
                        while (true) {
                            coroutineContext.ensureActive()
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read

                            if (totalBytes > 0L) {
                                val fraction = (downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                                val percent = (fraction * 100f).toInt()
                                if (percent != lastEmittedPercent) {
                                    lastEmittedPercent = percent
                                    withContext(Dispatchers.Main) {
                                        onProgress(fraction)
                                    }
                                }
                            }
                        }
                        output.flush()
                    }
                }
            } finally {
                connection.disconnect()
            }

            if (!tempFile.renameTo(targetFile)) {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
            }

            targetFile
        }
    }

    fun launchInstaller(context: Context, apkFile: File) {
        val apkUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(installIntent)
    }

    private fun parseBuildNumberFromTag(tagName: String): Long? {
        val match = Regex("(\\d+)\\s*$").find(tagName.trim()) ?: return null
        return match.groupValues[1].toLongOrNull()
    }

    private fun getInstalledVersionCode(context: Context): Long {
        return runCatching {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(0L)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, 0)
            }
            info.longVersionCode
        }.getOrDefault(0L)
    }

    private fun openHttpsConnection(urlString: String): HttpURLConnection {
        val connection = (URL(urlString).openConnection() as HttpURLConnection)
        connection.requestMethod = "GET"
        connection.connectTimeout = CONNECT_TIMEOUT_MS
        connection.readTimeout = READ_TIMEOUT_MS
        connection.instanceFollowRedirects = true
        connection.setRequestProperty("User-Agent", "SwipeBin-Android")
        return connection
    }

    private fun openHttpsConnectionWithRedirects(initialUrl: String): HttpURLConnection {
        var currentUrl = initialUrl
        repeat(MAX_REDIRECTS) {
            val connection = openHttpsConnection(currentUrl)
            connection.instanceFollowRedirects = false
            val code = connection.responseCode
            if (code == HttpURLConnection.HTTP_MOVED_PERM ||
                code == HttpURLConnection.HTTP_MOVED_TEMP ||
                code == HttpURLConnection.HTTP_SEE_OTHER ||
                code == 307 ||
                code == 308
            ) {
                val location = connection.getHeaderField("Location")
                connection.disconnect()
                if (location.isNullOrBlank() || !location.startsWith("https://")) {
                    error("Unsafe or missing redirect")
                }
                currentUrl = location
            } else {
                return connection
            }
        }
        error("Too many redirects")
    }
}
