package com.sjhrimon.bountylist

import android.content.Context
import android.util.AtomicFile
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.sjhrimon.bountylist.core.Marks
import com.sjhrimon.bountylist.core.Rules
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime

data class Delay(val on: LocalDateTime, val from: LocalDateTime, val to: LocalDateTime, val reason: String, val note: String)

data class Task(
    val id: Int, val name: String, val kind: String, val courseId: Int?, val first: LocalDateTime, val due: LocalDateTime,
    val reminders: List<Int>, val repeat: String, val high: Boolean, val details: String, val since: LocalDateTime,
    val delays: List<Delay> = emptyList(), val state: String = OPEN, val closedAt: LocalDateTime? = null,
    val closeNote: String = "", val snooze: LocalDateTime? = null, val markPending: Boolean = false,
    /** First date of a repeating task, so the 31st stays the 31st. */
    val origin: LocalDateTime = first,
) {
    val birthday get() = kind == "Birthday"
    fun reminderTimes(): List<LocalDateTime> =
        (reminders.map { Rules.reminderAt(due, it) } + listOfNotNull(snooze)).filter { it.isAfter(since) }.distinct()

    companion object { const val OPEN = "OPEN"; const val DONE = "DONE"; const val REMOVED = "REMOVED" }
}

data class Todo(val id: Int, val name: String, val doneAt: LocalDateTime? = null)

/** A mark is real, or a guess while the teacher has not entered it yet. */
data class M(val value: Double, val guess: Boolean)
data class Slot(val day: Int, val start: Int, val end: Int)

data class Course(
    val id: Int, val semesterId: Int, val code: String, val name: String, val credits: Double, val lab: Boolean,
    val slots: List<Slot> = emptyList(), val missed: List<LocalDate> = emptyList(),
    val quizzes: List<M?> = listOf(null, null, null), val quizCount: Int = 0,
    val parts: Map<String, M> = emptyMap(),
) {
    /** Everything except the final, out of 60, counting guesses. */
    fun beforeFinal(): Double =
        Marks.quizAverage(quizzes.filterNotNull().map { it.value }, quizCount) +
            listOf("Attendance", "Presentation", "Assignment", "Mid").sumOf { parts[it]?.value ?: 0.0 }
    /** Marks available in the parts that are filled in. */
    private fun filledMax(): Double =
        (if (quizzes.any { it != null }) 15.0 else 0.0) + PARTS.filter { it.first != "Final" && it.first in parts }.sumOf { it.second }
    val started get() = if (lab) "Total" in parts else filledMax() > 0 || "Final" in parts
    /** Uses the final mark or guess; without one, assumes the final goes like the marks so far. */
    fun expectedTotal(): Double {
        if (lab) return parts["Total"]?.value ?: 0.0
        val b = beforeFinal(); val f = parts["Final"]
        if (f != null) return b + f.value
        val max = filledMax(); return if (max == 0.0) 0.0 else b / max * 100
    }
    /** Filled floors of the pagoda, out of five. */
    val floors get() = if (lab) (if ("Total" in parts) 5 else 0) else listOf("Attendance" in parts, quizzes.any { it != null }, "Presentation" in parts || "Assignment" in parts, "Mid" in parts, "Final" in parts).count { it }
    val missingParts get() = PARTS.map { it.first }.filter { it != "Final" && it !in parts } + (if (quizzes.all { it == null }) listOf("Quiz") else emptyList())

    companion object { val PARTS = listOf("Attendance" to 7.0, "Presentation" to 8.0, "Assignment" to 5.0, "Mid" to 25.0, "Final" to 40.0) }
}

data class Semester(val id: Int, val name: String)
data class Entry(val id: Int, val date: LocalDate, val poisha: Long, val note: String)
data class Person(val name: String, val entries: List<Entry>) { val balance get() = entries.sumOf { it.poisha } }
data class LogItem(val id: Int, val date: LocalDate, val sent: String, val feedback: String)

