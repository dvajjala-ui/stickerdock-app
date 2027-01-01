package app.stickerdock.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.stickerdock.core.Rating
import app.stickerdock.discover.ForYou
import app.stickerdock.discover.RemoteSticker
import app.stickerdock.discover.StickerTwins
import coil3.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Profile shows an editable local name and avatar, library counts and shortcuts to Mine, WhatsApp and Settings.
 * The optional creator account has its own online identity. The 18+ switch and Settings sit in the Profile top bar.
 */
@Composable
internal fun ProfileScreen(
    app: AppModel,
    modifier: Modifier,
    onOpenWhatsApp: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenMineView: (MineView) -> Unit,
    onOpenVault: () -> Unit,
    onFindReply: () -> Unit,
    onOpenRemoteSticker: (RemoteSticker) -> Unit = {},
    /** Opens the packs by month; null leaves the row out. */
    onOpenPackHistory: (() -> Unit)? = null,
    creatorPanel: (@Composable () -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val sd = MaterialTheme.sd
    val includeAdult = app.adultEnabled
    val packs by remember(includeAdult) { app.library.packsFlow(includeAdult) }.collectAsState(emptyList())
    val likedIds by remember(includeAdult) { app.library.likedDiscoverIdsFlow(includeAdult) }.collectAsState(null)
    val (stickerCount, madeCount) = produceState(0L to 0L, packs.size, likedIds, includeAdult) {
        value = withContext(Dispatchers.Default) {
            runCatching { app.library.countSaved(includeAdult) to app.library.countMade(includeAdult) }.getOrDefault(0L to 0L)
        }
    }.value
    val whatsApp by app.host.whatsApp.collectAsState()
    val readyCount = whatsApp.targets.count { it.ready }
    var editingName by remember { mutableStateOf(false) }
    var monthOpen by rememberSaveable { mutableStateOf(false) }

    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = LocalDockSpace.current)) {
        Row(
            Modifier.fillMaxWidth()
                .background(Brush.verticalGradient(listOf(sd.accent.copy(alpha = 0.24f), colors.background)))
                .padding(horizontal = Spacing.lg, vertical = Spacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Avatar(app, size = 76.dp, onEdit = { editingName = true })
            Column(Modifier.weight(1f)) {
                Text(app.displayName, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            // The collection is what a person has built up here, so its size is the biggest thing on the card.
            if (stickerCount > 0) Column(
                Modifier.clip(RoundedCornerShape(Radius.md)).clickable(role = Role.Button) { onOpenMineView(MineView.STICKERS) }
                    .clearAndSetSemantics { contentDescription = "$stickerCount ${savedWords(stickerCount)}" }
                    .heightIn(min = 48.dp).padding(horizontal = Spacing.sm, vertical = Spacing.xs),
                horizontalAlignment = Alignment.End,
            ) {
                Text(stickerCount.toString(), style = MaterialTheme.typography.displayLarge, fontWeight = FontWeight.Bold, maxLines = 1)
                Text(savedWords(stickerCount), style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
            }
        }

        // Counts — each taps through to the matching view in Mine.
        Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.lg, vertical = Spacing.sm),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Stat(madeCount.toString(), "Made by you", Modifier.weight(1f)) { onOpenMineView(MineView.MADE) }
            Stat(packs.size.toString(), "Packs", Modifier.weight(1f)) { onOpenMineView(MineView.PACKS) }
            Stat((likedIds?.size ?: 0).toString(), "Likes", Modifier.weight(1f)) { onOpenMineView(MineView.LIKED) }
        }

        // The two ways into the library the counts above do not lead to.
        Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.lg, vertical = Spacing.sm),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            TabTile("Sent", DockIcons.Clock, Modifier.weight(1f)) { onOpenMineView(MineView.SENT) }
            TabTile("Vault", DockIcons.Lock, Modifier.weight(1f), onClick = onOpenVault)
        }

        Column(Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.sm),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            ProfileRow("WhatsApp", whatsAppStatus(readyCount, whatsApp.targets.size), DockIcons.Chat, onOpenWhatsApp)
            ProfileRow(HomeText.REPLY_TITLE, "Find a sticker from a message or screenshot", DockIcons.Sparkle, onFindReply)
            if (FeatureReady.MONTH_RECAP) ProfileRow(MonthRecap.TITLE, "What you used, and a picture to share", DockIcons.Heart) { monthOpen = true }
            if (FeatureReady.PACK_HISTORY) onOpenPackHistory?.let { ProfileRow("Pack history", "Your packs, month by month", DockIcons.Clock, it) }
            ProfileRow("Settings", "Theme, backup, 18+", DockIcons.Settings, onOpenSettings)
            creatorPanel?.invoke()
        }
        if (FeatureReady.STICKER_TWINS && app.discover.configured) TwinsSection(app, onOpenRemoteSticker,
            Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.md))
    }

    if (editingName) EditProfileDialog(app, onDismiss = { editingName = false })
    if (monthOpen) MonthRecapSheet(app) { monthOpen = false }
}

