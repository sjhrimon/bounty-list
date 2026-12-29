package com.sjhrimon.bountylist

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
import androidx.compose.ui.unit.dp
import com.sjhrimon.bountylist.core.Marks

val DAYS = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

/** What the final needs, in words and as a short number. */
fun need(c: Course, goal: Double): Pair<String, String> {
    if (c.lab) return if (c.started) "Lab total" + (if (c.parts["Total"]!!.guess) ", my guess" else "") to "${num(c.expectedTotal())}/100" else "Lab, no mark yet" to "-"
    if (!c.started) return "No marks yet" to "-"
    val f = c.parts["Final"]
    if (f != null && !f.guess) return "Total, grade point ${num(Marks.gradePoint(c.expectedTotal()))}" to "${num(c.expectedTotal())}/100"
    val n = Marks.neededInFinal(c.beforeFinal(), Marks.totalFor(goal))
    return when {
        n > 40 -> "Best possible is ${num(Marks.gradePoint(c.beforeFinal() + 40))}" to "${num(goal)} is out of reach"
        n == 0.0 -> "${num(goal)} is safe" to "0/40"
        n > 32 -> "Hard to reach, needed in the final" to "${num(n)}/40"
        else -> "Needed in the final" to "${num(n)}/40"
    }
}

@Composable fun MarksTab() {
    val d = Store.data; val cs = d.semesterCourses; val sgpa = d.sgpa()
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().background(Ink).padding(20.dp, 16.dp), Arrangement.SpaceBetween, Alignment.Bottom) {
            Column { Title("Marks", 27, Slip); T(d.semesters.firstOrNull { it.id == d.activeSemester }?.name ?: "No semester yet", 15, 700, Slip) }
            Column(horizontalAlignment = Alignment.End) { T("Expected SGPA, goal ${String.format(java.util.Locale.US, "%.2f", d.goal)}", 13, 700, Slip); Title(sgpa?.let { String.format(java.util.Locale.US, "%.2f", it) } ?: "-", 32, Slip) }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp, 14.dp), Arrangement.spacedBy(10.dp)) {
            d.tasks.filter { it.markPending }.forEach { t ->
                Card(bg = Red) {
                    T("${t.name} is done. Is the mark out?", 16, 900, Slip)
                    Row(Modifier.padding(top = 8.dp), Arrangement.spacedBy(8.dp)) {
                        Btn("Add mark", Slip, Ink, Modifier.weight(1f), 46.dp, 15) { val id = t.courseId!!; Store.markAsked(t.id); if (Store.data.course(id) != null) Nav.go(Scr.CourseMarks(id)) }
                        Btn("Not needed", Red, Slip, Modifier.weight(1f), 46.dp, 15, Slip) { Store.markAsked(t.id) }
                    }
                }
            }
            if (cs.isEmpty()) Card(click = { Nav.go(Scr.SemesterSetup) }) { T("Add your courses", 18, 900); T("Course code, name, credits and class times, once per semester.", 15, 500) }
            cs.forEach { c ->
                val (what, n) = need(c, d.goal); val bad = n.contains("out of reach") || what.startsWith("Hard")
                Card(click = { Nav.go(Scr.CourseMarks(c.id)) }) {
                    T(c.name, 17, 900); T("${c.code}, ${num(c.credits)} credits, missed ${c.missed.size}", 14, 700, Grey)
                    Row(Modifier.fillMaxWidth().padding(top = 6.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) { T(what, 15, 700, if (bad) RedText else Ink, Modifier.weight(1f)); T(n, 17, 900, if (bad) RedText else Ink) }
                    if (!c.lab && c.started && c.missingParts.isNotEmpty() && c.parts["Final"]?.guess != false) T("Counts 0 for: ${c.missingParts.joinToString(", ")}", 13, 500, Grey)
                }
            }
            if (sgpa != null) {
                val n = cs.count { it.started }
                T((if (n < cs.size) "SGPA counts $n of ${cs.size} courses. " else "") + "Where the final has no mark or guess, it assumes the final goes like your marks so far.", 14, 500, Grey)
                if (sgpa + 1e-9 < d.goal) {
                    val worst = cs.filter { it.started && Marks.gradePoint(it.expectedTotal()) < d.goal }.minByOrNull { Marks.gradePoint(it.expectedTotal()) }
                    if (worst != null) T("${worst.code} is pulling your SGPA down the most.", 15, 700, RedText)
                }
            }
        }
    }
}

