package app.stickerdock.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.stickerdock.core.WhatsNew
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Settings, grouped as the design brief asks: Account, Privacy, Notifications, WhatsApp setup and Advanced.
 * What appears in each group comes from [SettingsLayout] (unit-tested); this file only draws the rows.
 */
@Composable
fun SettingsScreen(
    app: AppModel,
    onBack: () -> Unit,
    onOpenDuplicates: () -> Unit,
    onOpenWhatsApp: () -> Unit,
    onOpenVault: () -> Unit,
    onOpenWhatsNew: () -> Unit = {},
    onOpenSync: () -> Unit = {},
    onOpenReports: () -> Unit = {},
) {
    val host = app.host
    val scope = rememberCoroutineScope()
    var confirmReset by remember { mutableStateOf(false) }
    var resetBusy by remember { mutableStateOf(false) }
    var restoreReset by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { restoreReset = withContext(Dispatchers.Default) { app.library.hasLibraryReset() } }
    var askAge by remember { mutableStateOf(false) }
    var askVault by remember { mutableStateOf(false) }
    var askVaultBackup by remember { mutableStateOf(false) }
    var diagnostics by remember { mutableStateOf<String?>(null) }
    var showGuide by rememberSaveable { mutableStateOf(false) }
    var storageBytes by remember { mutableStateOf<Long?>(null) }
    var digest by remember { mutableStateOf(host.prefs.getBoolean(SettingsLayout.KEY_NOTIFY_DIGEST, SettingsLayout.NOTIFY_DEFAULT)) }
    var showWhatsAppCard by remember { mutableStateOf(!host.prefs.getBoolean(HomeCards.KEY_WHATSAPP_CLOSED)) }
    val unread = WhatsNew.unreadCount(host.prefs.getString(WhatsNew.KEY_SEEN))
    val clipboard = LocalClipboardManager.current
    val syncState = app.sync?.state?.collectAsState()?.value
    val sections = SettingsLayout.sections(app.vaultOpen, host.canExportVault, host.canAutoTag,
        existingSync = syncState?.on == true || syncState?.backupOn == true)
    Scaffold(topBar = { PaperAppBar("Settings", onBack = onBack) }, containerColor = MaterialTheme.colorScheme.background) { inner ->
        Box(Modifier.padding(inner).fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier.widthIn(max = ScreenWidth).fillMaxWidth().verticalScroll(rememberScrollState()).padding(Spacing.lg),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                sections.forEach { section ->
                    SectionHeader(section.group.title, subtitle = section.group.intro)
                    PaperCard(spacing = Spacing.xs) {
                        section.rows.forEachIndexed { index, id ->
                            if (index > 0) HorizontalDivider(Modifier.padding(vertical = Spacing.xs))
                            when (id) {
                                SettingId.SYNC -> ActionRow(id, onClick = onOpenSync)
                                SettingId.BACKUP_EXPORT -> ActionRow(id, onClick = host::exportBackup)
                                SettingId.BACKUP_RESTORE -> ActionRow(id, onClick = host::importArchives)
                                SettingId.LIBRARY_RESET -> {
                                    if (resetBusy) Text("Working…", Modifier.padding(horizontal = Spacing.xs, vertical = Spacing.sm))
                                    else if (restoreReset) {
                                        Column(Modifier.fillMaxWidth().padding(vertical = Spacing.xs), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                                            Text("Saved backup ready", style = MaterialTheme.typography.titleSmall)
                                            Text("You can restore your cleared stickers for 30 days, or bring in stickers from your phone.",
                                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                                                TextButton({
                                                    resetBusy = true
                                                    scope.launch {
                                                        val result = withContext(Dispatchers.Default) { runCatching { app.library.restoreLibraryReset() } }
                                                        restoreReset = withContext(Dispatchers.Default) { app.library.hasLibraryReset() }
                                                        resetBusy = false
                                                        host.showMessage(result.fold({ "$it stickers restored" }, { "Couldn't restore the saved backup." }))
                                                    }
                                                }, Modifier.heightIn(min = 48.dp)) { Text("Undo library reset") }
                                                TextButton(host::importPhoneFolder, Modifier.heightIn(min = 48.dp)) { Text("Bring in stickers") }
                                            }
                                        }
                                    } else ActionRow(id) { confirmReset = true }
                                }
                                SettingId.BACKUP_VAULT -> ActionRow(id) { askVaultBackup = true }
                                SettingId.ADULT -> SwitchRow(id, app.adultEnabled) { on -> if (on) askAge = true else app.setAdult(false) }
                                SettingId.VAULT -> SwitchRow(id, app.vaultOpen) { on -> if (on) askVault = true else app.vaultOpen = false }
                                SettingId.NOTIFY_DIGEST -> SwitchRow(id, digest) { on ->
                                    digest = on
                                    host.prefs.putBoolean(SettingsLayout.KEY_NOTIFY_DIGEST, on)
                                }
                                SettingId.WHATS_NEW -> ActionRow(id, badge = if (unread > 0) "$unread new" else null, onClick = onOpenWhatsNew)
                                SettingId.WHATSAPP_SETUP -> ActionRow(id, onClick = onOpenWhatsApp)
                                SettingId.KEYBOARD -> ActionRow(id, onClick = host::openKeyboardSettings)
                                SettingId.KEYBOARD_TEST -> ActionRow(id, onClick = host::openKeyboardTest)
                                SettingId.THEME -> ThemeRow(app)
                                SettingId.REDUCE_MOTION -> SwitchRow(id, app.reduceMotion, app::setReducedMotion)
                                SettingId.HOME_CARDS -> SwitchRow(id, showWhatsAppCard) { on ->
                                    showWhatsAppCard = on
                                    host.prefs.putBoolean(HomeCards.KEY_WHATSAPP_CLOSED, !on)
                                }
                                SettingId.DUPLICATES -> ActionRow(id, onClick = onOpenDuplicates)
                                SettingId.LIBRARY_STORAGE -> ActionRow(id) {
                                    storageBytes = app.library.libraryStickerBytes()
                                }
                                SettingId.HOW_IT_WORKS -> ActionRow(id) { showGuide = true }
                                SettingId.MY_REPORTS -> ActionRow(id, onClick = onOpenReports)
                                SettingId.AUTO_TAG -> AutoTagRow(app)
                                SettingId.DIAGNOSTICS -> ActionRow(id) { diagnostics = host.diagnostics() }
                            }
                        }
                    }
                }
                Text("StickerDock ${host.appVersion}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    if (showGuide) AlertDialog(
        onDismissRequest = { showGuide = false },
        title = { Text("How it works") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text("Open a sticker and tap Send to share it.")
                Text("Use Discover to find stickers. Tap Save to keep one in Mine.")
                Text("Tap Create to make a sticker from a photo, a video or text.")
                Text("Open a pack in Mine and tap Add to WhatsApp to use it there.")
            }
        },
        confirmButton = { TextButton({ showGuide = false }) { Text("Close") } },
    )
    storageBytes?.let { bytes ->
        val size = when {
            bytes >= 1_000_000_000 -> "${bytes / 100_000_000 / 10}.${bytes / 100_000_000 % 10} GB"
            bytes >= 1_000_000 -> "${bytes / 100_000 / 10}.${bytes / 100_000 % 10} MB"
            bytes >= 1_000 -> "${bytes / 100 / 10}.${bytes / 100 % 10} KB"
            else -> "$bytes bytes"
        }
        AlertDialog(
            onDismissRequest = { storageBytes = null },
            title = { Text("Sticker storage") },
            text = { Text("Stickers in Mine use $size on this phone.") },
            confirmButton = { TextButton({ storageBytes = null }) { Text("Close") } },
        )
    }
    if (confirmReset) AlertDialog(
        onDismissRequest = { confirmReset = false },
        title = { Text("Clear my stickers?") },
        text = { Text("We’ll check the backup before clearing this library. It stays on this phone for 30 days so you can undo it (uses extra storage until then). Your private vault stays here.") },
        confirmButton = {
            TextButton({
                confirmReset = false
                resetBusy = true
                scope.launch {
                    val result = withContext(Dispatchers.Default) { runCatching { app.library.clearLibraryWithBackup() } }
                    restoreReset = withContext(Dispatchers.Default) { app.library.hasLibraryReset() }
                    resetBusy = false
                    host.showMessage(result.fold(
                        { "$it stickers cleared" },
                        { error ->
                            if (restoreReset) "Restore the saved backup before clearing again."
                            else error.message?.takeIf { it.isNotBlank() } ?: "Couldn't check the backup. Your stickers are still here."
                        },
                    ))
                }
            }) { Text("Back up and clear") }
        },
        dismissButton = { TextButton({ confirmReset = false }) { Text("Cancel") } },
    )
    if (askAge) AgeGateDialog(onConfirm = { app.setAdult(true); askAge = false }, onDismiss = { askAge = false })
    if (askVault) AlertDialog({ askVault = false }, title = { Text("Open private vault?") },
        text = { Text("Vault stickers can be explicit. They're yours, stay on this phone, and are never shared or synced.") },
        confirmButton = { TextButton({ app.vaultOpen = true; askVault = false; onOpenVault() }) { Text("Open vault") } },
        dismissButton = { TextButton({ askVault = false }) { Text("Cancel") } })
    if (askVaultBackup) AlertDialog({ askVaultBackup = false }, title = { Text("Include the private vault?") },
        text = {
            Text("This backup will also hold your vault stickers, so you can move them to a new phone. Anyone who " +
                "gets the file can open them. Keep it somewhere private.")
        },
        confirmButton = { TextButton({ askVaultBackup = false; host.exportBackupWithVault() }) { Text("Export with vault") } },
        dismissButton = { TextButton({ askVaultBackup = false }) { Text("Cancel") } })
    diagnostics?.let { text ->
        AlertDialog({ diagnostics = null }, title = { Text("Details for support") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    Text("If something isn't working, copy this and send it to us. It helps us see what's going on.",
                        style = MaterialTheme.typography.bodyMedium)
                    Text(text, Modifier.verticalScroll(rememberScrollState()), fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = { TextButton({ clipboard.setText(AnnotatedString(text)); diagnostics = null }) { Text("Copy") } },
            dismissButton = { TextButton({ diagnostics = null }) { Text("Close") } })
    }
}

/** Auto (as the phone) / Light / Dark, applied instantly. */
@Composable
private fun ThemeRow(app: AppModel) {
    Column(Modifier.padding(vertical = Spacing.xs), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Text(SettingId.THEME.title, fontWeight = FontWeight.SemiBold)
        PillTabs(ThemeMode.entries, app.themeMode, { it.label }, app::setTheme)
    }
}

/** Progress of on-device reading of words on stickers (search for stickers that arrived without any). */
@Composable
private fun AutoTagRow(app: AppModel) {
    var progress by remember { mutableStateOf(app.library.autoTagProgress()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(3_000)
            progress = withContext(Dispatchers.Default) { app.library.autoTagProgress() }
        }
    }
    Column(Modifier.padding(vertical = Spacing.xs), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(SettingId.AUTO_TAG.title, fontWeight = FontWeight.SemiBold)
        Text(
            if (progress.remaining == 0) "Read on all ${progress.total} stickers, so search finds them by their text."
            else "Read on ${progress.done} of ${progress.total}. The phone reads the rest in the background (on device, " +
                "nothing is uploaded), so search can find stickers by the words printed on them.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (progress.remaining > 0) TextButton(app.host::startAutoTagging) { Text("Read now") }
    }
}

/** A tappable row: plain title, one-sentence summary, optional "N new" badge. */
@Composable
private fun ActionRow(id: SettingId, badge: String? = null, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().sizeIn(minHeight = 48.dp).clickable(role = Role.Button, onClick = onClick).padding(vertical = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Column(Modifier.weight(1f)) {
            Text(id.title, fontWeight = FontWeight.SemiBold)
            Text(id.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (badge != null) Badge(badge, MaterialTheme.sd.accentSoft, MaterialTheme.sd.onAccentSoft)
    }
}

/** A switch row. The in-context [SettingId.detail] explanation sits under the summary. */
@Composable
private fun SwitchRow(id: SettingId, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().sizeIn(minHeight = 48.dp).toggleable(checked, role = Role.Switch, onValueChange = onChange)
            .padding(vertical = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(id.title, fontWeight = FontWeight.SemiBold)
            Text(id.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            id.detail?.let { RowDetail(it, id.more) }
        }
        Switch(checked, onCheckedChange = null)
    }
}

/**
 * A row's [detail]: shown at once, or behind a [more] link that opens it (screen review 9 Dec: two paragraphs under the
 * vault switch were too many). The link is a button of its own, so tapping it never flips the row's switch.
 */
@Composable
private fun RowDetail(detail: String, more: String?) {
    var open by rememberSaveable(detail) { mutableStateOf(false) }
    if (open || more == null) {
        Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    } else {
        TextButton({ open = true }, contentPadding = PaddingValues(horizontal = 0.dp, vertical = Spacing.xs)) {
            Text(more, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
        }
    }
}
