package com.sjhrimon.bountylist

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sjhrimon.bountylist.core.Rules
import java.time.LocalDate
import java.time.LocalDateTime

private fun balance(b: Long) = when { b > 0 -> "owes me ${Rules.taka(b)}"; b < 0 -> "I owe ${Rules.taka(b)}"; else -> "settled" }

@Composable fun MoneyTab() {
    val p = Store.data.people
    Section(Sec.Money, 10.dp) {
        Heading("Money", "Account book") { Refresh(); RoundAdd("Add money entry") { Nav.go(Scr.MoneyAdd()) } }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            listOf(Triple("They owe me", p.filter { it.balance > 0 }.sumOf { it.balance }, true), Triple("I owe", p.filter { it.balance < 0 }.sumOf { it.balance }, false)).forEach { (n, v, gold) ->
                Column(Modifier.weight(1f).height(110.dp).koban(gold), Arrangement.Center, Alignment.CenterHorizontally) { val t = Rules.taka(v); T(n, 14, 900, if (gold) Ink else White); Title(t, if (t.length > 11) 13 else if (t.length > 8) 17 else 22, if (gold) Ink else White) }
            }
        }
        if (p.isEmpty()) Column(Modifier.fillMaxWidth().bookPage().padding(38.dp, 14.dp, 16.dp, 14.dp)) { T("No entries yet", 18, 900); T("Tap + to write who owes whom. Each person gets one page.", 15, 500) }
        p.sortedByDescending { Math.abs(it.balance) }.forEach { x ->
            Column(Modifier.fillMaxWidth().bookPage().clickable { Nav.go(Scr.PersonView(x.name)) }.padding(38.dp, 10.dp, 10.dp, 8.dp)) {
                Row(Modifier.fillMaxWidth().heightIn(min = 38.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) { T(x.name, 18, 900, modifier = Modifier.weight(1f).padding(end = 8.dp)); T(balance(x.balance), 15, 900, if (x.balance < 0) RedText else Ink); Bin(x.name, WoodText) { askDeletePerson(x) } }
                x.entries.sortedWith(compareByDescending<Entry> { it.date }.thenByDescending { it.id }).take(3).forEach { e -> Box(Modifier.fillMaxWidth().height(1.5.dp).background(Color(0xFFC9A98A))); EntryRow(e) }
                if (x.entries.size > 3) T("${x.entries.size - 3} more. Tap to see all.", 13, 700, WoodText)
            }
        }
        if (p.size > 1) Btn("Clear everything in Money", Washi, RedText, Modifier.fillMaxWidth(), 50.dp, 15, RedText) { askDelete("Clear the account book?", "This deletes ${names(p.map { it.name })} and every entry. This can't be undone.", "Delete all") { Store.deletePeople(p.map { it.name }.toSet()) } }
    }
}
private fun askDeletePerson(p: Person, then: () -> Unit = {}) = askDelete("Delete ${p.name}?", "The whole page goes: ${if (p.entries.size == 1) "1 entry" else "${p.entries.size} entries"}, ${balance(p.balance)}. This can't be undone.") { Store.deletePeople(setOf(p.name)); then() }

