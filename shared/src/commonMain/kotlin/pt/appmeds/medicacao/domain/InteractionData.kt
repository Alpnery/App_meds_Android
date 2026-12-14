package pt.appmeds.medicacao.domain

/** Regra de interação entre dois grupos (ou substâncias). */
data class InteractionRule(val a: String, val b: String, val severity: Severity, val description: String)

/**
 * Lista curada e genérica de grupos de substâncias e interações conhecidas.
 *
 * Os nomes estão normalizados (minúsculas, sem acentos), com a denominação comum
 * usada em Portugal. A lista não é exaustiva: serve de rede de segurança, não de
 * substituto do farmacêutico ou do médico.
 */
object InteractionData {

    val groups: Map<String, Set<String>> = mapOf(
        "aine" to setOf(
            "ibuprofeno", "naproxeno", "diclofenac", "diclofenaco", "aceclofenac", "cetoprofeno",
            "dexcetoprofeno", "etoricoxib", "celecoxib", "nimesulida", "meloxicam", "piroxicam",
            "indometacina", "acido acetilsalicilico",
        ),
        "anticoagulante" to setOf(
            "varfarina", "acenocumarol", "apixabano", "rivaroxabano", "edoxabano", "dabigatrano",
        ),
        "antiagregante" to setOf("clopidogrel", "ticagrelor", "prasugrel", "acido acetilsalicilico"),
        "serotoninergico" to setOf(
            "paroxetina", "sertralina", "fluoxetina", "escitalopram", "citalopram", "fluvoxamina",
            "venlafaxina", "desvenlafaxina", "duloxetina", "vortioxetina", "clomipramina",
        ),
        "inibidor_cyp2d6_forte" to setOf("paroxetina", "fluoxetina", "bupropiom", "bupropiona"),
        "imao" to setOf("selegilina", "rasagilina", "safinamida", "moclobemida", "linezolida"),
        "triptano" to setOf("sumatriptano", "zolmitriptano", "rizatriptano", "eletriptano", "almotriptano", "frovatriptano", "naratriptano"),
        "opioide" to setOf(
            "tramadol", "tapentadol", "codeina", "morfina", "oxicodona", "hidromorfona",
            "fentanilo", "buprenorfina", "metadona", "petidina",
        ),
        "benzodiazepina" to setOf(
            "alprazolam", "lorazepam", "diazepam", "bromazepam", "clonazepam", "oxazepam",
            "mexazolam", "cloxazolam", "loflazepato de etilo", "midazolam", "zolpidem",
        ),
        "gabapentinoide" to setOf("gabapentina", "pregabalina"),
        "sedativo" to setOf("mirtazapina", "trazodona", "hidroxizina", "quetiapina", "zolpidem"),
        "sraa" to setOf(
            "telmisartan", "losartan", "valsartan", "candesartan", "olmesartan", "irbesartan",
            "enalapril", "lisinopril", "ramipril", "perindopril", "captopril", "quinapril", "sacubitril",
        ),
        "poupador_potassio" to setOf(
            "espironolactona", "eplerenona", "amilorida", "triamtereno", "cloreto de potassio", "potassio",
            "trimetoprim",
        ),
        "diuretico_espoliador_potassio" to setOf("furosemida", "torasemida", "hidroclorotiazida", "clorotalidona", "indapamida"),
        "bradicardizante_cv" to setOf("diltiazem", "verapamilo"),
        "inibidor_cyp3a4_forte" to setOf(
            "claritromicina", "eritromicina", "cetoconazol", "itraconazol", "posaconazol",
            "voriconazol", "ritonavir", "cobicistate",
        ),
        "prolonga_qt" to setOf(
            "citalopram", "escitalopram", "amiodarona", "sotalol", "haloperidol", "hidroxizina",
            "domperidona", "azitromicina", "claritromicina", "eritromicina", "metadona", "ondansetrom",
        ),
        "estatina_cyp3a4" to setOf("sinvastatina", "atorvastatina", "lovastatina"),
        "nitrato" to setOf("nitroglicerina", "mononitrato de isossorbida", "dinitrato de isossorbida", "isossorbida"),
        "ipde5" to setOf("sildenafil", "tadalafil", "vardenafil", "avanafil"),
        "quelante" to setOf(
            "carbonato de calcio", "calcio", "sulfato ferroso", "ferro", "magnesio",
            "hidroxido de aluminio", "hidroxido de magnesio", "almagato", "magaldrato", "sucralfato",
        ),
        "antiacido" to setOf("hidroxido de aluminio", "hidroxido de magnesio", "almagato", "magaldrato"),
        "quinolona" to setOf("ciprofloxacina", "levofloxacina", "moxifloxacina", "ofloxacina"),
        "ibp_cyp2c19" to setOf("omeprazol", "esomeprazol"),
        "litio" to setOf("litio", "carbonato de litio"),
    )

