package app.stickerdock.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.stickerdock.core.ReplyIntent
import app.stickerdock.core.ReplyTone
import app.stickerdock.core.Tags
import app.stickerdock.host.ReplyScreenshot
import app.stickerdock.host.ReplyShare
import app.stickerdock.library.StickerFilter
import app.stickerdock.library.StickerItem
import app.stickerdock.resources.Res
import app.stickerdock.resources.reply_playful
import app.stickerdock.resources.reply_surprised
import app.stickerdock.resources.reply_warm
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource

/** Reactions: in Reply one tap shows your stickers for it (Hinglish and English words both match). */
internal val MOODS = listOf(
    "😂" to "lol", "😤" to "gussa", "🥲" to "sad", "❤️" to "pyaar", "🙄" to "sarcasm", "😮" to "shock",
    "☕" to "chai", "🎉" to "party", "🙏" to "thanks", "😴" to "sleep",
)

/** A library that takes longer than this to answer gets placeholder tiles; a normal start never flashes them. */
private const val SLOW_LIBRARY_MS = 250L

/** By then the last tile of the first screen has sprung up. */
private const val GREETING_MS = 900L

private const val WAITING_ROWS = 3

/** Rows of stickers that answer a message. */
private const val SUGGESTED_ROWS = 3

/** What stands in Reply's box until it is used. */
private const val EXAMPLE_MESSAGE = "Can we move the call to tomorrow?"

/** A message this short that says nothing we know is looked for among the stickers as it stands, like a search. */
private const val SEARCH_WORDS = 3

/** Search answers looked at for a mood's picture. */
private const val MOOD_POOL = 12

/** Reply's words; the tests read them from here. */
internal object ReplyText {
    const val FIELD = "Paste their message"
    const val PRIVATE = "It stays on your phone."
    const val PICTURE = "Add screenshot"
    const val EXAMPLE = "Try an example"
    const val CLEAR = "Clear message"
    const val FIND = "Find stickers"
    const val PICK_LINE = "Choose a line to review and edit"
    const val NO_MATCH = "No sticker of yours says just that. These come close to the tone."
    const val COPY = "Copy reply"
}

