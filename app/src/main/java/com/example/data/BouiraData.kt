package com.example.data

import java.text.Normalizer

data class CommuneInfo(
    val id: String,
    val nameAr: String,
    val nameFr: String,
    val code: Int
) {
    fun displayName(lang: AppLanguage): String = if (lang == AppLanguage.FR) nameFr else nameAr
}

data class CraftCategory(
    val id: String,
    val nameAr: String,
    val nameFr: String,
    val group: String
) {
    fun displayName(lang: AppLanguage): String = if (lang == AppLanguage.FR) nameFr else nameAr
}

data class EthicsCriterion(
    val id: String,
    val labelAr: String,
    val labelFr: String
) {
    fun label(lang: AppLanguage): String = if (lang == AppLanguage.FR) labelFr else labelAr
}

object BouiraData {

    /**
     * All 45 communes of Bouira Province (ولاية البويرة — 10).
     * Never display "دائرة" — strictly label as "بلديات البويرة" / "ولاية البويرة".
     */
    val communes: List<CommuneInfo> = listOf(
        CommuneInfo("bouira", "البويرة", "Bouira", 1001),
        CommuneInfo("el_asnam", "الأسنام", "El Asnam", 1002),
        CommuneInfo("bechloul", "بشلول", "Bechloul", 1003),
        CommuneInfo("lakhdaria", "الأخضرية", "Lakhdaria", 1004),
        CommuneInfo("ain_bessem", "عين بسام", "Ain Bessem", 1005),
        CommuneInfo("sour_el_ghozlane", "سور الغزلان", "Sour El Ghozlane", 1006),
        CommuneInfo("m_chedallah", "مشدالة", "M'Chedallah", 1007),
        CommuneInfo("bir_ghbalou", "بئر غبالو", "Bir Ghbalou", 1008),
        CommuneInfo("haizer", "حيزر", "Haizer", 1009),
        CommuneInfo("kadiria", "قادرية", "Kadiria", 1010),
        CommuneInfo("el_hachimia", "الهاشمية", "El Hachimia", 1011),
        CommuneInfo("bordj_okhriss", "برج أوخريص", "Bordj Okhriss", 1012),
        CommuneInfo("souk_el_khemis", "سوق الخميس", "Souk El Khemis", 1013),
        CommuneInfo("chorfa", "الشرفاء", "Chorfa", 1014),
        CommuneInfo("taghzout", "تاغزوت", "Taghzout", 1015),
        CommuneInfo("ait_laaziz", "آيت لعزيز", "Ait Laaziz", 1016),
        CommuneInfo("el_adjiba", "العجيبة", "El Adjiba", 1017),
        CommuneInfo("ahl_el_ksar", "أهل القصر", "Ahl El Ksar", 1018),
        CommuneInfo("aghbalou", "أغبالو", "Aghbalou", 1019),
        CommuneInfo("saharij", "الصهاريج", "Saharidj", 1020),
        CommuneInfo("ath_mansour", "أث منصور", "Ath Mansour", 1021),
        CommuneInfo("aomar", "عمر", "Aomar", 1022),
        CommuneInfo("djebahia", "جباحية", "Djebahia", 1023),
        CommuneInfo("guerrouaou", "قرومة", "Guerrouma", 1024),
        CommuneInfo("bouderbala", "بودربالة", "Bouderbala", 1025),
        CommuneInfo("z_barbar", "زبربر", "Zbarbar", 1026),
        CommuneInfo("maala", "معلة", "Maala", 1027),
        CommuneInfo("boukram", "بوكرم", "Boukram", 1028),
        CommuneInfo("raouraoua", "روراوة", "Raouraoua", 1029),
        CommuneInfo("el_khabouzia", "الخبوزية", "El Khabouzia", 1030),
        CommuneInfo("ain_el_hadjar", "عين الحجر", "Ain El Hadjar", 1031),
        CommuneInfo("ain_laloui", "عين العلوي", "Ain Laloui", 1032),
        CommuneInfo("ain_turk", "عين الترك", "Ain Turk", 1033),
        CommuneInfo("hanif", "حنيف", "Hanif", 1034),
        CommuneInfo("dirah", "ديرة", "Dirah", 1035),
        CommuneInfo("decmia", "الدشمية", "Dechmia", 1036),
        CommuneInfo("ridane", "ريدان", "Ridane", 1037),
        CommuneInfo("mezdour", "مزدور", "Mezdour", 1038),
        CommuneInfo("el_hakimia", "الحاكمية", "El Hakimia", 1039),
        CommuneInfo("el_mokrani", "المقراني", "El Mokrani", 1040),
        CommuneInfo("maamora", "المعمورة", "Maamora", 1041),
        CommuneInfo("taguedit", "تاقديت", "Taguedit", 1042),
        CommuneInfo("hadjera_zerga", "الحجرة الزرقاء", "Hadjera Zerga", 1043),
        CommuneInfo("ouled_rached", "أولاد راشد", "Ouled Rached", 1044),
        CommuneInfo("oued_el_berdi", "وادي البردي", "Oued El Berdi", 1045)
    )

