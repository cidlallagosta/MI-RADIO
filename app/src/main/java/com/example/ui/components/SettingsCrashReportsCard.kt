package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Feedback
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.diagnostics.CrashReport
import com.example.diagnostics.CrashReportManager
import com.example.diagnostics.GitHubAutoIssueReporter

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsCrashReportsCard(
    repoSlug: String,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val reports by CrashReportManager.reports.collectAsStateWithLifecycle()
    val captureEnabled by CrashReportManager.captureEnabled.collectAsStateWithLifecycle()
    val autoIssueStatus by GitHubAutoIssueReporter.status.collectAsStateWithLifecycle()
    var showReportsDialog by remember { mutableStateOf(false) }
    var showFeedbackDialog by remember { mutableStateOf(false) }

    val hasValidRepo = CrashReportManager.isValidRepoSlug(repoSlug) ||
        GitHubAutoIssueReporter.resolveRepoSlug(context) != null

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.BugReport,
                    contentDescription = null,
                    tint = if (reports.any { !it.isTest }) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.tertiary
                    },
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Recopilación de fallos",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = when {
                            reports.isEmpty() -> "Sin fallos registrados en el dispositivo"
                            reports.size == 1 -> "1 informe guardado localmente"
                            else -> "${reports.size} informes guardados localmente"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (reports.any { !it.isTest }) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Guardar fallos automáticamente",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Registra el error al cerrarse la app para enviarlo después. Nunca se envía nada sin tu permiso.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = captureEnabled,
                    onCheckedChange = { CrashReportManager.setCaptureEnabled(context, it) },
                    modifier = Modifier.testTag("settings_switch_crash_capture"),
                )
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth(),
            ) {
                val statusMessage = when {
                    autoIssueStatus.isConfigured && autoIssueStatus.pendingCount > 0 ->
                        "Auto-fix activo • ${autoIssueStatus.pendingCount} error(es) pendiente(s) de enviar a GitHub."
                    autoIssueStatus.isConfigured ->
                        "Auto-fix activo: los errores no controlados crean un Issue en GitHub con la etiqueta auto-fix."
                    !hasValidRepo ->
                        "Para crear Issues automáticos (auto-fix), configura GITHUB_AUTO_FIX_TOKEN en Secrets y usuario/repositorio en Actualizaciones."
                    else ->
                        "Para activar el envío automático (auto-fix), añade GITHUB_AUTO_FIX_TOKEN en el panel Secrets de AI Studio."
                }
                Text(
                    text = statusMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (autoIssueStatus.isConfigured) {
                        MaterialTheme.colorScheme.tertiary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.padding(12.dp),
                )
            }

            Button(
                onClick = { showFeedbackDialog = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("settings_report_feedback_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Feedback,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Reportar fallo o mejora")
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = { showReportsDialog = true },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("settings_view_crash_reports_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.BugReport,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        if (reports.isEmpty()) "Ver informes" else "Ver informes (${reports.size})"
                    )
                }

                OutlinedButton(
                    onClick = {
                        CrashReportManager.createTestReport(context)
                        onShowMessage("Informe de prueba guardado")
                        showReportsDialog = true
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("settings_test_crash_report_button"),
                ) {
                    Text("Generar prueba")
                }

                val latest = reports.firstOrNull()
                if (latest != null) {
                    OutlinedButton(
                        onClick = {
                            CrashReportManager.copyToClipboard(context, latest)
                            onShowMessage("Último informe copiado. Ya puedes pegarlo aquí.")
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("settings_copy_latest_crash_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Copiar último")
                    }
                }
            }
        }
    }

    if (showReportsDialog) {
        CrashReportsDialog(
            reports = reports,
            repoSlug = repoSlug,
            onCopy = { report ->
                CrashReportManager.copyToClipboard(context, report)
                onShowMessage("Informe copiado. Pégalo aquí para repararlo.")
            },
            onShare = { report ->
                CrashReportManager.shareReport(context, report)
            },
            onOpenGitHub = { report ->
                val opened = CrashReportManager.openGitHubIssue(context, repoSlug, report)
                if (!opened) {
                    onShowMessage("Configura primero usuario/repositorio en Actualizaciones.")
                }
            },
            onDelete = { report ->
                CrashReportManager.deleteReport(context, report.id)
            },
            onClearAll = {
                CrashReportManager.clearAll(context)
                onShowMessage("Informes eliminados")
            },
            onDismiss = { showReportsDialog = false },
        )
    }

    if (showFeedbackDialog) {
        FeedbackReportDialog(
            repoSlug = repoSlug,
            onShowMessage = onShowMessage,
            onDismiss = { showFeedbackDialog = false },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CrashReportsDialog(
    reports: List<CrashReport>,
    repoSlug: String,
    onCopy: (CrashReport) -> Unit,
    onShare: (CrashReport) -> Unit,
    onOpenGitHub: (CrashReport) -> Unit,
    onDelete: (CrashReport) -> Unit,
    onClearAll: () -> Unit,
    onDismiss: () -> Unit,
) {
    val hasValidRepo = CrashReportManager.isValidRepoSlug(repoSlug)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Informes de fallos",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f),
                )
                if (reports.isNotEmpty()) {
                    IconButton(
                        onClick = onClearAll,
                        modifier = Modifier.testTag("crash_clear_all_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteSweep,
                            contentDescription = "Borrar todos los informes",
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        },
        text = {
            if (reports.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.BugReport,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(36.dp),
                    )
                    Text(
                        text = "No hay fallos registrados. Si la app se cierra inesperadamente, el informe aparecerá aquí automáticamente.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(reports, key = { it.id }) { report ->
                        var expanded by remember(report.id) { mutableStateOf(false) }

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { expanded = !expanded }
                                        .padding(vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = if (report.isTest) {
                                                    MaterialTheme.colorScheme.secondaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.errorContainer
                                                },
                                            ) {
                                                Text(
                                                    text = if (report.isTest) "PRUEBA" else "FALLO",
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontWeight = FontWeight.Bold,
                                                    ),
                                                    color = if (report.isTest) {
                                                        MaterialTheme.colorScheme.onSecondaryContainer
                                                    } else {
                                                        MaterialTheme.colorScheme.onErrorContainer
                                                    },
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                )
                                            }
                                            Text(
                                                text = report.formattedDate,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = report.shortSummary,
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontWeight = FontWeight.SemiBold,
                                            ),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = if (expanded) 4 else 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "v${report.appVersion} • ${report.deviceBrand} ${report.deviceModel} • Android ${report.androidVersion}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Icon(
                                        imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                        contentDescription = if (expanded) "Ocultar detalle" else "Ver detalle",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }

                                AnimatedVisibility(visible = expanded) {
                                    Text(
                                        text = report.stackTrace,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 11.sp,
                                            lineHeight = 14.sp,
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                                            .horizontalScroll(rememberScrollState())
                                            .padding(8.dp),
                                    )
                                }

                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    TextButton(
                                        onClick = { onCopy(report) },
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ContentCopy,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Copiar")
                                    }
                                    TextButton(
                                        onClick = { onShare(report) },
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Share,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Compartir")
                                    }
                                    TextButton(
                                        onClick = { onOpenGitHub(report) },
                                        enabled = hasValidRepo,
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.OpenInNew,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("GitHub")
                                    }
                                    IconButton(onClick = { onDelete(report) }) {
                                        Icon(
                                            imageVector = Icons.Rounded.Delete,
                                            contentDescription = "Eliminar informe",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cerrar")
            }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PendingCrashPromptDialog(
    report: CrashReport,
    repoSlug: String,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onOpenGitHub: () -> Unit,
    onDismiss: () -> Unit,
) {
    val hasValidRepo = CrashReportManager.isValidRepoSlug(repoSlug)

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.BugReport,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
            )
        },
        title = {
            Text(
                text = "Se detectó un cierre inesperado",
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Mi RADIO ha guardado el detalle técnico del fallo anterior para que puedas enviarlo a GitHub o copiarlo y pegarlo en el chat para repararlo en la próxima actualización.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = report.shortSummary,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${report.formattedDate} • v${report.appVersion}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (hasValidRepo) {
                        Button(
                            onClick = onOpenGitHub,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("pending_crash_github_button"),
                        ) {
                            Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Enviar a GitHub")
                        }
                    }
                    OutlinedButton(
                        onClick = onCopy,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("pending_crash_copy_button"),
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Copiar informe")
                    }
                    OutlinedButton(
                        onClick = onShare,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("pending_crash_share_button"),
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Compartir")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Más tarde")
            }
        },
    )
}
