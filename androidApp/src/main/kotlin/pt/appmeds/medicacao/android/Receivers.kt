package pt.appmeds.medicacao.android

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import kotlinx.coroutines.launch
import pt.appmeds.medicacao.data.DoseStatus
import pt.appmeds.medicacao.data.RecordResult
import pt.appmeds.medicacao.domain.ScheduleRules
import pt.appmeds.medicacao.domain.StockRules

/** Corre trabalho assíncrono dentro de um BroadcastReceiver sem o Android o matar a meio. */
private fun BroadcastReceiver.runAsync(context: Context, block: suspend () -> Unit) {
    val pending = goAsync()
    context.container.appScope.launch {
        try {
            block()
        } finally {
            pending.finish()
        }
    }
}

/** Dispara à hora das tomas: mostra as notificações e agenda o próximo alarme. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = runAsync(context) {
        val c = context.container
        val repo = c.repository
        when (intent.action) {
            ACTION_FIRE -> {
                val now = repo.now()
                val nowMillis = repo.toMillis(now)
                val logs = repo.logsSince(now.let { kotlinx.datetime.LocalDateTime(it.date, kotlinx.datetime.LocalTime(0, 0)) })
                val logged = logs.filter { it.scheduledAt != null }.map { it.medicationId to it.scheduledAt!! }.toSet()
                for (med in repo.activeMedications()) {
                    val units = ScheduleRules.unitsOn(med, now.date)
                    for (time in ScheduleRules.dosesOn(med, now.date)) {
                        val at = repo.toMillis(time)
                        // Tomas que já chegaram à hora (até 90 min atrás) e ainda sem registo.
                        if (at <= nowMillis + 60_000 && nowMillis - at <= 90 * 60_000L && (med.id to at) !in logged) {
                            Notifications.showDose(context, med, at, units, ScheduleRules.formatTime(time.time))
                        }
                    }
                }
            }
            ACTION_SNOOZE -> {
                val medId = intent.getLongExtra(AndroidReminderScheduler.EXTRA_MED_ID, -1)
                val at = intent.getLongExtra(AndroidReminderScheduler.EXTRA_SCHEDULED_AT, -1)
                val med = repo.medication(medId)
                if (med != null && !med.archived) {
                    val time = repo.toLocal(at)
                    Notifications.showDose(context, med, at, ScheduleRules.unitsOn(med, time.date), ScheduleRules.formatTime(time.time))
                }
            }
        }
        c.scheduler.reschedule()
    }

    companion object {
        const val ACTION_FIRE = "pt.appmeds.medicacao.FIRE"
        const val ACTION_SNOOZE = "pt.appmeds.medicacao.SNOOZE_FIRE"
    }
}

/** Botões da notificação: Tomei, Adiar e Saltar. */
class DoseActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = runAsync(context) {
        val c = context.container
        val repo = c.repository
        val medId = intent.getLongExtra(AndroidReminderScheduler.EXTRA_MED_ID, -1)
        val at = intent.getLongExtra(AndroidReminderScheduler.EXTRA_SCHEDULED_AT, -1)
        val notificationId = Notifications.doseNotificationId(medId, at)
        Notifications.cancel(context, notificationId)
        val med = repo.medication(medId) ?: return@runAsync
        val scheduled = repo.toLocal(at)
        when (intent.action) {
            ACTION_TAKEN -> when (val r = repo.record(medId, scheduled, DoseStatus.TAKEN)) {
                is RecordResult.AlreadyTaken -> Notifications.showInfo(
                    context, notificationId, "Já tinha registado esta toma",
                    "${med.name}: toma das ${ScheduleRules.formatTime(scheduled.time)} já registada às " +
                        "${ScheduleRules.formatTime(r.at.time)}. Não tome outra vez.",
                )
                else -> Unit
            }
            ACTION_SKIP -> repo.record(medId, scheduled, DoseStatus.SKIPPED)
            ACTION_SNOOZE -> c.scheduler.snooze(medId, at, 10)
        }
    }

    companion object {
        const val ACTION_TAKEN = "pt.appmeds.medicacao.TAKEN"
        const val ACTION_SKIP = "pt.appmeds.medicacao.SKIP"
        const val ACTION_SNOOZE = "pt.appmeds.medicacao.SNOOZE"
    }
}

/** Volta a agendar os lembretes depois de reiniciar o telemóvel ou mudar a hora. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = runAsync(context) {
        context.container.scheduler.reschedule()
    }
}

/** Verificação periódica de stock e receitas. */
class StockCheckWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val repo = applicationContext.container.repository
        val reminders = StockRules.reminders(repo.activeMedications(), repo.now())
        Notifications.showStock(applicationContext, reminders)
        return Result.success()
    }
}
