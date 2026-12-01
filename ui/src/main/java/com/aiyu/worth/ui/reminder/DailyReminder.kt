package com.aiyu.worth.ui.reminder

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.aiyu.worth.core.data.WorthRepository
import com.aiyu.worth.core.money.MonthKey
import com.aiyu.worth.core.money.monthSummary
import com.aiyu.worth.core.money.todayBudget
import com.aiyu.worth.core.settings.SettingsRepository
import com.aiyu.worth.ui.R
import com.aiyu.worth.ui.util.MoneyFormat
import dagger.hilt.android.AndroidEntryPoint
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Daily "log what you spent" reminder (D24). One inexact alarm (15-minute window, no exact-alarm permission) that
 * re-arms itself each time it fires; rescheduled on every app start, after boot and after an app update.
 */
object DailyReminder {
    private const val CHANNEL = "daily_reminder"
    private const val NOTIFICATION_ID = 21
    const val ACTION_FIRE = "com.aiyu.worth.action.DAILY_REMINDER"

    fun schedule(context: Context, on: Boolean, minuteOfDay: Int) {
        val alarms = context.getSystemService(AlarmManager::class.java) ?: return
        val pending = alarmIntent(context)
        alarms.cancel(pending)
        if (!on) return
        val now = LocalDateTime.now()
        var next = now.toLocalDate().atStartOfDay().plusMinutes(minuteOfDay.toLong())
        if (!next.isAfter(now)) next = next.plusDays(1)
        val at = next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        alarms.setWindow(AlarmManager.RTC_WAKEUP, at, 15 * 60 * 1000L, pending)
    }

    private fun alarmIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context, 0,
        Intent(context, ReminderReceiver::class.java).setAction(ACTION_FIRE),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    fun canNotify(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    /** Posts the reminder. Amounts only on the unlocked screen; the lock screen sees a version without money (D18 spirit). */
    fun post(context: Context, title: String, body: String) {
        if (!canNotify(context)) return
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, context.getString(R.string.reminder_channel), NotificationManager.IMPORTANCE_DEFAULT))
        val open = context.packageManager.getLaunchIntentForPackage(context.packageName)?.let {
            PendingIntent.getActivity(context, 0, it, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        }
        val public = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.reminder_public))
            .build()
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(public)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        @Suppress("MissingPermission") // checked in canNotify
        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, n)
    }
}

@AndroidEntryPoint
class ReminderReceiver : BroadcastReceiver() {
    @Inject lateinit var repo: WorthRepository
    @Inject lateinit var settingsRepo: SettingsRepository

    override fun onReceive(context: Context, intent: Intent) {
        val result = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                val s = settingsRepo.settings.first()
                // Re-arm first, so a failure below never stops tomorrow's reminder.
                DailyReminder.schedule(context, s.reminderOn, s.reminderMinute)
                if (intent.action != DailyReminder.ACTION_FIRE || !s.reminderOn) return@launch
                val ledger = repo.ledger.first()
                if (ledger.sources.isEmpty()) return@launch
                val today = LocalDate.now()
                val sum = monthSummary(MonthKey.of(today), today, ledger.sources, ledger.entries, ledger.loans, ledger.payments, ledger.expenses, ledger.incomeOverrides, ledger.subscriptions)
                val spentToday = ledger.expenses.filter { it.spentEpochDay == today.toEpochDay() }.sumOf { it.amountMinor }
                val t = todayBudget(sum.left, spentToday, sum.daysLeft)
                val money = MoneyFormat(s.currencyCode)
                val title = if (t.isOver) context.getString(R.string.reminder_title_over, money.whole(-t.leftToday))
                else context.getString(R.string.reminder_title, money.whole(t.leftToday))
                val body = context.getString(R.string.reminder_body, money.whole(t.spentToday), money.whole(t.allowance))
                DailyReminder.post(context, title, body)
            } finally {
                result.finish()
            }
        }
    }
}
