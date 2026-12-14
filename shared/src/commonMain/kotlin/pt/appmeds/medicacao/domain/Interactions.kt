package pt.appmeds.medicacao.domain

import pt.appmeds.medicacao.data.Medication

enum class Severity(val label: String) {
    SEVERE("Grave"),
    MODERATE("Moderada"),
    CAUTION("Atenção"),
}

data class InteractionAlert(
    val severity: Severity,
    val medications: List<Medication>,
    val title: String,
    val description: String,
)

/**
 * Verificação básica de interações, feita no telemóvel e sem internet.
 *
 * Não substitui o farmacêutico nem o médico: cobre apenas duplicações de substância
 * e uma lista curta de interações conhecidas entre grupos de medicamentos comuns.
 */
object InteractionChecker {

    /** Remove acentos e põe em minúsculas, para comparar nomes de substâncias. */
    fun normalize(text: String): String {
        val map = mapOf(
            'á' to 'a', 'à' to 'a', 'â' to 'a', 'ã' to 'a', 'ä' to 'a',
            'é' to 'e', 'è' to 'e', 'ê' to 'e', 'ë' to 'e',
            'í' to 'i', 'ì' to 'i', 'î' to 'i', 'ï' to 'i',
            'ó' to 'o', 'ò' to 'o', 'ô' to 'o', 'õ' to 'o', 'ö' to 'o',
            'ú' to 'u', 'ù' to 'u', 'û' to 'u', 'ü' to 'u',
            'ç' to 'c', 'ñ' to 'n',
        )
        return text.lowercase()
            .map { map[it] ?: it }
            .joinToString("")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    /** "Amlodipina + Valsartan" -> ["amlodipina", "valsartan"]. */
    fun substancesOf(med: Medication): Set<String> =
        med.activeSubstance.split('+', ',', ';', '/')
            .map { normalize(it) }
            .filter { it.isNotEmpty() }
            .toSet()

    /** Grupos a que uma substância pertence (inclui a própria substância). */
    fun groupsOf(substance: String): Set<String> {
        val groups = mutableSetOf(substance)
        InteractionData.groups.forEach { (group, members) ->
            if (members.any { substance == it || substance.startsWith("$it ") }) groups += group
        }
        return groups
    }

    fun check(medications: List<Medication>): List<InteractionAlert> {
        val meds = medications.filter { !it.archived }
        val alerts = mutableListOf<InteractionAlert>()

        // 1) A mesma substância em mais do que um medicamento.
        val bySubstance = mutableMapOf<String, MutableList<Medication>>()
        meds.forEach { med -> substancesOf(med).forEach { bySubstance.getOrPut(it) { mutableListOf() } += med } }
        bySubstance.filterValues { it.size > 1 }.forEach { (substance, list) ->
            alerts += InteractionAlert(
                severity = Severity.SEVERE,
                medications = list,
                title = "Substância repetida: $substance",
                description = "${list.joinToString(" e ") { it.name }} têm a mesma substância ativa. " +
                    "Confirme com o médico ou farmacêutico para evitar tomar a dose a dobrar.",
            )
        }

        // 2) Regras entre pares de medicamentos diferentes.
        val groupsByMed = meds.associateWith { med -> substancesOf(med).flatMap { groupsOf(it) }.toSet() }
        for (i in meds.indices) for (j in i + 1 until meds.size) {
            val a = meds[i]
            val b = meds[j]
            val ga = groupsByMed.getValue(a)
            val gb = groupsByMed.getValue(b)
            for (rule in InteractionData.rules) {
                val matches = (rule.a in ga && rule.b in gb) || (rule.a in gb && rule.b in ga)
                if (matches) {
                    alerts += InteractionAlert(rule.severity, listOf(a, b), "${a.name} + ${b.name}", rule.description)
                }
            }
        }
        return alerts
            .distinctBy { it.title + it.description }
            .sortedBy { it.severity.ordinal }
    }
}
