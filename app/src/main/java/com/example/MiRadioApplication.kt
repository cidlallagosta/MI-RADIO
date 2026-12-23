package com.example

import android.app.Application
import com.example.diagnostics.CrashReportManager
import com.example.diagnostics.GitHubAutoIssueReporter

/**
 * Installs crash capture before any Activity, ViewModel, or Service starts so even
 * cold-launch failures are saved locally for the next startup and queued for auto-fix reporting.
 */
class MiRadioApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        CrashReportManager.install(this)
        GitHubAutoIssueReporter.flushPendingAsync(this)
    }
}
