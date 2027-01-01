package app.stickerdock.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.saveable.SaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import app.stickerdock.core.DeepLink
import app.stickerdock.core.DeepLinkInbox
import app.stickerdock.core.Rating
import app.stickerdock.core.StickerRules
import app.stickerdock.create.DraftText
import app.stickerdock.discover.DiscoverClient
import app.stickerdock.discover.DiscoverSaver
import app.stickerdock.discover.RemotePack
import app.stickerdock.discover.RemoteSticker
import app.stickerdock.host.HostActions
import app.stickerdock.host.ReplyShare
import app.stickerdock.library.Library
import app.stickerdock.library.SoundMarks
import app.stickerdock.library.StickerItem
import app.stickerdock.sync.LikeCounts
import app.stickerdock.sync.SyncManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable

@Serializable object HomeRoute
@Serializable object WelcomeRoute
@Serializable object OnboardingRoute
@Serializable object FindReplyRoute
@Serializable data class PackRoute(val id: String)
@Serializable object SettingsRoute
@Serializable object WhatsAppRoute
@Serializable object DuplicatesRoute
@Serializable object WhatsNewRoute
@Serializable object SyncRoute
@Serializable object MyReportsRoute
/** What packs held each time they went to WhatsApp, by month. */
@Serializable object PackHistoryRoute
/** A Discover pack's page and a Discover sticker's page; each is pushed, so Back steps through what was opened. */
@Serializable data class RemotePackRoute(val id: String)
@Serializable data class RemoteStickerRoute(val id: String)

/** UI-wide state and services. */
class AppModel(val host: HostActions, val library: Library, val discover: DiscoverClient, val sync: SyncManager? = null,
               val reports: MyReports = MyReports(host.prefs, discover, library::nowMillis)) {
    val saver = DiscoverSaver(library, discover)
    val discoverUi = DiscoverUi(discover, host.prefs).apply { likeCounts = LikeCounts(discover)::likeCounts }
    var adultEnabled by mutableStateOf(host.prefs.getBoolean(KEY_ADULT))
        private set
    var vaultOpen by mutableStateOf(false)
    var reduceMotion by mutableStateOf(host.prefs.getBoolean(KEY_REDUCE_MOTION))
        private set
    var themeMode by mutableStateOf(ThemeMode.parse(host.prefs.getString(ThemeMode.KEY)))
        private set
    /** True once a sticker was shared by holding it; from then on no screen explains the gesture (UX review, 9 Dec). */
    var heldToShare by mutableStateOf(host.prefs.getBoolean(KEY_HELD_TO_SHARE))
        private set
    /** The name shown on Profile. Anonymous, local-only; defaults to "You" and the owner can change it (TODO 26). */
    var displayName by mutableStateOf(host.prefs.getString(KEY_NAME)?.takeIf { it.isNotBlank() } ?: "You")
        private set

    var likedPackIds by mutableStateOf(host.prefs.getString("liked_packs").orEmpty().split(',').filter(StickerRules::validIdentifier))
        private set

    fun toggleLikedPack(id: String) {
        if (!StickerRules.validIdentifier(id)) return
        likedPackIds = if (id in likedPackIds) likedPackIds - id else listOf(id) + likedPackIds
        host.prefs.putString("liked_packs", likedPackIds.joinToString(","))
    }

    /** Discover packs the person said "Not for me" to. They leave Discover's lists on this phone; a search still finds them. */
    var hiddenPackIds by mutableStateOf(host.prefs.getString("hidden_packs").orEmpty().split(',').filter(StickerRules::validIdentifier))
        private set

    fun setPackHidden(id: String, hidden: Boolean) {
        if (!StickerRules.validIdentifier(id)) return
        hiddenPackIds = if (hidden) (listOf(id) + (hiddenPackIds - id)).take(MAX_HIDDEN_PACKS) else hiddenPackIds - id
        host.prefs.putString("hidden_packs", hiddenPackIds.joinToString(","))
    }

    var defaultAvatar by mutableStateOf(profilePortrait(host.prefs))
        private set

    fun cycleDefaultAvatar() {
        defaultAvatar = nextPortrait(defaultAvatar)
        host.prefs.putString(PROFILE_PORTRAIT, defaultAvatar.toString())
    }

    fun model(item: StickerItem): Any = localModel(library.files.path(item.id))

    fun setName(name: String) {
        val cleaned = name.trim().take(24).ifBlank { "You" }
        host.prefs.putString(KEY_NAME, cleaned)
        displayName = cleaned
    }

    fun setAdult(enabled: Boolean) {
        host.prefs.putBoolean(KEY_ADULT, enabled)
        adultEnabled = enabled
    }

    fun setReducedMotion(enabled: Boolean) {
        host.prefs.putBoolean(KEY_REDUCE_MOTION, enabled)
        reduceMotion = enabled
    }

    fun noteHeldToShare() {
        if (heldToShare) return
        host.prefs.putBoolean(KEY_HELD_TO_SHARE, true)
        heldToShare = true
    }

    fun setTheme(mode: ThemeMode) {
        host.prefs.putString(ThemeMode.KEY, mode.name)
        themeMode = mode
        ThemeModeState.mode = mode
    }

    companion object {
        const val KEY_ADULT = "adult_enabled"
        const val KEY_WELCOME = "paper_welcome_seen"
        const val KEY_PACK_CELEBRATION = "first_pack_save_shown"
        const val KEY_REDUCE_MOTION = "reduce_motion"
        const val KEY_HELD_TO_SHARE = "held_to_share"
        const val KEY_NAME = "profile_name"
    }
}

