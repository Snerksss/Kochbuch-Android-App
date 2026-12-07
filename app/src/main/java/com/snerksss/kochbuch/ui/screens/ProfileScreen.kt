package com.snerksss.kochbuch.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil3.compose.AsyncImage
import com.snerksss.kochbuch.data.ApiException
import com.snerksss.kochbuch.data.RegistrationKeyInfo
import com.snerksss.kochbuch.ui.AppState
import com.snerksss.kochbuch.ui.components.CompactTopBar
import com.snerksss.kochbuch.ui.components.ConfirmDialog
import com.snerksss.kochbuch.ui.components.PhotoPickerSheet
import com.snerksss.kochbuch.util.formatFileSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    appState: AppState,
    onBack: (() -> Unit)? = null,
    bottomBar: @Composable () -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val user = appState.user

    var displayName by remember(user) { mutableStateOf(user?.displayName ?: "") }
    var email by remember(user) { mutableStateOf(user?.email ?: "") }
    var emailPassword by remember { mutableStateOf("") }
    var avatarId by remember(user) { mutableStateOf(user?.avatarImageId) }
    var uploadingAvatar by remember { mutableStateOf(false) }
    var showPhotoPicker by remember { mutableStateOf(false) }

    var registrationKeyInfo by remember { mutableStateOf<RegistrationKeyInfo?>(null) }
    var keyLoading by remember { mutableStateOf(false) }
    var keyError by remember { mutableStateOf<String?>(null) }
    var regeneratingKey by remember { mutableStateOf(false) }
    var showRegenerateConfirm by remember { mutableStateOf(false) }
    var isRefreshing by remember { mutableStateOf(false) }

    var currentPw by remember { mutableStateOf("") }
    var newPw by remember { mutableStateOf("") }
    var confirmPw by remember { mutableStateOf("") }
    var logoutOthers by remember { mutableStateOf(false) }

    var serverUrl by remember { mutableStateOf(appState.api.store.serverUrl) }
    var cacheBytes by remember { mutableLongStateOf(0L) }
    var clearingCache by remember { mutableStateOf(false) }

    var feedback by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        cacheBytes = withContext(Dispatchers.IO) { appState.api.totalCacheSizeBytes() }
    }

    val emailChanged = email.trim().lowercase() != (user?.email ?: "").lowercase()

    suspend fun loadRegistrationKey() {
        if (keyLoading) return
        keyLoading = true
        keyError = null
        try {
            registrationKeyInfo = appState.api.getRegistrationKey()
            appState.markOffline(false)
        } catch (e: Exception) {
            if (e is ApiException && e.statusCode == 0) {
                appState.markOffline(true)
            } else {
                keyError = e.message ?: "Einmal-Key konnte nicht geladen werden"
            }
        } finally {
            keyLoading = false
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                scope.launch { loadRegistrationKey() }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    Scaffold(
        topBar = {
            CompactTopBar(
                title = { Text("Mein Profil", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = if (onBack != null) {
                    {
                        IconButton(onClick = onBack, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück", modifier = Modifier.size(20.dp))
                        }
                    }
                } else null,
                actions = {
                    IconButton(
                        onClick = { scope.launch { appState.logout() } },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Abmelden", modifier = Modifier.size(20.dp))
                    }
                }
            )
        },
        bottomBar = bottomBar,
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = {
                scope.launch {
                    isRefreshing = true
                    try {
                        loadRegistrationKey()
                        appState.refreshUser()
                    } catch (_: Exception) {
                    } finally {
                        isRefreshing = false
                    }
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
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
                    Text(err, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall)
                }
            }

            // Avatar + Basic Profile Card
            Card(
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (avatarId != null) {
                            AsyncImage(
                                model = appState.api.imageRequest(avatarId!!, "thumb"),
                                imageLoader = appState.api.imageLoader,
                                contentDescription = "Profilbild",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(72.dp).clip(CircleShape)
                            )
                        } else {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(72.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        (user?.displayName ?: "?").take(2).uppercase(),
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.width(16.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Button(
                                onClick = { showPhotoPicker = true },
                                enabled = !uploadingAvatar
                            ) {
                                if (uploadingAvatar) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Profilbild ändern")
                                }
                            }
                            if (avatarId != null) {
                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            error = null
                                            try {
                                                appState.api.updateProfile(avatarImageId = null, includeAvatarNull = true)
                                                avatarId = null
                                                appState.refreshUser()
                                                feedback = "Profilbild entfernt."
                                            } catch (e: Exception) {
                                                error = e.message
                                            }
                                        }
                                    }
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Entfernen")
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { displayName = it },
                        label = { Text("Anzeigename") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("E-Mail-Adresse") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (emailChanged) {
                        OutlinedTextField(
                            value = emailPassword,
                            onValueChange = { emailPassword = it },
                            label = { Text("Aktuelles Passwort zur Bestätigung") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Button(
                        onClick = {
                            scope.launch {
                                error = null
                                feedback = null
                                try {
                                    appState.api.updateProfile(
                                        displayName = displayName.trim(),
                                        email = email.trim(),
                                        currentPassword = if (emailChanged) emailPassword else null
                                    )
                                    appState.refreshUser()
                                    emailPassword = ""
                                    feedback = "Profil gespeichert!"
                                } catch (e: Exception) {
                                    error = e.message
                                }
                            }
                        },
                        enabled = displayName.isNotBlank() && email.isNotBlank(),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Änderungen speichern") }
                }
            }

            // One-time Registration Key Card
            Card(
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.VpnKey,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "Einmal-Key zur Registrierung",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        "1× gültig – wird nach Nutzung automatisch erneuert",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    val info = registrationKeyInfo
                    when {
                        keyLoading && info == null -> {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    "Lade Einmal-Key…",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        keyError != null && info == null -> {
                            Text(
                                text = keyError!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                            OutlinedButton(
                                onClick = { scope.launch { loadRegistrationKey() } },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Erneut laden")
                            }
                        }
                        info != null -> {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = info.registrationKey,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                        Text(
                                            text = "Bereits eingeladen: ${info.usedCount}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                            cm.setPrimaryClip(ClipData.newPlainText("Einmal-Key", info.registrationKey))
                                            feedback = "Einmal-Key kopiert!"
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.ContentCopy,
                                            contentDescription = "Kopieren",
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(
                                                    Intent.EXTRA_TEXT,
                                                    "Mein Einmal-Key für die Küchenbuch-App: ${info.registrationKey}"
                                                )
                                            }
                                            context.startActivity(
                                                Intent.createChooser(shareIntent, "Einmal-Key teilen")
                                            )
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Share,
                                            contentDescription = "Teilen",
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                            }

                            keyError?.let { err ->
                                Text(
                                    text = err,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }

                            OutlinedButton(
                                onClick = { showRegenerateConfirm = true },
                                enabled = !regeneratingKey,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                if (regeneratingKey) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Text("Neuen Key generieren")
                            }
                        }
                    }
                }
            }

            // Password Change Card
            Card(
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Passwort ändern", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = currentPw,
                        onValueChange = { currentPw = it },
                        label = { Text("Aktuelles Passwort") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newPw,
                        onValueChange = { newPw = it },
                        label = { Text("Neues Passwort (mind. 8 Zeichen)") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = confirmPw,
                        onValueChange = { confirmPw = it },
                        label = { Text("Neues Passwort bestätigen") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = logoutOthers, onCheckedChange = { logoutOthers = it })
                        Text("Andere angemeldete Geräte abmelden", style = MaterialTheme.typography.bodySmall)
                    }
                    Button(
                        onClick = {
                            if (newPw != confirmPw) {
                                error = "Die neuen Passwörter stimmen nicht überein."
                                return@Button
                            }
                            scope.launch {
                                error = null
                                feedback = null
                                try {
                                    appState.api.changePassword(currentPw, newPw, logoutOthers)
                                    currentPw = ""
                                    newPw = ""
                                    confirmPw = ""
                                    feedback = "Passwort erfolgreich geändert!"
                                } catch (e: Exception) {
                                    error = e.message
                                }
                            }
                        },
                        enabled = currentPw.isNotBlank() && newPw.length >= 8,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Passwort aktualisieren") }
                }
            }

            // Server URL Card
            Card(
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Server-Verbindung", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = serverUrl,
                        onValueChange = { serverUrl = it },
                        label = { Text("Docker Server URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(
                        onClick = {
                            appState.api.store.serverUrl = serverUrl
                            feedback = "Server-URL gespeichert: ${appState.api.store.serverUrl}"
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Server-URL speichern") }
                }
            }

            // Speicher & Cache Card
            Card(
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Storage,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Speicher & Cache", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        text = "Bilder und Rezeptdaten werden lokal zwischengespeichert (${formatFileSize(cacheBytes)} belegt), damit die App schneller lädt.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                clearingCache = true
                                try {
                                    appState.clearAllCaches()
                                    cacheBytes = withContext(Dispatchers.IO) { appState.api.totalCacheSizeBytes() }
                                    feedback = "Cache geleert!"
                                } finally {
                                    clearingCache = false
                                }
                            }
                        },
                        enabled = !clearingCache,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (clearingCache) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                        }
                        Text("Cache leeren")
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showRegenerateConfirm) {
        ConfirmDialog(
            title = "Neuen Einmal-Key generieren?",
            description = "Dein aktueller Einmal-Key wird sofort ungültig. Falls du ihn bereits weitergegeben hast, kann er danach nicht mehr verwendet werden.",
            confirmLabel = "Neu generieren",
            isDanger = false,
            loading = regeneratingKey,
            onConfirm = {
                scope.launch {
                    regeneratingKey = true
                    keyError = null
                    feedback = null
                    try {
                        registrationKeyInfo = appState.api.regenerateRegistrationKey()
                        feedback = "Neuer Einmal-Key generiert!"
                    } catch (e: Exception) {
                        keyError = e.message ?: "Fehler beim Generieren"
                    } finally {
                        regeneratingKey = false
                        showRegenerateConfirm = false
                    }
                }
            },
            onDismiss = { showRegenerateConfirm = false }
        )
    }

    if (showPhotoPicker) {
        PhotoPickerSheet(
            title = "Profilbild auswählen",
            onPhotoSelected = { uri ->
                scope.launch {
                    uploadingAvatar = true
                    error = null
                    try {
                        val uploaded = appState.api.uploadImage(uri)
                        appState.api.updateProfile(avatarImageId = uploaded.id)
                        avatarId = uploaded.id
                        appState.refreshUser()
                        feedback = "Profilbild aktualisiert!"
                    } catch (e: Exception) {
                        error = e.message
                    } finally {
                        uploadingAvatar = false
                    }
                }
            },
            onDismiss = { showPhotoPicker = false }
        )
    }
}
