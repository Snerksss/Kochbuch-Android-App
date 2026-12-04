package com.snerksss.kochbuch.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PictureAsPdf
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
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import coil3.compose.AsyncImage
import com.snerksss.kochbuch.data.HouseholdMemberDto
import com.snerksss.kochbuch.ui.AppState
import com.snerksss.kochbuch.ui.components.ConfirmDialog
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HouseholdScreen(
    appState: AppState,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val active = appState.activeHousehold

    var members by remember { mutableStateOf<List<HouseholdMemberDto>>(emptyList()) }
    var inviteCode by remember { mutableStateOf<String?>(null) }
    var joinCode by remember { mutableStateOf("") }
    var newHouseholdName by remember { mutableStateOf("") }
    var feedback by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    var memberToRemove by remember { mutableStateOf<HouseholdMemberDto?>(null) }
    var showLogoutAllConfirm by remember { mutableStateOf(false) }
    var exportingType by remember { mutableStateOf<String?>(null) }
    var importingZip by remember { mutableStateOf(false) }

    val zipPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                importingZip = true
                error = null
                feedback = null
                try {
                    val res = appState.api.importCookbookZip(uri)
                    appState.refreshCatalog()
                    feedback = "Import erfolgreich: ${res.importedRecipes} Rezepte, ${res.importedImages} Bilder importiert!"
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

    LaunchedEffect(active?.id) {
        if (active != null) {
            try {
                members = appState.api.listMembers(active.id)
            } catch (e: Exception) {
                error = e.message
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Haushalt & Kochbuch") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück")
                    }
                }
            )
        }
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
                Card(shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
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
                                        model = appState.api.imageUrl(m.avatarImageId, "thumb"),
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
                    }
                }
            }

            // Join household
            Card(shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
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
            Card(shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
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
                Card(shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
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
                    }
                }
            }

            // Logout all devices
            Card(shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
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
}
