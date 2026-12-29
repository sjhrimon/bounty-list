package com.sjhrimon.bountylist

import android.app.Activity
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.os.Bundle
import com.sjhrimon.bountylist.core.Rules
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Battery: the app never stays running. Only the single next moment is handed to Android,
 * which wakes the app for an instant, then the app sets the one after that and closes.
 */
object Reminders {
    private const val NORMAL = "reminders"; private const val RING = "alarm_ring"; private const val QUIET = "alarm_class"
    const val EVENING_ID = 1_000_000_001
    private const val FIX = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT

    private fun nm(ctx: Context) = ctx.getSystemService(NotificationManager::class.java)

    fun channels(ctx: Context) {
        val alarm = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
        val buzz = longArrayOf(0, 600, 400, 600, 400, 600)
        nm(ctx).createNotificationChannels(listOf(
            NotificationChannel(NORMAL, "Reminders", NotificationManager.IMPORTANCE_HIGH),
            NotificationChannel(RING, "High priority alarm", NotificationManager.IMPORTANCE_HIGH).apply {
                setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM), alarm); enableVibration(true); vibrationPattern = buzz
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            },
            NotificationChannel(QUIET, "High priority during class", NotificationManager.IMPORTANCE_HIGH).apply {
                setSound(null, null); enableVibration(true); vibrationPattern = buzz; lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            },
        ))
    }

    private fun evening(d: AppData, day: LocalDate): LocalDateTime? =
        if (d.eveningDone == day || d.classesOn(day).isEmpty()) null else Rules.at(day, d.eveningMin)

    fun schedule(ctx: Context) {
        val d = Store.data; val now = LocalDateTime.now()
        val high = d.open.filter { it.high }.flatMap { it.reminderTimes() }.filter { it.isAfter(now) }.minOrNull()
        val rest = (d.open.filter { !it.high }.flatMap { it.reminderTimes() } + d.ringing.values + d.open.map { it.due } +
            listOfNotNull(evening(d, now.toLocalDate()), evening(d, now.toLocalDate().plusDays(1))) +
            now.toLocalDate().plusDays(1).atTime(0, 1)).filter { it.isAfter(now) }.min()
        val am = ctx.getSystemService(AlarmManager::class.java)
        val fire = PendingIntent.getBroadcast(ctx, 1, Intent(ctx, WakeReceiver::class.java), FIX)
        val next = if (high != null && !high.isAfter(rest)) high else rest
        val at = next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val exact = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()
        when {
            !exact -> am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, fire)
            next == high -> am.setAlarmClock(AlarmManager.AlarmClockInfo(at, PendingIntent.getActivity(ctx, 2, Intent(ctx, MainActivity::class.java), FIX)), fire)
            else -> am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, fire)
        }
    }

    /** Show everything that came due since the last look, also after the phone was switched off. */
    fun wake(ctx: Context) {
        channels(ctx)
        val d = Store.data; val now = LocalDateTime.now()
        val last = if (d.lastLook.isAfter(now)) now.minusMinutes(1) else d.lastLook
        val due = d.open.filter { t -> t.reminderTimes().any { Rules.fires(it, last, now) } }
        val ringOver = d.ringing.filterValues { !it.isAfter(now) }.keys
        ringOver.forEach { id -> cancel(ctx, id); d.task(id)?.takeIf { it.state == Task.OPEN }?.let { remind(ctx, it, false) } }
        due.forEach { remind(ctx, it, it.high) }
        val day = now.toLocalDate()
        if (evening(d, day)?.let { Rules.fires(it, last, now) } == true) askEvening(ctx)
        Store.update { x -> x.copy(lastLook = now, ringing = x.ringing - ringOver + due.filter { it.high }.associate { it.id to now.plusMinutes(2) }) }
    }

    fun open(ctx: Context, what: String, id: Int = 0): PendingIntent = PendingIntent.getActivity(
        ctx, 10 + id * 10 + what.length % 10, Intent(ctx, MainActivity::class.java).setAction("open.$what.$id").putExtra("open", what).putExtra("id", id)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP), FIX)

    private fun remind(ctx: Context, t: Task, ring: Boolean) {
        val quiet = ring && Store.data.inClass(LocalDateTime.now())
        val done = PendingIntent.getBroadcast(ctx, t.id, Intent(ctx, DoneReceiver::class.java).setAction("done.${t.id}").putExtra("id", t.id), FIX)
        val b = Notification.Builder(ctx, if (!ring) NORMAL else if (quiet) QUIET else RING)
            .setSmallIcon(R.drawable.ic_note).setColor(ctx.getColor(R.color.red)).setContentTitle(t.name)
            .setContentText(listOfNotNull(dueText(t.due, t.birthday), Store.data.course(t.courseId)?.code).joinToString(", "))
            .setContentIntent(open(ctx, "task", t.id)).setAutoCancel(true).setShowWhen(true)
            .addAction(Notification.Action.Builder(null, "Done", done).build())
            .addAction(Notification.Action.Builder(null, "Delay", open(ctx, "delay", t.id)).build())
        if (ring) {
            val full = PendingIntent.getActivity(ctx, t.id, Intent(ctx, AlarmActivity::class.java).setAction("alarm.${t.id}").putExtra("id", t.id)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP), FIX)
            b.setCategory(Notification.CATEGORY_ALARM).setFullScreenIntent(full, true).setContentIntent(full).setOngoing(true).setVisibility(Notification.VISIBILITY_PUBLIC)
        }
        val n = b.build(); if (ring) n.flags = n.flags or Notification.FLAG_INSISTENT
        nm(ctx).notify(t.id, n)
    }

    private fun askEvening(ctx: Context) = nm(ctx).notify(EVENING_ID, Notification.Builder(ctx, NORMAL).setSmallIcon(R.drawable.ic_note)
        .setColor(ctx.getColor(R.color.red)).setContentTitle("Did you miss any class today?").setContentText("Tap to answer")
        .setContentIntent(open(ctx, "evening")).setAutoCancel(true).build())

    fun allowed(ctx: Context) = nm(ctx).areNotificationsEnabled()
    fun cancel(ctx: Context, id: Int) = nm(ctx).cancel(id)
}

class WakeReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, i: Intent) { Store.init(ctx); Reminders.wake(ctx) }
}

class DoneReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, i: Intent) { Store.init(ctx); Store.done(i.getIntExtra("id", 0)) }
}

/** Handles taps on the board. Shows nothing itself. */
class BoardActionActivity : Activity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        Store.init(this)
        val id = intent.getIntExtra("id", 0)
        when (val what = intent.getStringExtra("do")) {
            "done" -> Store.done(id)
            "todo" -> Store.toggleTodo(id)
            null -> {}
            "addtodo" -> startActivity(Intent(this, MainActivity::class.java).putExtra("open", "todo").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
            else -> startActivity(Intent(this, MainActivity::class.java).putExtra("open", what).putExtra("id", id)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
        }
        finish()
    }
}
