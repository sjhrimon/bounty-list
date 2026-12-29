package com.sjhrimon.bountylist

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.sjhrimon.bountylist.core.Rules
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

val KINDS = listOf("Quiz", "Assignment", "Mid", "Final", "Presentation", "Report", "Thesis", "Personal", "Birthday")
val REMIND = listOf("7 days" to 10080, "3 days" to 4320, "1 day" to 1440, "3 hours" to 180, "1 hour" to 60, "On time" to 0, "8 AM that day" to Rules.MORNING)
val REPEAT = listOf("Never" to "NEVER", "Daily" to "DAILY", "Weekly" to "WEEKLY", "Monthly" to "MONTHLY", "Yearly" to "YEARLY")
fun defaultReminders(kind: String): Set<Int> = when (kind) {
    "Quiz", "Mid", "Final", "Presentation", "Report", "Thesis" -> setOf(10080, 4320, 1440, Rules.MORNING)
    "Assignment" -> setOf(4320, 1440, 180)
    "Birthday" -> setOf(1440, 0)
    else -> setOf(60, 0)
}

@Composable fun Tick(label: String, on: Boolean, color: Color, round: Boolean = false, click: () -> Unit) =
    Box(Modifier.size(46.dp).clickable(role = Role.Checkbox, onClick = click).semantics { contentDescription = label }, Alignment.Center) {
        Canvas(Modifier.size(23.dp)) {
            val w = 2.4.dp.toPx(); val r = CornerRadius(if (round) size.width / 2 else 6.dp.toPx())
            if (on) drawRoundRect(color, cornerRadius = r) else drawRoundRect(color, Offset(w / 2, w / 2), Size(size.width - w, size.height - w), r, Stroke(w))
            if (on) { val s = size.width; drawLine(Slip, Offset(s * .27f, s * .52f), Offset(s * .43f, s * .68f), w); drawLine(Slip, Offset(s * .43f, s * .68f), Offset(s * .73f, s * .33f), w) }
        }
    }

/** One task on its roofed notice board. */
fun askDeleteTask(t: Task, then: () -> Unit = {}) = askDelete("Delete this bounty?", "\"${t.name}\", ${dayText(t.due.toLocalDate())}." + (if (t.repeat != "NEVER" && t.state == Task.OPEN) " It repeats, and all future ones go too." else "") + " You can still find it in More, History.") { Store.delete(setOf(t.id)); then() }

@Composable fun TaskBoard(t: Task) {
    val done = t.state == Task.DONE; val fg = if (t.high) White else Ink; val late = !done && !t.birthday && t.due.isBefore(Nav.now)
    Row(Modifier.fillMaxWidth().noticeBoard(t.high).clickable { Nav.go(Scr.TaskView(t.id)) }.padding(17.dp, 24.dp, 10.dp, 13.dp).heightIn(min = 52.dp), Arrangement.spacedBy(7.dp), Alignment.CenterVertically) {
        KindIcon(t.kind, 30.dp, fg)
        Column(Modifier.weight(1f)) {
            T(t.name, 16, 900, fg, max = 2)
            val days = ChronoUnit.DAYS.between(LocalDate.now(), t.due.toLocalDate())
            val sub = if (done) listOf("Done " + (t.closedAt?.toLocalDate()?.let { if (it == Nav.now.toLocalDate()) "today" else dayText(it) } ?: "")) else listOfNotNull(if (days in 2..60 && !t.birthday) "In $days days, ${dayText(t.due.toLocalDate())}" else dueText(t.due, t.birthday), Store.data.course(t.courseId)?.code, if (t.delays.isNotEmpty()) "delayed ${t.delays.size}x" else null)
            T(sub.joinToString(", "), 13, 700, if (t.high) White else if (late) RedText else WoodText, max = 2)
        }
        Bin(t.name, if (t.high) White else WoodText) { askDeleteTask(t) }
        if (done) Box(Modifier.size(50.dp).rotate(-12f).border(3.dp, if (t.high) White else RedText, RoundedCornerShape(8.dp)), Alignment.Center) { T("Done", 14, 900, if (t.high) White else RedText) }
        else Tick("Mark done: ${t.name}", false, fg) { Store.done(t.id) }
    }
}

