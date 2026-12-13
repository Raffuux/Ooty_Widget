package fr.rafu.ooty

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import java.time.Duration
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Home screen widget: the current step of the evening routine, with Done and mode buttons. */
class TodayWidget : AppWidgetProvider() {

    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) {
        render(ctx, mgr, ids)
        schedule(ctx)
    }

    override fun onEnabled(ctx: Context) = schedule(ctx)

    override fun onReceive(ctx: Context, intent: Intent) {
        when (intent.action) {
            ACTION_DONE -> {
                val now = LocalDateTime.now()
                val i = Routine.current(ctx, now)
                if (i >= 0) Routine.markDone(ctx, now, i)
                updateAll(ctx)
            }
            ACTION_MODE -> {
                Routine.setMode(ctx, if (Routine.mode(ctx) == "min") "full" else "min")
                updateAll(ctx); schedule(ctx)
            }
            ACTION_TICK -> {
                val i = intent.getIntExtra("step", -1)
                val now = LocalDateTime.now()
                if (i >= 0 && i !in Routine.done(ctx, now)) notify(ctx, Routine.steps(ctx).getOrNull(i))
                updateAll(ctx); schedule(ctx)
            }
            else -> super.onReceive(ctx, intent)
        }
    }

    companion object {
        const val ACTION_DONE = "fr.rafu.ooty.DONE"
        const val ACTION_MODE = "fr.rafu.ooty.MODE"
        const val ACTION_TICK = "fr.rafu.ooty.TICK"
        private const val CHANNEL = "routine"
        private val HEADER = DateTimeFormatter.ofPattern("EEE d MMM", Locale.FRENCH)

        fun updateAll(ctx: Context) {
            val mgr = AppWidgetManager.getInstance(ctx)
            val ids = mgr.getAppWidgetIds(ComponentName(ctx, TodayWidget::class.java))
            if (ids.isNotEmpty()) render(ctx, mgr, ids)
        }

        private fun hm(t: String) = t.replace(':', 'h')

        fun render(ctx: Context, mgr: AppWidgetManager, ids: IntArray) {
            val now = LocalDateTime.now()
            val v = RemoteViews(ctx.packageName, R.layout.widget_today)
            val steps = Routine.steps(ctx)
            val done = Routine.done(ctx, now)
            val cur = Routine.current(ctx, now)
            val min = Routine.mode(ctx) == "min"

            v.setTextViewText(R.id.tvHeader, HEADER.format(now).replace(".", "") + if (min) " · mode minimum" else "")
            val nm = Routine.shifted(now.toLocalTime())
            val bed = Routine.shifted(Routine.bedTime(ctx)) - nm
            v.setTextViewText(R.id.tvCountdown, when {
                bed > 0 -> "Coucher dans ${bed / 60}h${"%02d".format(bed % 60)}"
                nm < Routine.shifted(java.time.LocalTime.of(7, 30)) -> "Au lit !"
                else -> "Lever fait ? Bonne journée"
            })
            val s = steps.getOrNull(cur)
            v.setTextViewText(R.id.tvTime, s?.let { hm(it.time) } ?: "✓")
            v.setTextViewText(R.id.tvTitle, s?.title ?: "Tout est fait, bravo")
            v.setTextViewText(R.id.tvDesc, s?.desc ?: "Lever à 7h30 demain.")
            v.setTextViewText(R.id.tvProgress, steps.indices.joinToString(" ") { if (it in done) "●" else if (it == cur) "◉" else "○" } + "  ${done.size}/${steps.size}")
            v.setTextViewText(R.id.btnMode, if (min) "Soir normal" else "Je déborde")

            v.setOnClickPendingIntent(R.id.root, PendingIntent.getActivity(
                ctx, 0, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
            v.setOnClickPendingIntent(R.id.btnDone, self(ctx, ACTION_DONE, 2))
            v.setOnClickPendingIntent(R.id.btnMode, self(ctx, ACTION_MODE, 3))
            mgr.updateAppWidget(ids, v)
        }

        private fun self(ctx: Context, action: String, code: Int) = PendingIntent.getBroadcast(
            ctx, code, Intent(ctx, TodayWidget::class.java).setAction(action),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

        /** Wakes the widget at the next step time (to refresh it and send the reminder). */
        fun schedule(ctx: Context) {
            val am = ctx.getSystemService(AlarmManager::class.java) ?: return
            val now = LocalDateTime.now()
            val (at, step) = Routine.nextTick(ctx, now)
            val intent = Intent(ctx, TodayWidget::class.java).setAction(ACTION_TICK).putExtra("step", step)
            val pi = PendingIntent.getBroadcast(ctx, 1, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val ms = at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms, pi)
        }

        fun channel(ctx: Context) {
            val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "Étapes de la routine", NotificationManager.IMPORTANCE_DEFAULT))
        }

        private fun notify(ctx: Context, s: Routine.Step?) {
            s ?: return
            channel(ctx)
            val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
            if (!nm.areNotificationsEnabled()) return
            val open = PendingIntent.getActivity(ctx, 0, Intent(ctx, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val n = android.app.Notification.Builder(ctx, CHANNEL)
                .setSmallIcon(R.drawable.ic_moon)
                .setContentTitle("${hm(s.time)} · ${s.title}")
                .setContentText(s.desc)
                .setContentIntent(open)
                .setAutoCancel(true)
                .build()
            nm.notify(10, n)
        }
    }
}