@Composable fun CourseMarksScreen(id: Int) {
    val c = Store.data.course(id)
    if (c == null) { LaunchedEffect(Unit) { Nav.back() }; return }
    var edit by remember { mutableStateOf<String?>(null) }
    @Composable fun row(name: String, key: String, m: M?, max: Double) = Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { edit = key }.padding(16.dp, 8.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        T(name, 16, 500); T(if (m == null) "Add" else (if (m.guess) "Waiting, guess " else "") + "${num(m.value)} / ${num(max)}", 16, 900, if (m == null || m.guess) RedText else Ink)
    }
    Page(c.code, { Nav.back() }) {
        T(c.name, 20, 900)
        Column(Modifier.clip(RoundedCornerShape(16.dp)).background(Slip)) {
            if (c.lab) row("Lab total", "Total", c.parts["Total"], 100.0) else {
                row("Attendance", "Attendance", c.parts["Attendance"], 7.0)
                c.quizzes.forEachIndexed { i, q -> row("Quiz ${i + 1}", "Q$i", q, 15.0) }
                Row(Modifier.fillMaxWidth().padding(16.dp, 8.dp), Arrangement.SpaceBetween) { T("Quiz average", 16, 900); T("${num(Marks.quizAverage(c.quizzes.filterNotNull().map { it.value }, c.quizCount))} / 15", 16, 900) }
                Course.PARTS.drop(1).forEach { (n, max) -> row(n, n, c.parts[n], max) }
            }
            val (what, n) = need(c, Store.data.goal)
            Row(Modifier.fillMaxWidth().background(Red).padding(16.dp, 12.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) { T(what, 16, 700, Slip, Modifier.weight(1f)); Title(n, if (n.length > 8) 16 else 25, Slip) }
        }
        if (!c.lab) {
            Btn("Add an extra quiz", Color.Transparent, Ink, Modifier.fillMaxWidth(), 48.dp, 16, Ink) { Store.course(id) { it.copy(quizzes = it.quizzes + null) } }
            T("Which quizzes count?", 15, 900)
            Chips(listOf("All", "Best 2", "Best 3"), { it == when (c.quizCount) { 0 -> "All"; 2 -> "Best 2"; else -> "Best 3" } }) { n -> Store.course(id) { it.copy(quizCount = when (n) { "All" -> 0; "Best 2" -> 2; else -> 3 }) } }
            T("The average uses only quizzes you filled in. If you missed one, enter 0.", 14, 500, Grey)
        }
        if (c.missed.isNotEmpty()) Card { T("Missed ${c.missed.size} classes", 16, 900); T(c.missed.sorted().joinToString(", ") { dayText(it) }, 14, 500) }
    }
    edit?.let { k ->
        val quiz = k.startsWith("Q"); val i = if (quiz) k.drop(1).toInt() else -1
        val max = if (quiz) 15.0 else if (k == "Total") 100.0 else Course.PARTS.first { it.first == k }.second
        val cur = if (quiz) c.quizzes.getOrNull(i) else c.parts[k]
        var text by remember(k) { mutableStateOf(cur?.let { num(it.value) } ?: "") }; var guess by remember(k) { mutableStateOf(cur?.guess ?: false) }
        val v = text.trim().toDoubleOrNull(); val ok = v != null && v >= 0 && v <= max
        fun put(m: M?) { Store.course(id) { x -> if (quiz) x.copy(quizzes = x.quizzes.mapIndexed { j, q -> if (j == i) m else q }) else x.copy(parts = if (m == null) x.parts - k else x.parts + (k to m)) }; edit = null }
        Ask(if (quiz) "Quiz ${i + 1}" else k, "", "Save", close = { edit = null }, extra = {
            Field("Out of ${num(max)}", text, "0", number = true) { text = it }
            if (text.isNotBlank() && !ok) T("Enter a number from 0 to ${num(max)}.", 14, 700, RedText)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Chip("Real mark", !guess, Ink, Modifier.weight(1f)) { guess = false }; Chip("My guess", guess, Ink, Modifier.weight(1f)) { guess = true } }
            if (cur != null) Btn("Clear this mark", Color.Transparent, RedText, Modifier.fillMaxWidth(), 44.dp, 15) { put(null) }
            else if (quiz && c.quizzes.size > 3) Btn("Delete this quiz", Color.Transparent, RedText, Modifier.fillMaxWidth(), 44.dp, 15) { Store.course(id) { x -> x.copy(quizzes = x.quizzes.filterIndexed { j, _ -> j != i }) }; edit = null }
        }) { if (ok) put(M(v!!, guess)) }
    }
}

