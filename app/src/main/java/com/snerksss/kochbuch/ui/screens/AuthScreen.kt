package com.snerksss.kochbuch.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.snerksss.kochbuch.data.ApiException
import com.snerksss.kochbuch.ui.AppState
import com.snerksss.kochbuch.ui.theme.LocalIsDarkTheme
import com.snerksss.kochbuch.ui.theme.successBadgeColors
import kotlinx.coroutines.launch

@Composable
fun AuthScreen(appState: AppState) {
    val scope = rememberCoroutineScope()
    val isDark = LocalIsDarkTheme.current

    var isRegister by remember { mutableStateOf(false) }
    var registerStep by remember { mutableStateOf(1) }
    var registrationKey by remember { mutableStateOf("") }
    var registrationToken by remember { mutableStateOf<String?>(null) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var displayName by remember { mutableStateOf("") }
    var householdName by remember { mutableStateOf("") }
    var serverUrl by remember { mutableStateOf(appState.api.store.serverUrl) }
    var showServerField by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }

    Scaffold { padding ->
        Box(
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
                    .padding(horizontal = 24.dp, vertical = 48.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(64.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Default.RestaurantMenu,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))
                Text(
                    text = "Küchenbuch",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "Eure Lieblingsrezepte an einem Ort",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(24.dp))

                Card(
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            SegmentedButton(
                                selected = !isRegister,
                                onClick = { isRegister = false; error = null },
                                enabled = !loading,
                                shape = SegmentedButtonDefaults.itemShape(0, 2)
                            ) { Text("Anmelden") }
                            SegmentedButton(
                                selected = isRegister,
                                onClick = { isRegister = true; error = null },
                                enabled = !loading,
                                shape = SegmentedButtonDefaults.itemShape(1, 2)
                            ) { Text("Registrieren") }
                        }

                        if (error != null) {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = error!!,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }

                        if (isRegister && registerStep == 1) {
                            Text(
                                text = "Für die Registrierung wird ein Einmal-Key eines bestehenden Nutzers benötigt.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            OutlinedTextField(
                                value = registrationKey,
                                onValueChange = { registrationKey = it },
                                label = { Text("Einmal-Key") },
                                placeholder = { Text("z. B. 7H4K-9M2P-Q8RX") },
                                singleLine = true,
                                enabled = !loading,
                                textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace),
                                keyboardOptions = KeyboardOptions(
                                    autoCorrectEnabled = false,
                                    keyboardType = KeyboardType.Ascii
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )

                            Button(
                                onClick = {
                                    appState.api.store.serverUrl = serverUrl
                                    error = null
                                    loading = true
                                    scope.launch {
                                        try {
                                            val res = appState.api.validateRegistrationKey(registrationKey.trim())
                                            registrationToken = res.registrationToken
                                            registerStep = 2
                                        } catch (e: Exception) {
                                            error = e.message ?: "Einmal-Key ungültig"
                                        } finally {
                                            loading = false
                                        }
                                    }
                                },
                                enabled = !loading && registrationKey.isNotBlank(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                if (loading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                } else {
                                    Text("Einmal-Key prüfen")
                                }
                            }
                        } else {
                            if (isRegister) {
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.CheckCircle,
                                                contentDescription = null,
                                                tint = successBadgeColors().content,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = "Einmal-Key bestätigt",
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer
                                            )
                                        }
                                        TextButton(
                                            onClick = {
                                                registerStep = 1
                                                registrationToken = null
                                                error = null
                                            },
                                            enabled = !loading
                                        ) {
                                            Text("Anderen Key eingeben")
                                        }
                                    }
                                }

                                OutlinedTextField(
                                    value = displayName,
                                    onValueChange = { displayName = it },
                                    label = { Text("Dein Name") },
                                    singleLine = true,
                                    enabled = !loading,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = householdName,
                                    onValueChange = { householdName = it },
                                    label = { Text("Name eures Kochbuchs (optional)") },
                                    singleLine = true,
                                    enabled = !loading,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }

                            OutlinedTextField(
                                value = email,
                                onValueChange = { email = it },
                                label = { Text("E-Mail") },
                                singleLine = true,
                                enabled = !loading,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                modifier = Modifier.fillMaxWidth()
                            )

                            OutlinedTextField(
                                value = password,
                                onValueChange = { password = it },
                                label = { Text(if (isRegister) "Passwort (mind. 8 Zeichen)" else "Passwort") },
                                singleLine = true,
                                enabled = !loading,
                                visualTransformation = PasswordVisualTransformation(),
                                modifier = Modifier.fillMaxWidth()
                            )

                            Button(
                                onClick = {
                                    appState.api.store.serverUrl = serverUrl
                                    error = null
                                    loading = true
                                    scope.launch {
                                        try {
                                            if (isRegister) {
                                                val token = registrationToken ?: run {
                                                    registerStep = 1
                                                    error = "Bitte zuerst einen Einmal-Key prüfen."
                                                    return@launch
                                                }
                                                appState.register(
                                                    token,
                                                    email.trim(),
                                                    password,
                                                    displayName.trim(),
                                                    householdName.trim().ifBlank { null }
                                                )
                                            } else {
                                                appState.login(email.trim(), password)
                                            }
                                        } catch (e: ApiException) {
                                            if (isRegister && e.statusCode == 400) {
                                                registrationToken = null
                                                registerStep = 1
                                            }
                                            error = e.message
                                        } catch (e: Exception) {
                                            error = e.message ?: if (isRegister) {
                                                "Registrierung fehlgeschlagen"
                                            } else {
                                                "Anmeldung fehlgeschlagen"
                                            }
                                        } finally {
                                            loading = false
                                        }
                                    }
                                },
                                enabled = !loading && email.isNotBlank() && password.length >= 8 &&
                                    (!isRegister || (registrationToken != null && displayName.isNotBlank())),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                if (loading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                } else {
                                    Text(if (isRegister) "Account erstellen" else "Anmelden")
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center
                        ) {
                            TextButton(onClick = { showServerField = !showServerField }) {
                                Icon(Icons.Default.Dns, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.size(6.dp))
                                Text("Server: ${serverUrl.removePrefix("http://")}", style = MaterialTheme.typography.labelMedium)
                            }
                        }

                        if (showServerField) {
                            OutlinedTextField(
                                value = serverUrl,
                                onValueChange = { serverUrl = it },
                                label = { Text("Server-URL (Docker Host)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            IconButton(
                onClick = { appState.toggleDarkMode(isDark) },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp)
            ) {
                Icon(
                    imageVector = if (isDark) Icons.Default.LightMode else Icons.Default.DarkMode,
                    contentDescription = "Design umschalten"
                )
            }
        }
    }
}