@Composable fun Head(name: String, right: String = "") = Row(Modifier.fillMaxWidth().padding(top = 5.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) { Tag(name); if (right.isNotEmpty()) Tag(right, 13, true) }

@Composable fun BountiesTab() {
    val d = Store.data; val today = Nav.now.toLocalDate(); val open = d.open; val ctx = LocalContext.current; val pick = Nav.day
    val due = { t: Task -> t.due.toLocalDate() }
    val n = open.count { due(it) == today }; val late = open.count { due(it) < today }
    Section(Sec.Bounties, 7.dp) {
        Heading("Bounties", (if (n == 0) "Nothing today" else "$n today") + (if (late > 0) ", $late late" else "")) {
            Refresh()
            RoundAdd("Add a bounty") { Nav.go(Scr.Edit(null, date = maxOf(today, pick))) }
        }
        if (!Nav.notify) Note({ ctx.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)) }) { T("Notifications are off", 17, 900, RedText); T("You won't get any reminders. Tap to turn them on.", 14, 500) }
        if (!d.setupSeen) Note({ Nav.go(Scr.PhoneSetup) }) { T("Set up your phone first", 17, 900); T("Two minutes, so POCO doesn't block your reminders.", 14, 500) }
        Calendar(d, today)
        // The picked day, then everything else, so nothing shows twice.
        Head(if (pick == today) "Today" else if (pick == today.plusDays(1)) "Tomorrow" else dayText(pick), if (pick <= today.plusDays(1) && pick >= today) dayText(pick) else "")
        val here = open.filter { due(it) == pick } + d.tasks.filter { it.state == Task.DONE && due(it) == pick }.sortedBy { it.due }
        here.forEach { key(it.id) { TaskBoard(it) } }
        if (here.isEmpty()) Note { T("No bounties on this day.", 16, 700) }
        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            if (pick >= today) Btn("Add a bounty on this day", modifier = Modifier.weight(1.5f), h = 50.dp, size = 15, border = Washi) { Nav.go(Scr.Edit(null, date = pick)) }
            if (here.isNotEmpty()) Btn("Clear this day", Washi, RedText, Modifier.weight(1f), 50.dp, 15, RedText) {
                val again = here.any { it.repeat != "NEVER" && it.state == Task.OPEN }
                askDelete("Clear ${dayText(pick)}?", "This deletes ${if (here.size == 1) "1 bounty" else "all ${here.size} bounties"}: ${names(here.map { it.name })}." + (if (again) " Repeating ones stop completely." else "") + " You can still find them in More, History.", "Delete all") { Store.delete(here.map { it.id }.toSet()) }
            }
        }
        @Composable fun group(name: String, date: String, l: List<Task>) { val rest = l.filter { due(it) != pick }; if (rest.isNotEmpty()) { Head(name, date); rest.forEach { key(it.id) { TaskBoard(it) } } } }
        group("Late", "", open.filter { due(it) < today })
        group("Today", dayText(today), open.filter { due(it) == today })
        group("Tomorrow", dayText(today.plusDays(1)), open.filter { due(it) == today.plusDays(1) })
        group("Next 7 days", "", open.filter { due(it) > today.plusDays(1) && due(it) <= today.plusDays(7) })
        group("Later", "", open.filter { due(it) > today.plusDays(7) })
        group("Done today", "", d.doneToday(today))
    }
}

