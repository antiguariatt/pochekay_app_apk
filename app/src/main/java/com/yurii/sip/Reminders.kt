package com.yurii.sip
import android.app.*
import android.content.*
import androidx.work.*
import java.time.*
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first

object Reminders {
    private const val CH = "water"
    private fun pi(c: Context, code: Int, i: Intent) =
        PendingIntent.getBroadcast(c, code, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    private fun intent(c: Context, action: String, idx: Int) =
        Intent(c, ReminderReceiver::class.java).setAction(action).putExtra("idx", idx)

    suspend fun schedule(c: Context) {
        val p = Store.profile(c).first()
        val am = c.getSystemService(AlarmManager::class.java)
        repeat(16) { am.cancel(pi(c, it, intent(c, "fire", it))) }
        if (!p.onboarded) return
        val now = LocalDateTime.now()
        val today = Calc.day(now, p.wake)
        Calc.slots(p).forEachIndexed { i, offset ->
            var date = today
            fun at() = date.atStartOfDay().plusMinutes((p.wake + offset).toLong())
            while (!at().isAfter(now)) date = date.plusDays(1)
            val ms = at().atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            val op = pi(c, i, intent(c, "fire", i).putExtra("date", date.toString()))
            if (android.os.Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms())
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms, op)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms, op)
        }
    }

    fun show(c: Context, date: String, idx: Int) {
        val nm = c.getSystemService(NotificationManager::class.java)
        if (!nm.areNotificationsEnabled()) return
        nm.createNotificationChannel(NotificationChannel(CH, c.getString(R.string.channel), NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val drink = pi(c, 100 + idx, intent(c, "drink", idx).putExtra("date", date))
        nm.notify(idx, Notification.Builder(c, CH).setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle(c.getString(R.string.time_water)).setContentText(c.getString(R.string.glass_n, idx + 1))
            .setContentIntent(open).setAutoCancel(true)
            .addAction(Notification.Action.Builder(null, c.getString(R.string.drank), drink).build()).build())
    }
}

private fun BroadcastReceiver.background(block: suspend () -> Unit) {
    val result = goAsync()
    CoroutineScope(Dispatchers.IO).launch { try { block() } finally { result.finish() } }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) = background {
        val date = i.getStringExtra("date") ?: return@background
        val idx = i.getIntExtra("idx", 0)
        val dao = Store.dao(c)
        if (i.action == "drink") {
            dao.put(Day(date, Store.profile(c).first().target))
            dao.add(Glass(date, idx, System.currentTimeMillis()))
            c.getSystemService(NotificationManager::class.java).cancel(idx)
        } else {
            val glasses = dao.glasses(date).first()
            val ml = glasses.size * 250 + dao.drinks(date).first().sumOf { (it.yieldOut ?: 0f).toInt() }
            if (glasses.none { it.idx == idx } && ml < Store.profile(c).first().target * 250) Reminders.show(c, date, idx)
            Reminders.schedule(c)
        }
    }
}
class RescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) = background { Reminders.schedule(c) }
}
class RescheduleWorker(c: Context, p: WorkerParameters) : CoroutineWorker(c, p) {
    override suspend fun doWork(): Result { Reminders.schedule(applicationContext); return Result.success() }
}
class App : Application() {
    override fun onCreate() {
        super.onCreate()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork("reschedule", ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<RescheduleWorker>(6, TimeUnit.HOURS).build())
    }
}
