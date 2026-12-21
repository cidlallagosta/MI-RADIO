package com.example.diagnostics

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import com.example.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class CrashReport(
    val id: String,
    val timestampMs: Long,
    val appVersion: String,
    val versionCode: Int,
    val androidVersion: String,
    val apiLevel: Int,
    val deviceBrand: String,
    val deviceModel: String,
    val supportedAbis: String,
    val threadName: String,
    val exceptionClass: String,
    val message: String,
    val stackTrace: String,
    val isTest: Boolean = false,
) {
    val formattedDate: String
        get() = SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.getDefault())
            .format(Date(timestampMs))

    val shortSummary: String
        get() = "${exceptionClass.substringAfterLast('.')}: ${message.ifBlank { "Sin detalle" }}"
}

/**
 * Lightweight, dependency-free crash & diagnostic recorder.
 * Uses SharedPreferences + JSON file directly so fatal exceptions are persisted
 * synchronously before the process exits, even on cold launch.
 */
object CrashReportManager {

    private const val PREFS_NAME = "mi_radio_crash_meta"
    private const val KEY_CAPTURE_ENABLED = "capture_enabled"
    private const val KEY_PENDING_CRASH_ID = "pending_crash_id"
    private const val FILE_NAME = "crash_reports.json"
    private const val MAX_REPORTS = 20
    private const val MAX_STACKTRACE_CHARS = 12_000
    private const val MAX_GITHUB_BODY_CHARS = 4_200

    private val lock = Any()
    private val repoSlugRegex = Regex("^[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+$")

    @Volatile
    private var installed = false

    @Volatile
    private var appContext: Context? = null

    private var previousHandler: Thread.UncaughtExceptionHandler? = null

    private val _reports = MutableStateFlow<List<CrashReport>>(emptyList())
    val reports: StateFlow<List<CrashReport>> = _reports.asStateFlow()

    private val _pendingCrash = MutableStateFlow<CrashReport?>(null)
    val pendingCrash: StateFlow<CrashReport?> = _pendingCrash.asStateFlow()

    private val _captureEnabled = MutableStateFlow(true)
    val captureEnabled: StateFlow<Boolean> = _captureEnabled.asStateFlow()

