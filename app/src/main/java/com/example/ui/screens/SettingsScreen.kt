package com.example.ui.screens

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.core.database.AuthorizedFolderEntity
import com.example.core.model.BookshelfStyle
import com.example.core.model.ImportMode
import com.example.core.model.ReaderSettings
import com.example.ui.theme.AppThemeMode

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: ReaderSettings,
    bookCount: Int,
    authorizedFolders: List<AuthorizedFolderEntity>,
    privateUnlocked: Boolean,
    onUpdateSettings: ((ReaderSettings) -> ReaderSettings) -> Unit,
    onAddAuthorizedFolder: () -> Unit,
    onRemoveAuthorizedFolder: (String) -> Unit,
    onSetPrivatePin: (String) -> Unit,
    onVerifyPrivatePin: (String) -> Boolean,
    onLockPrivateLibrary: () -> Unit,
    onRequestBackupExport: (passphrase: String) -> Unit,
    onRequestBackupRestore: (passphrase: String) -> Unit,
    onClearHistory: () -> Unit
) {
    var showBackupDialog by remember { mutableStateOf(false) }
    var showRestoreDialog by remember { mutableStateOf(false) }
    var showPinDialog by remember { mutableStateOf(false) }
    var showUnlockDialog by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            Column {
                Text("Settings", style = MaterialTheme.typography.headlineLarge)
                Text(
                    "Appearance, storage, privacy & encrypted portable backups",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Application Theme (independent of book reading theme)
        item {
            SettingsCard("Application Theme") {
                Text(
                    "Customize the library chrome independently of your book paper theme.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    AppThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.appThemeId == mode.id,
                            onClick = { onUpdateSettings { it.copy(appThemeId = mode.id) } },
                            label = { Text(mode.displayName) }
                        )
                    }
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Text("Bookshelf Surface", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    BookshelfStyle.entries.forEach { style ->
                        FilterChip(
                            selected = settings.bookshelfStyleId == style.id,
                            onClick = { onUpdateSettings { it.copy(bookshelfStyleId = style.id) } },
                            label = { Text(style.displayName) }
                        )
                    }
                }
            }
        }

        // Import & Authorized Folders
        item {
            SettingsCard("Import & Library Folders") {
                Text("Default Import Mode", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ImportMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.defaultImportMode == mode,
                            onClick = { onUpdateSettings { it.copy(defaultImportMode = mode) } },
                            label = { Text(mode.displayName) }
                        )
                    }
                }
                Text(
                    settings.defaultImportMode.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Authorized Folders (${authorizedFolders.size})", style = MaterialTheme.typography.titleSmall)
                    TextButton(onClick = onAddAuthorizedFolder) {
                        Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Authorize")
                    }
                }
                if (authorizedFolders.isEmpty()) {
                    Text(
                        "No folders authorized yet. Apex Reader uses scoped Android Storage Access Framework rather than broad storage permissions.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    authorizedFolders.forEach { folder ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(folder.displayName, style = MaterialTheme.typography.bodyMedium)
                                Text("${folder.bookCount} supported files discovered", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { onRemoveAuthorizedFolder(folder.treeUri) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Remove folder")
                            }
                        }
                    }
                }
            }
        }

        // Private Library & Security
        item {
            SettingsCard("Private Library & Privacy") {
                val hasPin = settings.privatePinHash.isNotBlank()
                Text(
                    if (hasPin) {
                        if (privateUnlocked) "Private library is currently UNLOCKED." else "Private books are hidden behind your PIN."
                    } else {
                        "Set a PIN to hide private books from your Home and Library views."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { showPinDialog = true }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (hasPin) "Change / Clear PIN" else "Set Private PIN")
                    }
                    if (hasPin) {
                        Button(
                            onClick = { if (privateUnlocked) onLockPrivateLibrary() else showUnlockDialog = true },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(if (privateUnlocked) Icons.Filled.Lock else Icons.Filled.LockOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (privateUnlocked) "Lock Now" else "Unlock")
                        }
                    }
                }
            }
        }

        // AES-256-GCM Encrypted Backup & Restore
        item {
            SettingsCard("Encrypted Backup & Restore") {
                Text(
                    "Export or restore your library catalog, reading positions, bookmarks, highlights, notes, vocabulary, and reading sessions encrypted with AES-256-GCM + PBKDF2.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { showBackupDialog = true },
                        modifier = Modifier.weight(1f).testTag("settings_backup_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Filled.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Create Backup")
                    }
                    OutlinedButton(
                        onClick = { showRestoreDialog = true },
                        modifier = Modifier.weight(1f).testTag("settings_restore_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Restore")
                    }
                }
            }
        }

        // Accessibility & Preferences
        item {
            SettingsCard("Accessibility & Reading Preferences") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Reduced Motion", style = MaterialTheme.typography.titleSmall)
                        Text("Use instant page transitions instead of curl animations", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = settings.reducedMotion,
                        onCheckedChange = { c -> onUpdateSettings { it.copy(reducedMotion = c) } }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Reading Milestones", style = MaterialTheme.typography.titleSmall)
                        Text("Show optional reading achievements in Statistics", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = settings.achievementsEnabled,
                        onCheckedChange = { c -> onUpdateSettings { it.copy(achievementsEnabled = c) } }
                    )
                }
                TextButton(onClick = { showClearConfirm = true }) {
                    Text("Clear Reading Session History", color = MaterialTheme.colorScheme.error)
                }
            }
        }

        // About & Diagnostics
        item {
            SettingsCard("About Apex Reader") {
                Text("Apex Reader · Every Book. Every Page. Your World.", style = MaterialTheme.typography.titleSmall)
                Text(
                    "100% offline-first native Android PDF & EPUB reader. Zero advertisements, zero tracking, no mandatory accounts.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "Diagnostics: $bookCount indexed books · Android API ${Build.VERSION.SDK_INT} · Room SQLite + Native PdfRenderer + EPUB 3 Engine",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }

    if (showBackupDialog) {
        var pass by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showBackupDialog = false },
            title = { Text("Encrypt Backup (AES-256-GCM)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Choose a passphrase (min 4 characters) to protect your backup archive.", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = pass,
                        onValueChange = { pass = it },
                        label = { Text("Backup Passphrase") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = pass.length >= 4,
                    onClick = {
                        showBackupDialog = false
                        onRequestBackupExport(pass)
                    }
                ) { Text("Choose Destination") }
            },
            dismissButton = { TextButton(onClick = { showBackupDialog = false }) { Text("Cancel") } }
        )
    }

    if (showRestoreDialog) {
        var pass by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showRestoreDialog = false },
            title = { Text("Restore Encrypted Backup") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Enter the passphrase used when creating your Apex Reader backup.", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = pass,
                        onValueChange = { pass = it },
                        label = { Text("Backup Passphrase") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = pass.length >= 4,
                    onClick = {
                        showRestoreDialog = false
                        onRequestBackupRestore(pass)
                    }
                ) { Text("Select Backup File") }
            },
            dismissButton = { TextButton(onClick = { showRestoreDialog = false }) { Text("Cancel") } }
        )
    }

    if (showPinDialog) {
        var pin by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = { Text("Private Library PIN") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Enter a 4–8 digit PIN, or leave blank and tap Save to disable PIN lock.", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = pin,
                        onValueChange = { pin = it.filter { c -> c.isDigit() }.take(8) },
                        label = { Text("PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSetPrivatePin(pin)
                    showPinDialog = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showPinDialog = false }) { Text("Cancel") } }
        )
    }

    if (showUnlockDialog) {
        var pin by remember { mutableStateOf("") }
        var wrong by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showUnlockDialog = false },
            title = { Text("Unlock Private Library") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = pin,
                        onValueChange = { pin = it.filter { c -> c.isDigit() }.take(8); wrong = false },
                        label = { Text("Enter PIN") },
                        isError = wrong,
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true
                    )
                    if (wrong) Text("Incorrect PIN", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (onVerifyPrivatePin(pin)) showUnlockDialog = false else wrong = true
                }) { Text("Unlock") }
            },
            dismissButton = { TextButton(onClick = { showUnlockDialog = false }) { Text("Cancel") } }
        )
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("Clear Reading History?") },
            text = { Text("This permanently removes recorded reading session logs. Your books, bookmarks, highlights, and notes will not be affected.") },
            confirmButton = {
                Button(onClick = {
                    onClearHistory()
                    showClearConfirm = false
                }) { Text("Clear") }
            },
            dismissButton = { TextButton(onClick = { showClearConfirm = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}
