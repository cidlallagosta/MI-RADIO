package com.example.diagnostics

import android.content.Context
import com.example.BuildConfig
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.atomic.AtomicBoolean

data class AutoIssueStatus(
    val isConfigured: Boolean = false,
    val pendingCount: Int = 0,
    val lastResultMessage: String = "",
)

/**
 * Global error catcher (Android equivalents of window.onerror + unhandledrejection)
 * that queues uncaught thread and coroutine errors and POSTs them as GitHub Issues
 * labeled `auto-fix` using credentials injected via BuildConfig (.env / Secrets).
 */
object GitHubAutoIssueReporter {

    private const val PREFS_NAME = "mi_radio_auto_issue_queue"
    private const val KEY_PENDING_IDS = "pending_issue_ids"
    private const val KEY_SENT_IDS = "sent_issue_ids"
    private const val DEFAULT_TOKEN_PLACEHOLDER = "GITHUB_AUTO_FIX_TOKEN_DEFAULT_VALUE"
    private const val DEFAULT_REPO_PLACEHOLDER = "GITHUB_REPO_SLUG_DEFAULT_VALUE"
    private const val AUTO_FIX_LABEL = "auto-fix"
    private const val MAX_BODY_CHARS = 12_000
    private const val MAX_QUEUE_SIZE = 20
    private const val MAX_SENT_HISTORY = 100
    private const val CONNECT_TIMEOUT_MS = 4_000
    private const val READ_TIMEOUT_MS = 5_000

    private val lock = Any()
    private val isFlushing = AtomicBoolean(false)
    private val reporterScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var appContext: Context? = null

    private val _status = MutableStateFlow(AutoIssueStatus())
    val status: StateFlow<AutoIssueStatus> = _status.asStateFlow()

    /**
     * Global handler for uncaught coroutine exceptions (Android equivalent of `unhandledrejection`).
     */
    val coroutineExceptionHandler: CoroutineExceptionHandler = CoroutineExceptionHandler { _, throwable ->
        val ctx = appContext ?: return@CoroutineExceptionHandler
        runCatching {
            CrashReportManager.recordUnhandledAsyncError(
                context = ctx,
                threadName = Thread.currentThread().name,
                throwable = throwable,
            )
        }
    }

    fun install(context: Context) {
        val ctx = context.applicationContext
        appContext = ctx
        refreshStatus(ctx)
    }

    fun resolveToken(): String? {
        val raw = runCatching { BuildConfig.GITHUB_AUTO_FIX_TOKEN }.getOrDefault("").trim()
        if (raw.isBlank() || raw == DEFAULT_TOKEN_PLACEHOLDER) return null
        return raw
    }

    fun resolveRepoSlug(context: Context): String? {
        val cached = CrashReportManager.getCachedRepoSlug(context)
        if (CrashReportManager.isValidRepoSlug(cached)) {
            return CrashReportManager.cleanRepoSlug(cached)
        }
        val envSlug = runCatching { BuildConfig.GITHUB_REPO_SLUG }.getOrDefault("").trim()
        if (envSlug.isNotBlank() && envSlug != DEFAULT_REPO_PLACEHOLDER && CrashReportManager.isValidRepoSlug(envSlug)) {
            return CrashReportManager.cleanRepoSlug(envSlug)
        }
        return null
    }

    fun isConfigured(context: Context): Boolean {
        return resolveToken() != null && resolveRepoSlug(context) != null
    }

    fun buildIssueEndpointUrl(repoSlug: String): String? {
        val clean = CrashReportManager.cleanRepoSlug(repoSlug)
        if (!CrashReportManager.isValidRepoSlug(clean)) return null
        return "https://api.github.com/repos/$clean/issues"
    }

    internal fun buildIssuePayloadJson(report: CrashReport): String {
        val shortEx = report.exceptionClass.substringAfterLast('.')
        val title = "[auto-fix] v${report.appVersion} - $shortEx: ${report.message.ifBlank { "Error inesperado" }}"
            .replace(Regex("\\s+"), " ")
            .take(180)
        val body = CrashReportManager.formatForSharing(report, maxStackChars = MAX_BODY_CHARS)
        return JSONObject().apply {
            put("title", title)
            put("body", body)
            put("labels", JSONArray().put(AUTO_FIX_LABEL))
        }.toString()
    }

    /**
     * Persists the report ID synchronously in the upload queue so even if the process dies
     * immediately after an uncaught crash, the Issue is created on the next launch.
     */
    fun enqueueSynchronously(context: Context, report: CrashReport) {
        if (report.isTest) return
        val ctx = context.applicationContext
        synchronized(lock) {
            val prefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val sent = readIdList(prefs.getString(KEY_SENT_IDS, null))
            if (report.id in sent) return
            val pending = readIdList(prefs.getString(KEY_PENDING_IDS, null)).toMutableList()
            if (report.id !in pending) {
                pending.add(0, report.id)
                val trimmed = pending.take(MAX_QUEUE_SIZE)
                prefs.edit().putString(KEY_PENDING_IDS, JSONArray(trimmed).toString()).commit()
            }
        }
        refreshStatus(ctx)
    }