val LocalSnackbar = staticCompositionLocalOf { SnackbarHostState() }

/** The whole app's scope, for work that must outlive the page that started it; null where a screen is drawn alone. */
val LocalAppScope = staticCompositionLocalOf<CoroutineScope?> { null }

/** The oldest go first past this many, so the list never grows without end. */
private const val MAX_HIDDEN_PACKS = 1_000

/** The words of "Not for me" on a Discover pack. */
object HidePackText {
    const val HIDE = "Not for me"
    const val SHOW = "Show this pack again"
    const val HIDDEN = "Hidden. You'll only see this pack if you search for it."
    const val SHOWN = "This pack is back in Discover."
}

/** Hides [id] from Discover's lists and offers Undo. [CoroutineScope] must outlive the page that asks. */
internal fun CoroutineScope.hidePack(app: AppModel, snackbar: SnackbarHostState, id: String) {
    app.setPackHidden(id, true)
    notify(snackbar, HidePackText.HIDDEN) { app.setPackHidden(id, false) }
}

/** Shows [message]; when [undo] is given, offers an Undo action. */
fun CoroutineScope.notify(snackbar: SnackbarHostState, message: String, undo: (() -> Unit)? = null) =
    notifyAction(snackbar, message, if (undo != null) "Undo" else null, undo)

/** Shows [message] with an optional [actionLabel] that runs [action]. */
fun CoroutineScope.notifyAction(snackbar: SnackbarHostState, message: String, actionLabel: String?, action: (() -> Unit)?) = launch {
    snackbar.currentSnackbarData?.dismiss()
    // With an action Material's default is "stay until dismissed"; an Undo that never leaves hides the screen's bottom.
    val result = snackbar.showSnackbar(message, actionLabel = actionLabel, withDismissAction = actionLabel == null,
        duration = if (actionLabel != null) androidx.compose.material3.SnackbarDuration.Long else androidx.compose.material3.SnackbarDuration.Short)
    if (result == androidx.compose.material3.SnackbarResult.ActionPerformed) action?.invoke()
}

/**
 * [dark] forces a theme (tests, previews); by default the user's Appearance choice applies, and "Auto"
 * follows the system. [reports] is the app's one list of reports, which outlives this screen; tests and previews leave
 * it out, and the screen then has its own.
 */
