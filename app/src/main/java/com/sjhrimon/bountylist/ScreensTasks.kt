package com.sjhrimon.bountylist

import androidx.compose.foundation.Canvas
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

@Composable fun TaskRow(t: Task) {
    val fg = if (t.high) Slip else Ink; val late = !t.birthday && t.due.isBefore(LocalDateTime.now())
    Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).clip(RoundedCornerShape(12.dp)).background(if (t.high) Red else Slip).clickable { Nav.go(Scr.TaskView(t.id)) }.padding(4.dp, 6.dp, 14.dp, 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Tick("Mark done: ${t.name}", false, fg) { Store.done(t.id) }
        Column(Modifier.weight(1f).padding(start = 2.dp)) {
            T(t.name, 16, 700, fg, max = 2)
            val sub = listOfNotNull(dueText(t.due, t.birthday), Store.data.course(t.courseId)?.code, if (t.delays.isNotEmpty()) "delayed ${t.delays.size}x" else null)
            T(sub.joinToString(", "), 13, 700, if (t.high) Slip else if (late) RedText else Grey)
        }
        val days = ChronoUnit.DAYS.between(LocalDate.now(), t.due.toLocalDate())
        if (days > 1) T("$days days", 14, 900, fg, Modifier.padding(start = 8.dp))
    }
}

@Composable fun BountiesTab() {
    val d = Store.data; val today = LocalDate.now(); val open = d.open
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxWidth().height(206.dp)) {
            Box(Modifier.fillMaxSize().clip(RoundedCornerShape(0.dp))) { Water(Modifier.fillMaxWidth().height(118.dp).align(Alignment.BottomCenter).offset(y = 52.dp)) }
            Koi(Modifier.fillMaxSize().padding(top = 4.dp))
        }
        Row(Modifier.fillMaxWidth().background(Ink).padding(20.dp, 6.dp, 12.dp, 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Title("Bounty List", 25, Slip, Modifier.weight(1f)); IconBtn("Add a bounty", true, Red) { Nav.go(Scr.Edit(null)) }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp, 12.dp), Arrangement.spacedBy(8.dp)) {
            if (!d.setupSeen) Card(bg = Ink, click = { Nav.go(Scr.PhoneSetup) }) { T("Set up your phone first", 17, 900, Slip); T("Two minutes, so POCO doesn't block your reminders.", 14, 500, Slip) }
            if (open.isEmpty() && d.visibleTodos(today).isEmpty()) Card { T("Nothing here yet", 18, 900); T("Tap + to add your first task or to-do.", 15, 500) }
            @Composable fun group(name: String, date: String, l: List<Task>) { if (l.isNotEmpty()) { Head(name, date); l.forEach { key(it.id) { TaskRow(it) } } } }
            val day = { t: Task -> t.due.toLocalDate() }
            group("Late", "", open.filter { day(it) < today })
            group("Today", dayText(today), open.filter { day(it) == today })
            val todos = d.visibleTodos(today)
            if (todos.isNotEmpty()) {
                Head("To-do", "")
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Slip)) {
                    todos.forEach { x -> key(x.id) { Row(Modifier.fillMaxWidth().padding(4.dp, 0.dp), verticalAlignment = Alignment.CenterVertically) {
                        Tick((if (x.doneAt == null) "Mark done: " else "Undo: ") + x.name, x.doneAt != null, Ink, true) { Store.toggleTodo(x.id) }
                        T(x.name, 16, 500, if (x.doneAt == null) Ink else Grey, Modifier.weight(1f).padding(vertical = 10.dp), strike = x.doneAt != null)
                        Box(Modifier.heightIn(min = 46.dp).clickable(role = Role.Button) { Store.deleteTodo(x.id) }.padding(horizontal = 12.dp), Alignment.Center) { T("Delete", 13, 700, Grey) }
                    } } }
                }
            }
            group("Tomorrow", dayText(today.plusDays(1)), open.filter { day(it) == today.plusDays(1) })
            group("Next 7 days", "", open.filter { day(it) > today.plusDays(1) && day(it) <= today.plusDays(7) })
            group("Later", "", open.filter { day(it) > today.plusDays(7) })
        }
    }
}

@Composable fun Head(name: String, right: String) = Row(Modifier.fillMaxWidth().padding(2.dp, 6.dp, 2.dp, 0.dp), Arrangement.SpaceBetween, Alignment.Bottom) { T(name, 18, 900); T(right, 14, 700, Grey) }