/** Month calendar on a wooden board. Each day shows an icon for every bounty, up to four. */
@Composable private fun Calendar(d: AppData, today: LocalDate) {
    val month = Nav.month; var key by remember { mutableStateOf(false) }
    val by = d.tasks.filter { it.state != Task.REMOVED }.sortedWith(compareBy<Task>({ it.state == Task.DONE }, { !it.high }, { it.due })).groupBy { it.due.toLocalDate() }
    val round = RoundedCornerShape(8.dp)
    Column(Modifier.fillMaxWidth().clip(round).background(Wood).border(3.dp, WoodEdge, round)) {
        Row(Modifier.fillMaxWidth().background(RedEdge).padding(4.dp, 2.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Arrow("Previous month", true) { Nav.month = month.minusMonths(1) }
            Column(Modifier.clickable(role = Role.Button) { Nav.pick(today) }.padding(8.dp, 5.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Title(month.month.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.ENGLISH) + " ${month.year}", 19, White)
                T("Updated ${timeText(Nav.now.toLocalTime())}" + (if (month != YearMonth.from(today) || Nav.day != today) ". Tap for today" else ""), 12, 700, Color(0xFFF1D9B8))
            }
            Arrow("Next month", false) { Nav.month = month.plusMonths(1) }
        }
        Column(Modifier.padding(6.dp, 8.dp), Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(3.dp)) { listOf("Sat", "Sun", "Mon", "Tue", "Wed", "Thu", "Fri").forEach { T(it, 13, 900, WoodText, Modifier.weight(1f), align = TextAlign.Center, max = 1, fixed = true) } }
            val lead = (month.atDay(1).dayOfWeek.value + 1) % 7
            (List<Int?>(lead) { null } + (1..month.lengthOfMonth())).chunked(7).forEach { week ->
                val most = week.maxOf { n -> if (n == null) 0 else by[month.atDay(n)]?.size ?: 0 }
                Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(3.dp)) {
                    week.forEach { n -> if (n == null) Spacer(Modifier.weight(1f)) else Day(month.atDay(n), by[month.atDay(n)].orEmpty(), today, if (most > 2) 66.dp else if (most > 0) 48.dp else 40.dp, Modifier.weight(1f)) }
                    repeat(7 - week.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            Box(Modifier.fillMaxWidth().heightIn(min = 40.dp).clickable(role = Role.Button) { key = !key }, Alignment.Center) { T(if (key) "Hide icon names" else "What do the icons mean?", 13, 700, WoodText) }
            if (key) KINDS.chunked(3).forEach { r -> Row(Modifier.fillMaxWidth().padding(6.dp, 2.dp)) { r.forEach { k -> Row(Modifier.weight(1f), Arrangement.spacedBy(5.dp), Alignment.CenterVertically) { KindIcon(k, 20.dp, Ink); T(k, 12, 700, max = 1, fixed = true) } } } }
        }
    }
}

@Composable private fun Day(date: LocalDate, l: List<Task>, today: LocalDate, h: androidx.compose.ui.unit.Dp, modifier: Modifier) {
    val on = date == Nav.day; val s = RoundedCornerShape(6.dp)
    Column(modifier.height(h).clip(s).background(if (on) Red else Washi).then(if (date == today) Modifier.border(2.dp, if (on) Gold else Red, s) else Modifier).clickable(role = Role.Button) { Nav.day = date }
        .semantics { contentDescription = "${dayText(date)}, ${l.size} bounties" }.padding(top = 2.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        T("${date.dayOfMonth}", 15, 900, if (on) White else if (date < today) Grey else Ink, max = 1, fixed = true)
        val show = if (l.size > 4) l.take(3) else l
        @Composable fun icon(t: Task) = KindIcon(t.kind, 19.dp, (if (on) White else if (t.high) RedText else Ink).copy(alpha = if (t.state == Task.DONE) .4f else 1f))
        show.chunked(2).forEachIndexed { i, r -> Row(Modifier.height(20.dp), verticalAlignment = Alignment.CenterVertically) { r.forEach { icon(it) }; if (i == 1 && l.size > 4) T("+${l.size - 3}", 12, 900, if (on) White else Ink, fixed = true) } }
    }
}

@Composable private fun Arrow(label: String, left: Boolean, click: () -> Unit) = Box(Modifier.size(46.dp).clickable(role = Role.Button, onClick = click).semantics { contentDescription = label }, Alignment.Center) {
    Canvas(Modifier.size(9.dp, 16.dp)) { val w = 3.dp.toPx(); val a = if (left) size.width else 0f; val b = size.width - a; val cap = androidx.compose.ui.graphics.StrokeCap.Round; drawLine(White, Offset(a, 0f), Offset(b, size.height / 2), w, cap); drawLine(White, Offset(b, size.height / 2), Offset(a, size.height), w, cap) }
}

private val PAPERS = listOf(Color(0xFFF6F1E6), Color(0xFFF3D9CF), Color(0xFFDDE6CB), Color(0xFFF1E2B4))

/** Wish papers hanging from bamboo. */
@Composable fun TodoTab() {
    val list = Store.data.visibleTodos(LocalDate.now()); val finished = list.filter { it.doneAt != null }
    Section(Sec.Todo, 0.dp) {
        Heading("To-do", "${list.count { it.doneAt == null }} left") { Refresh(); RoundAdd("Add a to-do") { Nav.addTodo = true } }
        if (list.isEmpty()) Note { T("No wishes hanging", 18, 900); T("Tap + to add something small, with no date.", 15, 500) }
        list.chunked(3).forEach { row ->
            Pole()
            Row(Modifier.fillMaxWidth().offset(y = (-8).dp).padding(bottom = 6.dp), Arrangement.spacedBy(11.dp)) {
                row.forEach { x -> key(x.id) { Paper(x, Modifier.weight(1f)) { askDelete("Delete this to-do?", "\"${x.name}\". This can't be undone.") { Store.deleteTodos(setOf(x.id)) } } } }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        if (list.isNotEmpty()) Row(Modifier.padding(top = 4.dp), Arrangement.spacedBy(9.dp)) {
            if (finished.isNotEmpty()) Btn("Clear finished", modifier = Modifier.weight(1f), h = 50.dp, size = 15, border = Washi) { askDelete("Clear finished to-dos?", "This deletes ${names(finished.map { it.name })}. This can't be undone.") { Store.deleteTodos(finished.map { it.id }.toSet()) } }
            Btn("Clear all", Washi, RedText, Modifier.weight(1f), 50.dp, 15, RedText) { askDelete("Clear the whole to-do list?", "This deletes ${if (list.size == 1) "1 to-do" else "all ${list.size} to-dos"}: ${names(list.map { it.name })}. This can't be undone.", "Delete all") { Store.deleteTodos(list.map { it.id }.toSet()) } }
        }
    }
    if (Nav.addTodo) {
        var text by remember { mutableStateOf("") }
        Ask("New to-do", "", "Add", close = { Nav.addTodo = false }, extra = { Field("What do you need to do?", text, "Type here", 2) { text = it } }) { if (text.isNotBlank()) { Store.addTodo(text.trim()); Nav.addTodo = false } }
    }
}

@Composable private fun Paper(x: Todo, modifier: Modifier, delete: () -> Unit) = Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
    val done = x.doneAt != null
    Canvas(Modifier.size(12.dp, 20.dp)) { drawLine(Red, Offset(size.width / 2, 0f), Offset(size.width / 2, size.height), 2.4.dp.toPx()); drawCircle(Red, 3.6.dp.toPx(), Offset(size.width / 2, 5.dp.toPx())) }
    Column(Modifier.fillMaxWidth().rotate(listOf(-1.4f, 1f, -.5f, 1.3f)[x.id % 4]).heightIn(min = 146.dp).clip(RoundedCornerShape(2.dp)).background(PAPERS[x.id % 4]).clickable(role = Role.Checkbox) { Store.toggleTodo(x.id) }.padding(9.dp, 14.dp, 4.dp, 2.dp), Arrangement.SpaceBetween) {
        T(x.name, if (x.name.length > 40) 14 else 16, 700, if (done) Grey else Ink, Modifier.fillMaxWidth().padding(end = 5.dp), max = 6, align = TextAlign.Center, strike = done)
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Tick((if (done) "Undo: " else "Mark done: ") + x.name, done, Red, true) { Store.toggleTodo(x.id) }
            Bin(x.name, WoodText, click = delete)
        }
    }
}

@Composable fun EditScreen(s: Scr.Edit) {
    val ctx = LocalContext.current; val old = s.id?.let { Store.data.task(it) }
    var name by remember { mutableStateOf(old?.name ?: s.name) }
    var kind by remember { mutableStateOf(old?.kind ?: s.kind) }
    var course by remember { mutableStateOf(old?.courseId) }
    var date by remember { mutableStateOf(old?.due?.toLocalDate() ?: s.date ?: LocalDate.now()) }
    var min by remember { mutableIntStateOf(old?.due?.let { it.hour * 60 + it.minute } ?: if (s.date != null && s.date > LocalDate.now()) 9 * 60 else minOf(23 * 60, (LocalDateTime.now().hour + 2) * 60)) }
    var remind by remember { mutableStateOf(old?.reminders?.toSet() ?: defaultReminders(kind)) }
    var touched by remember { mutableStateOf(old != null) }
    var repeat by remember { mutableStateOf(old?.repeat ?: "NEVER") }
    var high by remember { mutableStateOf(old?.high ?: false) }
    var details by remember { mutableStateOf(old?.details ?: "") }
    val due = Rules.at(date, min); val past = old == null && due.isBefore(LocalDateTime.now())
    Page(if (old == null) "New bounty" else "Edit", { Nav.back() }, {
        Btn(if (old == null) "Add to the list" else "Save", modifier = Modifier.fillMaxWidth(), on = name.isNotBlank() && !past) {
            Store.saveTask(old?.id) { id ->
                val now = LocalDateTime.now(); val c = course.takeIf { kind != "Personal" && kind != "Birthday" }
                old?.copy(name = name.trim(), kind = kind, courseId = c, due = due, first = if (old.delays.isEmpty()) due else old.first, reminders = remind.sorted(), repeat = repeat, high = high, details = details.trim(), since = if (due == old.due) old.since else now, origin = if (due == old.due) old.origin else due)
                    ?: Task(id, name.trim(), kind, c, due, due, remind.sorted(), repeat, high, details.trim(), now)
            }
            Nav.pick(date); Nav.back()
        }
    }) {
        Field(if (kind == "Birthday") "Whose birthday?" else "What do you need to do?", name, "Type here") { name = it }
        run {
            T("Type", 15, 900)
            KindChips(kind) { k ->
                kind = k; if (!touched) remind = defaultReminders(k)
                if (k == "Birthday") { repeat = "YEARLY"; min = 9 * 60 } else if (repeat == "YEARLY") repeat = "NEVER"
            }
            val cs = Store.data.semesterCourses
            if (kind != "Personal" && kind != "Birthday" && cs.isNotEmpty()) { T("Course", 15, 900); Chips(cs.map { it.code }, { c -> cs.any { it.id == course && it.code == c } }) { c -> val id = cs.first { it.code == c }.id; course = if (course == id) null else id } }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Pick("Date", dayText(date), Modifier.weight(1f)) { pickDate(ctx, date) { date = it } }
                Pick(if (kind == "Birthday") "Remind at" else "Time", minText(min), Modifier.weight(1f)) { pickTime(ctx, min) { min = it } }
            }
            if (past) T("This time has already passed. Pick a later one.", 14, 700, RedText)
            T("Remind me before", 15, 900)
            Chips(REMIND.map { it.first }, { n -> REMIND.first { it.first == n }.second in remind }) { n -> val v = REMIND.first { it.first == n }.second; touched = true; remind = if (v in remind) remind - v else remind + v }
            T("Repeat", 15, 900)
            Chips(REPEAT.map { it.first }, { n -> REPEAT.first { it.first == n }.second == repeat }) { n -> repeat = REPEAT.first { it.first == n }.second }
            T("Priority", 15, 900)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Chip("Normal", !high, WoodText, Modifier.weight(1f)) { high = false }; Chip("High", high, Red, Modifier.weight(1f)) { high = true } }
            if (high) T("High opens a full-screen alarm at each reminder. During class it only vibrates.", 14, 500)
            Field("Details (optional)", details, "Topics, room, links", 2) { details = it }
        }
    }
}

@Composable fun TaskScreen(id: Int) {
    val t = Store.data.task(id)
    if (t == null) { LaunchedEffect(Unit) { Nav.back() }; return }
    Page(t.kind, { Nav.back() }) {
        T(t.name, 24, 900)
        if (t.state == Task.OPEN) T(dueText(t.due, t.birthday), 17, 700, if (t.due.isBefore(LocalDateTime.now())) RedText else Ink)
        else T((if (t.state == Task.DONE) "Done " else "Removed ") + (t.closedAt?.let { dayText(it.toLocalDate()) } ?: ""), 17, 700)
        Store.data.course(t.courseId)?.let { T("${it.code}, ${it.name}", 16, 500) }
        if (t.details.isNotBlank()) Card { T(t.details, 16, 500) }
        if (t.closeNote.isNotBlank()) Card { T("Why it was removed", 13, 700, Grey); T(t.closeNote, 16, 500) }
        if (t.reminders.isNotEmpty() && t.state == Task.OPEN) T("Reminders: " + REMIND.filter { it.second in t.reminders }.joinToString(", ") { it.first }, 15, 500)
        if (t.delays.isNotEmpty()) Card {
            T("First deadline ${dayText(t.first.toLocalDate())}, delayed ${t.delays.size}x", 15, 900, RedText)
            t.delays.forEach { x -> T("${dayText(x.from.toLocalDate())} to ${dayText(x.to.toLocalDate())}: ${x.reason}. ${x.note}", 15, 500, modifier = Modifier.padding(top = 6.dp)) }
        }
        if (t.state == Task.OPEN) {
            Btn("Done", Red, modifier = Modifier.fillMaxWidth()) { Store.done(id); Nav.back() }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Btn("Delay or remove", WoodText, modifier = Modifier.weight(1f), size = 16) { Nav.go(Scr.DelayTask(id)) }
                Btn("Edit", Color.Transparent, Ink, Modifier.weight(1f), size = 16, border = Ink) { Nav.go(Scr.Edit(id)) }
            }
            Btn("Delete", Color.Transparent, RedText, Modifier.fillMaxWidth(), 48.dp, 16) { askDeleteTask(t) { Nav.back() } }
        } else {
            Btn("Put it back on the list", modifier = Modifier.fillMaxWidth()) { Store.reopen(id); Nav.back() }
            Btn("Delete forever", Color.Transparent, RedText, Modifier.fillMaxWidth(), 48.dp, 16) { askDelete("Delete forever?", "\"${t.name}\" also leaves your history. This can't be undone.") { Store.erase(setOf(id)); Nav.back() } }
        }
    }
}

