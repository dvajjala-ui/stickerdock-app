package app.stickerdock.ui

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.interaction.MutableInteractionSource
import app.stickerdock.core.Rating
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import app.stickerdock.discover.DiscoverRules
import app.stickerdock.discover.RemoteSticker
import coil3.compose.AsyncImage
import kotlinx.coroutines.CancellationException

private const val RELATED_STICKERS = 30
private const val RELATED_PLACEHOLDERS = 9
private const val MAX_TAGS = 12

/** This page's related rows survive covering it with another entry, and are released when the entry is popped. */
private class StickerRelatedState : ViewModel() {
    var matches by mutableStateOf<Pair<Boolean, List<RemoteSticker>>?>(null)
}

/**
 * A Discover sticker's own page: the sticker large, what can be done with it, and more like it close below. Its tags (each
 * one a search) stay behind a word. A tap or a hold on it likes it. Tapping a related sticker opens that sticker's page
 * on top, so Back returns to this one; holding one shares it.
 */
@Composable
internal fun DiscoverStickerPage(app: AppModel, stickerId: String, onBack: () -> Unit,
                                 onOpenSticker: (RemoteSticker) -> Unit, onSearch: (String) -> Unit) {
    // Opened from a row or the wall, a swipe goes on to the sticker beside it; the row is kept with the page, so Back
    // from a related sticker finds the same one.
    val trail = rememberSaveable(stickerId) { ArrayList(app.discoverUi.trailFor(stickerId)) }
    val pager = rememberPagerState(trail.indexOf(stickerId)) { trail.size }
    LaunchedEffect(pager.settledPage) { if (trail[pager.settledPage] != stickerId) app.discoverUi.noteSwiped() }
    HorizontalPager(pager, Modifier.fillMaxSize(), key = { trail[it] }) { page ->
        StickerPage(app, trail[page], canSwipe = trail.size > 1, onBack, onOpenSticker, onSearch)
    }
}

