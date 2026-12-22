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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Feedback
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.diagnostics.CrashReportManager
import com.example.diagnostics.FeedbackCategory
import com.example.diagnostics.FeedbackReportBuilder
import com.example.diagnostics.UserFeedbackReport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FeedbackReportDialog(
    repoSlug: String,
    onShowMessage: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var category by remember { mutableStateOf(FeedbackCategory.BUG) }
    var description by remember { mutableStateOf("") }
    var isCollecting by remember { mutableStateOf(false) }
    var generatedReport by remember { mutableStateOf<UserFeedbackReport?>(null) }
    var showPreview by remember { mutableStateOf(false) }

    val report = generatedReport
    val hasValidRepo = CrashReportManager.isValidRepoSlug(repoSlug)

    AlertDialog(
        onDismissRequest = { if (!isCollecting) onDismiss() },
        icon = {
            Icon(
                imageVector = if (category == FeedbackCategory.BUG) {
                    Icons.Rounded.Feedback
                } else {
                    Icons.Rounded.Lightbulb
                },
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        title = {
            Text(
                text = "Reportar fallo o mejora",
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            if (report == null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        FeedbackCategory.entries.forEach { item ->
                            FilterChip(
                                selected = category == item,
                                onClick = { category = item },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (item == FeedbackCategory.BUG) {
                                            Icons.Rounded.BugReport
                                        } else {
                                            Icons.Rounded.Lightbulb
                                        },
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                                label = { Text(item.label) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("feedback_category_${item.name.lowercase()}"),
                            )
                        }
                    }

                    OutlinedTextField(
                        value = description,
                        onValueChange = { if (it.length <= 1000) description = it },
                        label = { Text("Describe brevemente qué ha pasado") },
                        placeholder = {
                            Text(
                                if (category == FeedbackCategory.BUG) {
                                    "Ej.: Al cambiar de emisora se corta el audio..."
                                } else {
                                    "Ej.: Estaría bien añadir un acceso rápido a..."
                                },
                            )
                        },
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("feedback_description_input"),
                    )

                    Text(
                        text = "Al pulsar Enviar, la app recopilará automáticamente su versión, el modelo de dispositivo y los últimos errores internos locales. Sin servidores externos.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    if (isCollecting) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                            )
                            Text(
                                text = "Recopilando datos y logs internos…",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "Informe listo para enviar de forma gratuita. Elige cómo quieres compartirlo:",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = "${report.category.label}: ${report.userDescription}",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 3,
                            )
                            Text(
                                text = "Mi RADIO v${report.appVersion} • ${report.deviceBrand} ${report.deviceModel} • Android ${report.androidVersion}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = buildString {
                                    if (report.recentCrashSummaries.isNotEmpty()) {
                                        append("${report.recentCrashSummaries.size} fallo(s) reciente(s) • ")
                                    }
                                    append("${report.logLineCount} línea(s) de log adjuntas")
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.tertiary,
                            )

                            Spacer(modifier = Modifier.height(2.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { showPreview = !showPreview }
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = if (showPreview) "Ocultar detalle técnico" else "Ver detalle técnico",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Icon(
                                    imageVector = if (showPreview) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }

                            AnimatedVisibility(visible = showPreview) {
                                Text(
                                    text = report.internalLogs,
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
                        }
                    }

                    // Option 1: Send to GitHub via pre-filled browser URL
                    Button(
                        onClick = {
                            val opened = FeedbackReportBuilder.openInGitHub(context, repoSlug, report)
                            if (opened) {
                                val msg = if (hasValidRepo) {
                                    "Abriendo GitHub con el informe listo para publicar."
                                } else {
                                    "Abriendo GitHub. Puedes fijar usuario/repositorio en Actualizaciones."
                                }
                                onShowMessage(msg)
                            } else {
                                onShowMessage("No se encontró un navegador para abrir GitHub.")
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("feedback_send_github_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Enviar a GitHub")
                    }

                    // Option 2: Copy structured prompt for AI Studio
                    OutlinedButton(
                        onClick = {
                            FeedbackReportBuilder.copyForAiStudio(context, report)
                            onShowMessage("Informe copiado. Pégalo en AI Studio para analizarlo y corregirlo.")
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("feedback_copy_ai_studio_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Copiar informe para AI Studio")
                    }

                    if (!hasValidRepo) {
                        Text(
                            text = "Consejo: si indicas usuario/repositorio en Ajustes → Actualizaciones, GitHub abrirá directamente la página de nuevo Issue de tu proyecto.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (report == null) {
                Button(
                    onClick = {
                        isCollecting = true
                        scope.launch {
                            val built = withContext(Dispatchers.IO) {
                                FeedbackReportBuilder.buildReport(
                                    category = category,
                                    userDescription = description,
                                )
                            }
                            isCollecting = false
                            generatedReport = built
                        }
                    },
                    enabled = description.isNotBlank() && !isCollecting,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("feedback_submit_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Send,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Enviar")
                }
            } else {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Cerrar")
                }
            }
        },
        dismissButton = {
            if (report == null) {
                TextButton(
                    onClick = onDismiss,
                    enabled = !isCollecting,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Cancelar")
                }
            } else {
                TextButton(
                    onClick = {
                        generatedReport = null
                        showPreview = false
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Editar")
                }
            }
        },
    )
}
