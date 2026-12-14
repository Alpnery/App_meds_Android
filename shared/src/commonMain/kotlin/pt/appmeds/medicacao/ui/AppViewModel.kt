package pt.appmeds.medicacao.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.minus
import pt.appmeds.medicacao.data.DoseLog
import pt.appmeds.medicacao.data.DoseStatus
import pt.appmeds.medicacao.data.Medication
import pt.appmeds.medicacao.data.MedicationRepository
import pt.appmeds.medicacao.data.RecordResult
import pt.appmeds.medicacao.data.ScheduleType
import pt.appmeds.medicacao.domain.InteractionAlert
import pt.appmeds.medicacao.domain.InteractionChecker
import pt.appmeds.medicacao.domain.ScheduleRules
import pt.appmeds.medicacao.domain.StockInfo
import pt.appmeds.medicacao.domain.StockReminder
import pt.appmeds.medicacao.domain.StockRules

sealed interface DoseState {
    data object Pending : DoseState
    data object Late : DoseState
    data class Taken(val at: LocalDateTime, val logId: Long) : DoseState
    data class Skipped(val logId: Long) : DoseState
}

data class TodayDose(
    val medication: Medication,
    val time: LocalDateTime,
    val units: Double,
    val state: DoseState,
)

data class AsNeededItem(
    val medication: Medication,
    val lastTakenAt: LocalDateTime?,
    val takenLast24h: Int,
)

data class HistoryDay(val date: LocalDate, val entries: List<Pair<DoseLog, Medication?>>)

data class Adherence(val taken: Int, val expected: Int) {
    val percent: Int? get() = if (expected == 0) null else (taken * 100 / expected).coerceAtMost(100)
}

data class UiState(
    val now: LocalDateTime,
    val medications: List<Medication> = emptyList(),
    val today: List<TodayDose> = emptyList(),
    val asNeeded: List<AsNeededItem> = emptyList(),
    val stock: List<StockInfo> = emptyList(),
    val reminders: List<StockReminder> = emptyList(),
    val interactions: List<InteractionAlert> = emptyList(),
    val history: List<HistoryDay> = emptyList(),
    val adherence7: Adherence = Adherence(0, 0),
    val adherence30: Adherence = Adherence(0, 0),
    val loaded: Boolean = false,
)

/** Pedido de confirmação quando a toma parece duplicada ou cedo demais. */
data class ConfirmRequest(
    val medication: Medication,
    val scheduledAt: LocalDateTime?,
    val message: String,
)

/** Minutos depois da hora prevista em que a toma passa a "em atraso". */
private const val LATE_AFTER_MINUTES = 30

class AppViewModel(private val repo: MedicationRepository) : ViewModel() {

    private val ticker = flow {
        while (true) {
            emit(repo.now())
            delay(30_000)
        }
    }

    val state: StateFlow<UiState> = combine(
        repo.observeMedications(),
        repo.observeLogsSince(repo.now().minusDays(31)),
        ticker,
    ) { meds, logs, now -> buildState(meds, logs, now) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState(repo.now()))

    private val _confirm = MutableStateFlow<ConfirmRequest?>(null)
    val confirm: StateFlow<ConfirmRequest?> = _confirm.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun clearMessage() { _message.value = null }

    fun dismissConfirm() { _confirm.value = null }

    fun take(med: Medication, scheduledAt: LocalDateTime?, force: Boolean = false) {
        viewModelScope.launch {
            _confirm.value = null
            when (val r = repo.record(med.id, scheduledAt, DoseStatus.TAKEN, force = force)) {
                is RecordResult.Recorded -> _message.value = "${med.name}: toma registada."
                is RecordResult.AlreadyTaken -> _confirm.value = ConfirmRequest(
                    med, scheduledAt,
                    "Já registou esta toma de ${med.name} às ${ScheduleRules.formatTime(r.at.time)}. Registar outra vez?",
                )
                is RecordResult.TooSoon -> _confirm.value = ConfirmRequest(
                    med, scheduledAt,
                    "A última toma de ${med.name} foi às ${ScheduleRules.formatTime(r.lastAt.time)}. " +
                        "O intervalo mínimo é de ${r.minHours} h. Registar mesmo assim?",
                )
                is RecordResult.MaxPerDayReached -> _confirm.value = ConfirmRequest(
                    med, scheduledAt,
                    "Já tomou ${med.name} ${r.count} vezes nas últimas 24 horas (máximo ${med.maxPerDay}). Registar mesmo assim?",
                )
            }
        }
    }

