package com.example.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.example.model.HouseholdItem
import com.example.model.TaskStatus

class CutoffReminderScheduler(private val context: Context) {

    fun scheduleCutoffReminder(item: HouseholdItem) {
        val dueMillis = item.dueDateMillis ?: return
        if (item.statusEnum == TaskStatus.COMPLETED) {
            cancelReminder(item.id)
            return
        }
        val leadMs = item.reminderLeadHours.coerceAtLeast(1L) * 3_600_000L
        val triggerAtMillis = dueMillis - leadMs
        if (triggerAtMillis <= System.currentTimeMillis()) return

        CutoffReminderReceiver.ensureChannel(context)

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, CutoffReminderReceiver::class.java).apply {
            putExtra(CutoffReminderReceiver.EXTRA_TITLE, "${item.reminderLeadHours}h before cutoff: ${item.title}")
            putExtra(
                CutoffReminderReceiver.EXTRA_BODY,
                buildString {
                    append("For ${item.beneficiaryName}")
                    item.assigneeName?.let { append(" • Assigned to $it") }
                    item.cutoffRule?.let { append(" • $it") }
                }
            )
            putExtra(CutoffReminderReceiver.EXTRA_NOTIF_ID, item.id.hashCode())
            putExtra(CutoffReminderReceiver.EXTRA_ITEM_ID, item.id)
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            item.id.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        try {
            alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
        } catch (_: SecurityException) {
            // Exact alarms not required; non-exact RTC_WAKEUP is safe on all API levels
        }
    }

    fun cancelReminder(itemId: String) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, CutoffReminderReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            itemId.hashCode(),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }
}
