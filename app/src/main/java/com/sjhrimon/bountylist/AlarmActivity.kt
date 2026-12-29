package com.sjhrimon.bountylist

import android.app.KeyguardManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

/** Full screen for high priority tasks, also over the lock screen. */
class AlarmActivity : ComponentActivity() {
    private var id by mutableIntStateOf(0)
    override fun onCreate(b: Bundle?) {
        super.onCreate(b); Store.init(this); OwnArt.load(this)
        enableEdgeToEdge(SystemBarStyle.dark(android.graphics.Color.TRANSPARENT), SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)); id = intent.getIntExtra("id", 0)
        setContent {
            val t = Store.data.task(id)
            if (t == null || t.state != Task.OPEN) { androidx.compose.runtime.LaunchedEffect(id) { finish() }; return@setContent }
            Backdrop(Sec.Bounties) {
                Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) {
                        Box(Modifier.fillMaxWidth().aspectRatio(1f).drawBehind { taiko() }, Alignment.Center) {
                            Column(Modifier.fillMaxWidth(.62f), Arrangement.spacedBy(7.dp), Alignment.CenterHorizontally) {
                                T(dueText(t.due, t.birthday), 15, 900, RedText, align = TextAlign.Center, max = 2)
                                T(t.name, if (t.name.length > 60) 15 else if (t.name.length > 30) 18 else 24, 400, font = Dela, align = TextAlign.Center, max = 5)
                                KindIcon(t.kind, 34.dp, Ink)
                            }
                        }
                    }
                    if (t.details.isNotBlank()) Box(Modifier.padding(bottom = 12.dp).clip(RoundedCornerShape(4.dp)).background(Ink).padding(14.dp, 9.dp)) { T(t.details, 15, 700, White, max = 4) }
                    Btn("Done", Red, White, Modifier.fillMaxWidth(), 66.dp, 21, Slip) { Store.done(id); finish() }
                    Row(Modifier.padding(top = 10.dp), Arrangement.spacedBy(10.dp)) {
                        Btn("Remind in 1 hour", Slip, Ink, Modifier.weight(1f), size = 16) { Store.snooze(id); finish() }
                        Btn("Delay with a note", Slip, Ink, Modifier.weight(1f), size = 16) { delay() }
                    }
                }
            }
        }
    }
    override fun onNewIntent(i: Intent) { super.onNewIntent(i); id = i.getIntExtra("id", 0) }
    private fun delay() {
        Reminders.cancel(this, id)
        val go = Intent(this, MainActivity::class.java).putExtra("open", "delay").putExtra("id", id).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val k = getSystemService(KeyguardManager::class.java)
        if (k.isKeyguardLocked) k.requestDismissKeyguard(this, object : KeyguardManager.KeyguardDismissCallback() { override fun onDismissSucceeded() { startActivity(go); finish() } })
        else { startActivity(go); finish() }
    }
}
