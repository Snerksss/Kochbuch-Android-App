package com.snerksss.kochbuch.ui.screens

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
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Delete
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
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.snerksss.kochbuch.ui.AppState
import com.snerksss.kochbuch.ui.components.PhotoPickerSheet
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    appState: AppState,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val user = appState.user

    var displayName by remember(user) { mutableStateOf(user?.displayName ?: "") }
    var email by remember(user) { mutableStateOf(user?.email ?: "") }
    var emailPassword by remember { mutableStateOf("") }
    var avatarId by remember(user) { mutableStateOf(user?.avatarImageId) }
    var uploadingAvatar by remember { mutableStateOf(false) }
    var showPhotoPicker by remember { mutableStateOf(false) }

    var currentPw by remember { mutableStateOf("") }
    var newPw by remember { mutableStateOf("") }
    var confirmPw by remember { mutableStateOf("") }
    var logoutOthers by remember { mutableStateOf(false) }

    var serverUrl by remember { mutableStateOf(appState.api.store.serverUrl) }

    var feedback by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val emailChanged = email.trim().lowercase() != (user?.email ?: "").lowercase()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Mein Profil") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück")
                    }
                },
                actions = {
                    IconButton(onClick = { scope.launch { appState.logout() } }) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Abmelden")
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
                    Text(err, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall)
                }
            }

            // Avatar + Basic Profile Card
            Card(shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (avatarId != null) {
                            AsyncImage(
                                model = appState.api.imageUrl(avatarId!!, "thumb"),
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

            // Password Change Card
            Card(shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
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
            Card(shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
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

            Spacer(Modifier.height(16.dp))
        }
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
