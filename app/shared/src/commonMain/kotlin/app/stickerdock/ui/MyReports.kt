package app.stickerdock.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipboardManager
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import app.stickerdock.core.Formats
import app.stickerdock.core.LocalDates
import app.stickerdock.discover.DiscoverClient
import app.stickerdock.discover.ReportReceipt
import app.stickerdock.discover.ReportRefused
import app.stickerdock.host.Prefs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** One report sent from this phone. It keeps the number, never what was reported, and never an email address. */
@Serializable
data class SentReport(val ticket: String, val type: String, val reason: String, val sentAt: Long, val dueAt: String? = null,
                      val state: String = ReportReceipt.OPEN) {
    /** An answer that no longer changes, so nobody needs to ask for it again. */
    val closed: Boolean get() = state == ReportReceipt.REMOVED || state == ReportReceipt.KEPT
}

/** A report on its way. It ends with a [report], or with a [problem] in words for the person. */
class OutgoingReport internal constructor(val email: String?) {
    var report by mutableStateOf<SentReport?>(null)
        internal set
    var problem by mutableStateOf<String?>(null)
        internal set
    val sending: Boolean get() = report == null && problem == null
    /** Whether the dialog it was sent from is still open, which then says how it ended. */
    internal var watched = true
}

/**
 * The reports sent from this phone, newest first (owner's task 48). They stay on this phone. There is one of these for as
 * long as the app runs, and [scope] lives as long: the screens can be built anew at any time, and neither a report on its
 * way nor the list may be lost with them.
 */
class MyReports(private val prefs: Prefs, private val client: DiscoverClient, private val now: () -> Long,
                private val scope: CoroutineScope = MainScope()) {
    var list by mutableStateOf(load())
        private set

    /** How reports ended whose dialog was gone by then, in words. The app's root says them and then calls [told]. */
    var untold by mutableStateOf<List<String>>(emptyList())
        private set

    fun told(words: String) { untold -= words }

    /** Sends a report. It goes on when the dialog, or the whole screen, is left. */
    fun start(type: String, id: String, reason: String, email: String? = null): OutgoingReport {
        val out = OutgoingReport(email)
        scope.launch {
            val words = try {
                val sent = send(type, id, reason, email)
                out.report = sent
                "${ReportText.SENT}. Its number is ${sent.ticket}."
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                ReportText.problem(e).also { out.problem = it }
            }
            if (!out.watched) untold += words
        }
        return out
    }

    /** Sends a report and keeps its number. Throws when it did not arrive. */
    suspend fun send(type: String, id: String, reason: String, email: String? = null): SentReport {
        val receipt = client.report(type, id, reason, email)
        // Reporting the same thing again gives the number it already has: one line, with the day it was first sent
        // and the reason given last.
        val before = list.firstOrNull { it.ticket == receipt.ticket }
        val sent = before?.copy(reason = reason, dueAt = receipt.dueAt) ?: SentReport(receipt.ticket, type, reason, now(), receipt.dueAt)
        keep(listOf(sent) + list.filter { it.ticket != sent.ticket })
        return sent
    }

    /** Asks what became of the open reports. False when that could not be found out for every one of them. */
    suspend fun refresh(): Boolean {
        var reached = true
        for (ticket in list.filter { !it.closed }.map { it.ticket }) {
            val answer = try {
                client.reportStatus(ticket)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                reached = false
                break   // without a network the others would only wait for it too
            } ?: continue
            keep(list.map { if (it.ticket == ticket) it.copy(state = answer.state, dueAt = answer.dueAt) else it })
        }
        return reached
    }

    private fun keep(reports: List<SentReport>) {
        // A full list forgets answered reports first, the oldest of them, and only then one that still waits.
        val answered = reports.filter { it.closed }.takeLast((reports.size - MAX).coerceAtLeast(0)).toSet()
        list = (reports - answered).take(MAX)
        prefs.putString(KEY, JSON.encodeToString(list))
    }

    private fun load(): List<SentReport> =
        prefs.getString(KEY)?.let { runCatching { JSON.decodeFromString<List<SentReport>>(it) }.getOrNull() }.orEmpty()

    companion object {
        const val KEY = "my_reports"
        const val MAX = 50
        private val JSON = Json { ignoreUnknownKeys = true }
    }
}