@Composable
fun StickerDockRoot(
    host: HostActions,
    library: Library,
    discover: DiscoverClient,
    dark: Boolean? = null,
    creatorPanel: (@Composable () -> Unit)? = null,
    sync: SyncManager? = null,
    reports: MyReports? = null,
) {
    val own = rememberCoroutineScope()
    val app = remember(host, library, discover, sync, reports) {
        AppModel(host, library, discover, sync, reports ?: MyReports(host.prefs, discover, library::nowMillis, own))
    }
    LaunchedEffect(sync) { sync?.watch() }
    LaunchedEffect(app) { ThemeModeState.mode = app.themeMode }
    LaunchedEffect(host) {
        host.importProgress.collect { progress ->
            // A new import can finish before the person returns to Mine.
            if (progress?.running == true && host.prefs.getString(KEY_IMPORT_DISMISSED) != null) {
                host.prefs.putString(KEY_IMPORT_DISMISSED, null)
            }
        }
    }
    val isDark = dark ?: app.themeMode.isDark(isSystemInDarkTheme())
    LaunchedEffect(isDark) { host.applySystemBars(isDark) }
    StickerDockTheme(isDark) {
        val nav = rememberNavController()
        val tabs = rememberSaveableStateHolder()
        val snackbar = remember { SnackbarHostState() }
        val scope = rememberCoroutineScope()
        // How a report ended whose dialog was gone by then. It is crossed off only once it was shown, so a screen that is
        // built anew in between says it again.
        LaunchedEffect(app.reports) {
            while (true) {
                val words = snapshotFlow { app.reports.untold.firstOrNull() }.filterNotNull().first()
                snackbar.currentSnackbarData?.dismiss()
                snackbar.showSnackbar(words, withDismissAction = true, duration = androidx.compose.material3.SnackbarDuration.Long)
                app.reports.told(words)
            }
        }
        val startDestination = remember(host) {
            if (host.prefs.getBoolean(AppModel.KEY_WELCOME)) HomeRoute else WelcomeRoute
        }
        // The app opens on Discover, which starts with what is ready to send. Without a feed there is only the library.
        val firstTab = if (discover.configured) HomeTab.DISCOVER else HomeTab.HOME
        var tab by rememberSaveable { mutableStateOf(firstTab) }
        var packsRequest by rememberSaveable { mutableIntStateOf(0) }
        // Which view Mine opens into when a Profile tile or count is tapped; read once each time packsRequest bumps.
        var mineRequestView by rememberSaveable { mutableStateOf(MineView.PACKS) }
        var askVault by remember { mutableStateOf(false) }
        var firstSavedPack by rememberSaveable { mutableStateOf<String?>(null) }
        var replyShare by remember(host) { mutableStateOf<ReplyShare?>(null) }
        LaunchedEffect(app.vaultOpen) { if (!app.vaultOpen) tabs.removeState("vault") }
        val openPack: (String) -> Unit = { nav.navigate(PackRoute(it)) }
        val openSettings = { nav.navigate(SettingsRoute) }
        val goBack: () -> Unit = { nav.popBackStack() }
        val enter: (HomeTab) -> Unit = { target ->
            host.prefs.putBoolean(AppModel.KEY_WELCOME, true)
            tab = target
            nav.navigate(HomeRoute) { popUpTo<WelcomeRoute> { inclusive = true } }
        }
        // Back to Home from wherever we are. Already there, nothing needs popping, and a pop that removes nothing
        // must not be read as "Home is missing" and open a second Home on top of the first.
        val backToHome: (HomeTab) -> Unit = { ifAbsent ->
            val atHome = nav.currentBackStackEntry?.destination?.hasRoute<HomeRoute>() == true
            if (!atHome && !nav.popBackStack<HomeRoute>(inclusive = false)) enter(ifAbsent)
        }
        val showHome: (HomeTab) -> Unit = { target ->
            tab = target
            backToHome(target)
        }
        // A Profile tile or count opens Mine straight into one view (all stickers, packs, or Liked).
        val openMineView: (MineView) -> Unit = { view ->
            mineRequestView = view
            packsRequest++
            tab = HomeTab.MINE
        }
        // WhatsApp setup moved off the bottom bar (TODO 26) into a pushed page reached from the Profile WhatsApp row
        // and from Settings. Guard against stacking a second copy when one is already on top.
        val openWhatsApp: () -> Unit = {
            if (nav.currentDestination?.hasRoute<WhatsAppRoute>() != true) nav.navigate(WhatsAppRoute)
        }
        val openFindReply: () -> Unit = {
            if (nav.currentDestination?.hasRoute<FindReplyRoute>() != true) nav.navigate(FindReplyRoute)
        }
        LaunchedEffect(host, nav) {
            host.replyShares.collect { input ->
                val destination = nav.currentDestination
                if (destination?.hasRoute<WelcomeRoute>() == true || destination?.hasRoute<OnboardingRoute>() == true) {
                    backToHome(HomeTab.HOME)
                }
                replyShare = input
                openFindReply()
            }
        }
        // Discover pages. The tapped item is kept so its page draws at once; a second tap on the same one is ignored.
        // A different pack stacks its own page (like stickers), so it opens at the top and Back returns to this one —
        // launchSingleTop reused one page for every pack, which kept the old scroll and made Back skip the last pack.
        val openRemotePack: (RemotePack) -> Unit = { pack ->
            val showingPack = nav.currentBackStackEntry?.takeIf { it.destination.hasRoute<RemotePackRoute>() }
            if (showingPack?.toRoute<RemotePackRoute>()?.id != pack.id) {
                app.discoverUi.keep(pack)
                nav.navigate(RemotePackRoute(pack.id))
            }
        }
        val openRemoteSticker: (RemoteSticker) -> Unit = { sticker ->
            val showingSticker = nav.currentBackStackEntry?.takeIf { it.destination.hasRoute<RemoteStickerRoute>() }
            if (showingSticker?.toRoute<RemoteStickerRoute>()?.id != sticker.id) {
                app.discoverUi.keep(sticker)
                nav.navigate(RemoteStickerRoute(sticker.id))
            }
        }
        // A tag or a category chosen on a Discover page: Discover shows it.
        val showInDiscover: (DiscoverRequest) -> Unit = { request ->
            app.discoverUi.request = request
            showHome(HomeTab.DISCOVER)
        }
        val packSaved: (String) -> Unit = { id ->
            if (host.prefs.getBoolean(AppModel.KEY_PACK_CELEBRATION)) {
                scope.notify(snackbar, "Pack saved")
                openPack(id)
            } else {
                host.prefs.putBoolean(AppModel.KEY_PACK_CELEBRATION, true)
                firstSavedPack = id
            }
        }
        // Add-to-WhatsApp results: plain words, and Try again when WhatsApp refused.
        LaunchedEffect(host) {
            host.addOutcomes.collect { o ->
                scope.notifyAction(snackbar, o.message, if (o.retry) "Try again" else null,
                    if (o.retry) ({ host.addToWhatsApp(o.packId, o.targetId) }) else null)
            }
        }
        // Share links (stickerdock://pack/<id>, or the storefront's ?pack=<id>) arrive through DeepLinkInbox.
        // One effect collects them all. An effect keyed on the link was cancelled by its own consume() (the link going
        // back to null is a new key) while the pack was still being fetched, so a link to a pack that had to be
        // fetched opened nothing.
        LaunchedEffect(app, nav) {
            DeepLinkInbox.pending.collect { link ->
                val pack = link as? DeepLink.Pack ?: return@collect
                DeepLinkInbox.consume(pack)
                val fallback = if (discover.configured) HomeTab.DISCOVER else HomeTab.MINE
                val local = library.packByRemote(pack.id)?.takeIf { it.rating != Rating.ADULT || app.adultEnabled }
                if (local != null) { openPack(local.id); return@collect }
                // A pack already on screen in a list (its sheet's "Open the full page") needs no second fetch.
                val remote = if (!discover.configured) null else app.discoverUi.pack(pack.id) ?: withContext(Dispatchers.Default) {
                    try { discover.pack(pack.id) } catch (cancelled: CancellationException) { throw cancelled } catch (_: Exception) { null }
                }
                if (remote == null) {
                    showHome(fallback)
                    scope.notify(snackbar, "That pack isn't available right now. Here's Discover.")
                } else {
                    // The pack's page opens over the tab the viewer was on, so Back returns there.
                    backToHome(fallback)
                    openRemotePack(remote)
                }
            }
        }
        val heldToShare = remember(app) { { app.noteHeldToShare() } }
        val soundMarks by remember(library) { library.soundMarksFlow() }.collectAsState(SoundMarks())
        CompositionLocalProvider(LocalSnackbar provides snackbar, LocalReduceMotion provides app.reduceMotion,
            LocalHeldToShare provides heldToShare, LocalAppScope provides scope, LocalSoundMarks provides soundMarks) {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            NavHost(nav, startDestination = startDestination) {
                composable<WelcomeRoute> {
                    PaperWelcome(
                        // One short page of moods (and 18+, if wanted) on the way in; enter() pops it with the welcome.
                        onExplore = { if (Onboarding.needed(host.prefs)) nav.navigate(OnboardingRoute) else enter(firstTab) },
                        onImport = { enter(HomeTab.MINE); host.importPhoneFolder() },
                    )
                }
                composable<OnboardingRoute> { OnboardingScreen(app, onDone = { enter(firstTab) }) }
                composable<HomeRoute> {
                    HomeScreen(
                        app, tab, tabs, onSelectTab = {
                            if (it != HomeTab.MINE) app.vaultOpen = false
                            // Discover tapped while it is open: back to the top of the wall.
                            if (it == HomeTab.DISCOVER && tab == it) app.discoverUi.toTop++
                            tab = it
                        }, packsRequest = packsRequest, mineRequestView = mineRequestView,
                        onOpenPack = openPack, onOpenSettings = openSettings,
                        onOpenWhatsApp = openWhatsApp,
                        onFindReply = { replyShare = null; openFindReply() },
                        onOpenRemotePack = openRemotePack, onOpenRemoteSticker = openRemoteSticker,
                        onOpenPackHistory = { nav.navigate(PackHistoryRoute) },
                        onOpenMineView = openMineView, onOpenVault = { askVault = true },
                        creatorPanel = creatorPanel,
                    )
                    if (askVault) AlertDialog(
                        onDismissRequest = { askVault = false },
                        title = { Text("Open private vault?") },
                        text = { Text("Vault stickers can be explicit. They're yours, stay on this phone, and are never shared or synced.") },
                        confirmButton = { TextButton({ app.vaultOpen = true; askVault = false; tab = HomeTab.MINE }) { Text("Open vault") } },
                        dismissButton = { TextButton({ askVault = false }) { Text("Cancel") } },
                    )
                    val saved = firstSavedPack?.let(library::pack)
                    if (saved != null) {
                        PaperPackSaved(saved.name, app.reduceMotion,
                            onOpenPack = { firstSavedPack = null; openPack(saved.id) },
                            onBrowseLibrary = { firstSavedPack = null; openMineView(MineView.PACKS) },
                            onDismiss = { firstSavedPack = null })
                    }
                }
                composable<FindReplyRoute> {
                    val input = replyShare
                    FindReplyScreen(
                        app,
                        onBack = goBack,
                        onBrowse = { showHome(if (app.discover.configured) HomeTab.DISCOVER else HomeTab.MINE) },
                        sharedInput = input,
                        onSharedInputHandled = { if (replyShare === input) replyShare = null },
                    )
                }
                composable<PackRoute> { entry ->
                    // Deleting a pack both pops and makes the pack vanish (which pops again); only pop while this pack
                    // is still on top, or Home is popped too and the screen goes blank (review A18).
                    PackScreen(app, entry.toRoute<PackRoute>().id, onBack = {
                        if (nav.currentBackStackEntry?.id == entry.id) nav.popBackStack()
                    })
                }
                composable<SettingsRoute> {
                    SettingsScreen(app, onBack = goBack, onOpenDuplicates = { nav.navigate(DuplicatesRoute) },
                        onOpenWhatsApp = openWhatsApp, onOpenWhatsNew = { nav.navigate(WhatsNewRoute) }, onOpenSync = { nav.navigate(SyncRoute) },
                        onOpenReports = { nav.navigate(MyReportsRoute) }, onOpenVault = {
                            tab = HomeTab.MINE
                            nav.popBackStack<HomeRoute>(inclusive = false)
                        })
                }
                composable<WhatsAppRoute> {
                    // The WhatsApp tab's jobs live on their own page now (TODO 26), reached from the Profile WhatsApp row
                    // and from Settings. Back returns to whatever opened it.
                    Scaffold(topBar = { PaperAppBar("WhatsApp", onBack = goBack) },
                        containerColor = MaterialTheme.colorScheme.background) { inner ->
                        WhatsAppScreen(app, Modifier.padding(inner).fillMaxSize(), onOpenPack = openPack,
                            onOpenSettings = openSettings, onOpenLibrary = { showHome(HomeTab.MINE) })
                    }
                }
                if (FeatureReady.FIND_DUPLICATES) {
                    composable<DuplicatesRoute> { DuplicatesScreen(app, onBack = goBack) }
                }
                composable<WhatsNewRoute> { WhatsNewScreen(app, onBack = goBack) }
                composable<SyncRoute> { SyncScreen(app, onBack = goBack) }
                composable<MyReportsRoute> { MyReportsScreen(app, onBack = goBack) }
                composable<PackHistoryRoute> { PackHistoryScreen(app, onBack = goBack, onOpenPack = openPack) }
                composable<RemotePackRoute> { entry ->
                    // Only pop while this page is still on top: a double Back must not take Home with it.
                    val back = { if (nav.currentBackStackEntry?.id == entry.id) nav.popBackStack(); Unit }
                    DiscoverPackPage(app, entry.toRoute<RemotePackRoute>().id, onBack = back,
                        onOpenPack = openRemotePack, onOpenSticker = openRemoteSticker, onOpenLocal = openPack,
                        onSaved = { id ->
                            // The saved pack takes this page's place; the first ever save celebrates on Home instead.
                            if (host.prefs.getBoolean(AppModel.KEY_PACK_CELEBRATION)) back()
                            else nav.popBackStack<HomeRoute>(inclusive = false)
                            packSaved(id)
                        },
                        onCategory = { showInDiscover(DiscoverRequest(category = it)) },
                        onSearch = { showInDiscover(DiscoverRequest(query = it)) })
                }
                composable<RemoteStickerRoute> { entry ->
                    // The tabs stay under an opened sticker, so Home and Mine are one tap away. The tab it was opened from
                    // is the open one; tapping it goes back to where that tab was.
                    DockFrame(app, tab, onSelectTab = {
                        if (it != HomeTab.MINE) app.vaultOpen = false
                        showHome(it)
                    }, onFindReply = { replyShare = null; openFindReply() }) { dock ->
                        Box(Modifier.weight(1f)) {
                            DiscoverStickerPage(app, entry.toRoute<RemoteStickerRoute>().id,
                                onBack = { if (nav.currentBackStackEntry?.id == entry.id) nav.popBackStack() },
                                onOpenSticker = openRemoteSticker, onSearch = { showInDiscover(DiscoverRequest(query = it)) })
                            Box(Modifier.align(Alignment.BottomCenter)) { dock() }
                        }
                    }
                }
            }
            }
        }
    }
}

