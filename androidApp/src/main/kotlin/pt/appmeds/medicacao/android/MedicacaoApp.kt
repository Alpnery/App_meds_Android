package pt.appmeds.medicacao.android

import android.app.Application
import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import pt.appmeds.medicacao.data.MedicationRepository
import pt.appmeds.medicacao.data.createDatabase
import java.util.concurrent.TimeUnit

/** Dependências partilhadas pela app, pelos alarmes e pelas tarefas em segundo plano. */
class AppContainer(context: Context) {
    val scheduler = AndroidReminderScheduler(context)
    val repository = MedicationRepository(createDatabase(context), scheduler)
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    init {
        scheduler.repository = repository
    }
}

class MedicacaoApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        Notifications.createChannels(this)
        container.appScope.launch { container.scheduler.reschedule() }

        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "verificar-stock",
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<StockCheckWorker>(24, TimeUnit.HOURS).build(),
        )
    }
}

val Context.container: AppContainer get() = (applicationContext as MedicacaoApp).container
