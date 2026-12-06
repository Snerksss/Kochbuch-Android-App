package com.snerksss.kochbuch.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.snerksss.kochbuch.data.ApiClient
import com.snerksss.kochbuch.data.CreateRecipeNoteRequest
import com.snerksss.kochbuch.data.RecipeNoteDto
import com.snerksss.kochbuch.data.UpdateRecipeNoteRequest
import com.snerksss.kochbuch.ui.theme.successBadgeColors
import com.snerksss.kochbuch.ui.theme.warningBadgeColors
import com.snerksss.kochbuch.util.formatIsoDateTime
import com.snerksss.kochbuch.util.formatRelativeCookedDate
import kotlinx.coroutines.launch

@Composable
fun RecipeNotesSection(
    recipeId: String,
    cookCount: Int,
    lastCookedAt: String?,
    notes: List<RecipeNoteDto>,
    currentUserId: String?,
    isHouseholdOwner: Boolean,
    api: ApiClient,
    onNotesChanged: (List<RecipeNoteDto>) -> Unit,
    onRecipeStatsRefresh: suspend () -> Unit
) {
    val scope = rememberCoroutineScope()
    var noteInput by remember { mutableStateOf("") }
    var submitting by remember { mutableStateOf(false) }
    var editingNoteId by remember { mutableStateOf<String?>(null) }
    var editingContent by remember { mutableStateOf("") }
    var deletingNote by remember { mutableStateOf<RecipeNoteDto?>(null) }
    var deletingBusy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val cookedBadge = successBadgeColors()
    val noteBadge = warningBadgeColors()

    Card(
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Haushalts-Notizen & Koch-Log",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    val statsText = if (cookCount > 0) {
                        "${cookCount}× gekocht · Zuletzt: ${formatRelativeCookedDate(lastCookedAt)}"
                    } else {
                        "Noch nicht als gekocht markiert"
                    }
                    Text(
                        text = statsText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = {
                        scope.launch {
                            submitting = true
                            error = null
                            try {
                                api.createRecipeNote(
                                    recipeId = recipeId,
                                    request = CreateRecipeNoteRequest(
                                        content = noteInput.trim(),
                                        noteType = "cooked",
                                        cookedAt = null
                                    )
                                )
                                noteInput = ""
                                onNotesChanged(api.listRecipeNotes(recipeId))
                                onRecipeStatsRefresh()
                            } catch (e: Exception) {
                                error = e.message ?: "Konnte nicht gespeichert werden"
                            } finally {
                                submitting = false
                            }
                        }
                    },
                    enabled = !submitting
                ) {
                    Icon(Icons.Default.Restaurant, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Heute gekocht")
                }
            }

            error?.let { err ->
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(10.dp),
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

            OutlinedTextField(
                value = noteInput,
                onValueChange = { noteInput = it },
                label = { Text("Notiz oder Koch-Feedback (optional bei „Heute gekocht“)") },
                minLines = 2,
                enabled = !submitting,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedButton(
                onClick = {
                    val trimmed = noteInput.trim()
                    if (trimmed.isEmpty()) return@OutlinedButton
                    scope.launch {
                        submitting = true
                        error = null
                        try {
                            api.createRecipeNote(
                                recipeId = recipeId,
                                request = CreateRecipeNoteRequest(
                                    content = trimmed,
                                    noteType = "note",
                                    cookedAt = null
                                )
                            )
                            noteInput = ""
                            onNotesChanged(api.listRecipeNotes(recipeId))
                        } catch (e: Exception) {
                            error = e.message ?: "Notiz konnte nicht gespeichert werden"
                        } finally {
                            submitting = false
                        }
                    }
                },
                enabled = !submitting && noteInput.isNotBlank(),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (submitting) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                }
                Text("Notiz speichern")
            }

            if (notes.isEmpty()) {
                Text(
                    text = "Noch keine Notizen oder Koch-Einträge vorhanden.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                HorizontalDivider()
                notes.forEach { note ->
                    val canModify = (note.authorId != null && note.authorId == currentUserId) || isHouseholdOwner
                    val isCooked = note.noteType == "cooked"
                    val badge = if (isCooked) cookedBadge else noteBadge

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (note.authorAvatarImageId != null) {
                                    AsyncImage(
                                        model = api.imageRequest(note.authorAvatarImageId, "thumb"),
                                        imageLoader = api.imageLoader,
                                        contentDescription = note.authorName,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.size(32.dp).clip(CircleShape)
                                    )
                                } else {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = (note.authorName ?: "?").take(1).uppercase(),
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        }
                                    }
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = note.authorName ?: "Mitglied",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Surface(
                                            color = badge.container,
                                            shape = RoundedCornerShape(50)
                                        ) {
                                            Text(
                                                text = if (isCooked) "Gekocht" else "Notiz",
                                                color = badge.content,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = formatIsoDateTime(note.cookedAt ?: note.createdAt),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (canModify && editingNoteId != note.id) {
                                    IconButton(
                                        onClick = {
                                            editingNoteId = note.id
                                            editingContent = note.content
                                        },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Edit,
                                            contentDescription = "Bearbeiten",
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { deletingNote = note },
                                        modifier = Modifier.size(32.dp)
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

                            if (editingNoteId == note.id) {
                                OutlinedTextField(
                                    value = editingContent,
                                    onValueChange = { editingContent = it },
                                    minLines = 2,
                                    enabled = !submitting,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    TextButton(
                                        onClick = { editingNoteId = null },
                                        enabled = !submitting
                                    ) {
                                        Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Abbrechen")
                                    }
                                    Spacer(Modifier.width(6.dp))
                                    Button(
                                        onClick = {
                                            if (note.noteType == "note" && editingContent.isBlank()) {
                                                error = "Eine Notiz darf nicht leer sein."
                                                return@Button
                                            }
                                            scope.launch {
                                                submitting = true
                                                error = null
                                                try {
                                                    api.updateRecipeNote(
                                                        recipeId = recipeId,
                                                        noteId = note.id,
                                                        request = UpdateRecipeNoteRequest(content = editingContent.trim())
                                                    )
                                                    editingNoteId = null
                                                    onNotesChanged(api.listRecipeNotes(recipeId))
                                                } catch (e: Exception) {
                                                    error = e.message ?: "Aktualisierung fehlgeschlagen"
                                                } finally {
                                                    submitting = false
                                                }
                                            }
                                        },
                                        enabled = !submitting && (note.noteType == "cooked" || editingContent.isNotBlank())
                                    ) {
                                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Speichern")
                                    }
                                }
                            } else {
                                val displayText = note.content.ifBlank {
                                    if (isCooked) "Als gekocht markiert" else ""
                                }
                                if (displayText.isNotBlank()) {
                                    Text(
                                        text = displayText,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    deletingNote?.let { target ->
        ConfirmDialog(
            title = "Eintrag löschen?",
            description = "Möchtest du diesen Eintrag wirklich entfernen?",
            confirmLabel = "Löschen",
            loading = deletingBusy,
            onConfirm = {
                scope.launch {
                    deletingBusy = true
                    error = null
                    try {
                        api.deleteRecipeNote(recipeId, target.id)
                        onNotesChanged(api.listRecipeNotes(recipeId))
                        if (target.noteType == "cooked") {
                            onRecipeStatsRefresh()
                        }
                        deletingNote = null
                    } catch (e: Exception) {
                        error = e.message ?: "Löschen fehlgeschlagen"
                    } finally {
                        deletingBusy = false
                    }
                }
            },
            onDismiss = { deletingNote = null }
        )
    }
}
