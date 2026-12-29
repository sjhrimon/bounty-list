package com.sjhrimon.bountylist

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.net.Uri
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import java.time.LocalDate

/** The home screen board. Android draws it, so it costs nothing while it sits there. */
class BoardWidget : AppWidgetProvider() {
    override fun onUpdate(ctx: Context, m: AppWidgetManager, ids: IntArray) {
        Store.init(ctx); ids.forEach { m.updateAppWidget(it, views(ctx, it)) }
        m.notifyAppWidgetViewDataChanged(ids, R.id.list); Reminders.schedule(ctx)
    }

    companion object {
        fun ids(ctx: Context): IntArray = AppWidgetManager.getInstance(ctx).getAppWidgetIds(ComponentName(ctx, BoardWidget::class.java))
        fun refresh(ctx: Context) {
            val m = AppWidgetManager.getInstance(ctx); val ids = ids(ctx); if (ids.isEmpty()) return
            ids.forEach { m.updateAppWidget(it, views(ctx, it)) }
            m.notifyAppWidgetViewDataChanged(ids, R.id.list)
        }
        private fun views(ctx: Context, id: Int) = RemoteViews(ctx.packageName, R.layout.board).apply {
            val today = LocalDate.now(); val n = Store.data.board(today).size
            setTextViewText(R.id.date, dayText(today) + (if (n == 0) "" else if (n == 1) ", 1 task" else ", $n tasks"))
            val own = OwnArt.forBoard(ctx); if (own != null) setImageViewBitmap(R.id.art, own) else setImageViewResource(R.id.art, R.drawable.board_art)
            setRemoteAdapter(R.id.list, Intent(ctx, BoardService::class.java).setData(Uri.parse("board://$id")))
            setOnClickPendingIntent(R.id.add, Reminders.open(ctx, "add"))
            setOnClickPendingIntent(R.id.refresh, PendingIntent.getBroadcast(ctx, 6, Intent(ctx, WakeReceiver::class.java).setAction("refresh"), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
            setOnClickPendingIntent(R.id.head, Reminders.open(ctx, "home"))
            setPendingIntentTemplate(R.id.list, PendingIntent.getActivity(ctx, 5, Intent(ctx, BoardActionActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK), PendingIntent.FLAG_UPDATE_CURRENT or (if (android.os.Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)))
        }
    }
}

class BoardService : RemoteViewsService() {
    override fun onGetViewFactory(i: Intent): RemoteViewsFactory = Rows(applicationContext)

    private class Rows(val ctx: Context) : RemoteViewsFactory {
        private var rows: List<Any> = emptyList()
        override fun onCreate() {}
        override fun onDestroy() {}
        override fun onDataSetChanged() {
            Store.init(ctx); val d = Store.data; val today = LocalDate.now(); val todos = d.visibleTodos(today)
            rows = d.board(today) + listOf<Any>("To-do") + todos
        }
        override fun getCount() = rows.size
        override fun getViewTypeCount() = 3
        override fun getLoadingView(): RemoteViews? = null
        override fun hasStableIds() = true
        override fun getItemId(p: Int): Long = when (val r = rows.getOrNull(p)) { is Task -> r.id.toLong(); is Todo -> r.id.toLong(); else -> -1L }
        private fun icon(k: String) = when (k) {
            "Quiz" -> R.drawable.k_quiz; "Assignment" -> R.drawable.k_assignment; "Mid" -> R.drawable.k_mid; "Final" -> R.drawable.k_final; "Presentation" -> R.drawable.k_presentation
            "Report" -> R.drawable.k_report; "Thesis" -> R.drawable.k_thesis; "Birthday" -> R.drawable.k_birthday; else -> R.drawable.k_personal
        }
        private fun act(what: String, id: Int) = Intent().putExtra("do", what).putExtra("id", id)

        override fun getViewAt(p: Int): RemoteViews = when (val r = rows.getOrNull(p)) {
            is Task -> RemoteViews(ctx.packageName, R.layout.board_task).apply {
                val late = r.due.isBefore(java.time.LocalDateTime.now())
                val fg = ctx.getColor(if (r.high) R.color.slip else R.color.ink)
                setInt(R.id.face, "setBackgroundResource", if (r.high) R.drawable.wood_red else R.drawable.wood)
                setImageViewResource(R.id.kind, icon(r.kind)); setInt(R.id.kind, "setColorFilter", fg)
                setTextViewText(R.id.name, r.name); setTextColor(R.id.name, fg)
                setTextViewText(R.id.time, dueText(r.due, r.birthday)); setTextColor(R.id.time, if (r.high) fg else ctx.getColor(if (late && !r.birthday) R.color.red_text else R.color.wood_text))
                setImageViewResource(R.id.tick, if (r.high) R.drawable.box_light else R.drawable.box_dark)
                setTextColor(R.id.delay, fg); setInt(R.id.delay, "setBackgroundResource", if (r.high) R.drawable.outline_light else R.drawable.outline_dark)
                setContentDescription(R.id.tick, "Mark done: ${r.name}")
                setOnClickFillInIntent(R.id.tick, act("done", r.id)); setOnClickFillInIntent(R.id.delay, act("delay", r.id)); setOnClickFillInIntent(R.id.texts, act("task", r.id))
            }
            is Todo -> RemoteViews(ctx.packageName, R.layout.board_todo).apply {
                val done = r.doneAt != null
                setTextViewText(R.id.name, r.name); setTextColor(R.id.name, ctx.getColor(if (done) R.color.grey_text else R.color.ink))
                setInt(R.id.name, "setPaintFlags", Paint.ANTI_ALIAS_FLAG or (if (done) Paint.STRIKE_THRU_TEXT_FLAG else 0))
                setImageViewResource(R.id.tick, if (done) R.drawable.ring_done else R.drawable.ring)
                setOnClickFillInIntent(R.id.row, act("todo", r.id))
            }
            else -> RemoteViews(ctx.packageName, R.layout.board_head).apply { setOnClickFillInIntent(R.id.row, act("addtodo", 0)) }
        }
    }
}
