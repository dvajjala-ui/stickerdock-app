package app.stickerdock.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.stickerdock.core.LocalDates
import app.stickerdock.core.Rating
import app.stickerdock.discover.SourceCredit
import app.stickerdock.host.Prefs
import app.stickerdock.library.Library
import app.stickerdock.library.StickerItem
import app.stickerdock.library.StickerMonth
import coil3.compose.AsyncImage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * "Your month in stickers" (owner, 9 Dec, TODO 13): what you used and saved in a calendar month, with a picture to share.
 * Home shows last month's card on the first [SHOW_DAYS] days of a month, or until its X; Profile opens it at any time. All
 * of it is worked out on the phone, and nothing leaves it unless the person shares the picture. No streaks, no reminders.
 */
internal object MonthRecap {
    const val KEY_CLOSED = "month_recap_closed"
    const val SHOW_DAYS = 7
    const val MIN_USED = 3
    /** On the picture: one large sticker and four small ones. */
    const val TOP = 5

    /** The month before [month] (202701 gives 202612). */
    fun before(month: Int): Int = if (month % 100 == 1) month - 89 else month - 1

    /** Last month while its card may show, else null. */
    fun due(today: LocalDates.Day): Int? = if (today.day <= SHOW_DAYS) before(today.number / 100) else null

    /** The month for Home's card, or null. Reads the database: call it off the main thread. */
    fun load(prefs: Prefs, library: Library, adult: Boolean): StickerMonth? {
        val month = due(LocalDates.day(library.nowMillis())) ?: return null
        if (prefs.getString(KEY_CLOSED) == month.toString()) return null
        return library.month(month, adult, TOP).takeIf { it.used >= MIN_USED }
    }

    fun close(prefs: Prefs, month: Int) = prefs.putString(KEY_CLOSED, month.toString())

    const val TITLE = "Your month in stickers"
    const val CLOSE = "Close your month in stickers"
    const val SHARE = "Share picture"
    const val EMPTY = "Send a few stickers from StickerDock and your month shows up here."
    const val FAILED = "Couldn't make the picture. Try again."
    const val LEFT_OUT = "Some stickers aren't in the picture. 18+ ones never are, and ones from Discover need internet to show their source."

    /** "December 2026" */
    fun name(month: Int): String = LocalDates.of(month * 100 + 1).monthLabel

    /** "You used 12 stickers 40 times": how often only when every use was counted. */
    fun line(month: StickerMonth): String {
        val stickers = if (month.used == 1) "1 sticker" else "${month.used} stickers"
        return "You used $stickers" + when (month.sends) { null -> ""; 1L -> " once"; else -> " ${month.sends} times" }
    }

    /** The smaller facts under it; one that says nothing is left out. */
    fun facts(month: StickerMonth): List<String> = listOfNotNull(
        when (month.added) { 0 -> null; 1 -> "1 new sticker saved"; else -> "${month.added} new stickers saved" },
        month.busiest?.let { "Busiest day: ${LocalDates.of(it).label.substringBeforeLast(' ')}" },
    )
}

/** A sticker on the picture. [credit] names its source ("From Pinterest") and is written under it. */
internal class MonthSticker(val item: StickerItem, val credit: String?)

/**
 * The stickers that may be on a picture that leaves the phone: never an 18+ one, and one from Discover only with its source,
 * which only the catalogue knows. Without a connection, or once it was taken down, it is left out.
 */
internal suspend fun monthStickers(app: AppModel, month: StickerMonth): List<MonthSticker> {
    val open = month.top.filter { it.rating == Rating.GENERAL }
    val ids = open.filter { it.origin == "DISCOVER" }.mapNotNull { it.originRef }
    val remote = if (ids.isEmpty() || !app.discover.configured) emptyMap() else try {
        app.discover.stickersByIds(ids).associateBy { it.id }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        emptyMap()
    }
    return open.mapNotNull { item ->
        if (item.origin != "DISCOVER") return@mapNotNull MonthSticker(item, null)
        val found = remote[item.originRef] ?: return@mapNotNull null
        val credit = creditLine(found.credit)
        // A source that can't be named can't be shown, so its sticker stays off the picture.
        MonthSticker(item, credit).takeIf { credit != null || SourceCredit.from(found.credit) == null }
    }
}