    val rules: List<InteractionRule> = listOf(
        // Hemorragia
        InteractionRule("anticoagulante", "aine", Severity.SEVERE, "Aumenta muito o risco de hemorragia."),
        InteractionRule("anticoagulante", "antiagregante", Severity.SEVERE, "Aumenta muito o risco de hemorragia. Só em associação indicada pelo médico."),
        InteractionRule("anticoagulante", "serotoninergico", Severity.MODERATE, "Pode aumentar o risco de hemorragia."),
        InteractionRule("aine", "aine", Severity.MODERATE, "Dois anti-inflamatórios ao mesmo tempo aumentam o risco de úlcera e hemorragia digestiva sem melhorar o efeito."),
        InteractionRule("serotoninergico", "aine", Severity.MODERATE, "Aumenta o risco de hemorragia digestiva. Pergunte se precisa de proteção do estômago."),
        InteractionRule("serotoninergico", "antiagregante", Severity.MODERATE, "Pode aumentar o risco de hemorragia."),

        // Síndrome serotoninérgica e sistema nervoso
        InteractionRule("serotoninergico", "serotoninergico", Severity.SEVERE, "Dois antidepressivos serotoninérgicos juntos podem causar síndrome serotoninérgica."),
        InteractionRule("serotoninergico", "imao", Severity.SEVERE, "Risco de síndrome serotoninérgica grave. Associação normalmente contraindicada."),
        InteractionRule("serotoninergico", "tramadol", Severity.SEVERE, "Risco de síndrome serotoninérgica e de convulsões."),
        InteractionRule("serotoninergico", "triptano", Severity.MODERATE, "Risco de síndrome serotoninérgica (agitação, tremores, febre)."),
        InteractionRule("serotoninergico", "gabapentinoide", Severity.MODERATE, "Soma de efeitos no sistema nervoso: mais sonolência e tonturas. Cuidado a conduzir, sobretudo ao aumentar a dose."),
        InteractionRule("serotoninergico", "benzodiazepina", Severity.CAUTION, "Pode aumentar a sonolência."),
        InteractionRule("opioide", "benzodiazepina", Severity.SEVERE, "Sedação intensa e risco de depressão respiratória."),
        InteractionRule("opioide", "gabapentinoide", Severity.SEVERE, "Sedação intensa e risco de depressão respiratória."),
        InteractionRule("gabapentinoide", "benzodiazepina", Severity.MODERATE, "Soma de efeitos sedativos: sonolência, tonturas e risco de quedas."),
        InteractionRule("gabapentinoide", "sedativo", Severity.MODERATE, "Soma de efeitos sedativos: sonolência, tonturas e risco de quedas."),
        InteractionRule("opioide", "sedativo", Severity.MODERATE, "Soma de efeitos sedativos e risco de depressão respiratória."),
        InteractionRule("benzodiazepina", "sedativo", Severity.MODERATE, "Soma de efeitos sedativos: sonolência e risco de quedas."),
        InteractionRule("gabapentinoide", "antiacido", Severity.CAUTION, "Os antiácidos reduzem a absorção. Tome a gabapentina pelo menos 2 horas depois do antiácido."),
        InteractionRule("inibidor_cyp2d6_forte", "tamoxifeno", Severity.SEVERE, "Pode reduzir a eficácia do tamoxifeno."),
        InteractionRule("inibidor_cyp2d6_forte", "metoprolol", Severity.MODERATE, "Aumenta os níveis de metoprolol: pode baixar demasiado a frequência cardíaca e a tensão."),
        InteractionRule("inibidor_cyp2d6_forte", "codeina", Severity.MODERATE, "Pode reduzir o efeito analgésico da codeína."),

        // Coração e tensão arterial
        InteractionRule("ivabradina", "bradicardizante_cv", Severity.SEVERE, "Associação contraindicada: baixa demasiado a frequência cardíaca."),
        InteractionRule("ivabradina", "inibidor_cyp3a4_forte", Severity.SEVERE, "Aumenta muito os níveis de ivabradina. Associação contraindicada."),
        InteractionRule("ivabradina", "prolonga_qt", Severity.MODERATE, "Risco de alterações do ritmo cardíaco (prolongamento do QT)."),
        InteractionRule("ivabradina", "diuretico_espoliador_potassio", Severity.CAUTION, "A falta de potássio aumenta o risco de arritmia. Vigiar o potássio."),
        InteractionRule("sraa", "aine", Severity.MODERATE, "Os anti-inflamatórios reduzem o efeito na tensão arterial e podem prejudicar os rins."),
        InteractionRule("sraa", "poupador_potassio", Severity.MODERATE, "Risco de potássio alto no sangue (hipercaliemia)."),
        InteractionRule("sraa", "sraa", Severity.MODERATE, "Dois medicamentos do mesmo eixo da tensão: risco de potássio alto, tensão baixa e lesão renal."),
        InteractionRule("sraa", "litio", Severity.MODERATE, "Aumenta os níveis de lítio no sangue."),
        InteractionRule("nitrato", "ipde5", Severity.SEVERE, "Associação contraindicada: queda grave da tensão arterial."),
        InteractionRule("digoxina", "amiodarona", Severity.MODERATE, "Aumenta os níveis de digoxina."),
        InteractionRule("estatina_cyp3a4", "inibidor_cyp3a4_forte", Severity.SEVERE, "Risco de lesão muscular grave (miopatia)."),
        InteractionRule("clopidogrel", "ibp_cyp2c19", Severity.MODERATE, "Pode reduzir o efeito do clopidogrel. Pergunte se o pantoprazol é alternativa."),

        // Outras
        InteractionRule("levotiroxina", "quelante", Severity.CAUTION, "Reduz a absorção da levotiroxina. Separar as tomas pelo menos 4 horas."),
        InteractionRule("quinolona", "quelante", Severity.CAUTION, "Reduz a absorção do antibiótico. Separar as tomas pelo menos 2 horas."),
        InteractionRule("litio", "aine", Severity.MODERATE, "Aumenta os níveis de lítio no sangue."),
        InteractionRule("litio", "diuretico_espoliador_potassio", Severity.MODERATE, "Aumenta os níveis de lítio no sangue."),
        InteractionRule("metotrexato", "aine", Severity.MODERATE, "Aumenta a toxicidade do metotrexato."),
        InteractionRule("metotrexato", "trimetoprim", Severity.SEVERE, "Aumenta muito a toxicidade do metotrexato."),
        InteractionRule("alopurinol", "azatioprina", Severity.SEVERE, "Aumenta muito a toxicidade da azatioprina."),
    )
}
