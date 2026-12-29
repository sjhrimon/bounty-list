package com.sjhrimon.bountylist

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

sealed interface Scr {
    data class Edit(val id: Int?, val name: String = "", val kind: String = "Personal", val date: java.time.LocalDate? = null) : Scr
    data object Routine : Scr
    data object Background : Scr
    data class TaskView(val id: Int) : Scr
    data class DelayTask(val id: Int) : Scr
    data object Evening : Scr
    data class CourseMarks(val id: Int) : Scr
    data class CourseEdit(val id: Int?) : Scr
    data class MoneyAdd(val name: String = "") : Scr
    data class PersonView(val name: String) : Scr
    data object SemesterSetup : Scr
    data object Supervisor : Scr
    data object History : Scr
    data object PhoneSetup : Scr
    data object Backup : Scr
}

object Nav {
    var tab by mutableIntStateOf(0)
    /** Changes each time the app is opened, so dates are never stale. */
    var opened by mutableIntStateOf(0)
    var notify by mutableStateOf(true)
    var confirm by mutableStateOf<Confirm?>(null)
    var addTodo by mutableStateOf(false)
    /** The time shown on screen. Moves every minute while the app is open, and on refresh. */
    var now by mutableStateOf(java.time.LocalDateTime.now())
    /** The day picked in the calendar, kept while you visit other pages. */
    var day by mutableStateOf(java.time.LocalDate.now())
    var month by mutableStateOf(java.time.YearMonth.now())
    val scroll = List(5) { androidx.compose.foundation.ScrollState(0) }
    fun pick(d: java.time.LocalDate) { day = d; month = java.time.YearMonth.from(d) }
    val stack = mutableStateListOf<Scr>()
    fun go(s: Scr) { stack.add(s) }
    fun back() { stack.removeLastOrNullSafe() }
    private fun MutableList<Scr>.removeLastOrNullSafe() { if (isNotEmpty()) removeAt(size - 1) }
}

/** Asks for the fingerprint or PIN, then runs the action. */
object Auth { var ask: ((() -> Unit) -> Unit)? = null }

class MainActivity : ComponentActivity() {
    private var unlocked by mutableStateOf(false)

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        Store.init(this); Reminders.channels(this); Reminders.schedule(this)
        OwnArt.load(this); Auth.ask = { ok -> unlock(ok) }
        enableEdgeToEdge(SystemBarStyle.dark(android.graphics.Color.TRANSPARENT), SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        if (b == null) route(intent)
        // Only ask when it is not allowed yet: Android hides floating windows such as chat heads on its permission screen.
        if (Build.VERSION.SDK_INT >= 33 && b == null && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        setContent {
            BackHandler(Nav.stack.isNotEmpty() || Nav.tab != 0) { if (Nav.stack.isNotEmpty()) Nav.back() else Nav.tab = 0 }
            Box(Modifier.fillMaxSize().background(Ink).imePadding()) {
                val top = Nav.stack.lastOrNull(); val sec = section(top)
                val secret = top is Scr.CourseMarks || top is Scr.PersonView || top is Scr.MoneyAdd || top is Scr.Backup || (top == null && Nav.tab in 2..3)
                CompositionLocalProvider(LocalSec provides sec) {
                    if (secret && Store.data.lock && !unlocked) Locked(sec) else if (top == null) Tabs(sec) else key(top, Nav.opened) { Show(top) }
                    ConfirmPopup()
                }
            }
        }
    }
    private val clock = android.os.Handler(android.os.Looper.getMainLooper())
    private val tick = object : Runnable { override fun run() { look(); clock.postDelayed(this, 60_000L - System.currentTimeMillis() % 60_000L) } }
    /** Keeps "today", "late" and the picked day right, also when the app stays open past midnight. */
    private fun look() {
        val was = Nav.now.toLocalDate(); Nav.now = java.time.LocalDateTime.now(); Nav.notify = Reminders.allowed(this)
        if (Nav.now.toLocalDate() != was) { Nav.pick(Nav.now.toLocalDate()); Nav.opened++ }
    }
    override fun onResume() { super.onResume(); clock.removeCallbacks(tick); tick.run() }
    override fun onPause() { clock.removeCallbacks(tick); super.onPause() }
    override fun onDestroy() { if (isFinishing) Auth.ask = null; super.onDestroy() }
    override fun onNewIntent(i: Intent) { super.onNewIntent(i); route(i) }
    override fun onStop() { super.onStop(); unlocked = false; Nav.confirm = null }

    private fun route(i: Intent) {
        val id = i.getIntExtra("id", 0)
        val to = when (i.getStringExtra("open")) {
            "add" -> Scr.Edit(null); "task" -> Scr.TaskView(id); "delay" -> Scr.DelayTask(id); "evening" -> Scr.Evening
            "home", "todo" -> null
            else -> return
        }
        val todo = i.getStringExtra("open") == "todo"
        Nav.stack.clear(); Nav.confirm = null; Nav.tab = if (todo) 1 else 0; Nav.addTodo = todo; if (to != null) Nav.go(to)
        i.removeExtra("open")
    }

    private fun unlock(ok: () -> Unit) {
        if (Build.VERSION.SDK_INT < 30 || !getSystemService(android.app.KeyguardManager::class.java).isDeviceSecure) { ok(); return }
        BiometricPrompt.Builder(this).setTitle("Confirm it's you")
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL).build()
            .authenticate(CancellationSignal(), mainExecutor, object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(r: BiometricPrompt.AuthenticationResult) { ok() }
            })
    }

    @Composable private fun Locked(sec: Sec) = Backdrop(sec) {
        LaunchedEffect(Unit) { unlock { unlocked = true } }
        Column(Modifier.fillMaxSize()) {
            Column(Modifier.weight(1f).fillMaxWidth().padding(28.dp), Arrangement.spacedBy(18.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
                Plate("Locked"); Btn("Unlock with fingerprint or PIN", modifier = Modifier.fillMaxWidth(), border = Slip) { unlock { unlocked = true } }
            }
            if (Nav.stack.isEmpty()) NavBar()
        }
    }
}

