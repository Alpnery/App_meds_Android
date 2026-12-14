package pt.appmeds.medicacao.android

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import pt.appmeds.medicacao.data.Medication
import pt.appmeds.medicacao.data.MedicationRepository
import pt.appmeds.medicacao.data.ReminderScheduler
import pt.appmeds.medicacao.domain.ScheduleRules

/**
 * Agenda um único alarme exato para a próxima toma prevista.
 * Quando dispara, o [ReminderReceiver] mostra as notificações dessa hora e volta a agendar.
 */
class AndroidReminderScheduler(private val context: Context) : ReminderScheduler {

    lateinit var repository: MedicationRepository

    private val alarmManager get() = context.getSystemService(AlarmManager::class.java)

    fun canScheduleExact(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()

    override suspend fun reschedule() {
        val now = repository.now()
        val meds = repository.activeMedications()
        // Tira da barra as notificações de tomas que entretanto foram registadas na app.
        repository.logsSince(LocalDateTime(now.date, LocalTime(0, 0)))
            .filter { it.scheduledAt != null }
            .forEach { Notifications.cancel(context, Notifications.doseNotificationId(it.medicationId, it.scheduledAt!!)) }
        val next = nextDose(meds, now)
        val pending = PendingIntent.getBroadcast(
            context, REQUEST_NEXT,
            Intent(context, ReminderReceiver::class.java).setAction(ReminderReceiver.ACTION_FIRE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        if (next == null) {
            alarmManager.cancel(pending)
            return
        }
        setAlarm(repository.toMillis(next), pending)
    }

    /** Volta a lembrar uma toma concreta daqui a [minutes] minutos. */
    fun snooze(medicationId: Long, scheduledAtMillis: Long, minutes: Int) {
        val intent = Intent(context, ReminderReceiver::class.java)
            .setAction(ReminderReceiver.ACTION_SNOOZE)
            .putExtra(EXTRA_MED_ID, medicationId)
            .putExtra(EXTRA_SCHEDULED_AT, scheduledAtMillis)
        val pending = PendingIntent.getBroadcast(
            context, Notifications.doseNotificationId(medicationId, scheduledAtMillis), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        setAlarm(System.currentTimeMillis() + minutes * 60_000L, pending)
    }

    private fun setAlarm(atMillis: Long, pending: PendingIntent) {
        if (canScheduleExact()) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pending)
        } else {
            // Sem permissão de alarmes exatos: o Android pode atrasar alguns minutos.
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pending)
        }
    }

    companion object {
        const val REQUEST_NEXT = 1
        const val EXTRA_MED_ID = "medicationId"
        const val EXTRA_SCHEDULED_AT = "scheduledAt"

        fun nextDose(meds: List<Medication>, now: LocalDateTime): LocalDateTime? =
            meds.mapNotNull { ScheduleRules.nextDoseAfter(it, now) }.minOrNull()
    }
}