@Composable fun DelayScreen(id: Int) {
    val ctx = LocalContext.current; val t = Store.data.task(id)
    if (t == null || t.state != Task.OPEN) { LaunchedEffect(Unit) { Nav.back() }; return }
    val today = LocalDate.now(); val min = t.due.hour * 60 + t.due.minute
    val next = maxOf(today, t.due.toLocalDate()).plusDays(1)
    val thursday = next.with(TemporalAdjusters.nextOrSame(DayOfWeek.THURSDAY)).let { if (it == next) it.plusWeeks(1) else it }
    var date by remember { mutableStateOf(next) }; var time by remember { mutableIntStateOf(min) }
    var reason by remember { mutableStateOf("I couldn't do it") }; var note by remember { mutableStateOf("") }; var ask by remember { mutableStateOf(false) }
    val to = Rules.at(date, time); val ok = to.isAfter(LocalDateTime.now()) && to != t.due
    Page("Not today?", { Nav.back() }, {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (note.isBlank()) T("Write a note to delay or remove this.", 14, 700, Grey)
            Btn("Delay to ${dayText(date)}", modifier = Modifier.fillMaxWidth(), on = note.isNotBlank() && ok) { Store.delay(id, to, reason, note.trim()); Nav.stack.removeAll { it is Scr.TaskView || it is Scr.DelayTask } }
            Btn("Remove it, with this note", Color.Transparent, RedText, Modifier.fillMaxWidth(), 48.dp, 16, on = note.isNotBlank()) { ask = true }
        }
    }) {
        T(t.name, 20, 900)
        T(if (t.delays.isEmpty()) "Deadline ${dayText(t.due.toLocalDate())}" else "First deadline ${dayText(t.first.toLocalDate())}, delayed ${t.delays.size}x", 15, 700, RedText)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip(if (next == today.plusDays(1)) "Tomorrow" else dayText(next), date == next, Red, Modifier.weight(1f)) { date = next }
            Chip(dayText(thursday), date == thursday, Red, Modifier.weight(1f)) { date = thursday }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Pick("Date", dayText(date), Modifier.weight(1f)) { pickDate(ctx, date) { date = it } }
            Pick("Time", minText(time), Modifier.weight(1f)) { pickTime(ctx, time) { time = it } }
        }
        if (!ok) T("Pick a time that hasn't passed.", 14, 700, RedText)
        T("What happened?", 15, 900)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf("Deadline changed", "I couldn't do it").forEach { r -> Chip(r, reason == r, WoodText, Modifier.weight(1f)) { reason = r } } }
        Field("Note (needed)", note, "Why?", 3) { note = it }
    }
    if (ask) Ask("Remove it?", "\"${t.name}\" leaves your list. You can find it in More, History.", "Remove", close = { ask = false }) { Store.remove(id, note.trim()); Nav.stack.removeAll { it is Scr.TaskView || it is Scr.DelayTask } }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable private fun KindChips(kind: String, click: (String) -> Unit) = FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    KINDS.forEach { k -> val on = k == kind; Row(Modifier.heightIn(min = 46.dp).clip(RoundedCornerShape(10.dp)).background(if (on) WoodText else Slip).clickable(role = Role.RadioButton) { click(k) }.padding(11.dp, 8.dp), Arrangement.spacedBy(7.dp), Alignment.CenterVertically) { KindIcon(k, 22.dp, if (on) White else Ink); T(k, 15, 700, if (on) White else Ink) } }
}

