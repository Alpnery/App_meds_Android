package pt.appmeds.medicacao.domain

/** Uma sugestão do catálogo: nome comercial, substância ativa, dosagens habituais e forma. */
data class CatalogEntry(
    val name: String,
    val substance: String,
    val strengths: List<String>,
    val form: String = "comprimido",
)

/**
 * Catálogo indicativo de medicamentos comuns em Portugal, usado só para sugerir
 * nomes e dosagens ao escrever. Qualquer medicamento pode ser escrito à mão.
 * Confirme sempre a dosagem na embalagem.
 */
object MedicationCatalog {

    private fun e(name: String, substance: String, strengths: String, form: String = "comprimido") =
        CatalogEntry(name, substance, strengths.split('|'), form)

    val entries: List<CatalogEntry> = listOf(
        // Dor e inflamação
        e("Ben-u-ron", "paracetamol", "500 mg|1000 mg"),
        e("Panadol", "paracetamol", "500 mg"),
        e("Brufen", "ibuprofeno", "400 mg|600 mg"),
        e("Nolotil", "metamizol magnésico", "575 mg", "cápsula"),
        e("Aspirina", "ácido acetilsalicílico", "500 mg"),
        e("Cartia", "ácido acetilsalicílico", "100 mg"),
        e("Voltaren", "diclofenac", "50 mg|75 mg"),
        e("Naprosyn", "naproxeno", "250 mg|500 mg"),
        e("Arcoxia", "etoricoxib", "60 mg|90 mg|120 mg"),
        e("Celebrex", "celecoxib", "100 mg|200 mg", "cápsula"),
        e("Tramal", "tramadol", "50 mg|100 mg", "cápsula"),
        e("Zaldiar", "tramadol + paracetamol", "37,5 mg + 325 mg"),
        e("Imigran", "sumatriptano", "50 mg|100 mg"),

        // Coração e tensão arterial
        e("Procoralan", "ivabradina", "5 mg|7,5 mg"),
        e("Micardis", "telmisartan", "20 mg|40 mg|80 mg"),
        e("Pritor", "telmisartan", "40 mg|80 mg"),
        e("Cozaar", "losartan", "50 mg|100 mg"),
        e("Diovan", "valsartan", "80 mg|160 mg|320 mg"),
        e("Atacand", "candesartan", "8 mg|16 mg|32 mg"),
        e("Olmetec", "olmesartan", "10 mg|20 mg|40 mg"),
        e("Renitec", "enalapril", "5 mg|20 mg"),
        e("Coversyl", "perindopril", "5 mg|10 mg"),
        e("Tritace", "ramipril", "2,5 mg|5 mg|10 mg"),
        e("Norvasc", "amlodipina", "5 mg|10 mg"),
        e("Concor", "bisoprolol", "2,5 mg|5 mg|10 mg"),
        e("Nebilet", "nebivolol", "5 mg"),
        e("Lopresor", "metoprolol", "100 mg"),
        e("Lasix", "furosemida", "40 mg"),
        e("Fludex", "indapamida", "1,5 mg"),
        e("Aldactone", "espironolactona", "25 mg|100 mg"),
        e("Entresto", "sacubitril + valsartan", "24 mg + 26 mg|49 mg + 51 mg|97 mg + 103 mg"),
        e("Lanoxin", "digoxina", "0,25 mg"),
        e("Cordarone", "amiodarona", "200 mg"),
        e("Zocor", "sinvastatina", "20 mg|40 mg"),
        e("Zarator", "atorvastatina", "10 mg|20 mg|40 mg|80 mg"),
        e("Crestor", "rosuvastatina", "5 mg|10 mg|20 mg"),
        e("Ezetrol", "ezetimiba", "10 mg"),
        e("Plavix", "clopidogrel", "75 mg"),
        e("Brilique", "ticagrelor", "90 mg"),
        e("Eliquis", "apixabano", "2,5 mg|5 mg"),
        e("Xarelto", "rivaroxabano", "10 mg|15 mg|20 mg"),
        e("Varfine", "varfarina", "5 mg"),
        e("Sintrom", "acenocumarol", "1 mg|4 mg"),

        // Diabetes e tiroide
        e("Risidon", "metformina", "500 mg|850 mg|1000 mg"),
        e("Januvia", "sitagliptina", "50 mg|100 mg"),
        e("Janumet", "sitagliptina + metformina", "50 mg + 850 mg|50 mg + 1000 mg"),
        e("Jardiance", "empagliflozina", "10 mg|25 mg"),
        e("Forxiga", "dapagliflozina", "10 mg"),
        e("Diamicron", "gliclazida", "30 mg|60 mg"),
        e("Eutirox", "levotiroxina", "25 µg|50 µg|75 µg|88 µg|100 µg|112 µg|125 µg|150 µg"),

        // Estômago
        e("Losec", "omeprazol", "20 mg|40 mg", "cápsula"),
        e("Nexium", "esomeprazol", "20 mg|40 mg"),
        e("Zurcal", "pantoprazol", "20 mg|40 mg"),
        e("Motilium", "domperidona", "10 mg"),
        e("Zofran", "ondansetrom", "4 mg|8 mg"),
        e("Imodium", "loperamida", "2 mg", "cápsula"),
        e("Kompensan", "almagato", "500 mg", "comprimido mastigável"),

        // Sistema nervoso
        e("Neurontin", "gabapentina", "100 mg|300 mg|400 mg|600 mg|800 mg", "cápsula"),
        e("Lyrica", "pregabalina", "25 mg|50 mg|75 mg|150 mg|300 mg", "cápsula"),
        e("Seroxat", "paroxetina", "20 mg"),
        e("Zoloft", "sertralina", "50 mg|100 mg"),
        e("Prozac", "fluoxetina", "20 mg", "cápsula"),
        e("Cipralex", "escitalopram", "10 mg|15 mg|20 mg"),
        e("Efexor XR", "venlafaxina", "75 mg|150 mg", "cápsula"),
        e("Cymbalta", "duloxetina", "30 mg|60 mg", "cápsula"),
        e("Remeron", "mirtazapina", "15 mg|30 mg"),
        e("Triticum", "trazodona", "100 mg|150 mg"),
        e("Wellbutrin XR", "bupropiom", "150 mg|300 mg"),
        e("Seroquel", "quetiapina", "25 mg|100 mg|200 mg"),
        e("Xanax", "alprazolam", "0,25 mg|0,5 mg|1 mg"),
        e("Victan", "loflazepato de etilo", "2 mg"),
        e("Lorenin", "lorazepam", "1 mg|2,5 mg"),
        e("Valium", "diazepam", "5 mg|10 mg"),
        e("Lexotan", "bromazepam", "1,5 mg|3 mg|6 mg"),
        e("Rivotril", "clonazepam", "0,5 mg|2 mg"),
        e("Stilnox", "zolpidem", "10 mg"),
        e("Atarax", "hidroxizina", "25 mg"),
        e("Keppra", "levetiracetam", "250 mg|500 mg|1000 mg"),
        e("Priadel", "carbonato de lítio", "400 mg"),

        // Infeções
        e("Clamoxyl", "amoxicilina", "500 mg|1000 mg"),
        e("Augmentin", "amoxicilina + ácido clavulânico", "875 mg + 125 mg"),
        e("Ciproxina", "ciprofloxacina", "500 mg"),
        e("Klacid", "claritromicina", "250 mg|500 mg"),
        e("Zitromax", "azitromicina", "500 mg"),

        // Outros
        e("Zyloric", "alopurinol", "100 mg|300 mg"),
        e("Zyrtec", "cetirizina", "10 mg"),
        e("Aerius", "desloratadina", "5 mg"),
        e("Singulair", "montelucaste", "10 mg"),
        e("Omnic", "tansulosina", "0,4 mg", "cápsula"),
        e("Avodart", "dutasterida", "0,5 mg", "cápsula"),
        e("Viagra", "sildenafil", "50 mg|100 mg"),
        e("Cialis", "tadalafil", "5 mg|20 mg"),
        e("Lepicortinolo", "prednisolona", "5 mg|20 mg"),
        e("Medrol", "metilprednisolona", "4 mg|16 mg"),
        e("Ferro-Gradumet", "sulfato ferroso", "105 mg"),
        e("Vitamina D3", "colecalciferol", "22.400 UI|25.000 UI|2.000 UI", "gotas"),
        e("Carbonato de cálcio", "carbonato de cálcio", "600 mg|1000 mg"),
    )

    /** Procura por nome comercial ou substância (sem acentos, a partir do início das palavras). */
    fun search(query: String, limit: Int = 8): List<CatalogEntry> {
        val q = InteractionChecker.normalize(query)
        if (q.length < 2) return emptyList()
        fun startsWord(text: String) = InteractionChecker.normalize(text).split(' ', '-', '+').any { it.startsWith(q) } ||
            InteractionChecker.normalize(text).startsWith(q)
        val byName = entries.filter { startsWord(it.name) }
        val bySubstance = entries.filter { it !in byName && startsWord(it.substance) }
        return (byName + bySubstance).take(limit)
    }
}
