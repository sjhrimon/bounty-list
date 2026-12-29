package com.sjhrimon.bountylist

import android.Manifest
import android.content.Intent
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

sealed interface Scr {
    data class Edit(val id: Int?, val name: String = "", val kind: String = "Personal", val todo: Boolean = false) : Scr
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
    val stack = mutableStateListOf<Scr>()
    fun go(s: Scr) { stack.add(s) }
    fun back() { stack.removeLastOrNullSafe() }
    private fun MutableList<Scr>.removeLastOrNullSafe() { if (isNotEmpty()) removeAt(size - 1) }
}

class MainActivity : ComponentActivity() {
    private var unlocked by mutableStateOf(false)

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        Store.init(this); Reminders.channels(this); Reminders.schedule(this)
        if (b == null) route(intent)
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        setContent {
            BackHandler(Nav.stack.isNotEmpty() || Nav.tab != 0) { if (Nav.stack.isNotEmpty()) Nav.back() else Nav.tab = 0 }
            Box(Modifier.fillMaxSize().background(Paper).imePadding()) {
                val top = Nav.stack.lastOrNull()
                val secret = top is Scr.CourseMarks || top is Scr.PersonView || top is Scr.MoneyAdd || top is Scr.Backup || (top == null && Nav.tab in 1..2)
                if (secret && Store.data.lock && !unlocked) Locked() else if (top == null) Tabs() else key(top) { Show(top) }
            }
        }
    }
    override fun onNewIntent(i: Intent) { super.onNewIntent(i); route(i) }
    override fun onStop() { super.onStop(); unlocked = false }

    private fun route(i: Intent) {
        val id = i.getIntExtra("id", 0)
        val to = when (i.getStringExtra("open")) {
            "add" -> Scr.Edit(null); "task" -> Scr.TaskView(id); "delay" -> Scr.DelayTask(id); "evening" -> Scr.Evening
            "home" -> null
            else -> return
        }
        Nav.stack.clear(); Nav.tab = 0; if (to != null) Nav.go(to)
        i.removeExtra("open")
    }

    private fun unlock() {
        if (Build.VERSION.SDK_INT < 30) { unlocked = true; return }
        BiometricPrompt.Builder(this).setTitle("Open your marks and money")
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL).build()
            .authenticate(CancellationSignal(), mainExecutor, object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(r: BiometricPrompt.AuthenticationResult) { unlocked = true }
            })
    }

    @Composable private fun Locked() {
        LaunchedEffect(Unit) { unlock() }
        Column(Modifier.fillMaxSize()) {
            Column(Modifier.weight(1f).fillMaxWidth().padding(28.dp), Arrangement.spacedBy(18.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
                Title("Locked", 28); Btn("Unlock with fingerprint or PIN", modifier = Modifier.fillMaxWidth()) { unlock() }
            }
            if (Nav.stack.isEmpty()) NavBar()
        }
    }
}

@Composable fun NavBar() = Row(Modifier.fillMaxWidth().background(Ink).padding(8.dp, 12.dp)) {
    listOf("Bounties", "Marks", "Money", "More").forEachIndexed { i, n ->
        Box(Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(14.dp)).background(if (Nav.tab == i) Red else Color.Transparent).clickable(role = Role.Tab) { Nav.tab = i }, Alignment.Center) { T(n, 14, 700, Slip) }
    }
}

@Composable private fun Tabs() = Column(Modifier.fillMaxSize()) {
    Box(Modifier.weight(1f).fillMaxWidth()) { when (Nav.tab) { 0 -> BountiesTab(); 1 -> MarksTab(); 2 -> MoneyTab(); else -> MoreTab() } }
    NavBar()
}

@Composable private fun Show(s: Scr) = when (s) {
    is Scr.Edit -> EditScreen(s)
    is Scr.TaskView -> TaskScreen(s.id)
    is Scr.DelayTask -> DelayScreen(s.id)
    Scr.Evening -> EveningScreen()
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

@Composable fun Water(modifier: Modifier) = Image(painterResource(R.drawable.water), null, modifier, contentScale = ContentScale.FillBounds)
@Composable fun Koi(modifier: Modifier) = Image(painterResource(R.drawable.koi), null, modifier, contentScale = ContentScale.Fit)
