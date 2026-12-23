package com.example

import android.app.Application
import androidx.media3.common.util.UnstableApi
import androidx.test.core.app.ApplicationProvider
import com.example.audio.RadioPlaybackService
import com.example.data.model.AppLanguage
import com.example.data.remote.AppMoshi
import com.example.data.repository.FavoriteBackupItem
import com.example.diagnostics.CrashReportManager
import com.example.localization.resolveExtraStrings
import com.squareup.moshi.Types
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LaunchSmokeTest {

    @Test
    fun playbackServiceCreatesAndDestroysWithoutCrash() {
        val controller = Robolectric.buildService(RadioPlaybackService::class.java)
        controller.create()
        Thread.sleep(200)
        controller.destroy()
    }

    @Test
    fun moshiAdaptersAndCrashReportWork() {
        val listType = Types.newParameterizedType(List::class.java, FavoriteBackupItem::class.java)
        val adapter = AppMoshi.instance.adapter<List<FavoriteBackupItem>>(listType)
        val json = adapter.toJson(
            listOf(FavoriteBackupItem(uuid = "u1", presetSlot = 1, name = "SER", streamUrl = "https://example.com"))
        )
        val parsed = adapter.fromJson(json)
        assertTrue(!parsed.isNullOrEmpty())

        val ctx = ApplicationProvider.getApplicationContext<Application>()
        CrashReportManager.clearAll(ctx)
        val report = CrashReportManager.createTestReport(ctx)
        val url = CrashReportManager.buildGitHubIssueUrl("user/repo", report)
        assertTrue(!url.isNullOrBlank())
        CrashReportManager.clearAll(ctx)
    }

    @Test
    fun crashLoopBreakerDetectsAbruptLaunchExit() {
        val ctx = ApplicationProvider.getApplicationContext<Application>()
        CrashReportManager.clearAll(ctx)
        CrashReportManager.install(ctx)

        // First clean launch should NOT trigger recovery
        assertFalse(CrashReportManager.checkAndMarkLaunchStarted(ctx))
        // Second launch while previous never called markLaunchHealthy() MUST trigger recovery
        assertTrue(CrashReportManager.checkAndMarkLaunchStarted(ctx))
        val recoveryReport = CrashReportManager.getOrCreateRecoveryReport(ctx)
        assertTrue(recoveryReport.shortSummary.isNotBlank())

        // Safe mode clears loop flag and enables safe mode
        CrashReportManager.continueInSafeMode(ctx)
        assertTrue(CrashReportManager.isSafeModeActive())
        CrashReportManager.retryNormalLaunch(ctx)
        assertFalse(CrashReportManager.isSafeModeActive())
        CrashReportManager.markLaunchHealthy(ctx)
        assertFalse(CrashReportManager.checkAndMarkLaunchStarted(ctx))

        CrashReportManager.clearAll(ctx)
    }

    @Test
    fun allExtraFormatStringsAreValid() {
        for (lang in AppLanguage.entries) {
            val s = resolveExtraStrings(lang)
            String.format(s.reconnectingFormat, 1, 4)
            String.format(s.stationMemoryActiveFormat, "SER")
            String.format(s.favoritesSubtitleFormat, 5)
            String.format(s.favoritesImportSuccessFormat, 3)
            String.format(s.favoritesSlotLabelFormat, 1)
            String.format(s.carGpsProvinceFormat, "Barcelona", "Cataluña")
            String.format(s.carGpsRepeaterFormat, "Barcelona")
            String.format(s.provinceCountFormat, 52)
            String.format(s.orientationToastFormat, "Auto")
            String.format(s.settingsUpdatesCurrentVersionFormat, "1.0")
            String.format(s.settingsUpdatesAvailableFormat, "v1.1")
        }
    }

    @Test
    fun zoneTrackerValidationAndBarcelonaMapping() {
        val nullIsland = android.location.Location("gps").apply {
            latitude = 0.0
            longitude = 0.0
            time = System.currentTimeMillis()
        }
        assertFalse(com.example.location.ZoneTracker.isValidLocation(nullIsland))

        val now = System.currentTimeMillis()
        val accurateBcn = android.location.Location("gps").apply {
            latitude = 41.3874
            longitude = 2.1686
            accuracy = 15f
            time = now
        }
        assertTrue(com.example.location.ZoneTracker.isValidLocation(accurateBcn))

        val coarseMadrid = android.location.Location("network").apply {
            latitude = 40.4168
            longitude = -3.7038
            accuracy = 15_000f
            time = now + 10_000L
        }
        assertFalse(com.example.location.ZoneTracker.shouldReplaceLocation(accurateBcn, coarseMadrid))

        val province = com.example.data.model.SpanishProvincesDirectory.findNearest(41.3874, 2.1686)
        org.junit.Assert.assertEquals("barcelona", province.id)
        val zone = com.example.data.model.FmRegionalDirectory.findNearestZone(province.latitude, province.longitude)
        org.junit.Assert.assertEquals("barcelona", zone.id)
    }

    @Test
    fun feedbackReportBuilderEncodesGitHubUrlAndAiPrompt() {
        val report = com.example.diagnostics.FeedbackReportBuilder.buildReport(
            category = com.example.diagnostics.FeedbackCategory.BUG,
            userDescription = "No cambia de emisora & se queda en silencio",
            crashReports = emptyList(),
            includeLogcat = false,
        )

        val repoUrl = com.example.diagnostics.FeedbackReportBuilder.buildGitHubUrl("usuario/mi-radio", report)
        assertTrue(repoUrl.startsWith("https://github.com/usuario/mi-radio/issues/new?title="))
        assertTrue(repoUrl.contains("&body="))
        assertFalse(repoUrl.contains(" & "))

        val fallbackUrl = com.example.diagnostics.FeedbackReportBuilder.buildGitHubUrl("", report)
        assertTrue(fallbackUrl.startsWith("https://github.com/issues/new?title="))
        assertTrue(fallbackUrl.contains("&body="))

        val prompt = com.example.diagnostics.FeedbackReportBuilder.formatForAiStudioPrompt(report)
        assertTrue(prompt.contains("Mi RADIO"))
        assertTrue(prompt.contains(report.appVersion))
        assertTrue(prompt.contains("No cambia de emisora"))
        assertTrue(prompt.contains("Logs internos recientes"))
    }

    @Test
    fun gitHubAutoIssueReporterBuildsValidEndpointAndPayload() {
        val validEndpoint = com.example.diagnostics.GitHubAutoIssueReporter.buildIssueEndpointUrl("owner/my-repo")
        org.junit.Assert.assertEquals("https://api.github.com/repos/owner/my-repo/issues", validEndpoint)

        org.junit.Assert.assertNull(
            com.example.diagnostics.GitHubAutoIssueReporter.buildIssueEndpointUrl("javascript:alert(1)")
        )
        org.junit.Assert.assertNull(
            com.example.diagnostics.GitHubAutoIssueReporter.buildIssueEndpointUrl("owner/repo/extra")
        )

        val ctx = ApplicationProvider.getApplicationContext<Application>()
        val report = CrashReportManager.createTestReport(ctx)
        val payloadJson = com.example.diagnostics.GitHubAutoIssueReporter.buildIssuePayloadJson(report)
        val parsed = org.json.JSONObject(payloadJson)
        assertTrue(parsed.getString("title").contains("[auto-fix]"))
        assertTrue(parsed.getString("body").contains(report.exceptionClass))
        org.junit.Assert.assertEquals("auto-fix", parsed.getJSONArray("labels").getString(0))
        CrashReportManager.clearAll(ctx)
    }

    @Test
    fun appUpdateManagerParsesReleaseAndValidatesUrls() {
        assertTrue(com.example.update.AppUpdateManager.isNewerVersion("v1.1.0", "1.0"))
        assertTrue(com.example.update.AppUpdateManager.isNewerVersion("2.0", "1.9.9"))
        assertFalse(com.example.update.AppUpdateManager.isNewerVersion("v1.0", "1.0"))
        assertFalse(com.example.update.AppUpdateManager.isNewerVersion("0.9.5", "1.0"))

        assertTrue(
            com.example.update.AppUpdateManager.isAllowedGitHubDownloadUrl(
                "https://github.com/owner/repo/releases/download/v1.1/app.apk"
            )
        )
        assertTrue(
            com.example.update.AppUpdateManager.isAllowedGitHubDownloadUrl(
                "https://objects.githubusercontent.com/github-production-release-asset/12345"
            )
        )
        assertFalse(com.example.update.AppUpdateManager.isAllowedGitHubDownloadUrl("http://github.com/owner/repo/app.apk"))
        assertFalse(com.example.update.AppUpdateManager.isAllowedGitHubDownloadUrl("https://evil.example.com/app.apk"))

        val json = """
            {
              "tag_name": "v1.2.0",
              "name": "Mi RADIO 1.2",
              "body": "Mejoras de GPS y estabilidad",
              "html_url": "https://github.com/owner/repo/releases/tag/v1.2.0",
              "assets": [
                {
                  "name": "../../MiRADIO-1.2.apk",
                  "content_type": "application/vnd.android.package-archive",
                  "size": 12345678,
                  "browser_download_url": "https://github.com/owner/repo/releases/download/v1.2.0/MiRADIO-1.2.apk"
                }
              ]
            }
        """.trimIndent()

        val parsed = com.example.update.AppUpdateManager.parseReleaseJson(json, "owner/repo")
        org.junit.Assert.assertNotNull(parsed)
        org.junit.Assert.assertEquals("v1.2.0", parsed!!.latestTag)
        org.junit.Assert.assertEquals("MiRADIO-1.2.apk", parsed.apkFileName)
        assertFalse(parsed.apkFileName!!.contains(".."))
        org.junit.Assert.assertEquals(
            "https://github.com/owner/repo/releases/download/v1.2.0/MiRADIO-1.2.apk",
            parsed.apkDownloadUrl,
        )
    }
}