    /**
     * All 32 recognized crafts & specialized trades across Bouira Province.
     */
    val categories: List<CraftCategory> = listOf(
        CraftCategory("plumbing", "سباكة وترصيص", "Plomberie", "building"),
        CraftCategory("electricity", "كهرباء معمارية", "Électricité bâtiment", "building"),
        CraftCategory("carpentry", "نجارة عامة وأثاث", "Menuiserie bois", "wood"),
        CraftCategory("aluminium", "نجارة الألمنيوم وPVC", "Menuiserie Alu & PVC", "wood"),
        CraftCategory("painting", "دهان وديكور داخلي", "Peinture & Décoration", "building"),
        CraftCategory("ba13", "بلاكو بلاتر BA13", "Placoplâtre BA13", "building"),
        CraftCategory("masonry", "بناء وتبليط (ماصو)", "Maçonnerie & Carrelage", "building"),
        CraftCategory("hvac", "تبريد وتكييف", "Froid & Climatisation", "tech"),
        CraftCategory("welding", "حدادة وتلحيم", "Soudure & Ferronnerie", "metal"),
        CraftCategory("pottery", "فخار وخزف قبائلي", "Poterie & Céramique", "heritage"),
        CraftCategory("weaving", "زربية ونسيج تقليدي", "Tissage & Tapis", "heritage"),
        CraftCategory("kabyle_dress", "الألبسة التقليدية والجبّة", "Tenues traditionnelles", "heritage"),
        CraftCategory("silver_jewelry", "صناعة الحلي الفضية", "Bijoux en argent", "heritage"),
        CraftCategory("stone_carving", "النقش على الحجر والجبس", "Sculpture sur pierre", "heritage"),
        CraftCategory("olive_oil", "معاصر زيت الزيتون والمنتجات المحلية", "Huile d'olive & Terroir", "heritage"),
        CraftCategory("leather", "الجلود والسرّاجة", "Maroquinerie & Cuir", "heritage"),
        CraftCategory("basketry", "السلالة وأعمال الدوم", "Vannerie & Artisanat", "heritage"),
        CraftCategory("sewing", "خياطة وأزياء عصرية", "Couture & Mode", "fashion"),
        CraftCategory("embroidery", "طرز يدوي ومفروشات", "Broderie & Linge", "fashion"),
        CraftCategory("pastries", "حلويات تقليدية وكيك", "Gâteaux & Pâtisserie", "food"),
        CraftCategory("catering", "طبخ المناسبات والأعراس", "Traiteur & Cuisine", "food"),
        CraftCategory("auto_mech", "ميكانيك وكهرباء السيارات", "Mécanique & Élec. auto", "auto"),
        CraftCategory("auto_body", "طولري ودهان السيارات", "Tôlerie & Peinture auto", "auto"),
        CraftCategory("appliances", "تصليح الأجهزة الكهرومنزلية", "Réparation électroménager", "tech"),
        CraftCategory("phones_it", "صيانة الهواتف والحواسيب", "Réparation mobile & PC", "tech"),
        CraftCategory("solar", "الطاقة الشمسية وكاميرات المراقبة", "Solaire & Caméras", "tech"),
        CraftCategory("wood_decor", "ديكور وأعمال يدوية", "Décoration & Fait main", "creative"),
        CraftCategory("home_services", "خدمات منزلية وتنظيف", "Services à domicile", "services"),
        CraftCategory("moving", "نقل البضائع والأثاث", "Déménagement & Transport", "services"),
        CraftCategory("gardening", "البستنة وتنسيق الحدائق", "Jardinage & Espaces verts", "agri"),
        CraftCategory("agriculture", "خدمات فلاحية وتربية النحل", "Agriculture & Apiculture", "agri"),
        CraftCategory("calligraphy", "الخط العربي واللافتات الإشهارية", "Calligraphie & Enseignes", "creative")
    )

