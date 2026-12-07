package com.snerksss.kochbuch.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import coil3.compose.AsyncImage
import com.snerksss.kochbuch.data.ApiException
import com.snerksss.kochbuch.data.HouseholdMemberDto
import com.snerksss.kochbuch.data.ImportResultDto
import com.snerksss.kochbuch.data.TrashedHouseholdDto
import com.snerksss.kochbuch.ui.AppState
import com.snerksss.kochbuch.ui.components.CompactTopBar
import com.snerksss.kochbuch.ui.components.ConfirmDialog
import com.snerksss.kochbuch.ui.components.ImportOutcomeDialog
import com.snerksss.kochbuch.ui.components.SlideToConfirmDialog
import com.snerksss.kochbuch.ui.theme.dangerBadgeColors
import com.snerksss.kochbuch.ui.theme.warningBadgeColors
import com.snerksss.kochbuch.util.formatIsoDate
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HouseholdScreen(
    appState: AppState,
    onBack: (() -> Unit)? = null,
    bottomBar: @Composable () -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val active = appState.activeHousehold

    var members by remember { mutableStateOf<List<HouseholdMemberDto>>(emptyList()) }
    var trashedHouseholds by remember { mutableStateOf<List<TrashedHouseholdDto>>(emptyList()) }
    var inviteCode by remember { mutableStateOf<String?>(null) }
    var joinCode by remember { mutableStateOf("") }
    var newHouseholdName by remember { mutableStateOf("") }
    var feedback by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    var memberToRemove by remember { mutableStateOf<HouseholdMemberDto?>(null) }
    var showTrashConfirm by remember { mutableStateOf(false) }
    var trashingHousehold by remember { mutableStateOf(false) }
    var permanentDeleteTarget by remember { mutableStateOf<TrashedHouseholdDto?>(null) }
    var permanentDeleting by remember { mutableStateOf(false) }
    var restoringId by remember { mutableStateOf<String?>(null) }
    var showLogoutAllConfirm by remember { mutableStateOf(false) }
    var exportingType by remember { mutableStateOf<String?>(null) }
    var importingZip by remember { mutableStateOf(false) }
    var lastImportZipBytes by remember { mutableStateOf<ByteArray?>(null) }
    var importOutcome by remember { mutableStateOf<ImportResultDto?>(null) }
    var forceImportingIndices by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var importDialogError by remember { mutableStateOf<String?>(null) }

    suspend fun reloadTrash() {
        try {
            trashedHouseholds = appState.api.listTrashedHouseholds()
        } catch (_: Exception) {
        }
    }

    val zipPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                importingZip = true
                error = null
                feedback = null
                importDialogError = null
                try {
                    val bytes = appState.api.readUriBytes(uri)
                    val res = appState.api.importCookbookZipBytes(bytes)
                    lastImportZipBytes = bytes
                    importOutcome = res
                    appState.invalidateRecipeCaches()
                    appState.refreshCatalog()
                    feedback = if (res.skippedDuplicates.isEmpty()) {
                        "Import erfolgreich: ${res.importedRecipes} Rezepte, ${res.importedImages} Bilder importiert!"
                    } else {
                        "${res.importedRecipes} Rezepte importiert, ${res.skippedDuplicates.size} Duplikate übersprungen."
                    }
                } catch (e: Exception) {
                    error = e.message ?: "Bulk-Import fehlgeschlagen"
                } finally {
                    importingZip = false
                }
            }
        }
    }

    fun exportAndShare(type: String, mime: String, chooserTitle: String) {
        scope.launch {
            exportingType = type
            error = null
            feedback = null
            try {
                val file = appState.api.downloadCookbookExport(type)
                val contentUri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    file
                )
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    this.type = mime
                    putExtra(Intent.EXTRA_STREAM, contentUri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(shareIntent, chooserTitle))
            } catch (e: Exception) {
                error = e.message ?: "Export fehlgeschlagen"
            } finally {
                exportingType = null
            }
        }
    }

    fun exportAgentGuide() {
        scope.launch {
            exportingType = "guide"
            error = null
            feedback = null
            try {
                val file = appState.api.downloadAgentGuide(includeCatalog = true)
                val contentUri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    file
                )
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/markdown"
                    putExtra(Intent.EXTRA_STREAM, contentUri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(shareIntent, "Agent-Anleitung (.md) teilen / speichern"))
            } catch (e: Exception) {
                error = e.message ?: "Agent-Anleitung konnte nicht geladen werden"
            } finally {
                exportingType = null
            }
        }
    }

    LaunchedEffect(active?.id) {
        reloadTrash()
        if (active != null) {
            try {
                members = appState.api.listMembers(active.id)
                appState.markOffline(false)
            } catch (e: Exception) {
                if (e is ApiException && e.statusCode == 0) {
                    appState.markOffline(true)
                } else {
                    error = e.message
                }
            }
        } else {
            members = emptyList()
        }
    }

    Scaffold(
        topBar = {
            CompactTopBar(
                title = { Text("Haushalt & Kochbuch", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = if (onBack != null) {
                    {
                        IconButton(onClick = onBack, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück", modifier = Modifier.size(20.dp))
                        }
                    }
                } else null
            )
        },
        bottomBar = bottomBar,
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            feedback?.let { msg ->
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(msg, modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall)
                }
            }
            error?.let { err ->
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        err,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            if (active != null) {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Aktives Kochbuch", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        Text(active.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

                        Button(
                            onClick = {
                                scope.launch {
                                    error = null
                                    try {
                                        inviteCode = appState.api.createInvite(active.id).inviteCode
                                    } catch (e: Exception) {
                                        error = e.message
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.PersonAdd, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Einmal-Einladungscode erstellen (24h)")
                        }

                        inviteCode?.let { code ->
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            "Einmal-Code · gültig für 24 Stunden:",
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                        Text(
                                            code,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                    }
                                    IconButton(onClick = {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(ClipData.newPlainText("Einladungscode", code))
                                        feedback = "Einladungscode kopiert!"
                                    }) {
                                        Icon(Icons.Default.ContentCopy, contentDescription = "Kopieren")
                                    }
                                }
                            }
                        }

                        HorizontalDivider()
                        Text("Mitglieder (${members.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)

                        members.forEach { m ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (m.avatarImageId != null) {
                                    AsyncImage(
                                        model = appState.api.imageRequest(m.avatarImageId, "thumb"),
                                        imageLoader = appState.api.imageLoader,
                                        contentDescription = m.displayName,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.size(40.dp).clip(CircleShape)
                                    )
                                } else {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        modifier = Modifier.size(40.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                m.displayName.take(1).uppercase(),
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        }
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        if (m.userId == appState.user?.id) "${m.displayName} (Du)" else m.displayName,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        "${m.email} · ${if (m.role == "owner") "Eigentümer" else "Mitglied"}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (active.role == "owner" && m.userId != appState.user?.id) {
                                    IconButton(onClick = { memberToRemove = m }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Entfernen", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }

                        if (active.role == "owner") {
                            HorizontalDivider()
                            OutlinedButton(
                                onClick = { showTrashConfirm = true },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Kochbuch löschen",
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = "Wird zunächst 30 Tage im Papierkorb aufbewahrt.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (trashedHouseholds.isNotEmpty()) {
                val warnBadge = warningBadgeColors()
                val urgentBadge = dangerBadgeColors()
                Card(
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "Papierkorb (30 Tage)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Gelöschte Kochbücher können innerhalb von 30 Tagen wiederhergestellt werden, bevor alle Rezepte und Bilder endgültig entfernt werden.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        trashedHouseholds.forEach { th ->
                            val badge = if (th.daysRemaining <= 5) urgentBadge else warnBadge
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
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
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = th.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Surface(color = badge.container, shape = RoundedCornerShape(50)) {
                                            Text(
                                                text = "Noch ${th.daysRemaining} Tage",
                                                color = badge.content,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = "${th.recipeCount} Rezepte · ${th.memberCount} Mitglieder · Gelöscht am ${formatIsoDate(th.deletedAt)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (th.role == "owner") {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Button(
                                                onClick = {
                                                    scope.launch {
                                                        restoringId = th.id
                                                        error = null
                                                        feedback = null
                                                        try {
                                                            val restored = appState.api.restoreHousehold(th.id)
                                                            appState.invalidateRecipeCaches()
                                                            appState.loadHouseholdsAndCatalog()
                                                            appState.selectHousehold(restored.id)
                                                            reloadTrash()
                                                            feedback = "Kochbuch „${restored.name}“ wiederhergestellt!"
                                                        } catch (e: Exception) {
                                                            error = e.message ?: "Wiederherstellen fehlgeschlagen"
                                                        } finally {
                                                            restoringId = null
                                                        }
                                                    }
                                                },
                                                enabled = restoringId == null,
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                if (restoringId == th.id) {
                                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                                                } else {
                                                    Icon(Icons.Default.RestoreFromTrash, contentDescription = null, modifier = Modifier.size(16.dp))
                                                }
                                                Spacer(Modifier.width(6.dp))
                                                Text(
                                                    text = "Wiederherstellen",
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            OutlinedButton(
                                                onClick = { permanentDeleteTarget = th },
                                                enabled = restoringId == null,
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Icon(Icons.Default.DeleteForever, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text(
                                                    text = "Sofort löschen",
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Join household
            Card(
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Einem Kochbuch beitreten", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = joinCode,
                        onValueChange = { joinCode = it },
                        label = { Text("Einladungscode") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            scope.launch {
                                error = null
                                try {
                                    val joined = appState.api.joinHousehold(joinCode.trim())
                                    appState.loadHouseholdsAndCatalog()
                                    appState.selectHousehold(joined.id)
                                    joinCode = ""
                                    feedback = "Du bist „${joined.name}“ beigetreten!"
                                } catch (e: Exception) {
                                    error = e.message
                                }
                            }
                        },
                        enabled = joinCode.isNotBlank(),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Beitreten") }
                }
            }

            // Create new household
            Card(
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Neues Kochbuch anlegen", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = newHouseholdName,
                        onValueChange = { newHouseholdName = it },
                        label = { Text("Name des Kochbuchs") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                error = null
                                try {
                                    val created = appState.api.createHousehold(newHouseholdName.trim())
                                    appState.loadHouseholdsAndCatalog()
                                    appState.selectHousehold(created.id)
                                    newHouseholdName = ""
                                    feedback = "Kochbuch „${created.name}“ erstellt!"
                                } catch (e: Exception) {
                                    error = e.message
                                }
                            }
                        },
                        enabled = newHouseholdName.isNotBlank(),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Erstellen") }
                }
            }

            // Export & Bulk Import Card
            if (active != null) {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            "Kochbuch Export & Bulk-Import",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "Exportiere alle Rezepte als schön gestaltetes Druck-PDF (jedes Rezept auf einer eigenen Seite) oder als technisches ZIP-Backup inkl. Bildern.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = { exportAndShare("pdf", "application/pdf", "Kochbuch-PDF teilen / speichern") },
                            enabled = exportingType == null,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (exportingType == "pdf") {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                            } else {
                                Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                            }
                            Spacer(Modifier.width(8.dp))
                            Text("Als PDF exportieren")
                        }
                        OutlinedButton(
                            onClick = { exportAndShare("zip", "application/zip", "Kochbuch-Backup (.zip) speichern") },
                            enabled = exportingType == null,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (exportingType == "zip") {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Default.FolderZip, contentDescription = null)
                            }
                            Spacer(Modifier.width(8.dp))
                            Text("Technischer Export (.zip)")
                        }
                        OutlinedButton(
                            onClick = { zipPicker.launch("application/zip") },
                            enabled = !importingZip,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (importingZip) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Default.UploadFile, contentDescription = null)
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(if (importingZip) "Importiert..." else "Bulk-Import (.zip)")
                        }
                        OutlinedButton(
                            onClick = { exportAgentGuide() },
                            enabled = exportingType == null,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (exportingType == "guide") {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Default.Description, contentDescription = null)
                            }
                            Spacer(Modifier.width(8.dp))
                            Text("Agent-Anleitung (.md)")
                        }
                    }
                }
            }

            // Logout all devices
            Card(
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Security, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.width(8.dp))
                        Text("Sicherheit & Sitzungen", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        "Invalidiere sofort alle aktiven Auth-Tokens auf allen Geräten.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = { showLogoutAllConfirm = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Alle Geräte abmelden") }
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }

    memberToRemove?.let { m ->
        ConfirmDialog(
            title = "Mitglied entfernen?",
            description = "Möchtest du „${m.displayName}“ wirklich aus diesem Kochbuch entfernen?",
            confirmLabel = "Entfernen",
            onConfirm = {
                scope.launch {
                    try {
                        if (active != null) {
                            appState.api.removeMember(active.id, m.userId)
                            members = appState.api.listMembers(active.id)
                            appState.loadHouseholdsAndCatalog()
                        }
                    } catch (e: Exception) {
                        error = e.message
                    } finally {
                        memberToRemove = null
                    }
                }
            },
            onDismiss = { memberToRemove = null }
        )
    }

    if (showLogoutAllConfirm) {
        ConfirmDialog(
            title = "Alle Geräte abmelden?",
            description = "Alle aktiven Sitzungen und Auth-Tokens auf sämtlichen Geräten werden sofort widerrufen.",
            confirmLabel = "Alle abmelden",
            onConfirm = {
                showLogoutAllConfirm = false
                scope.launch { appState.logoutAll() }
            },
            onDismiss = { showLogoutAllConfirm = false }
        )
    }

    if (showTrashConfirm && active != null) {
        SlideToConfirmDialog(
            title = "Kochbuch löschen?",
            description = "„${active.name}“ wird in den Papierkorb verschoben und kann 30 Tage lang wiederhergestellt werden. Danach werden alle Rezepte und Bilder endgültig entfernt.",
            confirmLabel = "In Papierkorb",
            sliderPrompt = "Zum Löschen nach rechts ziehen",
            acknowledgeText = null,
            loading = trashingHousehold,
            onConfirm = {
                scope.launch {
                    trashingHousehold = true
                    error = null
                    feedback = null
                    try {
                        appState.api.trashHousehold(active.id)
                        appState.invalidateRecipeCaches()
                        inviteCode = null
                        appState.loadHouseholdsAndCatalog()
                        reloadTrash()
                        showTrashConfirm = false
                        feedback = "Kochbuch in den Papierkorb verschoben."
                    } catch (e: Exception) {
                        error = e.message ?: "Löschen fehlgeschlagen"
                    } finally {
                        trashingHousehold = false
                    }
                }
            },
            onDismiss = { showTrashConfirm = false }
        )
    }

    permanentDeleteTarget?.let { target ->
        SlideToConfirmDialog(
            title = "Endgültig löschen?",
            description = "„${target.name}“ mit ${target.recipeCount} Rezepten wird sofort und unwiderruflich gelöscht. Dies kann nicht rückgängig gemacht werden.",
            confirmLabel = "Endgültig löschen",
            sliderPrompt = "Zum Freigeben nach rechts ziehen",
            acknowledgeText = "Ich verstehe, dass alle Rezepte und Bilder unwiderruflich gelöscht werden.",
            loading = permanentDeleting,
            onConfirm = {
                scope.launch {
                    permanentDeleting = true
                    error = null
                    feedback = null
                    try {
                        appState.api.permanentlyDeleteHousehold(target.id)
                        reloadTrash()
                        permanentDeleteTarget = null
                        feedback = "Kochbuch „${target.name}“ endgültig gelöscht."
                    } catch (e: Exception) {
                        error = e.message ?: "Endgültiges Löschen fehlgeschlagen"
                    } finally {
                        permanentDeleting = false
                    }
                }
            },
            onDismiss = { permanentDeleteTarget = null }
        )
    }

    importOutcome?.let { currentOutcome ->
        ImportOutcomeDialog(
            result = currentOutcome,
            importingIndices = forceImportingIndices,
            error = importDialogError,
            onForceImport = { indices ->
                val bytes = lastImportZipBytes
                if (bytes == null) {
                    importDialogError = "ZIP-Daten nicht mehr verfügbar. Bitte Datei erneut auswählen."
                    return@ImportOutcomeDialog
                }
                scope.launch {
                    forceImportingIndices = indices.toSet()
                    importDialogError = null
                    try {
                        val res = appState.api.importCookbookZipBytes(
                            bytes = bytes,
                            onlyIndices = indices,
                            allowDuplicates = true
                        )
                        appState.invalidateRecipeCaches()
                        appState.refreshCatalog()
                        val importedIndexSet = indices.toSet()
                        val remainingSkipped = currentOutcome.skippedDuplicates.filterNot { it.index in importedIndexSet }
                        importOutcome = currentOutcome.copy(
                            importedRecipes = currentOutcome.importedRecipes + res.importedRecipes,
                            skippedDuplicatesCount = remainingSkipped.size,
                            importedImages = currentOutcome.importedImages + res.importedImages,
                            createdIngredients = currentOutcome.createdIngredients + res.createdIngredients,
                            createdLabels = currentOutcome.createdLabels + res.createdLabels,
                            createdEquipment = currentOutcome.createdEquipment + res.createdEquipment,
                            addedRecipes = currentOutcome.addedRecipes + res.addedRecipes,
                            skippedDuplicates = remainingSkipped
                        )
                    } catch (e: Exception) {
                        importDialogError = e.message ?: "Nachimport fehlgeschlagen"
                    } finally {
                        forceImportingIndices = emptySet()
                    }
                }
            },
            onDismiss = {
                importOutcome = null
                lastImportZipBytes = null
                importDialogError = null
            }
        )
    }
}
