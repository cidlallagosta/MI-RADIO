package com.example.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.BuildConfig
import com.example.diagnostics.CrashReportManager
import com.example.diagnostics.GitHubAutoIssueReporter
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class ReleaseUpdateInfo(
    val latestTag: String,
    val releaseName: String,
    val releaseNotes: String,
    val htmlUrl: String,
    val apkDownloadUrl: String?,
    val apkFileName: String?,
    val apkSizeBytes: Long?,
)

sealed class UpdateDownloadState {
    data object Idle : UpdateDownloadState()
    data class Downloading(val progressPercent: Int?) : UpdateDownloadState()
    data class ReadyToInstall(val apkFile: File) : UpdateDownloadState()
    data class PermissionNeeded(val apkFile: File) : UpdateDownloadState()
    data class Error(val message: String) : UpdateDownloadState()
}

sealed class ReleaseCheckOutcome {
    data object MissingRepo : ReleaseCheckOutcome()
    data object UpToDate : ReleaseCheckOutcome()
    data class Available(val info: ReleaseUpdateInfo) : ReleaseCheckOutcome()
    data object Error : ReleaseCheckOutcome()
}

/**
 * Checks the public GitHub Releases API, downloads the attached .apk securely into cacheDir/updates/,
 * and hands it off to Android's package installer via FileProvider.
 */
object AppUpdateManager {

    private const val UPDATES_SUBDIR = "updates"
    private const val MAX_REDIRECTS = 5
    private const val MAX_APK_BYTES = 200L * 1024L * 1024L // 200 MB safety ceiling
    private const val CONNECT_TIMEOUT_MS = 8_000
    private const val READ_TIMEOUT_MS = 20_000

    fun resolveRepoSlug(context: Context, userSlug: String): String? {
        val cleaned = CrashReportManager.cleanRepoSlug(userSlug)
        if (CrashReportManager.isValidRepoSlug(cleaned)) return cleaned
        return GitHubAutoIssueReporter.resolveRepoSlug(context)
    }

    fun isAllowedGitHubDownloadUrl(rawUrl: String): Boolean {
        val uri = runCatching { URL(rawUrl) }.getOrNull() ?: return false
        if (!uri.protocol.equals("https", ignoreCase = true)) return false
        val host = uri.host.lowercase()
        return host == "github.com" ||
            host == "api.github.com" ||
            host.endsWith(".githubusercontent.com")
    }

    fun isNewerVersion(latestTag: String, currentVersion: String = BuildConfig.VERSION_NAME): Boolean {
        val cleanLatest = latestTag.trim().trimStart('v', 'V')
        val cleanCurrent = currentVersion.trim().trimStart('v', 'V')
        if (cleanLatest.isBlank() || cleanLatest == cleanCurrent) return false
        return compareVersions(cleanLatest, cleanCurrent) > 0
    }

    fun compareVersions(a: String, b: String): Int {
        val partsA = a.split('.', '-', '+').map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        val partsB = b.split('.', '-', '+').map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        val maxLen = maxOf(partsA.size, partsB.size)
        for (i in 0 until maxLen) {
            val va = partsA.getOrElse(i) { 0 }
            val vb = partsB.getOrElse(i) { 0 }
            if (va != vb) return va.compareTo(vb)
        }
        return 0
    }