    val ethicsCriteria: List<EthicsCriterion> = listOf(
        EthicsCriterion("bad_treatment", "سوء المعاملة", "Mauvais accueil / comportement"),
        EthicsCriterion("poor_quality", "عدم إتقان العمل", "Travail non maîtrisé"),
        EthicsCriterion("fraud_lies", "غش أو كذب", "Fraude ou mensonge"),
        EthicsCriterion("overcharge_theft", "سرقة أو زيادة غير متفق عليها", "Surfacturation ou vol"),
        EthicsCriterion("unethical_religious", "مخالفة شرعية (ربا أو عمل غير لائق)", "Contraire à l'éthique islamique"),
        EthicsCriterion("late_no_show", "عدم الالتزام بالموعد", "Retard ou absence injustifiée")
    )

    val quickRepliesAr: List<String> = listOf(
        "السلام عليكم، هل أنت متاح اليوم؟",
        "كم السعر التقريبي للخدمة؟",
        "هل تتنقل إلى بلديتي؟",
        "أرسل لي موقعك من فضلك"
    )

    val quickRepliesFr: List<String> = listOf(
        "Bonjour, êtes-vous disponible aujourd'hui ?",
        "Quel est le tarif approximatif ?",
        "Vous déplacez-vous dans ma commune ?",
        "Pouvez-vous envoyer votre localisation ?"
    )

    fun quickReplies(lang: AppLanguage): List<String> =
        if (lang == AppLanguage.FR) quickRepliesFr else quickRepliesAr

    /**
     * Normalizes Arabic & French text so searching "الاسنام" matches "الأسنام",
     * "بشلول" matches "بشلول", and "ain bessem" matches "Aïn Bessem".
     */
    fun normalize(input: String): String {
        val decomposed = Normalizer.normalize(input.trim().lowercase(), Normalizer.Form.NFD)
        return buildString(decomposed.length) {
            for (ch in decomposed) {
                when (ch) {
                    'أ', 'إ', 'آ', 'ٱ' -> append('ا')
                    'ة' -> append('ه')
                    'ى', 'ئ' -> append('ي')
                    'ؤ' -> append('و')
                    in '\u064B'..'\u065F', '\u0670', '\u0640' -> Unit // strip Arabic diacritics & tatweel
                    in '\u0300'..'\u036F' -> Unit // strip Latin accents
                    else -> append(ch)
                }
            }
        }
    }

    fun filterCommunes(query: String): List<CommuneInfo> {
        val norm = normalize(query)
        if (norm.isEmpty()) return communes
        return communes.filter { c ->
            normalize(c.nameAr).contains(norm) || normalize(c.nameFr).contains(norm)
        }
    }

    fun findCommuneDisplay(raw: String, lang: AppLanguage): String {
        if (raw.isBlank()) return if (lang == AppLanguage.FR) "Bouira" else "البويرة"
        val norm = normalize(raw)
        val match = communes.firstOrNull {
            normalize(it.nameAr) == norm || normalize(it.nameFr) == norm || it.id == raw
        }
        return match?.displayName(lang) ?: raw
    }

    fun findCategoryDisplay(raw: String, lang: AppLanguage): String {
        if (raw.isBlank()) return raw
        val norm = normalize(raw)
        val match = categories.firstOrNull {
            it.id == raw || normalize(it.nameAr) == norm || normalize(it.nameFr) == norm
        }
        return match?.displayName(lang) ?: raw
    }

    fun findEthicsLabel(raw: String, lang: AppLanguage): String {
        val match = ethicsCriteria.firstOrNull { it.id == raw || it.labelAr == raw || it.labelFr == raw }
        return match?.label(lang) ?: raw
    }
}
