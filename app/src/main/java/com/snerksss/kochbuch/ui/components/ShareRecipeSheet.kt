package com.snerksss.kochbuch.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.snerksss.kochbuch.data.ApiClient
import com.snerksss.kochbuch.data.CreateShareLinkRequest
import com.snerksss.kochbuch.data.ShareLinkDto
import com.snerksss.kochbuch.ui.theme.dangerBadgeColors
import com.snerksss.kochbuch.ui.theme.neutralBadgeColors
import com.snerksss.kochbuch.ui.theme.successBadgeColors
import com.snerksss.kochbuch.ui.theme.warningBadgeColors
import com.snerksss.kochbuch.util.formatIsoDateTime
import com.snerksss.kochbuch.util.isIsoExpired
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ShareRecipeSheet(
    recipeId: String,
    recipeTitle: String,
    api: ApiClient,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var links by remember { mutableStateOf<List<ShareLinkDto>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var creating by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var feedback by remember { mutableStateOf<String?>(null) }

    var preset by remember { mutableStateOf("7d") }
    var labelInput by remember { mutableStateOf("") }
    var latestCreatedUrl by remember { mutableStateOf<String?>(null) }

    // Custom date/time state (local zone, converted to UTC ISO-8601 on submit)
    var customDate by remember { mutableStateOf(LocalDate.now().plusDays(7)) }
    var customTime by remember { mutableStateOf(LocalTime.of(23, 59)) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    fun copyUrl(url: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("Rezept-Link", url))
        feedback = "Link in die Zwischenablage kopiert!"
    }

    fun shareUrl(url: String) {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, recipeTitle)
            putExtra(Intent.EXTRA_TEXT, "Schau dir dieses Rezept an: $recipeTitle\n$url")
        }
        context.startActivity(Intent.createChooser(shareIntent, "Rezept-Link teilen"))
    }

    LaunchedEffect(recipeId) {
        loading = true
        error = null
        try {
            links = api.listShareLinks(recipeId)
        } catch (e: Exception) {
            error = e.message ?: "Links konnten nicht geladen werden"
        } finally {
            loading = false
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Rezept öffentlich teilen",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Erstelle einen schreibgeschützten Link ohne Login-Zwang (ohne Haushalts-Notizen).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            feedback?.let { msg ->
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = msg,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
            error?.let { err ->
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = err,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            Text("Gültigkeit", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    "24h" to "24 Stunden",
                    "7d" to "7 Tage",
                    "30d" to "30 Tage",
                    "never" to "Bis zur Deaktivierung",
                    "custom" to "Benutzerdefiniert"
                ).forEach { (key, title) ->
                    FilterChip(
                        selected = preset == key,
                        onClick = { preset = key },
                        label = { Text(title) }
                    )
                }
            }

            if (preset == "custom") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { showDatePicker = true },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.DateRange, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(customDate.format(DateTimeFormatter.ofPattern("dd.MM.yyyy")))
                    }
                    OutlinedButton(
                        onClick = { showTimePicker = true },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(customTime.format(DateTimeFormatter.ofPattern("HH:mm")))
                    }
                }
            }

            OutlinedTextField(
                value = labelInput,
                onValueChange = { labelInput = it },
                label = { Text("Bezeichnung (optional, z. B. Für Mama)") },
                singleLine = true,
                enabled = !creating,
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = {
                    val customExpiresAt = if (preset == "custom") {
                        val zdt = ZonedDateTime.of(customDate, customTime, ZoneId.systemDefault())
                        if (!zdt.toInstant().isAfter(Instant.now())) {
                            error = "Das Ablaufdatum muss in der Zukunft liegen."
                            return@Button
                        }
                        zdt.withZoneSameInstant(ZoneOffset.UTC).toInstant().toString()
                    } else {
                        null
                    }
                    scope.launch {
                        creating = true
                        error = null
                        feedback = null
                        try {
                            val created = api.createShareLink(
                                recipeId = recipeId,
                                request = CreateShareLinkRequest(
                                    durationPreset = preset,
                                    expiresAt = customExpiresAt,
                                    label = labelInput.trim().ifBlank { null }
                                )
                            )
                            latestCreatedUrl = api.shareWebUrl(created.sharePath)
                            labelInput = ""
                            links = api.listShareLinks(recipeId)
                            feedback = "Share-Link erstellt!"
                        } catch (e: Exception) {
                            error = e.message ?: "Link konnte nicht erstellt werden"
                        } finally {
                            creating = false
                        }
                    }
                },
                enabled = !creating,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (creating) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(Modifier.width(8.dp))
                } else {
                    Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                }
                Text("Link erstellen")
            }

            latestCreatedUrl?.let { url ->
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = url,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { copyUrl(url) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Kopieren")
                            }
                            Button(
                                onClick = { shareUrl(url) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Teilen")
                            }
                        }
                    }
                }
            }

            HorizontalDivider()
            Text(
                text = "Vorhandene Links (${links.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )

            if (loading) {
                BoxRowLoading()
            } else if (links.isEmpty()) {
                Text(
                    text = "Noch keine Share-Links für dieses Rezept erstellt.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                links.forEach { link ->
                    val expired = link.revokedAt == null && isIsoExpired(link.expiresAt)
                    val isUsable = link.isActive && link.revokedAt == null && !expired
                    val badge = when {
                        link.revokedAt != null || !link.isActive -> dangerBadgeColors()
                        expired -> warningBadgeColors()
                        else -> successBadgeColors()
                    }
                    val badgeLabel = when {
                        link.revokedAt != null -> "Deaktiviert"
                        expired -> "Abgelaufen"
                        !link.isActive -> "Inaktiv"
                        else -> "Aktiv"
                    }
                    val webUrl = api.shareWebUrl(link.sharePath)

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = link.label?.ifBlank { null } ?: "Ohne Bezeichnung",
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Surface(color = badge.container, shape = RoundedCornerShape(50)) {
                                    Text(
                                        text = badgeLabel,
                                        color = badge.content,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }

                            val expiryDesc = if (link.expiresAt != null) {
                                "Gültig bis: ${formatIsoDateTime(link.expiresAt)}"
                            } else {
                                "Kein Ablaufdatum"
                            }
                            Text(
                                text = "$expiryDesc · ${link.accessCount} Aufrufe",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row {
                                    if (isUsable) {
                                        IconButton(onClick = { copyUrl(webUrl) }) {
                                            Icon(Icons.Default.ContentCopy, contentDescription = "Kopieren", modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(onClick = { shareUrl(webUrl) }) {
                                            Icon(Icons.Default.Share, contentDescription = "Teilen", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (isUsable) {
                                        TextButton(
                                            onClick = {
                                                scope.launch {
                                                    error = null
                                                    try {
                                                        api.revokeShareLink(recipeId, link.id)
                                                        links = api.listShareLinks(recipeId)
                                                    } catch (e: Exception) {
                                                        error = e.message
                                                    }
                                                }
                                            }
                                        ) {
                                            Icon(Icons.Default.Block, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Deaktivieren")
                                        }
                                    }
                                    IconButton(
                                        onClick = {
                                            scope.launch {
                                                error = null
                                                try {
                                                    api.deleteShareLink(recipeId, link.id)
                                                    links = api.listShareLinks(recipeId)
                                                } catch (e: Exception) {
                                                    error = e.message
                                                }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            Icons.Default.Delete,
                                            contentDescription = "Löschen",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
        }
    }

    if (showDatePicker) {
        val initialMillis = customDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val dateState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    dateState.selectedDateMillis?.let { millis ->
                        customDate = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                    }
                    showDatePicker = false
                }) { Text("Übernehmen") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Abbrechen") }
            }
        ) {
            DatePicker(state = dateState)
        }
    }

    if (showTimePicker) {
        val timeState = rememberTimePickerState(
            initialHour = customTime.hour,
            initialMinute = customTime.minute,
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("Uhrzeit wählen") },
            text = { TimePicker(state = timeState) },
            confirmButton = {
                TextButton(onClick = {
                    customTime = LocalTime.of(timeState.hour, timeState.minute)
                    showTimePicker = false
                }) { Text("Übernehmen") }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) { Text("Abbrechen") }
            }
        )
    }
}

@Composable
private fun BoxRowLoading() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.Center
    ) {
        CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
    }
}