@Composable
private fun StickerPage(app: AppModel, stickerId: String, canSwipe: Boolean, onBack: () -> Unit,
                        onOpenSticker: (RemoteSticker) -> Unit, onSearch: (String) -> Unit) {
    val client = app.discover
    val ui = app.discoverUi
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    val saveScope = LocalAppScope.current ?: scope
    val adult = app.adultEnabled
    var sticker by remember(stickerId) { mutableStateOf(ui.sticker(stickerId)) }
    var failed by remember(stickerId) { mutableStateOf(false) }
    var gone by remember(stickerId) { mutableStateOf(false) }
    var attempt by remember(stickerId) { mutableIntStateOf(0) }
    LaunchedEffect(stickerId, attempt) {
        if (sticker != null) return@LaunchedEffect
        failed = false
        try {
            val found = ui.search.sticker(stickerId)
            if (found == null) gone = true else { ui.keep(found); sticker = found }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            failed = true
        }
    }
    val current = sticker
    if (current == null) {
        DiscoverPage("Sticker", onBack) {
            when {
                gone -> EmptyState("This sticker isn't available", "It may have been removed. There are plenty more in Discover.",
                    primary = "Back" to onBack)
                failed -> LoadFailed({ attempt++ }, Modifier.padding(Spacing.lg))
                else -> StickerTilePlaceholder(Modifier.padding(Spacing.lg).size(232.dp))
            }
        }
        return
    }
    // An 18+ sticker is not shown, not even blurred at this size, until the viewer has confirmed their age.
    if (current.adult && !adult) {
        DiscoverPage("Sticker", onBack) {}
        AgeGateDialog(onConfirm = { app.setAdult(true) }, onDismiss = onBack)
        return
    }
    val saved = remoteStickerSaved(app, current)
    val listen = rememberListen(app, current)
    val voice = rememberVoice(app)
    var saving by remember(stickerId) { mutableStateOf(false) }

    val relatedState = viewModel(key = stickerId) { StickerRelatedState() }
    val related = relatedState.matches?.takeIf { it.first == adult }?.second
    var relatedFailed by remember(stickerId, adult) { mutableStateOf(false) }
    var relatedAttempt by remember(stickerId) { mutableIntStateOf(0) }
    LaunchedEffect(stickerId, adult, relatedAttempt) {
        relatedFailed = false
        try {
            relatedState.matches = adult to ui.search.relatedStickers(current, adult, RELATED_STICKERS)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            relatedFailed = related == null
        }
    }
    LaunchedEffect(stickerId) { ui.loadLikes(listOf(stickerId)) }
    // Filtered again when drawn: turning 18+ off must clear the row before the new list arrives.
    val more = related?.let { DiscoverRules.stickers(it, adult) }
    var sending by remember { mutableStateOf(false) }
    // A long-pressed related sticker is downloading; kept apart so Send doesn't say "Getting it…" for another sticker.
    var sharingRelated by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var report by remember { mutableStateOf(false) }
    var showTags by remember(stickerId) { mutableStateOf(false) }
    var likes by remember(stickerId) { mutableIntStateOf(0) }
    var adding by remember(stickerId) { mutableStateOf(false) }
    val tags = remember(current.tags) { current.tags.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(MAX_TAGS) }
    val grid = rememberLazyGridState()
    // After process recreation the scroll can be restored before the results arrive. Keep enough rows for that offset.
    val placeholderCount = remember(grid) {
        if (grid.firstVisibleItemIndex > 0 || grid.firstVisibleItemScrollOffset > 0) RELATED_STICKERS else RELATED_PLACEHOLDERS
    }

    // The sticker says what this is; its page needs no name (owner, TODO).
    DiscoverPage("", onBack,
        actions = {
            Box {
                IconButton({ menu = true }) { Icon(Icons.Filled.MoreVert, "More") }
                DropdownMenu(menu, { menu = false }) {
                    DropdownMenuItem({ Text("Report this sticker") }, { menu = false; report = true })
                }
            }
        },
    ) {
        val low = isLowAndWide()
        /** The sticker. Send is right below it, so touching the picture is free to like it. */
        val picture: @Composable () -> Unit = {
            // No tile: the sticker lies on a soft glow that ends before the picture's edge.
            Box(Modifier.size(if (low) 200.dp else 236.dp).clip(RoundedCornerShape(Radius.xl))
                .background(Brush.radialGradient(0f to MaterialTheme.sd.glow, 1f to MaterialTheme.sd.glow.copy(alpha = 0f)))
                .touchToLike(onPlay = listen?.toggle) { likes++; likeRemote(app, current) }, contentAlignment = Alignment.Center) {
                AsyncImage(rememberArt(client.imageUrl(current.filePath), play = !LocalReduceMotion.current), current.spokenName(),
                    Modifier.fillMaxSize().padding(Spacing.md),
                    contentScale = ContentScale.Fit)
                LikeBurst(likes)
            }
        }
        /** Like, Save and Send hang under the sticker and scroll away with it; the tabs stay. */
        val actions: @Composable () -> Unit = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                StickerActions(app, current, LikeText.count(ui.likes[stickerId]), saved, saving, sending,
                    onSave = { SendFirst.saveRemote(app, current, saveScope, snackbar) { saving = it } },
                    onSend = { SendFirst.sendRemote(app, current, scope, snackbar) { sending = it } })
                // What else can be done with it: hear it, take it to WhatsApp, give it your voice.
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    if (listen != null) ListenPill(listen, current.soundMs)
                    QuietButton("Add to WhatsApp", enabled = !adding) { SendFirst.addRemoteToTray(app, current, saveScope, snackbar) { adding = it } }
                    if (voice != null) QuietButton(SoundText.ADD, DockIcons.Mic) { voice(current) }
                }
            }
        }
        LazyVerticalGrid(GridCells.Adaptive(TileMin), Modifier.widthIn(max = WallWidth).fillMaxSize(),
            state = grid,
            contentPadding = gridPadding(Spacing.xl + LocalDockSpace.current, side = DiscoverGridMargin),
            horizontalArrangement = Arrangement.spacedBy(DiscoverGridGap), verticalArrangement = Arrangement.spacedBy(DiscoverGridGap)) {
            item(span = { GridItemSpan(maxLineSpan) }, key = "header") {
                Column(Modifier.bleed(DiscoverGridMargin).padding(horizontal = Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    // Sideways there is no height for the actions under the sticker, and plenty of width beside it.
                    if (low) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.lg), verticalAlignment = Alignment.CenterVertically) {
                        picture()
                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { actions() }
                    } else Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        picture()
                        actions()
                    }
                    if (canSwipe && !ui.swiped) Text("Swipe for the next sticker", Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (current.aiGenerated || current.adult) {
                        Text(listOfNotNull("AI-generated".takeIf { current.aiGenerated }, "18+".takeIf { current.adult }).joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (current.hasSound) Text(ListenText.NOT_WITH_SEND, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FilmLine(current.film, onSearch)
                    // The tags lead to more stickers too, so they wait on this line instead of pushing it down.
                    SectionRow("More like this", action = if (tags.isEmpty()) null else if (showTags) "Hide tags" else "Tags",
                        onAction = { showTags = !showTags })
                    if (showTags) FlowRow(Modifier.fillMaxWidth()) {
                        tags.forEachIndexed { i, tag ->
                            Text(if (i < tags.lastIndex) "$tag," else tag, Modifier.clickable(role = Role.Button) { onSearch(tag) }
                                .padding(end = Spacing.sm, top = Spacing.sm, bottom = Spacing.sm),
                                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    when {
                        relatedFailed -> LoadFailed({ relatedAttempt++ })
                        more != null && more.isEmpty() -> Text("Nothing similar yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            if (more == null && !relatedFailed) items(placeholderCount, key = { "wait-$it" }) { StickerTilePlaceholder() }
            items(more.orEmpty(), key = { it.id }) { s ->
                StickerTile(rememberArt(client.imageUrl(s.filePath), play = false), s.spokenName(), animated = s.animated, sound = s.hasSound,
                    shape = DiscoverTileShape, tint = discoverTileColor(), artPadding = DiscoverArtInset,
                    onClickLabel = StickerGestures.OPEN, onLongClickLabel = StickerGestures.SHARE,
                    onSave = { SendFirst.saveRemote(app, s, scope, snackbar) },
                    onClick = { ui.keep(s, more.orEmpty()); onOpenSticker(s) },
                    onLongClick = { if (!sharingRelated) SendFirst.sendRemote(app, s, scope, snackbar) { sharingRelated = it } })
            }
        }
    }
    if (report) ReportDialog(app, "sticker", current.id, onDismiss = { report = false })
}

/**
 * What to do with the sticker above, always in this order: Like, Send, Save. Send is the one main action. Under the heart
 * stands the number of [likes], or the word while there are too few to count.
 */
@Composable
internal fun StickerActions(app: AppModel, sticker: RemoteSticker, likes: String?, saved: Boolean?, saving: Boolean, sending: Boolean,
                            onSave: () -> Unit, onSend: () -> Unit) {
    val rating = if (sticker.adult) Rating.ADULT else Rating.GENERAL
    val state by remember(app.library, sticker.id, sticker.sha256, rating) {
        app.library.discoverLikedFlow(sticker.id, sticker.sha256, rating)
    }.collectAsState(null)
    val liked = state == true
    Row(Modifier.widthIn(max = 340.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        RoundAction(if (liked) DockIcons.HeartFilled else DockIcons.Heart, likes ?: if (liked) "Liked" else "Like", enabled = state != null,
            semantics = {
                contentDescription = if (liked) "Unlike sticker" else "Like sticker"
                if (likes != null) stateDescription = LikeText.spoken(likes)
            }) { toggleRemoteLike(app, sticker) }
        Button(onSend, Modifier.weight(1f).heightIn(min = 48.dp), enabled = !sending, contentPadding = PaddingValues(horizontal = Spacing.sm),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.sd.accent, contentColor = MaterialTheme.sd.onAccent)) {
            Icon(HomeIcons.Send, null, Modifier.padding(end = Spacing.sm).size(19.dp))
            Text(if (sending) "Getting it…" else "Send", style = MaterialTheme.typography.titleMedium, maxLines = 1)
        }
        RoundAction(DockIcons.Save, if (saved == true) "Saved" else if (saving) "Saving…" else "Save", enabled = saved == false && !saving, onClick = onSave)
    }
}

/** A round button with its word under it, 48 dp wide and easy to hit. */
@Composable
private fun RoundAction(icon: ImageVector, label: String, enabled: Boolean, semantics: SemanticsPropertyReceiver.() -> Unit = {}, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.6f)
    Column(Modifier.widthIn(min = 60.dp).pressScale(interaction).clickable(interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
        .semantics(properties = semantics), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Box(Modifier.size(48.dp).clip(CircleShape).background(MaterialTheme.sd.tile), contentAlignment = Alignment.Center) { Icon(icon, null, Modifier.size(22.dp), tint = color) }
        Text(label, style = MaterialTheme.typography.labelSmall, color = color, maxLines = 1)
    }
}

/** A second choice beside the main one: a quiet pill, as strong to read and never as loud. */
@Composable
internal fun QuietButton(label: String, icon: ImageVector? = null, enabled: Boolean = true, onClick: () -> Unit) {
    Button(onClick, Modifier.heightIn(min = 48.dp), enabled = enabled, contentPadding = PaddingValues(horizontal = Spacing.lg, vertical = Spacing.sm),
        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.sd.tile, contentColor = MaterialTheme.colorScheme.onSurface)) {
        if (icon != null) Icon(icon, null, Modifier.padding(end = Spacing.sm).size(18.dp))
        Text(label, maxLines = 1)
    }
}