data class AppData(
    val nextId: Int = 1, val tasks: List<Task> = emptyList(), val todos: List<Todo> = emptyList(),
    val semesters: List<Semester> = emptyList(), val activeSemester: Int? = null, val courses: List<Course> = emptyList(),
    val people: List<Person> = emptyList(), val log: List<LogItem> = emptyList(),
    val eveningMin: Int = 21 * 60, val goal: Double = 3.0, val lock: Boolean = false,
    val eveningDone: LocalDate? = null, val lastLook: LocalDateTime = LocalDateTime.now(),
    val ringing: Map<Int, LocalDateTime> = emptyMap(), val lastBackup: LocalDate? = null, val setupSeen: Boolean = false,
) {
    val open get() = tasks.filter { it.state == Task.OPEN }.sortedBy { it.due }
    val semesterCourses get() = courses.filter { it.semesterId == activeSemester }
    fun course(id: Int?) = courses.firstOrNull { it.id == id }
    fun task(id: Int) = tasks.firstOrNull { it.id == id }
    fun board(today: LocalDate) = open.filter { Rules.onBoard(it.due.toLocalDate(), it.birthday, today) }
        .sortedWith(compareByDescending<Task> { it.high }.thenBy { it.due })
    fun doneToday(today: LocalDate) = tasks.filter { it.state == Task.DONE && it.closedAt?.toLocalDate() == today }.sortedByDescending { it.closedAt }
    /** To-dos ticked today stay visible until tomorrow. */
    fun visibleTodos(today: LocalDate) = todos.filter { it.doneAt == null || it.doneAt.toLocalDate() == today }.sortedBy { it.doneAt != null }
    fun classesOn(d: LocalDate) = semesterCourses.filter { c -> c.slots.any { it.day == d.dayOfWeek.value } }
        .sortedBy { c -> c.slots.filter { it.day == d.dayOfWeek.value }.minOf { it.start } }
    fun inClass(now: LocalDateTime) = semesterCourses.any { c -> c.slots.any { Rules.inClass(it.day, it.start, it.end, now) } }
    fun sgpa(): Double? = semesterCourses.filter { it.started }.takeIf { it.isNotEmpty() }
        ?.let { l -> Marks.sgpa(l.map { Marks.CourseTotal(it.credits, it.expectedTotal()) }) }
}

/** All data lives in one small file in the app's private storage. */
object Store {
    var data by mutableStateOf(AppData()); private set
    private var loaded = false
    private lateinit var app: Context
    private fun file() = AtomicFile(File(app.filesDir, "data.json"))

    @Synchronized fun init(ctx: Context) {
        if (loaded) return
        app = ctx.applicationContext
        val f = file()
        if (f.baseFile.exists()) {
            try { data = parse(String(f.readFully())) }
            catch (e: Exception) { f.baseFile.copyTo(File(app.filesDir, "data.broken.json"), overwrite = true) }
        }
        loaded = true
    }

    @Synchronized fun update(change: (AppData) -> AppData) {
        data = change(data)
        val f = file(); val out = f.startWrite()
        try { out.write(json(data).toString().toByteArray()); f.finishWrite(out) } catch (e: Exception) { f.failWrite(out); throw e }
        Reminders.schedule(app)
        BoardWidget.refresh(app)
    }

    // ---- tasks ----
    fun saveTask(id: Int?, make: (Int) -> Task) = update { d ->
        if (id == null) d.copy(nextId = d.nextId + 1, tasks = d.tasks + make(d.nextId))
        else d.copy(tasks = d.tasks.map { if (it.id == id) make(id) else it })
    }
    private val MARKED = setOf("Quiz", "Assignment", "Mid", "Final", "Presentation")
    const val TEST = "Test"
    fun done(id: Int) {
        val t = data.task(id)?.takeIf { it.state == Task.OPEN } ?: return
        if (t.kind == TEST) { update { d -> d.copy(tasks = d.tasks - t, ringing = d.ringing - id) }; Reminders.cancel(app, id); return }
        val now = LocalDateTime.now()
        val closed = t.copy(state = Task.DONE, closedAt = now, snooze = null, markPending = t.kind in MARKED && t.courseId != null)
        val next = Rules.nextOccurrence(t.origin, t.repeat, maxOf(now, t.due))
        update { d ->
            if (next == null) d.copy(tasks = d.tasks.map { if (it.id == id) closed else it }, ringing = d.ringing - id)
            else d.copy(
                nextId = d.nextId + 1, ringing = d.ringing - id,
                tasks = d.tasks.map { if (it.id == id) it.copy(first = next, due = next, delays = emptyList(), snooze = null, since = now) else it } + closed.copy(id = d.nextId, repeat = "NEVER"),
            )
        }
        Reminders.cancel(app, id)
    }
    fun delay(id: Int, to: LocalDateTime, reason: String, note: String) {
        change(id) { it.copy(due = to, delays = it.delays + Delay(LocalDateTime.now(), it.due, to, reason, note), snooze = null, since = LocalDateTime.now()) }
    }
    fun remove(id: Int, note: String) = change(id) { it.copy(state = Task.REMOVED, closedAt = LocalDateTime.now(), closeNote = note, snooze = null) }
    /** Deleted bounties go to History, where they can be put back or erased. */
    fun delete(ids: Set<Int>) {
        update { d -> d.copy(tasks = d.tasks.map { if (it.id in ids) it.copy(state = Task.REMOVED, closedAt = LocalDateTime.now(), closeNote = "Deleted", snooze = null, markPending = false) else it }, ringing = d.ringing - ids) }
        ids.forEach { Reminders.cancel(app, it) }
    }
    fun erase(ids: Set<Int>) = update { d -> d.copy(tasks = d.tasks.filter { it.id !in ids || it.state == Task.OPEN }) }
    fun reopen(id: Int) = change(id) { it.copy(state = Task.OPEN, closedAt = null, closeNote = "", since = LocalDateTime.now(), markPending = false) }
    fun snooze(id: Int) = change(id) { it.copy(snooze = LocalDateTime.now().plusHours(1).withNano(0)) }
    private fun change(id: Int, f: (Task) -> Task) {
        update { d -> d.copy(tasks = d.tasks.map { if (it.id == id) f(it) else it }, ringing = d.ringing - id) }
        Reminders.cancel(app, id)
    }
    fun markAsked(id: Int) = update { d -> d.copy(tasks = d.tasks.map { if (it.id == id) it.copy(markPending = false) else it }) }