@Composable private fun EntryRow(e: Entry, modifier: Modifier = Modifier, bin: (() -> Unit)? = null) = Row(modifier.fillMaxWidth().heightIn(min = 48.dp).padding(vertical = 4.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
    Column(Modifier.weight(1f).padding(end = 8.dp)) { T(e.note, 15, 700, max = 2); T(dayText(e.date), 12, 700, WoodText) }
    T((if (e.poisha > 0) "+" else "-") + Rules.taka(e.poisha).drop(3), 16, 900, if (e.poisha > 0) Ink else RedText)
    if (bin != null) Bin(e.note, WoodText, click = bin)
}

@Composable fun PersonScreen(name: String) {
    val p = Store.data.people.firstOrNull { it.name == name }
    if (p == null) { LaunchedEffect(Unit) { Nav.back() }; return }
    Page(p.name, { Nav.back() }, { Btn("Add entry", modifier = Modifier.fillMaxWidth()) { Nav.go(Scr.MoneyAdd(p.name)) } }) {
        Title(balance(p.balance).replaceFirstChar { it.uppercase() }, 22)
        Card { p.entries.sortedWith(compareByDescending<Entry> { it.date }.thenByDescending { it.id }).forEach { e ->
            EntryRow(e) { askDelete("Delete this entry?", "${e.note}, ${Rules.taka(e.poisha)}, ${dayText(e.date)}. This can't be undone.") { Store.deleteMoney(e.id) } }
        } }
        T("Plus means money that went to ${p.name}, minus means money that came to you.", 14, 500, Grey)
        if (p.balance != 0L) Btn("Remind me about this", Color.Transparent, Ink, Modifier.fillMaxWidth(), 48.dp, 16, Ink) { Nav.go(Scr.Edit(null, if (p.balance > 0) "Get ${Rules.taka(p.balance)} from ${p.name}" else "Pay ${Rules.taka(p.balance)} to ${p.name}")) }
        Btn("Delete ${p.name}'s page", Color.Transparent, RedText, Modifier.fillMaxWidth(), 48.dp, 16) { askDeletePerson(p) }
    }
}

@Composable fun MoneyAddScreen(who: String) {
    val ctx = LocalContext.current
    val kinds = listOf("I gave" to 1, "I took" to -1, "They paid me back" to -1, "I paid them back" to 1)
    var name by remember { mutableStateOf(who) }; var amount by remember { mutableStateOf("") }; var note by remember { mutableStateOf("") }
    var kind by remember { mutableStateOf(kinds[0].first) }; var date by remember { mutableStateOf(LocalDate.now()) }
    val v = Rules.poisha(amount); val people = Store.data.people; val known = people.firstOrNull { Rules.personKey(it.name) == Rules.personKey(name) }
    Page("Money entry", { Nav.back() }, { Btn("Save", modifier = Modifier.fillMaxWidth(), on = name.isNotBlank() && v > 0 && note.isNotBlank()) { Store.addMoney(name, date, v * kinds.first { it.first == kind }.second, note.trim()); Nav.back() } }) {
        Field("Who?", name, "Name") { name = it }
        if (known != null) T("Adds to ${known.name}'s account: ${balance(known.balance)}", 14, 700, Grey)
        else { val near = people.filter { name.isBlank() || Rules.personKey(it.name).contains(Rules.personKey(name)) }.take(6); if (near.isNotEmpty()) Chips(near.map { it.name }, { false }) { name = it } }
        T("What happened?", 15, 900); Chips(kinds.map { it.first }, { it == kind }, Red) { kind = it }
        Field("Amount in taka", amount, "500", number = true) { amount = it }
        if (amount.isNotBlank() && v < 0) T("Enter an amount above 0.", 14, 700, RedText)
        Pick("Date", dayText(date), Modifier.fillMaxWidth()) { pickDate(ctx, date) { date = it } }
        Field("Note (needed)", note, "Lunch, bus tickets...", 2) { note = it }
    }
}

@Composable fun MoreTab() {
    val d = Store.data; val ctx = LocalContext.current
    Section(Sec.More, 10.dp) {
        Heading("More", "Tools and settings")
        val items = listOf<Triple<String, String, () -> Unit>>(
            Triple("Supervisor", "What you sent, what they said") { Nav.go(Scr.Supervisor) },
            Triple("History", "Done and removed") { Nav.go(Scr.History) },
            Triple("Missed a class?", "Answer now") { Nav.go(Scr.Evening) },
            Triple("Backup", d.lastBackup?.let { "Saved ${dayText(it)}" } ?: "Not saved yet") { Nav.go(Scr.Backup) },
            Triple("Background", if (OwnArt.image == null) "Koi, or your own picture" else "Your own picture") { Nav.go(Scr.Background) },
            Triple("Board", "Put it on the home screen") { addBoard(ctx) },
            Triple("Phone setup", "Settings and alarm test") { Nav.go(Scr.PhoneSetup) },
            Triple("Evening question", "${minText(d.eveningMin)}, class days") { pickTime(ctx, d.eveningMin) { m -> Store.update { it.copy(eveningMin = m) } } },
            Triple("Lock", if (d.lock) "On for marks and money" else "Off. Tap to turn on") {
                if (Build.VERSION.SDK_INT < 30 || !ctx.getSystemService(android.app.KeyguardManager::class.java).isDeviceSecure) Toast.makeText(ctx, "Set a screen lock on your phone first.", Toast.LENGTH_LONG).show()
                else Auth.ask?.invoke { Store.update { it.copy(lock = !it.lock) } }
            },
        )
        val cloth = listOf(Indigo, RedText, Color(0xFF3E5938), Color(0xFF5C3A56), Color(0xFF6E5118))
        items.withIndex().chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), Arrangement.spacedBy(14.dp)) {
                pair.forEach { (i, x) -> Column(Modifier.weight(1f).fillMaxHeight().heightIn(min = 122.dp).noren(cloth[i % 5]).clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = x.third).padding(12.dp, 26.dp, 12.dp, 36.dp), Arrangement.spacedBy(2.dp), Alignment.CenterHorizontally) {
                    T(x.first, 16, 900, White, align = TextAlign.Center); T(x.second, 13, 700, White, align = TextAlign.Center)
                } }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        T("Bounty List ${ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName}", 13, 700, White)
    }
}

