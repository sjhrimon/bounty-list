package com.sjhrimon.bountylist

import android.app.KeyguardManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Full screen for high priority tasks, also over the lock screen. */
class AlarmActivity : ComponentActivity() {
    private var id by mutableIntStateOf(0)
    override fun onCreate(b: Bundle?) {
        super.onCreate(b); Store.init(this); id = intent.getIntExtra("id", 0)
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContent {
            val t = Store.data.task(id)
            if (t == null || t.state != Task.OPEN) { androidx.compose.runtime.LaunchedEffect(id) { finish() }; return@setContent }
            Column(Modifier.fillMaxSize().background(Paper)) {
                Koi(Modifier.fillMaxWidth().weight(1f).padding(top = 20.dp))
                Column(Modifier.fillMaxWidth().padding(24.dp, 12.dp), Arrangement.spacedBy(8.dp)) {
                    T(dueText(t.due, t.birthday), 18, 900, RedText); Title(t.name, if (t.name.length > 40) 24 else 33)
                    if (t.details.isNotBlank()) T(t.details, 16, 700, max = 4)
                }
                Box(Modifier.fillMaxWidth()) {
                    Water(Modifier.fillMaxWidth().height(130.dp).align(Alignment.TopCenter))
                    Column(Modifier.fillMaxWidth().padding(top = 74.dp)) {
                        Column(Modifier.fillMaxWidth().background(Ink).padding(20.dp, 10.dp, 20.dp, 24.dp), Arrangement.spacedBy(10.dp)) {
                            Btn("Done", Red, Slip, Modifier.fillMaxWidth(), 66.dp, 21) { Store.done(id); finish() }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Btn("Remind in 1 hour", Slip, Ink, Modifier.weight(1f), size = 16) { Store.snooze(id); finish() }
                                Btn("Delay with a note", Slip, Ink, Modifier.weight(1f), size = 16) { delay() }
                            }
                        }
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
