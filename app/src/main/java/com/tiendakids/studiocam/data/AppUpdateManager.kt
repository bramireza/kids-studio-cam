package com.tiendakids.studiocam.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.tiendakids.studiocam.BuildConfig
import com.tiendakids.studiocam.domain.update.ReleaseInfo
import com.tiendakids.studiocam.domain.update.UpdateDecision
import com.tiendakids.studiocam.domain.update.UpdatePolicy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

class AppUpdateManager(private val context: Context) {
    private val prefs by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    fun shouldShowStartupPopup(versionCode: Int): Boolean =
        prefs.getInt(KEY_PROMPTED_VERSION, -1) < versionCode

    fun markStartupPopupShown(versionCode: Int) {
        prefs.edit().putInt(KEY_PROMPTED_VERSION, versionCode).apply()
    }

    suspend fun checkForUpdate(): UpdateDecision = withContext(Dispatchers.IO) {
        val url = URL("${BuildConfig.UPDATE_BASE_URL}/version.json")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 10_000
            requestMethod = "GET"
        }
        try {
            if (conn.responseCode != HttpURLConnection.HTTP_OK) {
                throw IOException("HTTP ${conn.responseCode}")
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val remote = ReleaseInfo(
                versionCode = json.optInt("versionCode", -1),
                versionName = json.optString("versionName", ""),
                sha256 = json.optString("sha256", ""),
                sizeBytes = json.optLong("sizeBytes", 0L),
                downloadPath = json.optString("downloadPath", "/descargar"),
            )
            UpdatePolicy.evaluate(BuildConfig.VERSION_CODE, remote)
        } finally {
            conn.disconnect()
        }
    }

    suspend fun downloadAndVerify(
        release: ReleaseInfo,
        onProgress: (Int) -> Unit,
    ): Uri = withContext(Dispatchers.IO) {
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        val apkFile = File(updatesDir, "tienda-kids-studio-${release.versionName}.apk")
        val url = URL("${BuildConfig.UPDATE_BASE_URL}${release.downloadPath}")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 60_000
            requestMethod = "GET"
        }
        try {
            if (conn.responseCode != HttpURLConnection.HTTP_OK) {
                throw IOException("Download failed with HTTP ${conn.responseCode}")
            }
            val expectedTotal = release.sizeBytes.takeIf { it > 0L } ?: conn.contentLengthLong
            val digest = MessageDigest.getInstance("SHA-256")
            var downloaded = 0L
            var lastReportedPct = -1

            conn.inputStream.use { input ->
                apkFile.outputStream().use { output ->
                    val buffer = ByteArray(16_384)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        digest.update(buffer, 0, read)
                        output.write(buffer, 0, read)
                        downloaded += read
                        if (expectedTotal > 0L) {
                            val pct = ((downloaded * 100L) / expectedTotal).toInt().coerceIn(0, 100)
                            if (pct != lastReportedPct) {
                                lastReportedPct = pct
                                onProgress(pct)
                            }
                        }
                    }
                }
            }

            val actualSha = digest.digest().joinToString("") { "%02x".format(it) }
            if (!actualSha.equals(release.sha256, ignoreCase = true)) {
                apkFile.delete()
                throw IOException("APK SHA-256 verification failed")
            }
            onProgress(100)
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
        } finally {
            conn.disconnect()
        }
    }

    fun buildInstallIntent(apkUri: Uri): Intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(apkUri, "application/vnd.android.package-archive")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    private companion object {
        const val PREFS_NAME = "update_prefs"
        const val KEY_PROMPTED_VERSION = "last_prompted_version_code"
    }
}