/** Which theme a page belongs to. */
private fun section(s: Scr?): Sec = when (s) {
    null -> Sec.entries[Nav.tab]
    is Scr.Edit, is Scr.TaskView, is Scr.DelayTask -> Sec.Bounties
    Scr.Evening, Scr.Routine, Scr.SemesterSetup, is Scr.CourseMarks, is Scr.CourseEdit -> Sec.Academic
    is Scr.MoneyAdd, is Scr.PersonView -> Sec.Money
    Scr.Supervisor, Scr.History, Scr.PhoneSetup, Scr.Backup, Scr.Background -> Sec.More
}

@Composable fun NavBar() = Row(Modifier.fillMaxWidth().background(androidx.compose.ui.graphics.lerp(LocalSec.current.accent, Color.Black, .62f)).drawBehind { drawRect(Gold, size = androidx.compose.ui.geometry.Size(size.width, 2 * density)) }.navigationBarsPadding().padding(6.dp, 12.dp)) {
    listOf("Bounties", "To-do", "Academic", "Money", "More").forEachIndexed { i, n ->
        val on = Nav.tab == i
        Box(Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(13.dp)).background(if (on) Sec.entries[i].tab else Color.Transparent).clickable(role = Role.Tab) { Nav.tab = i }, Alignment.Center) { T(n, 13, 700, if (on && i == 3) Ink else White, max = 1, fixed = true) }
    }
}

@Composable private fun Tabs(sec: Sec) = Backdrop(sec) {
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxWidth()) { key(Nav.tab, Nav.opened) { when (Nav.tab) { 0 -> BountiesTab(); 1 -> TodoTab(); 2 -> AcademicTab(); 3 -> MoneyTab(); else -> MoreTab() } } }
        NavBar()
    }
}

@Composable private fun Show(s: Scr) = when (s) {
    is Scr.Edit -> EditScreen(s)
    is Scr.TaskView -> TaskScreen(s.id)
    is Scr.DelayTask -> DelayScreen(s.id)
    Scr.Evening -> EveningScreen()
    Scr.Routine -> RoutineScreen()
    Scr.Background -> BackgroundScreen()
    is Scr.CourseMarks -> CourseMarksScreen(s.id)
    is Scr.CourseEdit -> CourseEditScreen(s.id)
    is Scr.MoneyAdd -> MoneyAddScreen(s.name)
    is Scr.PersonView -> PersonScreen(s.name)
    Scr.SemesterSetup -> SemesterScreen()
    Scr.Supervisor -> SupervisorScreen()
    Scr.History -> HistoryScreen()
    Scr.PhoneSetup -> PhoneSetupScreen()
    Scr.Backup -> BackupScreen()
}
