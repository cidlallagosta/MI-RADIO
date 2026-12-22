package com.example.diagnostics

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Process
import com.example.BuildConfig
import java.io.BufferedReader
import java.io.InputStreamReader
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

enum class FeedbackCategory(val label: String, val tag: String) {
    BUG("Fallo", "[Fallo]"),
    IMPROVEMENT("Mejora", "[Mejora]"),
}

data class UserFeedbackReport(
    val category: FeedbackCategory,
    val userDescription: String,
    val timestampMs: Long,
    val appVersion: String,
    val versionCode: Int,
    val deviceBrand: String,
    val deviceModel: String,
    val androidVersion: String,
    val apiLevel: Int,
    val supportedAbis: String,
    val recentCrashSummaries: List<String>,
    val internalLogs: String,
) {
    val formattedDate: String
        get() = SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.getDefault())
            .format(Date(timestampMs))

    val logLineCount: Int
        get() = internalLogs.lineSequence().count { it.isNotBlank() }
}

/**
 * Purely local, zero-server diagnostic report builder for user-submitted bugs and improvements.
 * Collects device/app info, recent CrashReportManager entries, and own-process logcat warnings/errors.
 */
object FeedbackReportBuilder {

    private const val MAX_DESCRIPTION_CHARS = 1_000
    private const val MAX_LOG_LINES = 60
    private const val MAX_LOG_CHARS = 3_200
    private const val MAX_GITHUB_BODY_CHARS = 4_200

    private val internalEvents = ArrayDeque<String>()
    private val eventsLock = Any()
    private const val MAX_INTERNAL_EVENTS = 40

    /** Optional hook for recording noteworthy runtime warnings/errors in-memory. */
    fun logEvent(tag: String, message: String) {
        val time = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
        val line = "$time [$tag] ${message.trim().take(240)}"
        synchronized(eventsLock) {
            if (internalEvents.size >= MAX_INTERNAL_EVENTS) {
                internalEvents.removeFirst()
            }
            internalEvents.addLast(line)
        }
    }

    fun buildReport(
        category: FeedbackCategory,
        userDescription: String,
        crashReports: List<CrashReport> = CrashReportManager.reports.value,
        includeLogcat: Boolean = true,
    ): UserFeedbackReport {
        val cleanDesc = userDescription.trim().take(MAX_DESCRIPTION_CHARS)
        val recentCrashes = crashReports
            .filterNot { it.isTest }
            .take(3)
            .map { r ->
                val stackExcerpt = r.stackTrace.lineSequence().take(6).joinToString("\n")
                "[${r.formattedDate}] ${r.shortSummary}\n$stackExcerpt"
            }

        val memoryEvents = synchronized(eventsLock) { internalEvents.toList() }
        val logcatLines = if (includeLogcat) readOwnProcessErrorLogs() else emptyList()

        val combinedLogs = buildString {
            if (memoryEvents.isNotEmpty()) {
                appendLine("--- Eventos recientes de la app ---")
                memoryEvents.takeLast(20).forEach { appendLine(it) }
            }
            if (logcatLines.isNotEmpty()) {
                if (isNotEmpty()) appendLine()
                appendLine("--- Errores / advertencias del proceso (logcat) ---")
                logcatLines.takeLast(MAX_LOG_LINES).forEach { appendLine(it) }
            }
            if (isEmpty()) {
                append("Sin errores internos recientes registrados.")
            }
        }.take(MAX_LOG_CHARS)

        val abis = Build.SUPPORTED_ABIS.joinToString(", ").ifBlank { "desconocido" }
        return UserFeedbackReport(
            category = category,
            userDescription = cleanDesc,
            timestampMs = System.currentTimeMillis(),
            appVersion = BuildConfig.VERSION_NAME,
            versionCode = BuildConfig.VERSION_CODE,
            deviceBrand = Build.BRAND.orEmpty().replaceFirstChar { it.uppercase() },
            deviceModel = Build.MODEL.orEmpty(),
            androidVersion = Build.VERSION.RELEASE ?: "?",
            apiLevel = Build.VERSION.SDK_INT,
            supportedAbis = abis,
            recentCrashSummaries = recentCrashes,
            internalLogs = combinedLogs,
        )
    }

    /**
     * Reads only warnings/errors emitted by this app's own PID (requires no extra permissions).
     */
    private fun readOwnProcessErrorLogs(): List<String> {
        return runCatching {
            val pid = Process.myPid()
            val process = ProcessBuilder(
                "logcat",
                "-d",
                "-v",
                "time",
                "--pid=$pid",
                "-t",
                "120",
                "*:W",
            ).redirectErrorStream(true).start()

            val lines = mutableListOf<String>()
            BufferedReader(InputStreamReader(process.inputStream)).use { reader ->
                var line = reader.readLine()
                while (line != null && lines.size < MAX_LOG_LINES) {
                    if (line.isNotBlank() && !line.startsWith("--------- beginning")) {
                        lines.add(line.take(260))
                    }
                    line = reader.readLine()
                }
            }
            process.waitFor(1_500L, TimeUnit.MILLISECONDS)
            process.destroy()
            lines
        }.getOrDefault(emptyList())
    }