private fun savedWords(count: Long) = if (count == 1L) "sticker saved" else "stickers saved"

/** The words of Profile's twins; tests read them from here. */
internal object TwinText {
    const val TITLE = "Your sticker twins"
    const val LINE = "Discover stickers closest to the ones you send most"
    const val NOTHING_SENT = "Send a few stickers first. The Discover stickers closest to them show up here."
    const val NO_MATCH = "Nothing in Discover comes close to your stickers yet. New ones arrive every day."
    const val OFFLINE = "Couldn't look for twins. Check your connection."
}

/**
 * "Your sticker twins" (owner, 23 Dec): your most sent stickers, each beside the Discover sticker closest to it. A
 * sticker meets a sticker here; it never says anything about other people.
 */
@Composable
private fun TwinsSection(app: AppModel, onOpen: (RemoteSticker) -> Unit, modifier: Modifier) {
    val ui = app.discoverUi
    val adult = app.adultEnabled
    val scope = rememberCoroutineScope()
    val snackbar = LocalSnackbar.current
    var attempt by remember { mutableIntStateOf(0) }
    var sending by remember { mutableStateOf(false) }
    LaunchedEffect(adult, attempt) {
        val (mine, had) = withContext(Dispatchers.Default) {
            app.library.week(0L, adult, StickerTwins.SEEDS).top to OnceSaved.read(app)
        }
        ui.loadTwins(mine, adult, ForYou.day(app.library.nowMillis())) { TasteSource.owns(app, it, had) }
    }
    // Filtered again when drawn: turning 18+ off must clear a pair before the new ones arrive.
    val twins = ui.twins ?: return
    val pairs = twins.pairs.filter { adult || (!it.twin.adult && it.mine.rating != Rating.ADULT) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        SectionRow(TwinText.TITLE)
        if (pairs.isEmpty()) {
            if (twins.failed) LoadFailed({ attempt++ }, text = TwinText.OFFLINE)
            else Text(if (twins.nothingSent) TwinText.NOTHING_SENT else TwinText.NO_MATCH,
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            return@Column
        }
        Text(TwinText.LINE, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        LazyRow(Modifier.bleed(Spacing.lg).padding(top = Spacing.xs), contentPadding = PaddingValues(horizontal = Spacing.lg),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            items(pairs, key = { it.mine.id }) { (mine, twin) ->
                Row(Modifier.clip(RoundedCornerShape(Radius.lg)).background(MaterialTheme.colorScheme.surfaceContainer).padding(Spacing.sm),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    TwinHalf("Yours") {
                        AsyncImage(app.model(mine), mine.title, Modifier.size(84.dp).padding(6.dp), contentScale = ContentScale.Fit)
                    }
                    TwinHalf("Twin") {
                        StickerTile(app.discover.imageUrl(twin.filePath), twin.spokenName(), Modifier.size(84.dp),
                            animated = twin.animated, sound = twin.hasSound, onClickLabel = StickerGestures.OPEN, onLongClickLabel = StickerGestures.SHARE,
                            onSave = { SendFirst.saveRemote(app, twin, scope, snackbar) },
                            onClick = { ui.keep(twin); onOpen(twin) },
                            onLongClick = { if (!sending) SendFirst.sendRemote(app, twin, scope, snackbar) { sending = it } })
                    }
                }
            }
        }
    }
}

@Composable
private fun TwinHalf(label: String, sticker: @Composable () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        sticker()
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** A local illustration by default. Tapping the portrait opens the profile editor. */
@Composable
private fun Avatar(app: AppModel, size: Dp, onEdit: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val path by app.host.avatar.collectAsState()
    Box(Modifier.size(size).semantics(mergeDescendants = true) {
        contentDescription = "Edit profile"
    }.clickable(role = Role.Button, onClick = onEdit)) {
        Box(Modifier.fillMaxSize().clip(CircleShape)) {
            val photo = path
            if (photo == null) ProfilePortrait(app.defaultAvatar, Modifier.fillMaxSize())
            else AsyncImage(localModel(photo), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
        Box(Modifier.align(Alignment.BottomEnd).size(24.dp).clip(CircleShape).background(colors.surface)
            .padding(4.dp), contentAlignment = Alignment.Center) {
            Icon(DockIcons.Pencil, null, Modifier.fillMaxSize(), tint = colors.onSurface)
        }
    }
}

@Composable
private fun Stat(value: String, label: String, modifier: Modifier, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier.clip(RoundedCornerShape(Radius.md)).background(colors.surfaceContainer)
            .clickable(role = Role.Button, onClick = onClick)
            .clearAndSetSemantics { contentDescription = "$value $label" }
            .padding(vertical = Spacing.md),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
    }
}

/** An icon and a word side by side, opening one face of the library. */
@Composable
private fun TabTile(label: String, icon: ImageVector, modifier: Modifier, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier.clip(RoundedCornerShape(Radius.md)).background(colors.surfaceContainer)
            .clickable(role = Role.Button, onClick = onClick).semantics(mergeDescendants = true) {}
            .heightIn(min = 48.dp).padding(horizontal = Spacing.md, vertical = Spacing.sm),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(20.dp), tint = colors.onSurface)
        Text(label, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun ProfileRow(title: String, subtitle: String, icon: ImageVector, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.md)).background(colors.surfaceContainer)
            .clickable(role = Role.Button, onClick = onClick).semantics(mergeDescendants = true) {}
            .padding(horizontal = Spacing.md, vertical = Spacing.md),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(Radius.sm)).background(colors.surfaceContainerLowest),
            contentAlignment = Alignment.Center) { Icon(icon, null, Modifier.size(22.dp), tint = colors.onSurface) }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(DockIcons.ChevronRight, null, Modifier.size(20.dp), tint = colors.onSurfaceVariant)
    }
}

/** Edit profile (Sticker.ly's Edit Profile): the display name, and change or remove the photo. */
@Composable
private fun EditProfileDialog(app: AppModel, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf(app.displayName) }
    val avatar by app.host.avatar.collectAsState()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit profile") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                OutlinedTextField(text, { text = it.take(24) }, singleLine = true, label = { Text("Name") },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done))
                TextButton({ app.host.pickAvatar(); onDismiss() }) { Text(if (avatar == null) "Add photo" else "Change photo") }
                if (avatar != null) TextButton({ app.host.removeAvatar() }) { Text("Remove photo") }
                else TextButton({ app.cycleDefaultAvatar(); onDismiss() }) { Text("Try another illustration") }
            }
        },
        confirmButton = { TextButton({ app.setName(text); onDismiss() }) { Text("Save") } },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } },
    )
}

private fun whatsAppStatus(ready: Int, total: Int): String = when {
    total == 0 -> "No WhatsApp found"
    ready == 0 -> "Tap to set up"
    ready == total -> if (total == 1) "Ready" else "All $total ready"
    else -> "$ready of $total ready"
}