/** What the app says about a report. */
internal object ReportText {
    const val SENT = "Report sent"
    const val NUMBER = "Your report number"
    const val COPY = "Copy number"
    const val FAILED = "Couldn't send the report. Check your connection and try again."
    const val GONE = "This isn't in Discover any more, so there is nothing left to report."
    const val TOO_MANY = "There are too many reports right now. Try again later."
    const val OFFLINE = "Couldn't check for answers. This is what we knew last."
    const val MAIL = "Get the answer by email"
    const val MAIL_USE = "We use it only to answer this report, and delete it 30 days after the report is closed."

    val REASONS = listOf("copyright" to "It's my content / copyright", "person" to "It shows me or someone without consent",
        "hate" to "Hateful or abusive", "sexual" to "Sexual or explicit", "minor" to "Involves a child", "other" to "Something else")

    fun reason(key: String): String = REASONS.firstOrNull { it.first == key }?.second ?: "Something else"

    private fun due(report: SentReport): Long? = Formats.epochMillis(report.dueAt)

    private fun moment(millis: Long) = "${LocalDates.day(millis).label}, ${LocalDates.time(millis)}"

    fun problem(e: Exception): String = if (e !is ReportRefused) FAILED else if (e.gone) GONE else TOO_MANY

    /** Until when an answer comes. A repeated report keeps its first time, and that can be over. */
    fun promise(report: SentReport, now: Long): String {
        val due = due(report)
        return (if (due == null) "We'll look at it." else if (now <= due) "You'll get an answer by ${moment(due)}." else "We're still looking at it.") +
            " Find it in Settings, under My reports."
    }

    /** What became of it. A state this version does not know reads as still waiting. */
    fun state(report: SentReport, now: Long): String = when (report.state) {
        // For a pack this can also mean that one sticker went and the pack is in Discover again.
        ReportReceipt.REMOVED -> (if (report.type == "pack") "We took it down, or took the sticker out." else "We took it down.") +
            " Thank you for telling us."
        ReportReceipt.KEPT -> "We checked it, and it stays."
        ReportReceipt.DOWN_FOR_NOW -> "It isn't shown for now. We'll still check it."
        else -> due(report).let { due ->
            if (due == null) "Waiting for an answer."
            else if (now <= due) "Waiting for an answer, by ${moment(due)}."
            else "This is taking longer than we said. We'll still check it."
        }
    }

    fun what(report: SentReport): String =
        "${if (report.type == "pack") "Pack" else "Sticker"}, sent on ${LocalDates.day(report.sentAt).label}"

    private val EMAIL = Regex("""[^\s@,;<>"]+@[^\s@,;<>"]+\.[^\s@,;<>"]+""")

    /** The same check the database makes. */
    fun isEmail(text: String) = text.length <= 254 && EMAIL.matches(text)
}