    fun addTodo(name: String) = update { it.copy(nextId = it.nextId + 1, todos = it.todos + Todo(it.nextId, name)) }
    fun toggleTodo(id: Int) = update { d -> d.copy(todos = d.todos.map { if (it.id == id) it.copy(doneAt = if (it.doneAt == null) LocalDateTime.now() else null) else it }) }
    fun deleteTodos(ids: Set<Int>) = update { d -> d.copy(todos = d.todos.filter { it.id !in ids }) }
    fun course(id: Int, f: (Course) -> Course) = update { d -> d.copy(courses = d.courses.map { if (it.id == id) f(it) else it }) }

    fun addMoney(name: String, date: LocalDate, poisha: Long, note: String) = update { d ->
        val e = Entry(d.nextId, date, poisha, note); val key = Rules.personKey(name)
        val known = d.people.any { Rules.personKey(it.name) == key }
        d.copy(nextId = d.nextId + 1, people = if (known) d.people.map { if (Rules.personKey(it.name) == key) it.copy(entries = it.entries + e) else it }
            else d.people + Person(name.trim().replace(Regex("\\s+"), " "), listOf(e)))
    }
    fun deletePeople(names: Set<String>) = update { d -> d.copy(people = d.people.filter { it.name !in names }) }
    fun deleteMoney(entryId: Int) = update { d -> d.copy(people = d.people.map { p -> p.copy(entries = p.entries.filter { it.id != entryId }) }.filter { it.entries.isNotEmpty() }) }

    // ---- backup ----
    fun export(): String = json(data).toString(1)
    fun import(text: String) { val d = parse(text); update { d.copy(lastLook = LocalDateTime.now(), ringing = emptyMap()) } }

    // ---- file format ----
    private fun <X> arr(l: List<X>, f: (X) -> Any) = JSONArray().also { a -> l.forEach { a.put(f(it)) } }
    private fun obj(vararg p: Pair<String, Any?>) = JSONObject().also { o -> p.forEach { (k, v) -> if (v != null) o.put(k, v) } }
    private fun m(x: M?): Any = if (x == null) JSONObject.NULL else obj("v" to x.value, "g" to x.guess)

    private fun json(d: AppData): JSONObject = obj(
        "app" to "bounty-list", "version" to 1, "nextId" to d.nextId, "activeSemester" to d.activeSemester,
        "eveningMin" to d.eveningMin, "goal" to d.goal, "lock" to d.lock, "eveningDone" to d.eveningDone?.toString(),
        "lastLook" to d.lastLook.toString(), "lastBackup" to d.lastBackup?.toString(), "setupSeen" to d.setupSeen,
        "ringing" to arr(d.ringing.toList()) { obj("id" to it.first, "until" to it.second.toString()) },
        "tasks" to arr(d.tasks) { t ->
            obj("id" to t.id, "name" to t.name, "kind" to t.kind, "course" to t.courseId, "first" to t.first.toString(), "due" to t.due.toString(),
                "reminders" to arr(t.reminders) { it }, "repeat" to t.repeat, "high" to t.high, "details" to t.details, "since" to t.since.toString(),
                "delays" to arr(t.delays) { obj("on" to it.on.toString(), "from" to it.from.toString(), "to" to it.to.toString(), "reason" to it.reason, "note" to it.note) },
                "state" to t.state, "closedAt" to t.closedAt?.toString(), "closeNote" to t.closeNote, "snooze" to t.snooze?.toString(), "markPending" to t.markPending, "origin" to t.origin.toString())
        },
        "todos" to arr(d.todos) { obj("id" to it.id, "name" to it.name, "doneAt" to it.doneAt?.toString()) },
        "semesters" to arr(d.semesters) { obj("id" to it.id, "name" to it.name) },
        "courses" to arr(d.courses) { c ->
            obj("id" to c.id, "semester" to c.semesterId, "code" to c.code, "name" to c.name, "credits" to c.credits, "lab" to c.lab,
                "slots" to arr(c.slots) { obj("day" to it.day, "start" to it.start, "end" to it.end) },
                "missed" to arr(c.missed) { it.toString() }, "quizzes" to arr(c.quizzes) { m(it) }, "quizCount" to c.quizCount,
                "parts" to JSONObject().also { o -> c.parts.forEach { (k, v) -> o.put(k, m(v)) } })
        },
        "people" to arr(d.people) { p -> obj("name" to p.name, "entries" to arr(p.entries) { obj("id" to it.id, "date" to it.date.toString(), "poisha" to it.poisha, "note" to it.note) }) },
        "log" to arr(d.log) { obj("id" to it.id, "date" to it.date.toString(), "sent" to it.sent, "feedback" to it.feedback) },
    )