// Owner, 12 Dec (TODO 26): four tabs — Home · Discover · (+) · Mine · Profile — with the Create (+) centred (DockBar
// splits the four evenly around it). MINE is the library (its ProfileScreen wraps LibraryScreen, so every "show my
// stickers" jump and the vault point at MINE). PROFILE is a Sticker.ly-shaped identity page (avatar, name, counts,
// settings); the 18+ switch and Settings gear live only on its top bar. The WhatsApp controls stay on a row on
// Profile and a pushed WhatsAppRoute.
internal enum class HomeTab(val label: String, val title: String) {
    HOME("Home", "Home"), DISCOVER("Discover", "Discover"), MINE("Mine", "Mine"), PROFILE("Profile", "Profile");

    val icon: ImageVector get() = when (this) {
        HOME -> DockIcons.Home
        DISCOVER -> DockIcons.Discover
        MINE -> DockIcons.Library
        PROFILE -> DockIcons.Profile
    }
}

/**
 * The tabs and the + menu around a page: the bar floating over its end, or at its left on a phone held sideways. [page] places the bar it is
 * given; sideways that bar is empty, because the rail stands outside.
 */
@Composable
private fun DockFrame(app: AppModel, tab: HomeTab, onSelectTab: (HomeTab) -> Unit, onFindReply: () -> Unit,
                      page: @Composable RowScope.(dock: @Composable () -> Unit) -> Unit) {
    var createOpen by rememberSaveable { mutableStateOf(false) }
    val avatar by app.host.avatar.collectAsState()
    val items = remember(avatar) {
        HomeTab.entries.map { DockItem(it.name, it.label, it.icon, avatarPath = if (it == HomeTab.PROFILE) avatar else null) }
    }
    val select: (String) -> Unit = { key -> onSelectTab(HomeTab.valueOf(key)) }
    // Sideways the bar stands at the left, so the stickers get the height; the outer padding keeps everything clear of
    // the camera hole and of Android's own buttons, which move to a side as well.
    val side = isLowAndWide()
    Row(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))) {
        if (side) DockRail(items, selected = tab.name, onSelect = select, onCreate = { createOpen = true })
        CompositionLocalProvider(LocalDockSpace provides if (side) 0.dp else dockSpace()) {
            page { if (!side) DockBar(items, selected = tab.name, onSelect = select, onCreate = { createOpen = true }) }
        }
    }
    if (createOpen) CreateSheet(
        whatsAppFolder = app.host.canOpenWhatsAppFolder,
        onDismiss = { createOpen = false },
        onDraft = { createOpen = false; app.host.continueDraft() }.takeIf { remember { app.library.hasDraft() } },
        onPhoto = { createOpen = false; app.host.createFromPhoto() },
        onVideo = { createOpen = false; app.host.createFromVideo() },
        onText = { createOpen = false; app.host.createTextSticker() },
        onFindReply = { createOpen = false; onFindReply() },
        onImport = { createOpen = false; app.host.importImages() },
        onImportArchive = { createOpen = false; onSelectTab(HomeTab.MINE); app.host.importArchives() },
        onWhatsAppFolder = { createOpen = false; onSelectTab(HomeTab.MINE); app.host.importPhoneFolder() },
    )
}