/**
 * Reply: what to send back. Paste their message or show a picture of the chat, or pick a mood; the answer is always a sticker of
 * your own. With nothing chosen it shows what is ready to send. Chat text stays in this screen's composition: it is kept out of
 * Android's saved state and never leaves the phone.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun ReplyScreen(
    app: AppModel,
    modifier: Modifier,
    onLibrary: (MineView) -> Unit,
    /** Opens Discover, on a search for the given words when there are any. */
    onDiscover: (String?) -> Unit,
    /** A message or a chat picture another app shared with StickerDock. */
    sharedInput: ReplyShare? = null,
    onSharedInputHandled: () -> Unit = {},
) {
    var message by remember { mutableStateOf("") }
    /** What was read from a chat picture, to choose one line from. */
    var lines by remember { mutableStateOf(emptyList<String>()) }
    /** The message stickers are shown for. Typing on takes the answer away. */
    var asked by remember { mutableStateOf<String?>(null) }
    var tone by rememberSaveable { mutableStateOf(ReplyTone.PLAYFUL) }
    var mood by rememberSaveable { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    var readingPicture by remember { mutableStateOf(false) }
    var pickerJob by remember { mutableStateOf<Job?>(null) }
    val reading = readingPicture || sharedInput is ReplyShare.Screenshot
    val adult = app.adultEnabled
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    val snackbar = LocalSnackbar.current
    val clipboard = LocalClipboardManager.current

    fun write(text: String) { message = text.take(ReplyShare.MESSAGE_LIMIT); asked = null; notice = null; if (text.isNotBlank()) mood = null }
    fun clear() { write(""); lines = emptyList(); mood = null; focus.clearFocus() }
    fun find() { if (message.isNotBlank()) { focus.clearFocus(); lines = emptyList(); notice = null; asked = message.trim() } }
    fun show(result: ReplyScreenshot?) {
        when (result) {
            is ReplyScreenshot.Lines -> { write(""); mood = null; lines = result.values }
            ReplyScreenshot.ModelUnavailable -> notice = "Can't read the text right now. Try again later, or paste the message instead."
            ReplyScreenshot.Unreadable -> notice = "Couldn’t read that image. Try another screenshot or paste a message."
            null -> Unit
        }
    }
    LaunchedEffect(sharedInput) {
        if (sharedInput == null) return@LaunchedEffect
        try {
            pickerJob?.cancelAndJoin()
            clear()
            when (sharedInput) {
                is ReplyShare.Text -> write(sharedInput.value)
                is ReplyShare.Screenshot -> show(app.host.readSharedReplyScreenshot(sharedInput.source))
            }
        } finally {
            onSharedInputHandled()
        }
    }
    // Back takes the message or the mood away before it leaves Reply.
    BackHandler(enabled = message.isNotBlank() || lines.isNotEmpty() || mood != null) { clear() }

    val intent = remember(asked) { asked?.let(ReplyIntent::detect) }
    // A mood is a search of its own, and so is a short message that means nothing we know.
    val term = mood ?: asked?.takeIf { intent == null && it.split(' ').size <= SEARCH_WORDS }.orEmpty()
    // The moods picked on the first-run page lead the row; the rest keep their order.
    val moods = remember(app) { Onboarding.ordered(MOODS, Onboarding.picks(app.host.prefs)) { it.second } }
    // null until the library has answered. The start card is for an empty library, not for one that is still
    // loading: with an empty list as the first value it flashed on every start before the stickers arrived.
    val ready = rememberReady(app, HOME_POOL)
    // Your own sticker for each mood: the same search a tap on the mood runs, so the picture is one of its answers. The
    // newest sticker is only watched as a signal that something in the library changed.
    val faces by remember(adult) {
        val words = MOODS.map { it.second }
        app.library.stickersFlow(StickerFilter(includeAdult = adult, limit = 1)).conflate().map {
            moodFaces(words, words.associateWith { word ->
                app.library.stickers(StickerFilter(query = word, includeAdult = adult, limit = MOOD_POOL, typos = false))
            })
        }.distinctUntilChanged().flowOn(Dispatchers.Default)
    }.collectAsState(null)
    // Each answer carries the term it is for, so "Nothing for …" waits for that term's own answer.
    val found by remember(term, adult) {
        if (term.isBlank()) flowOf(term to emptyList<StickerItem>())
        else app.library.stickersFlow(StickerFilter(query = term, includeAdult = adult, limit = HOME_POOL)).map { term to it }
    }.collectAsState(null)
    val results = found?.second.orEmpty()
    val searched = found?.first == term
    // For a forgiving search: only read while the strict one found nothing. Kept small so the in-memory pass stays cheap.
    val pool by remember(adult, term.isBlank()) {
        if (term.isBlank()) emptyFlow<List<StickerItem>>() else app.library.stickersFlow(StickerFilter(includeAdult = adult, limit = 120))
    }.collectAsState(emptyList())
    val matches = remember(term, results, pool, searched) {
        if (term.isBlank() || !searched || results.isNotEmpty()) results
        else pool.asSequence().filter { Tags.looseMatch(term, "${it.label} ${it.tags} ${it.autoTags} ${it.autoCaption}") }.take(HOME_POOL).toList()
    }
    val open = rememberStickerOpener(app)
    val loaded = ready != null
    // The tiles spring up once, when Reply first has its stickers; coming back finds them in place.
    var greeted by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(loaded) { if (loaded) { delay(GREETING_MS); greeted = true } }
    var slow by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(SLOW_LIBRARY_MS); slow = true }

    val width = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() }.coerceAtMost(ScreenWidth)
    val columns = wallColumns(width.value, margin = Spacing.md, gap = TileGap)
    val cards = remember(ready, columns) { ready.orEmpty().chunked(columns) }
    val list = rememberLazyListState()
    val playing by rememberPlayingCards(list, cards, HomeMotion.HERO)
    val side = Modifier.padding(horizontal = Spacing.md)
    LazyColumn(modifier.fillMaxSize().imePadding(), list, contentPadding = PaddingValues(top = Spacing.sm, bottom = Spacing.xl + LocalDockSpace.current),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        item("message") {
            Column(side, verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                MessageBox(message, ::write, reading, onFind = ::find,
                    onClear = { clear() }.takeIf { message.isNotEmpty() || lines.isNotEmpty() },
                    onExample = { write(EXAMPLE_MESSAGE) }.takeIf { message.isBlank() && lines.isEmpty() },
                    onPicture = {
                        focus.clearFocus()
                        readingPicture = true
                        notice = null
                        pickerJob = scope.launch { try { show(app.host.readReplyScreenshot()) } finally { readingPicture = false } }
                        Unit
                    }.takeIf { app.host.canReadReplyScreenshot })
                notice?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall) }
                if (message.isNotBlank() && asked == null) Button(::find, Modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = !reading,
                    colors = whatsAppButtonColors()) { Text(ReplyText.FIND) }
            }
        }
        if (lines.isNotEmpty()) item("lines") {
            PickLine(lines, side) { line -> focus.clearFocus(); write(line); lines = emptyList(); notice = "Review the line, then tap ${ReplyText.FIND}." }
        }
        val answer = asked
        if (answer != null) {
            item("tones") { ToneRow(tone) { tone = it } }
            if (term.isNotEmpty() && matches.isNotEmpty()) item("results") {
                Column(side, verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    SectionRow(if (results.isEmpty()) "Closest matches" else "Your stickers", action = "Open all", onAction = { onLibrary(MineView.STICKERS) })
                    QuickStickerGrid(app, matches, columns = columns)
                }
            } else if (term.isEmpty() || searched) item("suggestions") {
                key(tone, intent) {
                    Suggestions(app, tone, intent, columns, side, onBrowse = { if (app.discover.configured) onDiscover(null) else onLibrary(MineView.STICKERS) })
                }
            }
            intent?.draft(tone)?.let { words ->
                item("words") {
                    ReplyWords(words, side) { clipboard.setText(AnnotatedString(words)); scope.notify(snackbar, "Reply copied") }
                }
            }
        } else if (lines.isEmpty()) homeSections(loaded, term.isNotEmpty(), !ready.isNullOrEmpty(), app.discover.configured).forEach { section ->
            when (section) {
                HomeSection.MOODS -> item("moods") {
                    MoodRail(app, moods, faces, selected = term.lowercase(), fresh = !greeted) { word ->
                        mood = word.takeIf { !mood.equals(it, ignoreCase = true) }
                        message = ""; notice = null; focus.clearFocus()
                    }
                }
                HomeSection.HERO -> {
                    item("hero") { SectionRow(HomeText.HERO_TITLE, side) }
                    itemsIndexed(cards, key = { i, _ -> heroKey(i) }) { i, row ->
                        HeroCards(app, row, i * columns, columns, playing, fresh = !greeted, side, onOpen = open)
                    }
                }
                HomeSection.WAITING -> if (slow) items(WAITING_ROWS) { BandPlaceholder(0, columns, mixed = false, compact = false) }
                HomeSection.RESULTS -> {
                    if (matches.isNotEmpty()) {
                        if (results.isEmpty()) item("results-title") { SectionRow("Closest matches", side) }
                        item("results") { QuickStickerGrid(app, matches, side, columns = columns) }
                        if (app.discover.configured) item("discover-link") {
                            HomeLink(HomeText.moreInDiscover(term), null, { onDiscover(term) }, side)
                        }
                    } else if (searched) item("no-results") {
                        NoResults(term, app.discover.configured, onDiscover = { onDiscover(term) }, clear = "Show all", onClear = { clear() }, side)
                    }
                }
                HomeSection.START -> item("start") { StartCard(app, side) }
                HomeSection.DISCOVER -> item("discover-link") {
                    HomeLink("Browse Discover", HomeText.DISCOVER_LINE, { onDiscover(null) }, side)
                }
            }
        }
    }
}