    fun skip(med: Medication, scheduledAt: LocalDateTime) {
        viewModelScope.launch { repo.record(med.id, scheduledAt, DoseStatus.SKIPPED) }
    }

    fun undo(logId: Long) {
        viewModelScope.launch { repo.undo(logId) }
    }

    fun save(med: Medication, onSaved: () -> Unit) {
        viewModelScope.launch {
            repo.save(med)
            onSaved()
        }
    }

    fun archive(id: Long) {
        viewModelScope.launch { repo.archive(id) }
    }

    fun addPacks(id: Long, packs: Int, fromPrescription: Boolean) {
        viewModelScope.launch { repo.addPacks(id, packs, fromPrescription) }
    }

    fun setStock(id: Long, units: Double) {
        viewModelScope.launch { repo.setStock(id, units) }
    }

    fun setPrescription(id: Long, expires: String, packs: Int) {
        viewModelScope.launch {
            if (!repo.setPrescription(id, expires, packs)) _message.value = "Data inválida. Use DD/MM/AAAA."
        }
    }

    private fun buildState(meds: List<Medication>, logs: List<DoseLog>, now: LocalDateTime): UiState {
        val medsById = meds.associateBy { it.id }
        val today = now.date

        val byScheduled = logs.filter { it.scheduledAt != null }
            .groupBy { it.medicationId to it.scheduledAt!! }

        val todayDoses = meds.flatMap { med ->
            val units = ScheduleRules.unitsOn(med, today)
            ScheduleRules.dosesOn(med, today).map { time ->
                val log = byScheduled[med.id to repo.toMillis(time)]?.maxByOrNull { it.actionAt }
                val state = when {
                    log?.status == DoseStatus.TAKEN -> DoseState.Taken(repo.toLocal(log.actionAt), log.id)
                    log?.status == DoseStatus.SKIPPED -> DoseState.Skipped(log.id)
                    repo.toMillis(now) - repo.toMillis(time) > LATE_AFTER_MINUTES * 60_000L -> DoseState.Late
                    else -> DoseState.Pending
                }
                TodayDose(med, time, log?.units ?: units, state)
            }
        }.sortedWith(compareBy({ it.time }, { it.medication.name }))

        val dayAgo = repo.toMillis(now) - 24 * 3_600_000L
        val asNeeded = meds.filter { it.scheduleType == ScheduleType.AS_NEEDED }.map { med ->
            val taken = logs.filter { it.medicationId == med.id && it.status == DoseStatus.TAKEN }
            AsNeededItem(
                med,
                taken.maxByOrNull { it.actionAt }?.let { repo.toLocal(it.actionAt) },
                taken.count { it.actionAt >= dayAgo },
            )
        }

        val history = logs
            .groupBy { repo.toLocal(it.actionAt).date }
            .toSortedMap(compareByDescending { it })
            .map { (date, entries) -> HistoryDay(date, entries.sortedByDescending { it.actionAt }.map { it to medsById[it.medicationId] }) }

        return UiState(
            now = now,
            medications = meds,
            today = todayDoses,
            asNeeded = asNeeded,
            stock = meds.map { StockRules.stockInfo(it, now) },
            reminders = StockRules.reminders(meds, now),
            interactions = InteractionChecker.check(meds),
            history = history,
            adherence7 = adherence(meds, logs, now, 7),
            adherence30 = adherence(meds, logs, now, 30),
            loaded = true,
        )
    }

    /** Tomas registadas como tomadas / tomas previstas nos últimos [days] dias (até agora). */
    private fun adherence(meds: List<Medication>, logs: List<DoseLog>, now: LocalDateTime, days: Int): Adherence {
        val takenKeys = logs.filter { it.status == DoseStatus.TAKEN && it.scheduledAt != null }
            .map { it.medicationId to it.scheduledAt!! }.toSet()
        var expected = 0
        var taken = 0
        var date = now.date.minus(days - 1, DateTimeUnit.DAY)
        while (date <= now.date) {
            for (med in meds) for (time in ScheduleRules.dosesOn(med, date)) {
                if (time > now) continue
                expected++
                if ((med.id to repo.toMillis(time)) in takenKeys) taken++
            }
            date = date.plus1()
        }
        return Adherence(taken, expected)
    }

    private fun LocalDate.plus1(): LocalDate = LocalDate.fromEpochDays(toEpochDays() + 1)

    private fun LocalDateTime.minusDays(days: Int): LocalDateTime =
        LocalDateTime(date.minus(days, DateTimeUnit.DAY), LocalTime(0, 0))
}