/** The month and its picture, with the other months to go back to. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MonthRecapSheet(app: AppModel, first: Int? = null, onDismiss: () -> Unit) {
    val adult = app.adultEnabled
    val months by produceState<List<Int>?>(null, adult) { value = withContext(Dispatchers.Default) { app.library.usedMonths(adult) } }
    var chosen by rememberSaveable { mutableStateOf(first) }
    val shown = chosen?.takeIf { it in months.orEmpty() } ?: months?.firstOrNull()
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = Spacing.xl).padding(bottom = Spacing.xxl),
            verticalArrangement = Arrangement.spacedBy(Spacing.md), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(MonthRecap.TITLE, style = MaterialTheme.typography.titleLarge)
            if (months?.isEmpty() == true) Text(MonthRecap.EMPTY, style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            if (months.orEmpty().size > 1) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                months.orEmpty().forEach { month -> FilterChip(month == shown, { chosen = month }, { Text(MonthRecap.name(month)) }) }
            }
            if (shown != null) MonthPage(app, shown, adult)
        }
    }
}

@Composable
private fun MonthPage(app: AppModel, number: Int, adult: Boolean) {
    var month by remember(number, adult) { mutableStateOf<StickerMonth?>(null) }
    var stickers by remember(number, adult) { mutableStateOf<List<MonthSticker>?>(null) }
    LaunchedEffect(number, adult) {
        val read = withContext(Dispatchers.Default) { app.library.month(number, adult, MonthRecap.TOP) }
        month = read
        stickers = monthStickers(app, read)
    }
    val read = month ?: return
    val scope = rememberCoroutineScope()
    val layer = rememberGraphicsLayer()
    var busy by remember { mutableStateOf(false) }
    MonthPicture(app, read, stickers.orEmpty(), Modifier.widthIn(max = 300.dp).fillMaxWidth().clip(RoundedCornerShape(Radius.lg)).keepIn(layer))
    if (stickers != null && stickers.orEmpty().size < read.top.size) Text(MonthRecap.LEFT_OUT, style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    Button(enabled = !busy && stickers != null, modifier = Modifier.fillMaxWidth().height(48.dp), onClick = {
        busy = true
        scope.launch {
            try {
                val image = layer.toImageBitmap()
                app.host.sharePicture(withContext(Dispatchers.Default) { image.toPng() }, "stickerdock-$number.png")
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                app.host.showMessage(MonthRecap.FAILED)
            } finally {
                busy = false
            }
        }
    }) { Text(MonthRecap.SHARE, style = MaterialTheme.typography.titleMedium) }
}

/** The picture looks the same whatever theme the phone is in. */
private val PictureInk = Color(0xFF12130F)
private val PicturePaper = Color(0xFFF2F2EA)

/** A story's size, so it fills the screen as a WhatsApp status. */
private val PictureSize = IntSize(1080, 1920)

/** Draws the content as it is, and keeps the same drawing in [layer] at [PictureSize]. */
private fun Modifier.keepIn(layer: GraphicsLayer): Modifier = drawWithContent {
    val picture = this
    val factor = PictureSize.width / size.width
    // This scope's own record: the layer's plain one leaves drawContent on the screen, and the picture stays empty.
    layer.record(PictureSize) {
        // The preview's height is rounded to whole pixels, so the drawing can end a hair above the picture's edge.
        drawRect(PictureInk)
        scale(factor, factor, Offset.Zero) { picture.drawContent() }
    }
    scale(1 / factor, 1 / factor, Offset.Zero) { drawLayer(layer) }
}

/** The picture itself, laid out as on a 360 x 640 screen whatever room it gets, so what is shared is what was seen. */
@Composable
internal fun MonthPicture(app: AppModel, month: StickerMonth, stickers: List<MonthSticker>, modifier: Modifier = Modifier) {
    val sd = MaterialTheme.sd
    BoxWithConstraints(modifier.aspectRatio(9f / 16f)) {
        val density = LocalDensity.current.density * (maxWidth / 360.dp)
        CompositionLocalProvider(LocalDensity provides Density(density, 1f)) {
            Column(Modifier.fillMaxSize().background(PictureInk).padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(MonthRecap.name(month.month), color = sd.volt, fontSize = 34.sp, lineHeight = 38.sp, fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.headlineLarge)
                Text(MonthRecap.line(month), color = PicturePaper, fontSize = 20.sp, lineHeight = 26.sp, style = MaterialTheme.typography.titleLarge)
                Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    if (stickers.isEmpty()) StickerFace(180.dp)
                    stickers.firstOrNull()?.let { PictureSticker(app, it, 210) }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        stickers.drop(1).forEach { PictureSticker(app, it, 72) }
                    }
                }
                MonthRecap.facts(month).forEach { Text(it, color = PicturePaper, fontSize = 15.sp, lineHeight = 20.sp) }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LogoMark(24.dp)
                    Text("stickerdock", color = PicturePaper, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun PictureSticker(app: AppModel, sticker: MonthSticker, side: Int) {
    Column(Modifier.widthIn(max = side.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(side.dp), contentAlignment = Alignment.Center) {
            AsyncImage(app.model(sticker.item), sticker.item.spokenName(), Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        }
        if (sticker.credit != null) Text(sticker.credit, color = PicturePaper.copy(alpha = 0.8f), fontSize = 9.sp, lineHeight = 11.sp,
            maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
    }
}

/** A PNG of the picture, for the share sheet. */
internal expect fun ImageBitmap.toPng(): ByteArray