    fun install(context: Context) {
        val ctx = context.applicationContext
        appContext = ctx
        synchronized(lock) {
            val prefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val enabled = prefs.getBoolean(KEY_CAPTURE_ENABLED, true)
            _captureEnabled.value = enabled

            val loaded = loadReportsLocked(ctx)
            _reports.value = loaded

            val pendingId = prefs.getString(KEY_PENDING_CRASH_ID, null)
            _pendingCrash.value = if (!pendingId.isNullOrBlank()) {
                loaded.firstOrNull { it.id == pendingId }
            } else {
                null
            }

            if (installed) return
            installed = true
            previousHandler = Thread.getDefaultUncaughtExceptionHandler()
            Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
                runCatching {
                    val isEnabled = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                        .getBoolean(KEY_CAPTURE_ENABLED, true)
                    if (isEnabled) {
                        val report = buildReport(
                            threadName = thread.name,
                            throwable = throwable,
                            isTest = false,
                        )
                        persistCrashSynchronously(ctx, report, markPending = true)
                    }
                }
                previousHandler?.uncaughtException(thread, throwable)
            }
        }
    }

    fun setCaptureEnabled(context: Context, enabled: Boolean) {
        val ctx = context.applicationContext
        appContext = ctx
        synchronized(lock) {
            ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_CAPTURE_ENABLED, enabled)
                .apply()
            _captureEnabled.value = enabled
        }
    }

    fun createTestReport(context: Context): CrashReport {
        val ctx = context.applicationContext
        appContext = ctx
        val sampleException = IllegalStateException(
            "Informe de prueba generado manualmente desde Ajustes (no es un fallo real)."
        )
        val report = buildReport(
            threadName = Thread.currentThread().name,
            throwable = sampleException,
            isTest = true,
        )
        synchronized(lock) {
            val updated = (listOf(report) + loadReportsLocked(ctx)).take(MAX_REPORTS)
            saveReportsLocked(ctx, updated)
            _reports.value = updated
        }
        return report
    }

    fun dismissPendingCrash(context: Context) {
        val ctx = context.applicationContext
        synchronized(lock) {
            ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .remove(KEY_PENDING_CRASH_ID)
                .apply()
            _pendingCrash.value = null
        }
    }

    fun deleteReport(context: Context, id: String) {
        val ctx = context.applicationContext
        synchronized(lock) {
            val updated = loadReportsLocked(ctx).filterNot { it.id == id }
            saveReportsLocked(ctx, updated)
            _reports.value = updated
            if (_pendingCrash.value?.id == id) {
                ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .remove(KEY_PENDING_CRASH_ID)
                    .apply()
                _pendingCrash.value = null
            }
        }
    }

    fun clearAll(context: Context) {
        val ctx = context.applicationContext
        synchronized(lock) {
            runCatching { reportFile(ctx).delete() }
            ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .remove(KEY_PENDING_CRASH_ID)
                .apply()
            _reports.value = emptyList()
            _pendingCrash.value = null
        }
    }

    fun formatForSharing(report: CrashReport, maxStackChars: Int = MAX_STACKTRACE_CHARS): String {
        val header = if (report.isTest) {
            "### Informe de prueba - Mi RADIO"
        } else {
            "### Informe de fallo - Mi RADIO"
        }
        val trimmedStack = if (report.stackTrace.length > maxStackChars) {
            report.stackTrace.take(maxStackChars) + "\n... (traza recortada)"
        } else {
            report.stackTrace
        }
        return buildString {
            appendLine(header)
            appendLine("- **Fecha:** ${report.formattedDate}")
            appendLine("- **Versión app:** ${report.appVersion} (code ${report.versionCode})")
            appendLine("- **Dispositivo:** ${report.deviceBrand} ${report.deviceModel}")
            appendLine("- **Android:** ${report.androidVersion} (API ${report.apiLevel})")
            appendLine("- **ABI:** ${report.supportedAbis}")
            appendLine("- **Hilo:** ${report.threadName}")
            appendLine("- **Error:** `${report.exceptionClass}`")
            if (report.message.isNotBlank()) {
                appendLine("- **Mensaje:** ${report.message}")
            }
            appendLine()
            appendLine("```text")
            appendLine(trimmedStack)
            appendLine("```")
        }
    }

    fun cleanRepoSlug(rawSlug: String): String {
        return rawSlug.trim()
            .removePrefix("https://github.com/")
            .removePrefix("http://github.com/")
            .trim('/')
    }

    fun isValidRepoSlug(rawSlug: String): Boolean {
        return repoSlugRegex.matches(cleanRepoSlug(rawSlug))
    }

    fun buildGitHubIssueUrl(rawSlug: String, report: CrashReport): String? {
        val slug = cleanRepoSlug(rawSlug)
        if (!repoSlugRegex.matches(slug)) return null
        val prefix = if (report.isTest) "[Prueba]" else "[Fallo]"
        val shortEx = report.exceptionClass.substringAfterLast('.')
        val title = "$prefix v${report.appVersion} - $shortEx (${report.deviceModel})".take(120)
        val body = formatForSharing(report, maxStackChars = MAX_GITHUB_BODY_CHARS)
        val encodedTitle = Uri.encode(title)
        val encodedBody = Uri.encode(body)
        return "https://github.com/$slug/issues/new?title=$encodedTitle&body=$encodedBody"
    }

    fun copyToClipboard(context: Context, report: CrashReport) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        val label = if (report.isTest) "Mi RADIO - Informe de prueba" else "Mi RADIO - Informe de fallo"
        clipboard.setPrimaryClip(ClipData.newPlainText(label, formatForSharing(report)))
    }

    fun shareReport(context: Context, report: CrashReport): Boolean {
        return runCatching {
            val subject = if (report.isTest) {
                "Mi RADIO - Informe de prueba v${report.appVersion}"
            } else {
                "Mi RADIO - Fallo v${report.appVersion} (${report.exceptionClass.substringAfterLast('.')})"
            }
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_TEXT, formatForSharing(report))
            }
            val chooser = Intent.createChooser(intent, "Enviar informe de fallo").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }

    fun openGitHubIssue(context: Context, rawSlug: String, report: CrashReport): Boolean {
        val url = buildGitHubIssueUrl(rawSlug, report) ?: return false
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    private fun buildReport(
        threadName: String,
        throwable: Throwable,
        isTest: Boolean,
    ): CrashReport {
        val sw = StringWriter()
        throwable.printStackTrace(PrintWriter(sw))
        val stack = sw.toString().take(MAX_STACKTRACE_CHARS)
        val abis = Build.SUPPORTED_ABIS.joinToString(", ").ifBlank { "desconocido" }
        return CrashReport(
            id = UUID.randomUUID().toString(),
            timestampMs = System.currentTimeMillis(),
            appVersion = BuildConfig.VERSION_NAME,
            versionCode = BuildConfig.VERSION_CODE,
            androidVersion = Build.VERSION.RELEASE ?: "?",
            apiLevel = Build.VERSION.SDK_INT,
            deviceBrand = Build.BRAND.orEmpty().replaceFirstChar { it.uppercase() },
            deviceModel = Build.MODEL.orEmpty(),
            supportedAbis = abis,
            threadName = threadName,
            exceptionClass = throwable::class.java.name,
            message = throwable.message.orEmpty().take(500),
            stackTrace = stack,
            isTest = isTest,
        )
    }

    private fun persistCrashSynchronously(ctx: Context, report: CrashReport, markPending: Boolean) {
        synchronized(lock) {
            val existing = loadReportsLocked(ctx)
            val updated = (listOf(report) + existing).take(MAX_REPORTS)
            saveReportsLocked(ctx, updated)
            if (markPending) {
                // Use commit() so the pending flag is flushed before the crashing process dies
                ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putString(KEY_PENDING_CRASH_ID, report.id)
                    .commit()
            }
        }
    }

    private fun reportFile(ctx: Context): File = File(ctx.filesDir, FILE_NAME)

    private fun loadReportsLocked(ctx: Context): List<CrashReport> {
        return runCatching {
            val file = reportFile(ctx)
            if (!file.exists()) return emptyList()
            val raw = file.readText()
            if (raw.isBlank()) return emptyList()
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    add(
                        CrashReport(
                            id = obj.optString("id", UUID.randomUUID().toString()),
                            timestampMs = obj.optLong("timestampMs", 0L),
                            appVersion = obj.optString("appVersion", "?"),
                            versionCode = obj.optInt("versionCode", 0),
                            androidVersion = obj.optString("androidVersion", "?"),
                            apiLevel = obj.optInt("apiLevel", 0),
                            deviceBrand = obj.optString("deviceBrand", ""),
                            deviceModel = obj.optString("deviceModel", ""),
                            supportedAbis = obj.optString("supportedAbis", ""),
                            threadName = obj.optString("threadName", ""),
                            exceptionClass = obj.optString("exceptionClass", "Throwable"),
                            message = obj.optString("message", ""),
                            stackTrace = obj.optString("stackTrace", ""),
                            isTest = obj.optBoolean("isTest", false),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun saveReportsLocked(ctx: Context, reports: List<CrashReport>) {
        runCatching {
            val arr = JSONArray()
            reports.forEach { r ->
                arr.put(
                    JSONObject().apply {
                        put("id", r.id)
                        put("timestampMs", r.timestampMs)
                        put("appVersion", r.appVersion)
                        put("versionCode", r.versionCode)
                        put("androidVersion", r.androidVersion)
                        put("apiLevel", r.apiLevel)
                        put("deviceBrand", r.deviceBrand)
                        put("deviceModel", r.deviceModel)
                        put("supportedAbis", r.supportedAbis)
                        put("threadName", r.threadName)
                        put("exceptionClass", r.exceptionClass)
                        put("message", r.message)
                        put("stackTrace", r.stackTrace)
                        put("isTest", r.isTest)
                    },
                )
            }
            reportFile(ctx).writeText(arr.toString())
        }
    }
}
