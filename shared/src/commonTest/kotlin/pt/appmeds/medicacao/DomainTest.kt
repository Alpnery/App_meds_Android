package pt.appmeds.medicacao

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import pt.appmeds.medicacao.data.Medication
import pt.appmeds.medicacao.data.ScheduleType
import pt.appmeds.medicacao.domain.InteractionChecker
import pt.appmeds.medicacao.domain.MedicationCatalog
import pt.appmeds.medicacao.domain.ReminderKind
import pt.appmeds.medicacao.domain.ScheduleRules
import pt.appmeds.medicacao.domain.Severity
import pt.appmeds.medicacao.domain.StockRules
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DomainTest {
    private val start = LocalDate(2026, 12, 14) // segunda-feira
    private fun med(
        name: String = "Teste",
        substance: String = "",
        times: String = "08:00,20:00",
        type: ScheduleType = ScheduleType.DAILY,
        stock: Double = 0.0,
        steps: String = "",
        weekdays: Int = 0,
        everyN: Int = 1,
    ) = Medication(
        id = name.hashCode().toLong(), name = name, activeSubstance = substance, times = times,
        scheduleType = type, startEpochDay = start.toEpochDays(), stockUnits = stock, doseSteps = steps,
        weekdays = weekdays, everyNDays = everyN,
    )

    @Test
    fun parsesTimesLeniently() {
        assertEquals(
            listOf(LocalTime(8, 0), LocalTime(20, 30)),
            ScheduleRules.parseTimes("20:30, 8h, 08:00, 25:00"),
        )
    }

    @Test
    fun doseStepsChangeByWeek() {
        val m = med(steps = "7:1;7:2;0:3")
        assertEquals(1.0, ScheduleRules.unitsOn(m, start))
        assertEquals(1.0, ScheduleRules.unitsOn(m, LocalDate(2026, 12, 20)))
        assertEquals(2.0, ScheduleRules.unitsOn(m, LocalDate(2026, 12, 21)))
        assertEquals(3.0, ScheduleRules.unitsOn(m, LocalDate(2026, 12, 28)))
        assertEquals(3.0, ScheduleRules.unitsOn(m, LocalDate(2027, 6, 1)))
        assertEquals(2, ScheduleRules.stepIndexOn(m, LocalDate(2027, 1, 30)))
    }

    @Test
    fun weekdayAndIntervalSchedules() {
        val mwf = med(type = ScheduleType.WEEKDAYS, weekdays = 0b0010101, times = "09:00")
        assertEquals(1, ScheduleRules.dosesOn(mwf, start).size) // segunda
        assertEquals(0, ScheduleRules.dosesOn(mwf, LocalDate(2026, 12, 15)).size) // terça
        val weekly = med(type = ScheduleType.EVERY_N_DAYS, everyN = 7, times = "09:00")
        assertEquals(1, ScheduleRules.dosesOn(weekly, LocalDate(2026, 12, 21)).size)
        assertEquals(0, ScheduleRules.dosesOn(weekly, LocalDate(2026, 12, 22)).size)
        assertEquals(
            LocalDateTime(2026, 12, 21, 9, 0),
            ScheduleRules.nextDoseAfter(weekly, LocalDateTime(2026, 12, 14, 10, 0)),
        )
    }

    @Test
    fun stockRunOutRespectsStepsAndTimeOfDay() {
        // 2 tomas/dia, 1 unidade: 10 unidades a partir das 12:00 dão para 20:00 + 4 dias completos + 08:00.
        val m = med(stock = 10.0)
        val now = LocalDateTime(2026, 12, 14, 12, 0)
        assertEquals(LocalDate(2026, 12, 19), ScheduleRules.stockRunsOutOn(m, now))
        // Etapas: 2 dias com 1 (4 un.), depois 2 por toma (4 un./dia): 20 un. chegam até dia 19.
        val titration = med(stock = 20.0, steps = "2:1;0:2")
        assertEquals(LocalDate(2026, 12, 20), ScheduleRules.stockRunsOutOn(titration, LocalDateTime(2026, 12, 14, 0, 0)))
    }

    @Test
    fun lowStockAndPrescriptionReminders() {
        val now = LocalDateTime(2026, 12, 14, 9, 0)
        val low = med(name = "A", stock = 6.0)
        val reminders = StockRules.reminders(listOf(low), now)
        assertTrue(reminders.any { it.kind == ReminderKind.LOW_STOCK })
        assertTrue(reminders.any { it.kind == ReminderKind.ASK_PRESCRIPTION })

        val withRx = low.copy(prescriptionPacksLeft = 2, prescriptionExpiresEpochDay = LocalDate(2026, 12, 20).toEpochDays())
        val r2 = StockRules.reminders(listOf(withRx), now)
        assertTrue(r2.none { it.kind == ReminderKind.ASK_PRESCRIPTION })
        assertTrue(r2.any { it.kind == ReminderKind.PRESCRIPTION_EXPIRING })
    }

    @Test
    fun detectsDuplicatesAndKnownInteractions() {
        val alerts = InteractionChecker.check(
            listOf(
                med("Seroxat", "Paroxetina"),
                med("Neurontin", "gabapentina"),
                med("Micardis", "telmisartan"),
                med("Brufen", "ibuprofeno"),
                med("Ben-u-ron", "paracetamol"),
                med("Zaldiar", "tramadol + paracetamol"),
            ),
        )
        fun has(a: String, b: String) = alerts.any { al -> al.medications.map { it.name }.toSet() == setOf(a, b) }
        assertTrue(has("Seroxat", "Neurontin"))
        assertTrue(has("Micardis", "Brufen"))
        assertTrue(has("Seroxat", "Brufen"))
        assertTrue(has("Seroxat", "Zaldiar")) // serotoninérgico + tramadol
        assertTrue(alerts.any { it.title.contains("paracetamol") && it.severity == Severity.SEVERE })
        assertTrue(InteractionChecker.check(listOf(med("X", "paracetamol"), med("Y", "omeprazol"))).isEmpty())
    }

    @Test
    fun catalogSearchIgnoresAccentsAndMatchesSubstance() {
        assertEquals("Procoralan", MedicationCatalog.search("proco").first().name)
        assertTrue(MedicationCatalog.search("acido acetil").any { it.name == "Cartia" })
        assertTrue(MedicationCatalog.search("gabap").any { it.name == "Neurontin" })
        assertTrue(MedicationCatalog.search("x").isEmpty())
    }

    @Test
    fun parsesDates() {
        assertEquals(LocalDate(2027, 3, 1), StockRules.parseDate("01/03/2027"))
        assertEquals(LocalDate(2027, 3, 1), StockRules.parseDate("2027-03-01"))
        assertNull(StockRules.parseDate("31/02/2027"))
    }
}