    /** Best-effort quick background attempt right after capturing an uncaught error. */
    fun attemptSendInBackground(context: Context, report: CrashReport) {
        if (report.isTest) return
        val ctx = context.applicationContext
        if (!isConfigured(ctx)) return
        Thread {
            runCatching {
                val success = postIssue(ctx, report, connectTimeoutMs = 2_500, readTimeoutMs = 2_500)
                if (success) {
                    markSent(ctx, report.id)
                }
            }
        }.apply {
            name = "github-auto-issue-sender"
            isDaemon = true
            start()
        }
    }

    /** Flushes any queued crash/coroutine reports asynchronously on startup or reconnect. */
    fun flushPendingAsync(context: Context) {
        val ctx = context.applicationContext
        if (!isConfigured(ctx)) {
            refreshStatus(ctx)
            return
        }
        if (!CrashReportManager.captureEnabled.value) return
        if (!isFlushing.compareAndSet(false, true)) return

        reporterScope.launch {
            try {
                val pendingIds = synchronized(lock) {
                    val prefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    readIdList(prefs.getString(KEY_PENDING_IDS, null))
                }
                if (pendingIds.isEmpty()) return@launch

                val reportsById = CrashReportManager.reports.value.associateBy { it.id }
                for (id in pendingIds) {
                    val report = reportsById[id]
                    if (report == null || report.isTest) {
                        removePending(ctx, id)
                        continue
                    }
                    val ok = postIssue(ctx, report)
                    if (ok) {
                        markSent(ctx, id)
                    } else {
                        // Stop on first failure (e.g., offline or rate-limited) to retry next launch
                        break
                    }
                }
            } finally {
                isFlushing.set(false)
                refreshStatus(ctx)
            }
        }
    }

    fun refreshStatus(context: Context) {
        val ctx = context.applicationContext
        val pendingCount = synchronized(lock) {
            val prefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            readIdList(prefs.getString(KEY_PENDING_IDS, null)).size
        }
        val configured = isConfigured(ctx)
        _status.value = _status.value.copy(
            isConfigured = configured,
            pendingCount = pendingCount,
        )
    }

    private fun postIssue(
        context: Context,
        report: CrashReport,
        connectTimeoutMs: Int = CONNECT_TIMEOUT_MS,
        readTimeoutMs: Int = READ_TIMEOUT_MS,
    ): Boolean {
        val token = resolveToken() ?: return false
        val slug = resolveRepoSlug(context) ?: return false
        val endpoint = buildIssueEndpointUrl(slug) ?: return false
        val payload = buildIssuePayloadJson(report).toByteArray(Charsets.UTF_8)

        return runCatching {
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                instanceFollowRedirects = false
                doOutput = true
                connectTimeout = connectTimeoutMs
                readTimeout = readTimeoutMs
                setRequestProperty("Authorization", "Bearer $token")
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("User-Agent", "MiRADIO/${BuildConfig.VERSION_NAME} (Android)")
            }
            try {
                conn.outputStream.use { it.write(payload) }
                val code = conn.responseCode
                val ok = code in 200..299
                if (ok) {
                    _status.value = _status.value.copy(
                        lastResultMessage = "Issue auto-fix creado en GitHub",
                    )
                }
                ok
            } finally {
                conn.disconnect()
            }
        }.getOrDefault(false)
    }

    private fun markSent(context: Context, reportId: String) {
        synchronized(lock) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val pending = readIdList(prefs.getString(KEY_PENDING_IDS, null)).filterNot { it == reportId }
            val sent = (listOf(reportId) + readIdList(prefs.getString(KEY_SENT_IDS, null)))
                .distinct()
                .take(MAX_SENT_HISTORY)
            prefs.edit()
                .putString(KEY_PENDING_IDS, JSONArray(pending).toString())
                .putString(KEY_SENT_IDS, JSONArray(sent).toString())
                .commit()
        }
        refreshStatus(context)
    }

    private fun removePending(context: Context, reportId: String) {
        synchronized(lock) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val pending = readIdList(prefs.getString(KEY_PENDING_IDS, null)).filterNot { it == reportId }
            prefs.edit().putString(KEY_PENDING_IDS, JSONArray(pending).toString()).commit()
        }
    }

    private fun readIdList(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val v = arr.optString(i)
                    if (v.isNotBlank()) add(v)
                }
            }
        }.getOrDefault(emptyList())
    }
}