    private fun <X> JSONObject.list(k: String, f: (JSONObject) -> X): List<X> { val a = optJSONArray(k) ?: return emptyList(); return (0 until a.length()).map { f(a.getJSONObject(it)) } }
    private fun JSONObject.str(k: String): String? = if (has(k) && !isNull(k)) getString(k) else null
    private fun JSONObject.time(k: String) = str(k)?.let { LocalDateTime.parse(it) }
    private fun JSONObject.day(k: String) = str(k)?.let { LocalDate.parse(it) }
    private fun JSONObject.intOrNull(k: String): Int? = if (has(k) && !isNull(k)) getInt(k) else null
    private fun mark(o: JSONObject) = M(o.getDouble("v"), o.getBoolean("g"))

    private fun parse(text: String): AppData {
        val o = JSONObject(text)
        require(o.optString("app") == "bounty-list") { "not a Bounty List backup" }
        return AppData(
            nextId = o.getInt("nextId"), activeSemester = o.intOrNull("activeSemester"), eveningMin = o.optInt("eveningMin", 1260),
            goal = o.optDouble("goal", 3.0), lock = o.optBoolean("lock"), eveningDone = o.day("eveningDone"),
            lastLook = o.time("lastLook") ?: LocalDateTime.now(), lastBackup = o.day("lastBackup"), setupSeen = o.optBoolean("setupSeen"),
            ringing = o.list("ringing") { it.getInt("id") to it.time("until")!! }.toMap(),
            tasks = o.list("tasks") { t ->
                val r = t.getJSONArray("reminders")
                Task(t.getInt("id"), t.getString("name"), t.getString("kind"), t.intOrNull("course"), t.time("first")!!, t.time("due")!!,
                    (0 until r.length()).map { r.getInt(it) }, t.getString("repeat"), t.getBoolean("high"), t.optString("details"), t.time("since")!!,
                    t.list("delays") { Delay(it.time("on")!!, it.time("from")!!, it.time("to")!!, it.getString("reason"), it.getString("note")) },
                    t.getString("state"), t.time("closedAt"), t.optString("closeNote"), t.time("snooze"), t.optBoolean("markPending"), t.time("origin") ?: t.time("first")!!)
            },
            todos = o.list("todos") { Todo(it.getInt("id"), it.getString("name"), it.time("doneAt")) },
            semesters = o.list("semesters") { Semester(it.getInt("id"), it.getString("name")) },
            courses = o.list("courses") { c ->
                val q = c.getJSONArray("quizzes"); val ms = c.getJSONArray("missed"); val p = c.getJSONObject("parts")
                Course(c.getInt("id"), c.getInt("semester"), c.getString("code"), c.getString("name"), c.getDouble("credits"), c.getBoolean("lab"),
                    c.list("slots") { Slot(it.getInt("day"), it.getInt("start"), it.getInt("end")) },
                    (0 until ms.length()).map { LocalDate.parse(ms.getString(it)) },
                    (0 until q.length()).map { if (q.isNull(it)) null else mark(q.getJSONObject(it)) }, c.getInt("quizCount"),
                    p.keys().asSequence().associateWith { mark(p.getJSONObject(it)) })
            },
            people = o.list("people") { p -> Person(p.getString("name"), p.list("entries") { Entry(it.getInt("id"), it.day("date")!!, it.getLong("poisha"), it.getString("note")) }) },
            log = o.list("log") { LogItem(it.getInt("id"), it.day("date")!!, it.getString("sent"), it.getString("feedback")) },
        )
    }
}