    fun sanitizeApkFileName(rawName: String?, fallbackTag: String): String {
        val candidate = rawName?.substringAfterLast('/')?.substringAfterLast('\\').orEmpty()
        val cleaned = candidate.replace(Regex("[^A-Za-z0-9._-]"), "_").trim('_')
        val base = if (cleaned.endsWith(".apk", ignoreCase = true) && cleaned.length > 4) {
            cleaned
        } else {
            val safeTag = fallbackTag.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "latest" }
            "mi-radio-$safeTag.apk"
        }
        return base.take(80)
    }

    internal fun parseReleaseJson(jsonBody: String, repoSlug: String): ReleaseUpdateInfo? {
        return runCatching {
            val obj = JSONObject(jsonBody)
            val tagName = obj.optString("tag_name").trim()
            if (tagName.isBlank()) return null

            val releaseName = obj.optString("name").trim().ifBlank { tagName }
            val releaseNotes = obj.optString("body").trim().take(1_200)
            val htmlRaw = obj.optString("html_url").trim()
            val htmlUrl = if (isAllowedGitHubDownloadUrl(htmlRaw)) {
                htmlRaw
            } else {
                "https://github.com/$repoSlug/releases"
            }

            var apkUrl: String? = null
            var apkName: String? = null
            var apkSize: Long? = null
            val assets = obj.optJSONArray("assets")
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val name = asset.optString("name").trim()
                    val downloadUrl = asset.optString("browser_download_url").trim()
                    val contentType = asset.optString("content_type").trim()
                    val isApk = name.endsWith(".apk", ignoreCase = true) ||
                        contentType.equals("application/vnd.android.package-archive", ignoreCase = true)
                    if (isApk && isAllowedGitHubDownloadUrl(downloadUrl)) {
                        apkUrl = downloadUrl
                        apkName = sanitizeApkFileName(name, tagName)
                        val sz = asset.optLong("size", -1L)
                        apkSize = sz.takeIf { it > 0L }
                        break
                    }
                }
            }

            ReleaseUpdateInfo(
                latestTag = tagName,
                releaseName = releaseName,
                releaseNotes = releaseNotes,
                htmlUrl = htmlUrl,
                apkDownloadUrl = apkUrl,
                apkFileName = apkName,
                apkSizeBytes = apkSize,
            )
        }.getOrNull()
    }

    fun checkLatestRelease(rawSlug: String): ReleaseCheckOutcome {
        val slug = CrashReportManager.cleanRepoSlug(rawSlug)
        if (!CrashReportManager.isValidRepoSlug(slug)) {
            return ReleaseCheckOutcome.MissingRepo
        }
        return runCatching {
            val conn = (URL("https://api.github.com/repos/$slug/releases/latest").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = false
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
                setRequestProperty("User-Agent", "MiRADIO/${BuildConfig.VERSION_NAME} (Android)")
            }
            try {
                when (conn.responseCode) {
                    200 -> {
                        val body = conn.inputStream.bufferedReader().use { it.readText() }
                        val info = parseReleaseJson(body, slug) ?: return ReleaseCheckOutcome.UpToDate
                        if (isNewerVersion(info.latestTag, BuildConfig.VERSION_NAME)) {
                            ReleaseCheckOutcome.Available(info)
                        } else {
                            ReleaseCheckOutcome.UpToDate
                        }
                    }
                    404 -> ReleaseCheckOutcome.UpToDate
                    else -> ReleaseCheckOutcome.Error
                }
            } finally {
                conn.disconnect()
            }
        }.getOrElse { ReleaseCheckOutcome.Error }
    }

    /**
     * Downloads the release .apk into cacheDir/updates/ while validating HTTPS GitHub hosts,
     * redirect targets, path confinement, size bounds, and APK (ZIP) header magic bytes.
     */
    fun downloadApk(
        context: Context,
        info: ReleaseUpdateInfo,
        onProgress: (Int?) -> Unit,
    ): Result<File> {
        val startUrl = info.apkDownloadUrl
            ?: return Result.failure(IllegalStateException("Este Release no contiene un archivo .apk adjunto."))
        if (!isAllowedGitHubDownloadUrl(startUrl)) {
            return Result.failure(IllegalArgumentException("La URL de descarga no pertenece a GitHub HTTPS."))
        }

        return runCatching {
            val updatesDir = File(context.applicationContext.cacheDir, UPDATES_SUBDIR).apply {
                if (exists()) {
                    listFiles()?.forEach { runCatching { it.delete() } }
                } else {
                    mkdirs()
                }
            }
            val safeName = sanitizeApkFileName(info.apkFileName, info.latestTag)
            val targetFile = File(updatesDir, safeName)
            val canonicalDir = updatesDir.canonicalPath + File.separator
            if (!targetFile.canonicalPath.startsWith(canonicalDir)) {
                throw SecurityException("Ruta de archivo inválida para la actualización.")
            }

            var currentUrl = startUrl
            var conn: HttpURLConnection? = null
            var redirects = 0
            while (true) {
                if (!isAllowedGitHubDownloadUrl(currentUrl)) {
                    throw SecurityException("Redirección bloqueada fuera de GitHub HTTPS.")
                }
                val nextConn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    instanceFollowRedirects = false
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = READ_TIMEOUT_MS
                    setRequestProperty("Accept", "application/octet-stream")
                    setRequestProperty("User-Agent", "MiRADIO/${BuildConfig.VERSION_NAME} (Android)")
                }
                val code = nextConn.responseCode
                if (code in listOf(301, 302, 303, 307, 308)) {
                    val loc = nextConn.getHeaderField("Location").orEmpty()
                    nextConn.disconnect()
                    if (loc.isBlank() || ++redirects > MAX_REDIRECTS) {
                        throw IllegalStateException("No se pudo seguir la redirección de GitHub.")
                    }
                    currentUrl = loc
                    continue
                }
                if (code != 200) {
                    nextConn.disconnect()
                    throw IllegalStateException("Error al descargar la actualización (HTTP $code).")
                }
                conn = nextConn
                break
            }

            try {
                val totalBytes = conn.contentLengthLong.takeIf { it > 0L } ?: info.apkSizeBytes ?: -1L
                var downloaded = 0L
                var lastPct = -1
                conn.inputStream.use { input ->
                    FileOutputStream(targetFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            downloaded += read
                            if (downloaded > MAX_APK_BYTES) {
                                throw IllegalStateException("El archivo APK supera el límite máximo permitido.")
                            }
                            output.write(buffer, 0, read)
                            if (totalBytes > 0L) {
                                val pct = ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 100)
                                if (pct != lastPct) {
                                    lastPct = pct
                                    onProgress(pct)
                                }
                            } else if (lastPct == -1) {
                                lastPct = 0
                                onProgress(null)
                            }
                        }
                    }
                }

                // Basic APK/ZIP magic bytes verification (PK\x03\x04)
                val header = ByteArray(4)
                val headerRead = targetFile.inputStream().use { it.read(header) }
                val isZip = headerRead == 4 &&
                    header[0] == 0x50.toByte() &&
                    header[1] == 0x4B.toByte() &&
                    header[2] == 0x03.toByte() &&
                    header[3] == 0x04.toByte()
                if (!isZip) {
                    runCatching { targetFile.delete() }
                    throw IllegalStateException("El archivo descargado no es un APK válido.")
                }

                targetFile
            } finally {
                conn.disconnect()
            }
        }
    }

    fun canInstallPackages(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching { context.packageManager.canRequestPackageInstalls() }.getOrDefault(false)
        } else {
            true
        }
    }

    fun openUnknownSourcesSettings(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                val intent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}"),
                ).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                true
            }.getOrDefault(false)
        } else {
            true
        }
    }

    fun launchApkInstaller(context: Context, apkFile: File): Boolean {
        if (!apkFile.exists() || apkFile.length() <= 0L) return false
        return runCatching {
            val authority = "${context.packageName}.fileprovider"
            val apkUri = FileProvider.getUriForFile(context, authority, apkFile)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}