@Composable
private fun HomeScreen(
    app: AppModel,
    tab: HomeTab,
    tabs: SaveableStateHolder,
    onSelectTab: (HomeTab) -> Unit,
    packsRequest: Int,
    mineRequestView: MineView,
    onOpenPack: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenWhatsApp: () -> Unit,
    onFindReply: () -> Unit,
    onOpenRemotePack: (RemotePack) -> Unit,
    onOpenRemoteSticker: (RemoteSticker) -> Unit,
    onOpenPackHistory: () -> Unit,
    onOpenMineView: (MineView) -> Unit,
    onOpenVault: () -> Unit,
    creatorPanel: (@Composable () -> Unit)?,
) {
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    var askAge by remember { mutableStateOf(false) }
    val importProgress by app.host.importProgress.collectAsState()
    val side = isLowAndWide()
    DockFrame(app, tab, onSelectTab, onFindReply) { dock ->
    Scaffold(
        modifier = Modifier.weight(1f),
        topBar = {
            // The 18+ switch and the Settings gear live only on Profile now (owner, 12 Dec): the other tabs get a clean
            // title bar, Sticker.ly-style.
            if (tab == HomeTab.PROFILE) {
                // No screen-name heading (owner: those aren't needed); the 18+ switch and Settings still live here.
                DockTopBar(title = "") {
                    AdultSwitch(app.adultEnabled, onTurnOn = { askAge = true }, onTurnOff = { app.setAdult(false) })
                    IconButton(onOpenSettings) { Icon(DockIcons.Settings, "Settings", tint = MaterialTheme.colorScheme.onSurface) }
                }
            } else if (tab == HomeTab.HOME) {
                // Home starts with search, below the system status bar.
                Spacer(Modifier.windowInsetsPadding(WindowInsets.statusBars))
            } else if (tab == HomeTab.DISCOVER && app.discover.configured) {
                // Discover starts with its search field: a title over it only pushed the stickers down.
                Spacer(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars))
            } else if (tab == HomeTab.MINE && app.vaultOpen) {
                // The vault keeps its label: it says which space the person is in, not just the screen's name.
                DockTopBar(title = "Private vault")
            } else if (tab == HomeTab.MINE) {
                // Mine needs no screen-name heading either; start below the status bar like Home.
                Spacer(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars))
            } else {
                DockTopBar(title = tab.title)
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            Column {
                val activeImport = importProgress?.takeIf { it.running || it.paused }
                if (tab != HomeTab.MINE && activeImport != null) {
                    TextButton(
                        onClick = { onSelectTab(HomeTab.MINE) },
                        modifier = Modifier.fillMaxWidth().then(
                            if (side) Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)) else Modifier,
                        ),
                    ) {
                        Icon(DockIcons.BringIn, null, Modifier.size(20.dp))
                        Text(
                            if (activeImport.paused) "View paused import" else "View import progress",
                            Modifier.padding(start = Spacing.sm),
                        )
                    }
                }
                dock()
            }
        },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { padding ->
        // The page runs on behind the floating bar; its list keeps the bar's height free at its end.
        CompositionLocalProvider(LocalDockSpace provides padding.calculateBottomPadding()) {
        Box(Modifier.padding(top = padding.calculateTopPadding()).consumeWindowInsets(padding).fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            val content = Modifier.widthIn(max = ScreenWidth).fillMaxSize()
            val inVault = tab == HomeTab.MINE && app.vaultOpen
            tabs.SaveableStateProvider(if (inVault) "vault" else tab.name) {
                when (tab) {
                    HomeTab.HOME -> ReactionHome(app, content,
                        onLibrary = onOpenMineView,
                        onDiscover = { words ->
                            if (words != null) app.discoverUi.request = DiscoverRequest(query = words)
                            onSelectTab(HomeTab.DISCOVER)
                        },
                    )
                    HomeTab.DISCOVER -> DiscoverScreen(app, content, scope, onOpenRemotePack, onOpenRemoteSticker)
                    HomeTab.MINE -> LibraryScreen(
                        app, content, onOpenPack, scope, if (inVault) 0 else packsRequest,
                        mineRequestView = mineRequestView,
                        onOpenRemoteSticker = onOpenRemoteSticker,
                        onOpenWhatsApp = onOpenWhatsApp,
                        onOpenRemotePack = onOpenRemotePack,
                    )
                    HomeTab.PROFILE -> ProfileScreen(
                        app, content, onOpenWhatsApp = onOpenWhatsApp, onOpenSettings = onOpenSettings,
                        onOpenMineView = onOpenMineView, onOpenVault = onOpenVault, onFindReply = onFindReply,
                        onOpenRemoteSticker = onOpenRemoteSticker, onOpenPackHistory = onOpenPackHistory,
                        creatorPanel = creatorPanel,
                    )
                }
            }
        }
        }
    }
    }
    if (askAge) AgeGateDialog(onConfirm = { app.setAdult(true); askAge = false }, onDismiss = { askAge = false })
}

