package pt.appmeds.medicacao.android

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import pt.appmeds.medicacao.data.Medication
import pt.appmeds.medicacao.domain.ScheduleRules
import pt.appmeds.medicacao.domain.StockReminder
import pt.appmeds.medicacao.ui.medTitle
import pt.appmeds.medicacao.ui.unitsText

object Notifications {
    const val CHANNEL_DOSES = "tomas"
    const val CHANNEL_STOCK = "stock"

    fun createChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_DOSES, "Lembretes de tomas", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Avisa à hora de cada toma"
                enableVibration(true)
            },
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_STOCK, "Stock e receitas", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Avisa quando o stock está a acabar ou é preciso pedir receita"
            },
        )
    }

    fun doseNotificationId(medicationId: Long, scheduledAtMillis: Long): Int =
        (medicationId * 31 + scheduledAtMillis / 60_000L).hashCode()

    private fun canNotify(context: Context) =
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun openAppIntent(context: Context): PendingIntent = PendingIntent.getActivity(
        context, 0,
        Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun actionIntent(context: Context, action: String, medId: Long, scheduledAt: Long): PendingIntent {
        val intent = Intent(context, DoseActionReceiver::class.java)
            .setAction(action)
            .putExtra(AndroidReminderScheduler.EXTRA_MED_ID, medId)
            .putExtra(AndroidReminderScheduler.EXTRA_SCHEDULED_AT, scheduledAt)
        return PendingIntent.getBroadcast(
            context, (doseNotificationId(medId, scheduledAt).toString() + action).hashCode(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    fun showDose(context: Context, med: Medication, scheduledAtMillis: Long, units: Double, timeText: String) {
        if (!canNotify(context)) return
        val text = buildString {
            append("${unitsText(units, med.form)} às $timeText")
            if (med.notes.isNotBlank()) append(" · ${med.notes}")
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_DOSES)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Hora de tomar ${medTitle(med)}")
            .setContentText(text)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(openAppIntent(context))
            .setAutoCancel(false)
            .setOnlyAlertOnce(true)
            .addAction(0, "Tomei", actionIntent(context, DoseActionReceiver.ACTION_TAKEN, med.id, scheduledAtMillis))
            .addAction(0, "Adiar 10 min", actionIntent(context, DoseActionReceiver.ACTION_SNOOZE, med.id, scheduledAtMillis))
            .addAction(0, "Saltar", actionIntent(context, DoseActionReceiver.ACTION_SKIP, med.id, scheduledAtMillis))
            .build()
        NotificationManagerCompat.from(context).notify(doseNotificationId(med.id, scheduledAtMillis), notification)
    }

    fun showInfo(context: Context, id: Int, title: String, text: String) {
        if (!canNotify(context)) return
        val notification = NotificationCompat.Builder(context, CHANNEL_DOSES)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(openAppIntent(context))
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(id, notification)
    }

    fun showStock(context: Context, reminders: List<StockReminder>) {
        if (!canNotify(context) || reminders.isEmpty()) return
        val title = if (reminders.size == 1) "Medicação: 1 aviso" else "Medicação: ${reminders.size} avisos"
        val body = reminders.joinToString("\n") { it.message }
        val notification = NotificationCompat.Builder(context, CHANNEL_STOCK)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(reminders.first().message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(openAppIntent(context))
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(STOCK_NOTIFICATION_ID, notification)
    }

    fun cancel(context: Context, id: Int) = NotificationManagerCompat.from(context).cancel(id)

    fun formatTime(millis: Long, context: Context): String =
        ScheduleRules.formatTime(context.container.repository.toLocal(millis).time)

    private const val STOCK_NOTIFICATION_ID = 900_001
}