@Composable fun SemesterScreen() {
    val d = Store.data; var adding by remember { mutableStateOf(d.activeSemester == null) }; var name by remember { mutableStateOf("") }
    Page("Semester", { Nav.back() }) {
        if (d.semesters.isNotEmpty()) { T("Current semester", 15, 900); Chips(d.semesters.map { it.name }, { n -> d.semesters.any { it.id == d.activeSemester && it.name == n } }, Red) { n -> Store.update { x -> x.copy(activeSemester = x.semesters.first { it.name == n }.id) } } }
        if (adding) {
            Field("New semester name", name, "Fall 2026") { name = it }
            Btn("Start this semester", modifier = Modifier.fillMaxWidth(), on = name.isNotBlank() && d.semesters.none { it.name == name.trim() }) { Store.update { x -> x.copy(nextId = x.nextId + 1, semesters = x.semesters + Semester(x.nextId, name.trim()), activeSemester = x.nextId) }; adding = false; name = "" }
        } else Btn("Start a new semester", Color.Transparent, Ink, Modifier.fillMaxWidth(), 48.dp, 16, Ink) { adding = true }
        if (d.activeSemester != null) {
            T("Courses", 18, 900)
            d.semesterCourses.forEach { c -> Card(click = { Nav.go(Scr.CourseEdit(c.id)) }) {
                T("${c.code}, ${c.name}", 16, 900); T("${num(c.credits)} credits" + (if (c.lab) ", lab" else ""), 14, 700, Grey)
                T(if (c.slots.isEmpty()) "No class times yet" else c.slots.sortedBy { it.day }.joinToString("\n") { "${DAYS[it.day - 1]} ${minText(it.start)} to ${minText(it.end)}" }, 14, 500)
            } }
            Btn("Add a course", Red, modifier = Modifier.fillMaxWidth()) { Nav.go(Scr.CourseEdit(null)) }
            T("SGPA goal", 15, 900)
            Chips(listOf("2.50", "2.75", "3.00", "3.25", "3.50", "3.75", "4.00"), { it.toDouble() == d.goal }) { g -> Store.update { it.copy(goal = g.toDouble()) } }
        }
    }
}

@Composable fun CourseEditScreen(id: Int?) {
    val ctx = LocalContext.current; val old = Store.data.course(id)
    var code by remember { mutableStateOf(old?.code ?: "") }; var name by remember { mutableStateOf(old?.name ?: "") }
    var lab by remember { mutableStateOf(old?.lab ?: false) }; var credits by remember { mutableStateOf(old?.let { num(it.credits) } ?: "3") }
    var slots by remember { mutableStateOf(old?.slots ?: emptyList()) }
    var day by remember { mutableIntStateOf(7) }; var start by remember { mutableIntStateOf(8 * 60 + 30) }; var end by remember { mutableIntStateOf(10 * 60) }; var ask by remember { mutableStateOf(false) }
    val cr = credits.toDoubleOrNull()
    Page(if (old == null) "Add a course" else "Edit course", { Nav.back() }, {
        Btn("Save course", modifier = Modifier.fillMaxWidth(), on = code.isNotBlank() && name.isNotBlank() && cr != null && cr > 0 && cr <= 20) {
            Store.update { x ->
                if (old != null) x.copy(courses = x.courses.map { if (it.id == id) it.copy(code = code.trim(), name = name.trim(), lab = lab, credits = cr!!, slots = slots) else it })
                else x.copy(nextId = x.nextId + 1, courses = x.courses + Course(x.nextId, x.activeSemester!!, code.trim(), name.trim(), cr!!, lab, slots))
            }
            Nav.back()
        }
    }) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Chip("Theory", !lab, Red, Modifier.weight(1f)) { lab = false; credits = "3" }; Chip("Lab", lab, Red, Modifier.weight(1f)) { lab = true; credits = "1.5" } }
        Field("Course code", code, "CSE323") { code = it }; Field("Course name", name, "Operating Systems") { name = it }; Field("Credits", credits, "3", number = true) { credits = it }
        T("Weekly classes", 18, 900)
        slots.sortedWith(compareBy({ it.day }, { it.start })).forEach { s -> Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Slip).padding(start = 14.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) { T("${DAYS[s.day - 1]} ${minText(s.start)} to ${minText(s.end)}", 16, 700); Btn("Delete", Slip, RedText, h = 46.dp, size = 14) { slots = slots - s } } }
        Chips(listOf("Sat", "Sun", "Mon", "Tue", "Wed", "Thu", "Fri"), { it == DAYS[day - 1] }) { day = DAYS.indexOf(it) + 1 }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Pick("Starts", minText(start), Modifier.weight(1f)) { pickTime(ctx, start) { start = it; if (end <= it) end = minOf(it + 90, 1439) } }; Pick("Ends", minText(end), Modifier.weight(1f)) { pickTime(ctx, end) { end = it } } }
        if (end <= start) T("The class must end after it starts.", 14, 700, RedText)
        Btn("Add this class time", Color.Transparent, Ink, Modifier.fillMaxWidth(), 48.dp, 16, Ink, on = end > start) { val s = Slot(day, start, end); if (s !in slots) slots = slots + s }
        if (old != null) Btn("Delete this course", Color.Transparent, RedText, Modifier.fillMaxWidth(), 48.dp, 16) { ask = true }
    }
    if (ask && old != null) Ask("Delete ${old.code}?", "Its marks and missed classes are deleted too. This can't be undone.", "Delete", close = { ask = false }) { Store.update { x -> x.copy(courses = x.courses.filter { it.id != id }) }; Nav.back() }
}