/**
 * 18+ humour in the header (owner, 9 Dec: "bring it from Settings to the header"). Turning it on asks for the age
 * confirmation every time; turning it off is one tap. Reads as a switch to TalkBack, 48 dp tall to touch. When on it
 * is in the 18+ magenta, like the 18+ mark on blurred tiles; the AI violet with white text was 2.1:1 in dark mode.
 */
@Composable
internal fun AdultSwitch(on: Boolean, onTurnOn: () -> Unit, onTurnOff: () -> Unit) {
    val sd = MaterialTheme.sd
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier.height(48.dp).padding(horizontal = Spacing.xs)
            .toggleable(on, role = Role.Switch) { want -> if (want) onTurnOn() else onTurnOff() }
            .semantics { contentDescription = "18+ humour"; stateDescription = if (on) "On" else "Off" },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            "18+", Modifier.clip(RoundedCornerShape(Radius.pill))
                .background(if (on) sd.adult else Color.Transparent)
                .border(1.5.dp, if (on) sd.adult else colors.outline, RoundedCornerShape(Radius.pill))
                .padding(horizontal = 12.dp, vertical = 5.dp),
            style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold,
            color = if (on) sd.onAdult else colors.onSurfaceVariant,
        )
    }
}

/** The Create entry: a photo or a short video becomes a sticker, or bring in what's already on the phone. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateSheet(
    whatsAppFolder: Boolean,
    onDismiss: () -> Unit,
    onDraft: (() -> Unit)?,
    onPhoto: () -> Unit,
    onVideo: () -> Unit,
    onText: () -> Unit,
    onFindReply: () -> Unit,
    onImport: () -> Unit,
    onImportArchive: () -> Unit,
    onWhatsAppFolder: () -> Unit,
) {
    val sd = MaterialTheme.sd
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = sd.raised) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = Spacing.lg).padding(bottom = Spacing.xxl),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Text("Make a sticker", style = MaterialTheme.typography.headlineSmall)
            if (onDraft != null) CreateRow(DraftText.RESUME, DraftText.RESUME_LINE, DockIcons.Clock, onDraft)
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                // Mango beside ink. Not the AI violet: neither uses AI (screen review 9 Dec).
                CreateTile("Photo", "Cut out + caption", sd.accent, sd.onAccent, DockIcons.Cutout, Modifier.weight(1f), onPhoto)
                CreateTile("Video / GIF", "A moving sticker", sd.ink, sd.onInk, DockIcons.Motion, Modifier.weight(1f), onVideo)
            }
            CreateRow("Text sticker", "Type a line and pick a look. No photo needed", DockIcons.Lettering, onText)
            CreateRow(HomeText.REPLY_TITLE, "Find a sticker from a message or screenshot", DockIcons.Chat, onFindReply)
            CreateRow("Use pictures as they are", "Photos and memes from this phone", DockIcons.Picture, onImport)
            CreateRow("Open a sticker file", "A sticker pack or ZIP from this phone", DockIcons.Archive, onImportArchive)
            if (whatsAppFolder) CreateRow("Bring in WhatsApp stickers", "Pack names come along", DockIcons.BringIn, onWhatsAppFolder)
            else CreateRow(HomeText.FOLDER, HomeText.FOLDER_LINE, DockIcons.BringIn, onWhatsAppFolder)
        }
    }
}

@Composable
private fun CreateTile(title: String, subtitle: String, color: Color, onColor: Color, icon: ImageVector, modifier: Modifier, onClick: () -> Unit) {
    PeelSticker(color, modifier.height(128.dp).clickable(role = Role.Button, onClick = onClick),
        flap = onColor.copy(alpha = 0.55f).compositeOver(color), fold = 20.dp) {
        Column(Modifier.fillMaxSize().padding(Spacing.md), verticalArrangement = Arrangement.SpaceBetween) {
            Icon(icon, null, Modifier.size(34.dp), tint = onColor)
            Column {
                Text(title, style = MaterialTheme.typography.titleLarge, color = onColor)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = onColor)
            }
        }
    }
}

@Composable
private fun CreateRow(title: String, subtitle: String, icon: ImageVector, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.md)).background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = Spacing.md, vertical = Spacing.md),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Box(Modifier.size(44.dp).clip(RoundedCornerShape(Radius.sm)).background(MaterialTheme.colorScheme.surfaceContainerLowest),
            contentAlignment = Alignment.Center) { Icon(icon, null, Modifier.size(26.dp), tint = MaterialTheme.colorScheme.onSurface) }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