@Composable fun EditScreen(s: Scr.Edit) {
    val ctx = LocalContext.current; val old = s.id?.let { Store.data.task(it) }
    var todo by remember { mutableStateOf(s.todo) }
    var name by remember { mutableStateOf(old?.name ?: s.name) }
    var kind by remember { mutableStateOf(old?.kind ?: s.kind) }
    var course by remember { mutableStateOf(old?.courseId) }
    var date by remember { mutableStateOf(old?.due?.toLocalDate() ?: LocalDate.now()) }
    var min by remember { mutableIntStateOf(old?.due?.let { it.hour * 60 + it.minute } ?: minOf(23 * 60, (LocalDateTime.now().hour + 2) * 60)) }
    var remind by remember { mutableStateOf(old?.reminders?.toSet() ?: defaultReminders(kind)) }
    var touched by remember { mutableStateOf(old != null) }
    var repeat by remember { mutableStateOf(old?.repeat ?: "NEVER") }
    var high by remember { mutableStateOf(old?.high ?: false) }
    var details by remember { mutableStateOf(old?.details ?: "") }
    val due = Rules.at(date, min); val past = !todo && old == null && due.isBefore(LocalDateTime.now())
    Page(if (old == null) "New bounty" else "Edit", { Nav.back() }, {
        Btn(if (old == null) "Add to the list" else "Save", modifier = Modifier.fillMaxWidth(), on = name.isNotBlank() && !past) {
            if (todo) Store.addTodo(name.trim()) else Store.saveTask(old?.id) { id ->
                val now = LocalDateTime.now(); val c = course.takeIf { kind != "Personal" && kind != "Birthday" }
                old?.copy(name = name.trim(), kind = kind, courseId = c, due = due, first = if (old.delays.isEmpty()) due else old.first, reminders = remind.sorted(), repeat = repeat, high = high, details = details.trim(), since = if (due == old.due) old.since else now)
                    ?: Task(id, name.trim(), kind, c, due, due, remind.sorted(), repeat, high, details.trim(), now)
            }
            Nav.back()
        }
    }) {
        if (old == null) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Chip("Task with a date", !todo, Red, Modifier.weight(1f)) { todo = false }; Chip("Simple to-do", todo, Red, Modifier.weight(1f)) { todo = true } }
        Field(if (kind == "Birthday" && !todo) "Whose birthday?" else "What do you need to do?", name, "Type here") { name = it }
        if (!todo) {
            T("Type", 15, 900)
            Chips(KINDS, { it == kind }) { k ->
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
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Chip("Normal", !high, Ink, Modifier.weight(1f)) { high = false }; Chip("High", high, Red, Modifier.weight(1f)) { high = true } }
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
                Btn("Delay or remove", modifier = Modifier.weight(1f), size = 16) { Nav.go(Scr.DelayTask(id)) }
                Btn("Edit", Color.Transparent, Ink, Modifier.weight(1f), size = 16, border = Ink) { Nav.go(Scr.Edit(id)) }
            }
        } else Btn("Put it back on the list", modifier = Modifier.fillMaxWidth()) { Store.reopen(id); Nav.back() }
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
            Btn("Remove it, with this note", Color.Transparent, RedText, Modifier.fillMaxWidth(), 48.dp, 16, on = true) { if (note.isNotBlank()) ask = true }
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
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf("Deadline changed", "I couldn't do it").forEach { r -> Chip(r, reason == r, Ink, Modifier.weight(1f)) { reason = r } } }
        Field("Note (needed)", note, "Why?", 3) { note = it }
    }
    if (ask) Ask("Remove it?", "\"${t.name}\" leaves your list. You can find it in More, History.", "Remove", close = { ask = false }) { Store.remove(id, note.trim()); Nav.stack.removeAll { it is Scr.TaskView || it is Scr.DelayTask } }
}

@Composable fun EveningScreen() {
    val d = Store.data; val today = LocalDate.now(); val planned = d.classesOn(today)
    var missed by remember { mutableStateOf(d.semesterCourses.filter { today in it.missed }.map { it.id }.toSet()) }
    var all by remember { mutableStateOf(planned.isEmpty()) }
    fun save(m: Set<Int>) {
        Store.update { x -> x.copy(eveningDone = today, courses = x.courses.map { c -> if (c.semesterId != x.activeSemester) c else c.copy(missed = if (c.id in m) (c.missed - today) + today else c.missed - today) }) }
        Nav.back()
    }
    Column(Modifier.fillMaxSize().background(Ink)) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp, 28.dp), Arrangement.spacedBy(12.dp)) {
            T(dayText(today), 16, 700, Slip); Title("Did you miss any class?", 32, Slip)
            T(if (d.semesterCourses.isEmpty()) "Add your courses in More, Semester setup." else "Tap the ones you missed. Leave out a class that was cancelled.", 16, 500, Slip)
            (if (all) d.semesterCourses else planned).forEach { c ->
                val m = c.id in missed; val fg = if (m) Slip else Ink
                Row(Modifier.fillMaxWidth().heightIn(min = 78.dp).clip(RoundedCornerShape(16.dp)).background(if (m) Red else Slip).clickable(role = Role.Checkbox) { missed = if (m) missed - c.id else missed + c.id }.padding(16.dp, 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        T(c.name, 17, 900, fg); val s = c.slots.filter { it.day == today.dayOfWeek.value }.joinToString(" and ") { minText(it.start) }
                        T(listOf(s, "missed ${c.missed.count { it != today }} before").filter { it.isNotEmpty() }.joinToString(", "), 14, 700, fg)
                    }
                    T(if (m) "Missed" else "Not missed", 15, 900, fg)
                }
            }
            if (!all && d.semesterCourses.size > planned.size) Btn("I had an extra class", Ink, Slip, Modifier.fillMaxWidth(), 48.dp, 16) { all = true }
        }
        Row(Modifier.padding(20.dp, 8.dp, 20.dp, 20.dp), Arrangement.spacedBy(10.dp)) {
            Btn("Missed none", Ink, Slip, Modifier.weight(1f), border = Slip) { save(emptySet()) }
            Btn("Save", Slip, Ink, Modifier.weight(1f)) { save(missed) }
        }
    }
}
