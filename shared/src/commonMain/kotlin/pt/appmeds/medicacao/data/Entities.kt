package pt.appmeds.medicacao.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** Como o medicamento se repete ao longo do tempo. */
enum class ScheduleType {
    /** Todos os dias, nas horas indicadas. */
    DAILY,

    /** Só em certos dias da semana. */
    WEEKDAYS,

    /** De N em N dias (por exemplo, semanal = 7). */
    EVERY_N_DAYS,

    /** Só quando necessário (sem lembretes). */
    AS_NEEDED,
}

enum class DoseStatus { TAKEN, SKIPPED }

/**
 * Um medicamento, com o horário, o stock e a receita.
 *
 * Os campos de texto em listas usam formatos simples para a base de dados ficar fácil de migrar:
 * - [times]: "08:00,20:00"
 * - [weekdays]: máscara de bits, segunda = 1, terça = 2, quarta = 4, ... domingo = 64
 * - [doseSteps]: etapas de dose "dias:unidades;dias:unidades;0:unidades" (0 = até ao fim)
 */
@Entity(tableName = "medications")
data class Medication(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /** Substância(s) ativa(s), separadas por "+" ou ",". Usado nas interações. */
    val activeSubstance: String = "",
    /** Dosagem por unidade, por exemplo "5 mg". Só informativo. */
    val strength: String = "",
    /** Forma: comprimido, cápsula, gotas... */
    val form: String = "comprimido",
    val notes: String = "",

    // Horário
    val scheduleType: ScheduleType = ScheduleType.DAILY,
    val times: String = "08:00",
    val weekdays: Int = 0,
    val everyNDays: Int = 1,
    /** Dia em que começa o tratamento (dias desde 1970-01-01). */
    val startEpochDay: Long,
    /** Último dia do tratamento, ou nulo se for contínuo. */
    val endEpochDay: Long? = null,
    /** Unidades por toma (quando não há etapas). */
    val doseUnits: Double = 1.0,
    val doseSteps: String = "",
    /** Para "se necessário": horas mínimas entre tomas e máximo de tomas por dia (0 = sem limite). */
    val minHoursBetween: Int = 0,
    val maxPerDay: Int = 0,

    // Stock
    val stockUnits: Double = 0.0,
    val unitsPerPack: Int = 0,
    val lowStockDays: Int = 7,

    // Receita
    /** Validade da receita (dias desde 1970-01-01), ou nulo. */
    val prescriptionExpiresEpochDay: Long? = null,
    /** Embalagens que ainda se podem levantar com a receita atual. */
    val prescriptionPacksLeft: Int = 0,

    val archived: Boolean = false,
)

/** Registo de uma toma (ou de uma toma saltada). */
@Entity(
    tableName = "dose_logs",
    foreignKeys = [
        ForeignKey(
            entity = Medication::class,
            parentColumns = ["id"],
            childColumns = ["medicationId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("medicationId"), Index("actionAt")],
)
data class DoseLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val medicationId: Long,
    /** Hora prevista da toma (epoch millis), ou nulo para tomas "se necessário". */
    val scheduledAt: Long?,
    /** Quando foi registada (epoch millis). */
    val actionAt: Long,
    val status: DoseStatus,
    val units: Double,
)