@Composable fun BackgroundScreen() {
    val ctx = LocalContext.current; var msg by remember { mutableStateOf("") }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { u -> if (u != null) msg = if (OwnArt.set(ctx, u)) "Done. It's behind every page now." else "Could not open that picture. Try another one." }
    Page("Background", { Nav.back() }) {
        T("Use the koi, or any picture from your phone. A tall picture fits best.", 16, 500)
        Btn("Choose a picture", modifier = Modifier.fillMaxWidth()) { pick.launch(androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
        if (OwnArt.image != null) Btn("Go back to the koi", Color.Transparent, Ink, Modifier.fillMaxWidth(), border = Ink) { OwnArt.clear(ctx); msg = "The koi are back." }
        if (msg.isNotEmpty()) T(msg, 16, 900)
        T("Your picture stays on this phone. It isn't part of the backup.", 14, 500, Grey)
    }
}

private fun addBoard(ctx: Context) {
    val m = AppWidgetManager.getInstance(ctx)
    if (!m.isRequestPinAppWidgetSupported || !m.requestPinAppWidget(ComponentName(ctx, BoardWidget::class.java), null, null))
        Toast.makeText(ctx, "Hold an empty spot on your home screen, tap Widgets, then pick Bounty List.", Toast.LENGTH_LONG).show()
}

@Composable fun SupervisorScreen() {
    val ctx = LocalContext.current; var date by remember { mutableStateOf(LocalDate.now()) }; var sent by remember { mutableStateOf("") }; var said by remember { mutableStateOf("") }; var editing by remember { mutableStateOf<Int?>(null) }; var ask by remember { mutableStateOf(false) }
    Page("Supervisor", { Nav.back() }) {
        T(if (editing == null) "New update" else "Edit update", 18, 900)
        Pick("Date", dayText(date), Modifier.fillMaxWidth()) { pickDate(ctx, date) { date = it } }
        Field("What did you send or show?", sent, "Chapter 3 draft", 2) { sent = it }; Field("What did they say?", said, "You can add this later", 2) { said = it }
        Btn("Save update", modifier = Modifier.fillMaxWidth(), on = sent.isNotBlank()) {
            Store.update { x -> val e = editing; if (e == null) x.copy(nextId = x.nextId + 1, log = x.log + LogItem(x.nextId, date, sent.trim(), said.trim())) else x.copy(log = x.log.map { if (it.id == e) LogItem(e, date, sent.trim(), said.trim()) else it }) }
            sent = ""; said = ""; editing = null; date = LocalDate.now()
        }
        if (editing != null) Btn("Delete this update", Color.Transparent, RedText, Modifier.fillMaxWidth(), 46.dp, 15) { ask = true }
        Btn("Plan the next update", Color.Transparent, Ink, Modifier.fillMaxWidth(), 48.dp, 16, Ink) { Nav.go(Scr.Edit(null, "Update supervisor", "Thesis")) }
        Store.data.log.sortedWith(compareByDescending<LogItem> { it.date }.thenByDescending { it.id }).forEach { l -> Card(click = { editing = l.id; date = l.date; sent = l.sent; said = l.feedback }) { T(dayText(l.date), 14, 700, Grey); T(l.sent, 16, 900); T(l.feedback.ifBlank { "No feedback yet. Tap to add." }, 15, 500, if (l.feedback.isBlank()) RedText else Ink) } }
    }
    if (ask) Ask("Delete this update?", "This can't be undone.", "Delete", close = { ask = false }) { Store.update { x -> x.copy(log = x.log.filter { it.id != editing }) }; ask = false; editing = null; sent = ""; said = ""; date = LocalDate.now() }
}

@Composable fun HistoryScreen() {
    val l = Store.data.tasks.filter { it.state != Task.OPEN }.sortedByDescending { it.closedAt ?: LocalDateTime.MIN }
    Page("History", { Nav.back() }) {
        if (l.isEmpty()) T("Finished and removed tasks show up here.", 16, 500)
        l.take(300).forEach { t -> Card(click = { Nav.go(Scr.TaskView(t.id)) }) { Row(verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { T(t.name, 16, 900); T((if (t.state == Task.DONE) "Done " else "Removed ") + (t.closedAt?.let { dayText(it.toLocalDate()) } ?: "") + (if (t.closeNote.isBlank()) "" else ": ${t.closeNote}"), 14, 700, if (t.state == Task.DONE) Grey else RedText) }; Bin(t.name, WoodText) { askDelete("Delete forever?", "\"${t.name}\" also leaves your history. This can't be undone.") { Store.erase(setOf(t.id)) } } } } }
        if (l.isNotEmpty()) Btn("Clear history", Color.Transparent, RedText, Modifier.fillMaxWidth(), 48.dp, 16) { askDelete("Clear the whole history?", "This deletes ${l.size} finished and removed bounties forever. Your open bounties stay.", "Delete all") { Store.erase(l.map { it.id }.toSet()) } }
    }
}

@Composable fun BackupScreen() {
    val ctx = LocalContext.current; var file by remember { mutableStateOf<String?>(null) }; var msg by remember { mutableStateOf("") }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { u ->
        if (u != null) msg = try {
            (ctx.contentResolver.openOutputStream(u, "wt") ?: error("no file")).use { it.write(Store.export().toByteArray()) }
            Store.update { it.copy(lastBackup = LocalDate.now()) }; "Saved."
        } catch (e: Exception) { "Could not save. Try another place." }
    }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u ->
        if (u != null) try { file = ctx.contentResolver.openInputStream(u)!!.use { String(it.readBytes()) } } catch (e: Exception) { msg = "Could not open that file." }
    }
    Page("Backup", { Nav.back() }) {
        T("Saves everything into one file. Choose Google Drive in the next screen to keep it online.", 16, 500)
        T("Anyone with the file can read it, so keep it private.", 15, 700, RedText)
        Btn("Save a backup", Red, modifier = Modifier.fillMaxWidth()) { save.launch("bounty-list-backup.json") }
        Btn("Restore from a backup", Color.Transparent, Ink, Modifier.fillMaxWidth(), border = Ink) { open.launch(arrayOf("*/*")) }
        if (msg.isNotEmpty()) T(msg, 16, 900)
    }
    file?.let { t -> Ask("Restore this backup?", "It replaces everything in the app now.", "Restore", close = { file = null }) { msg = try { Store.import(t); "Restored." } catch (e: Exception) { "This is not a Bounty List backup. Nothing changed." }; file = null } }
}

@Composable fun PhoneSetupScreen() {
    val ctx = LocalContext.current
    fun start(vararg i: Intent) { for (x in i) try { ctx.startActivity(x); return } catch (e: Exception) { } }
    val info = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}"))
    Page("Phone setup", { Nav.back() }, { Btn("I've done this", modifier = Modifier.fillMaxWidth()) { Store.update { it.copy(setupSeen = true) }; Nav.back() } }) {
        T("POCO phones stop apps in the background. Do these once, then test.", 16, 500)
        @Composable fun step(n: String, s: String, b: String, c: () -> Unit) = Card { T(n, 17, 900); T(s, 15, 500); Btn(b, modifier = Modifier.fillMaxWidth().padding(top = 8.dp), h = 46.dp, size = 15, click = c) }
        step("1. Autostart", "Turn on Bounty List in the list.", "Open autostart") { start(Intent().setComponent(ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity")), info) }
        step("2. Battery", "Open Battery saver and choose No restrictions.", "Open app info") { start(info) }
        step("3. Lock screen and pop-ups", "In Other permissions, allow Show on Lock screen and Display pop-up windows while running in the background.", "Open permissions") {
            start(Intent("miui.intent.action.APP_PERM_EDITOR").setClassName("com.miui.securitycenter", "com.miui.permcenter.permissions.PermissionsEditorActivity").putExtra("extra_pkgname", ctx.packageName), info)
        }
        step("4. Test it", "Tap, then lock your phone. The full-screen alarm should open in about 15 seconds.", "Test the alarm") {
            val at = LocalDateTime.now().plusSeconds(15)
            Store.saveTask(null) { id -> Task(id, "Test alarm", Store.TEST, null, at, at, listOf(0), "NEVER", true, "If you can see this, reminders work. Tap Done.", at.minusSeconds(15)) }
            Toast.makeText(ctx, "Lock your phone now", Toast.LENGTH_LONG).show()
        }
        step("5. Board", "Put the task board on your home screen.", "Add the board") { addBoard(ctx) }
    }
}