/**
 * Reply's one box: their message on top, what else can go in under it. [onExample], [onPicture] and [onClear] are null while they have
 * nothing to do.
 */
@Composable
private fun MessageBox(message: String, onMessage: (String) -> Unit, reading: Boolean, onFind: () -> Unit, onClear: (() -> Unit)?,
                       onExample: (() -> Unit)?, onPicture: (() -> Unit)?) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.lg)).background(MaterialTheme.sd.tile)) {
        Row {
            BasicTextField(
                message, onMessage, Modifier.weight(1f).semantics { contentDescription = ReplyText.FIELD }, enabled = !reading,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface), cursorBrush = SolidColor(MaterialTheme.sd.ink),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { onFind() }),
                maxLines = 4,
                decorationBox = { field ->
                    Box(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = Spacing.lg, vertical = 14.dp)) {
                        if (message.isEmpty()) Text(if (reading) "Reading the picture…" else ReplyText.FIELD,
                            style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant)
                        field()
                    }
                },
            )
            if (onClear != null) IconButton(onClear, enabled = !reading) {
                Icon(Icons.Filled.Clear, ReplyText.CLEAR, Modifier.size(20.dp), tint = colors.onSurfaceVariant)
            }
        }
        FlowRow(Modifier.padding(start = Spacing.md, end = Spacing.md, bottom = Spacing.xs), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            if (onPicture != null) BoxTool(DockIcons.Picture, ReplyText.PICTURE, !reading, onPicture)
            if (onExample != null) BoxTool(null, ReplyText.EXAMPLE, !reading, onExample)
        }
        Text(ReplyText.PRIVATE, Modifier.padding(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.md),
            style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
    }
}