    fun formatForGitHubBody(report: UserFeedbackReport): String {
        val raw = buildString {
            appendLine("## ${report.category.label} reportado desde Mi RADIO")
            appendLine()
            appendLine("### Descripción del usuario")
            appendLine(report.userDescription)
            appendLine()
            appendLine("### Datos técnicos automáticos")
            appendLine("- **Fecha:** ${report.formattedDate}")
            appendLine("- **Versión app:** ${report.appVersion} (code ${report.versionCode})")
            appendLine("- **Dispositivo:** ${report.deviceBrand} ${report.deviceModel}")
            appendLine("- **Android:** ${report.androidVersion} (API ${report.apiLevel})")
            appendLine("- **ABI:** ${report.supportedAbis}")
            if (report.recentCrashSummaries.isNotEmpty()) {
                appendLine()
                appendLine("### Últimos cierres inesperados")
                appendLine("```text")
                report.recentCrashSummaries.forEach { appendLine(it) }
                appendLine("```")
            }
            appendLine()
            appendLine("### Logs internos recientes")
            appendLine("```text")
            appendLine(report.internalLogs)
            appendLine("```")
        }
        return if (raw.length > MAX_GITHUB_BODY_CHARS) {
            raw.take(MAX_GITHUB_BODY_CHARS) + "\n... (informe recortado)"
        } else {
            raw
        }
    }

    fun formatForAiStudioPrompt(report: UserFeedbackReport): String {
        val taskInstruction = if (report.category == FeedbackCategory.BUG) {
            "Analiza el siguiente fallo en la app Android 'Mi RADIO' (Kotlin + Jetpack Compose + Media3 + Room), identifica la causa raíz y propón/aplica la corrección exacta:"
        } else {
            "Analiza la siguiente propuesta de mejora para la app Android 'Mi RADIO' (Kotlin + Jetpack Compose + Media3 + Room) y diseña/aplica su implementación:"
        }
        return buildString {
            appendLine(taskInstruction)
            appendLine()
            appendLine("## Tipo: ${report.category.label}")
            appendLine(report.userDescription)
            appendLine()
            appendLine("## Entorno técnico")
            appendLine("- App: Mi RADIO v${report.appVersion} (versionCode ${report.versionCode})")
            appendLine("- Dispositivo: ${report.deviceBrand} ${report.deviceModel}")
            appendLine("- Android: ${report.androidVersion} (API ${report.apiLevel})")
            appendLine("- ABI: ${report.supportedAbis}")
            appendLine("- Fecha del informe: ${report.formattedDate}")
            if (report.recentCrashSummaries.isNotEmpty()) {
                appendLine()
                appendLine("## Últimos fallos registrados")
                appendLine("```text")
                report.recentCrashSummaries.forEach { appendLine(it) }
                appendLine("```")
            }
            appendLine()
            appendLine("## Logs internos recientes")
            appendLine("```text")
            appendLine(report.internalLogs)
            appendLine("```")
        }
    }

    /**
     * Builds a safe https://github.com URL with URL-encoded ?title= and ?body= parameters.
     * Targets the configured repository's /issues/new page when a valid owner/repo slug exists,
     * otherwise opens https://github.com/issues/new with the same encoded parameters.
     */
    fun buildGitHubUrl(rawSlug: String, report: UserFeedbackReport): String {
        val slug = CrashReportManager.cleanRepoSlug(rawSlug)
        val baseUrl = if (CrashReportManager.isValidRepoSlug(slug)) {
            "https://github.com/$slug/issues/new"
        } else {
            "https://github.com/issues/new"
        }
        val shortDesc = report.userDescription
            .replace(Regex("\\s+"), " ")
            .take(70)
        val title = "${report.category.tag} v${report.appVersion} - $shortDesc".take(120)
        val body = formatForGitHubBody(report)
        val encodedTitle = Uri.encode(title)
        val encodedBody = Uri.encode(body)
        return "$baseUrl?title=$encodedTitle&body=$encodedBody"
    }

    fun openInGitHub(context: Context, rawSlug: String, report: UserFeedbackReport): Boolean {
        val url = buildGitHubUrl(rawSlug, report)
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun copyForAiStudio(context: Context, report: UserFeedbackReport) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        clipboard.setPrimaryClip(
            ClipData.newPlainText(
                "Mi RADIO - Informe para AI Studio",
                formatForAiStudioPrompt(report),
            ),
        )
    }
}