@Composable fun EveningScreen() {
    val ctx = LocalContext.current; val d = Store.data; val today = LocalDate.now(); val planned = d.classesOn(today)
    var missed by remember { mutableStateOf(d.semesterCourses.filter { today in it.missed }.map { it.id }.toSet()) }
    var all by remember { mutableStateOf(planned.isEmpty()) }
    fun save(m: Set<Int>) {
        Store.update { x -> x.copy(eveningDone = today, courses = x.courses.map { c -> if (c.semesterId != x.activeSemester) c else c.copy(missed = if (c.id in m) (c.missed - today) + today else c.missed - today) }) }
        Reminders.cancel(ctx, Reminders.EVENING_ID); Nav.back()
    }
    Backdrop(Sec.Academic) { Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp, 14.dp), Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth().padding(top = 70.dp), Arrangement.SpaceBetween, Alignment.Bottom) { Plate("Did you miss any class?", dayText(today), 23, Modifier.weight(1f, false)); Spacer(Modifier.width(10.dp)); CloseBtn { Nav.back() } }
            Note { T(if (d.semesterCourses.isEmpty()) "Add your courses in Academic first." else if (planned.isEmpty()) "Your routine has no class today. Tap a course if you missed one anyway." else "Tap the ones you missed. Leave out a class that was cancelled.", 15, 500) }
            (if (all) d.semesterCourses else planned).forEach { c ->
                val m = c.id in missed; val fg = if (m) White else Ink
                Row(Modifier.fillMaxWidth().then(if (m) Modifier.background(Red) else Modifier).shojiOrMissed(m).clickable(role = Role.Checkbox) { missed = if (m) missed - c.id else missed + c.id }.padding(16.dp, 14.dp).heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).clip(RoundedCornerShape(2.dp)).background(if (m) Red else Color(0xFFFFFDF6)).padding(8.dp, 5.dp)) {
                        T(c.name, 17, 900, fg); val s = c.slots.filter { it.day == today.dayOfWeek.value }.joinToString(" and ") { minText(it.start) }
                        T(listOf(s, "missed ${c.missed.count { it != today }} before").filter { it.isNotEmpty() }.joinToString(", "), 14, 700, fg)
                    }
                    Box(Modifier.padding(start = 8.dp).clip(RoundedCornerShape(2.dp)).background(if (m) RedEdge else Indigo).padding(9.dp, 6.dp)) { T(if (m) "Missed" else "Not missed", 14, 900, White) }
                }
            }
            if (!all && d.semesterCourses.size > planned.size) Btn("I had an extra class", Indigo, White, Modifier.fillMaxWidth(), 48.dp, 16, Washi) { all = true }
        }
        Row(Modifier.padding(16.dp, 8.dp, 16.dp, 16.dp), Arrangement.spacedBy(10.dp)) {
            Btn("Missed none", Indigo, White, Modifier.weight(1f), border = Slip) { save(emptySet()) }
            Btn("Save", Slip, Ink, Modifier.weight(1f)) { save(missed) }
        }
    } }
}
private fun Modifier.shojiOrMissed(m: Boolean) = if (m) this else this.shoji(false)