/** A small button inside the box: drawn 36 dp high, 48 dp to touch. */
@Composable
private fun BoxTool(icon: ImageVector?, label: String, enabled: Boolean, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    Box(Modifier.heightIn(min = 48.dp).clickable(interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center) {
        Row(Modifier.pressScale(interaction).heightIn(min = 36.dp).clip(RoundedCornerShape(Radius.pill)).background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(horizontal = Spacing.md), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (icon != null) Icon(icon, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurface)
            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

/** What was read from a chat picture: one line of it is the message to answer. */
@Composable
private fun PickLine(lines: List<String>, modifier: Modifier, onPick: (String) -> Unit) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Text(ReplyText.PICK_LINE, style = MaterialTheme.typography.titleMedium)
        lines.forEach { line ->
            Box(Modifier.fillMaxWidth().clip(TileShape).background(MaterialTheme.sd.tile).clickable(role = Role.Button) { onPick(line) }
                .heightIn(min = 48.dp).padding(horizontal = Spacing.md, vertical = Spacing.sm), contentAlignment = Alignment.CenterStart) {
                Text(line, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

/** How the answer should sound: the same circles as the moods, in their place while a message is being answered. */
@Composable
private fun ToneRow(tone: ReplyTone, onPick: (ReplyTone) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.sm)) {
        ReplyTone.entries.forEach { option ->
            RoundPick(option.title, option == tone, onPick = { onPick(option) }) {
                Image(painterResource(when (option) {
                    ReplyTone.PLAYFUL -> Res.drawable.reply_playful
                    ReplyTone.WARM -> Res.drawable.reply_warm
                    ReplyTone.SURPRISED -> Res.drawable.reply_surprised
                }), null, Modifier.size(40.dp))
            }
        }
    }
}

/** Your stickers that answer the message: what it means first, then how it should sound. */
@Composable
private fun Suggestions(app: AppModel, tone: ReplyTone, intent: ReplyIntent?, columns: Int, modifier: Modifier, onBrowse: () -> Unit) {
    val suggestions: List<StickerItem>? by remember(app.library, tone, intent) {
        val intentWords = intent?.stickerWords.orEmpty()
        val words = (intentWords + tone.keywords).distinct()
        // Exact words only: a near-miss ("call" for "calm") is a wrong suggestion here, not a forgiven typo.
        combine(words.map { app.library.stickersFlow(StickerFilter(query = it, limit = 8, typos = false)) }) { matches ->
            val byWord = matches.map { stickers -> stickers.map { it.id }.toSet() }
            val candidates = matches.take(if (intent == null) matches.size else intentWords.size)
            candidates.flatten().distinctBy { it.id }.sortedByDescending { sticker ->
                byWord.indices.sumOf { index ->
                    if (sticker.id !in byWord[index]) 0 else if (words[index] in intentWords) 4 else 2
                } + if (sticker.favorite) 1 else 0
            }.take(columns * SUGGESTED_ROWS)
        }
    }.collectAsState(initial = null)
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val stickers = suggestions
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        SectionRow(if (intent != null) "Suggested stickers" else "${tone.title} stickers")
        when {
            stickers == null -> Unit
            stickers.isEmpty() -> {
                Text(if (intent == null) "No ${tone.title.lowercase()} stickers in your library yet." else "No close matches in your stickers yet.", color = muted)
                OutlinedButton(onBrowse, Modifier.heightIn(min = 48.dp)) { Text(if (app.discover.configured) "Browse Discover" else "Open your stickers") }
            }
            else -> {
                if (intent == null) Text(ReplyText.NO_MATCH, style = MaterialTheme.typography.bodySmall, color = muted)
                QuickStickerGrid(app, stickers, columns = columns)
            }
        }
    }
}

/** Words to send along, for who would rather type. */
@Composable
private fun ReplyWords(words: String, modifier: Modifier, onCopy: () -> Unit) {
    Row(modifier.fillMaxWidth().clip(TileShape).background(MaterialTheme.sd.tile).padding(start = Spacing.lg, end = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically) {
        Text(words, Modifier.weight(1f).padding(vertical = Spacing.md), style = MaterialTheme.typography.bodyMedium)
        TextButton(onCopy, Modifier.heightIn(min = 48.dp)) { Text(ReplyText.COPY, color = MaterialTheme.colorScheme.onSurface) }
    }
}

/** The empty-library start: two big, plain choices instead of a blank screen. */
@Composable
private fun StartCard(app: AppModel, modifier: Modifier) {
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.lg)).background(MaterialTheme.sd.tile)
            .padding(Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        // Sideways there is no height to spare for it.
        if (!isLowAndWide()) StickerCollage(Modifier.fillMaxWidth().height(196.dp))
        Text(HomeText.START_TITLE, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall)
        Text(if (app.host.canOpenWhatsAppFolder) HomeText.START_LINE else HomeText.START_LINE_FILES,
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        // 48 dp to touch, and a label that needs two lines at a large font gets them (it was cut off at 44 dp, one
        // line); both buttons stay the same height.
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Button(app.host::importPhoneFolder, Modifier.weight(1f).fillMaxHeight().heightIn(min = 48.dp),
                colors = whatsAppButtonColors(),
                contentPadding = PaddingValues(horizontal = Spacing.sm, vertical = Spacing.xs)) {
                Text(if (app.host.canOpenWhatsAppFolder) "Add from WhatsApp" else HomeText.FOLDER, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            OutlinedButton(app.host::createFromPhoto, Modifier.weight(1f).fillMaxHeight().heightIn(min = 48.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                contentPadding = PaddingValues(horizontal = Spacing.sm, vertical = Spacing.xs)) {
                Text("Make one", textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/**
 * Reply's words for your own stickers, kept short (owner, 9 Dec: fewer words). The tests read them from here, so a change of wording
 * is one edit.
 */
internal object HomeText {
    const val START_LINE_FILES = "Add sticker files or pictures, or make one."
    const val FOLDER = "Choose a folder"
    const val FOLDER_LINE = "Pick a folder in Files that holds stickers or pictures"
    const val START_TITLE = "Start your collection"
    const val START_LINE = "Add the stickers on this phone, or make one."
    const val NO_RESULTS = "Try a mood above or another word."
    const val DISCOVER_LINE = "New stickers every day"
    const val HERO_TITLE = "Ready to send"

    /** What TalkBack says for a big sticker's own Send button. */
    fun send(sticker: String) = "Send $sticker"
    fun moreInDiscover(term: String) = "Find more “$term” in Discover"
}

@Composable
private fun NoResults(term: String, discover: Boolean, onDiscover: () -> Unit, clear: String, onClear: () -> Unit, modifier: Modifier) {
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.lg)).background(MaterialTheme.colorScheme.surfaceContainerLow)
        .padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Text("Nothing for “$term” yet", style = MaterialTheme.typography.titleMedium)
        Text(HomeText.NO_RESULTS,
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        // Side by side where they fit, one under the other on a narrow screen or at a large font (they were squeezed
        // into a fixed 40 dp row and the second label was cut).
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            if (discover) Button(onDiscover, Modifier.heightIn(min = 48.dp)) { Text("Search Discover") }
            OutlinedButton(onClear, Modifier.heightIn(min = 48.dp)) { Text(clear) }
        }
    }
}

@Composable
private fun HomeLink(title: String, description: String?, onClick: () -> Unit, modifier: Modifier) {
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.md)).background(MaterialTheme.colorScheme.surfaceContainerLow)
            .clickable(role = Role.Button, onClick = onClick).heightIn(min = 48.dp).padding(Spacing.md),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(Radius.sm)).background(MaterialTheme.colorScheme.surfaceContainerHigh), contentAlignment = Alignment.Center) {
            Icon(DockIcons.Discover, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.onSurface)
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (description != null) Text(description, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(DockIcons.ChevronRight, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * A grid of the user's stickers (a tap opens one, a long press shares it), for the moods and what a message calls for.
 * Lays out in rows, so it can sit in a LazyColumn.
 */
@Composable
internal fun QuickStickerGrid(app: AppModel, stickers: List<StickerItem>, modifier: Modifier = Modifier, columns: Int,
                              /** How many moving ones play at once; the rest show their first frame. */
                              playing: Int = HomeMotion.GRID) {
    val open = rememberStickerOpener(app)
    val live = remember(stickers, playing) { playingIds(stickers, playing) }
    val fill = MaterialTheme.sd.tile
    Column(modifier, verticalArrangement = Arrangement.spacedBy(TileGap)) {
        stickers.chunked(columns).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(TileGap)) {
                row.forEach { sticker ->
                    HomeSticker(app, sticker, Modifier.weight(1f).aspectRatio(1f), sticker.id in live, fill, shape = TileShape) { open(sticker.id) }
                }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}