/** Pick a reason, and the report is sent. Then its number, with a button to copy it. */
@Composable
internal fun ReportDialog(app: AppModel, type: String, id: String, onDismiss: () -> Unit, byMail: Boolean = FeatureReady.REPORT_MAIL) {
    val clipboard = LocalClipboardManager.current
    var outgoing by remember { mutableStateOf<OutgoingReport?>(null) }
    // The report that had already arrived when an address for its answer was sent after it.
    var arrived by remember { mutableStateOf<SentReport?>(null) }
    DisposableEffect(Unit) { onDispose { outgoing?.watched = false } }

    fun send(reason: String, email: String? = null) {
        arrived = outgoing?.report ?: arrived
        outgoing = app.reports.start(type, id, reason, email)
    }

    val report = outgoing?.report ?: arrived
    val sending = outgoing?.sending == true
    val problem = outgoing?.problem
    if (report != null) {
        AlertDialog(onDismiss, title = { Text(ReportText.SENT) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    Text(ReportText.NUMBER, style = MaterialTheme.typography.bodyMedium)
                    Text(report.ticket, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurface)
                    Text(ReportText.promise(report, app.library.nowMillis()), style = MaterialTheme.typography.bodyMedium)
                    if (problem != null) Text(problem, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                    if (byMail) MailAnswer(outgoing?.takeIf { it.report != null }?.email, sending) { send(report.reason, it) }
                }
            },
            confirmButton = { TextButton(onDismiss, Modifier.heightIn(min = 48.dp)) { Text("Done") } },
            dismissButton = { CopyNumber(report.ticket, clipboard) })
    } else {
        AlertDialog(onDismiss, title = { Text("Report this $type") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    if (sending) LoadingState("Sending…")
                    else {
                        if (problem != null) Text(problem, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                        ReportText.REASONS.forEach { (key, label) ->
                            TextButton({ send(key) }, Modifier.heightIn(min = 48.dp)) { Text(label) }
                        }
                    }
                }
            },
            confirmButton = {}, dismissButton = { TextButton(onDismiss) { Text(if (sending) "Close" else "Cancel") } })
    }
}

/** Asks for an address only when the person wants the answer that way. The address is sent with the report and not kept here. */
@Composable
private fun MailAnswer(mailedTo: String?, sending: Boolean, onSend: (String) -> Unit) {
    var asked by remember { mutableStateOf(false) }
    var address by remember { mutableStateOf("") }
    when {
        mailedTo != null -> Text("We'll write to $mailedTo.", style = MaterialTheme.typography.bodyMedium)
        !asked -> TextButton({ asked = true }, Modifier.heightIn(min = 48.dp)) { Text(ReportText.MAIL) }
        else -> {
            OutlinedTextField(address, { address = it }, Modifier.fillMaxWidth(), label = { Text("Your email") }, singleLine = true)
            Text(ReportText.MAIL_USE, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton({ onSend(address.trim()) }, Modifier.heightIn(min = 48.dp), enabled = !sending && ReportText.isEmail(address.trim())) {
                Text(if (sending) "Sending…" else "Send email")
            }
        }
    }
}

@Composable
private fun CopyNumber(ticket: String, clipboard: ClipboardManager = LocalClipboardManager.current) {
    var copied by remember(ticket) { mutableStateOf(false) }
    val label = if (copied) "Copied" else ReportText.COPY
    TextButton({ clipboard.setText(AnnotatedString(ticket)); copied = true },
        Modifier.heightIn(min = 48.dp).semantics { contentDescription = "$label $ticket" }) { Text(label) }
}

/** Settings, My reports: every report sent from this phone, with its number and what became of it. */
@Composable
fun MyReportsScreen(app: AppModel, onBack: () -> Unit) {
    val reports = app.reports.list
    var offline by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { offline = !app.reports.refresh() }
    Scaffold(topBar = { PaperAppBar("My reports", onBack = onBack) }, containerColor = MaterialTheme.colorScheme.background) { inner ->
        Box(Modifier.padding(inner).fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            if (reports.isEmpty()) {
                EmptyState("No reports yet", "If something in Discover isn't right, open it and tap Report. Its number and our answer show up here.",
                    "Done" to onBack)
            } else LazyColumn(Modifier.widthIn(max = ScreenWidth).fillMaxSize(), contentPadding = PaddingValues(Spacing.lg),
                verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                if (offline) item(key = "offline") {
                    Text(ReportText.OFFLINE, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                items(reports, key = { it.ticket }) { report ->
                    PaperCard(spacing = Spacing.xs) {
                        Text(report.ticket, style = MaterialTheme.typography.titleMedium)
                        Text(ReportText.state(report, app.library.nowMillis()), style = MaterialTheme.typography.bodyMedium)
                        Text("${ReportText.what(report)}. ${ReportText.reason(report.reason)}.", style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        CopyNumber(report.ticket)
                    }
                }
            }
        }
    }
}
