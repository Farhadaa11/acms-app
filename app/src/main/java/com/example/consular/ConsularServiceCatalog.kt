package com.example.consular

import com.example.localization.AcmsLanguage

enum class ConsularServiceId {
    PASSPORT,
    TAZKIRA,
    POWER_OF_ATTORNEY,
    DOCUMENT_LEGALIZATION,
    CIVIL_REGISTRATION,
    LAISSEZ_PASSER,
    VISA,
}

enum class ConsularFieldType {
    TEXT,
    PHONE,
    NUMBER,
    DATE,
}

data class ConsularFieldSpec(
    val key: String,
    val labelDari: String,
    val labelPashto: String,
    val labelEnglish: String,
    val hintDari: String,
    val hintPashto: String,
    val hintEnglish: String,
    val required: Boolean = true,
    val fieldType: ConsularFieldType = ConsularFieldType.TEXT,
) {
    fun localizedLabel(language: AcmsLanguage): String = when (language) {
        AcmsLanguage.IRAN, AcmsLanguage.DARI -> labelDari
        AcmsLanguage.PASHTO -> labelPashto
        AcmsLanguage.ENGLISH -> labelEnglish
    }

    fun localizedHint(language: AcmsLanguage): String = when (language) {
        AcmsLanguage.IRAN, AcmsLanguage.DARI -> hintDari
        AcmsLanguage.PASHTO -> hintPashto
        AcmsLanguage.ENGLISH -> hintEnglish
    }
}

data class ConsularServiceSpec(
    val id: ConsularServiceId,
    val titleDari: String,
    val titlePashto: String,
    val titleEnglish: String,
    val summaryDari: String,
    val summaryPashto: String,
    val summaryEnglish: String,
    val attendanceNoteDari: String,
    val attendanceNotePashto: String,
    val attendanceNoteEnglish: String,
    val officialUrl: String,
    val requirementsDari: List<String>,
    val requirementsPashto: List<String>,
    val requirementsEnglish: List<String>,
    val extraFields: List<ConsularFieldSpec>,
) {
    fun localizedTitle(language: AcmsLanguage): String = when (language) {
        AcmsLanguage.IRAN, AcmsLanguage.DARI -> titleDari
        AcmsLanguage.PASHTO -> titlePashto
        AcmsLanguage.ENGLISH -> titleEnglish
    }

    fun localizedSummary(language: AcmsLanguage): String = when (language) {
        AcmsLanguage.IRAN, AcmsLanguage.DARI -> summaryDari
        AcmsLanguage.PASHTO -> summaryPashto
        AcmsLanguage.ENGLISH -> summaryEnglish
    }

    fun localizedAttendanceNote(language: AcmsLanguage): String = when (language) {
        AcmsLanguage.IRAN, AcmsLanguage.DARI -> attendanceNoteDari
        AcmsLanguage.PASHTO -> attendanceNotePashto
        AcmsLanguage.ENGLISH -> attendanceNoteEnglish
    }

    fun localizedRequirements(language: AcmsLanguage): List<String> = when (language) {
        AcmsLanguage.IRAN, AcmsLanguage.DARI -> requirementsDari
        AcmsLanguage.PASHTO -> requirementsPashto
        AcmsLanguage.ENGLISH -> requirementsEnglish
    }
}

object ConsularServiceCatalog {
    const val OFFICIAL_MFA_URL = "https://mfa.gov.af"
    const val OFFICIAL_CONSULAR_PORTAL_URL = "https://mfa.gov.af/consular-services/"

    val commonApplicantFields: List<ConsularFieldSpec> = listOf(
        ConsularFieldSpec(
            key = "full_name",
            labelDari = "نام و تخلص متقاضی",
            labelPashto = "د غوښتونکي بشپړ نوم",
            labelEnglish = "Applicant Full Name",
            hintDari = "مطابق تذکره یا پاسپورت",
            hintPashto = "د تذکرې یا پاسپورټ مطابق",
            hintEnglish = "As shown on Tazkira or Passport",
        ),
        ConsularFieldSpec(
            key = "father_name",
            labelDari = "نام پدر",
            labelPashto = "د پلار نوم",
            labelEnglish = "Father's Name",
            hintDari = "نام کامل پدر",
            hintPashto = "د پلار بشپړ نوم",
            hintEnglish = "Father's full name",
        ),
        ConsularFieldSpec(
            key = "tazkira_number",
            labelDari = "شماره تذکره / مدرک شناسایی",
            labelPashto = "د تذکرې / پېژندپاڼې شمېره",
            labelEnglish = "Tazkira / ID Number",
            hintDari = "شماره تذکره کاغذی یا الکترونیکی",
            hintPashto = "د کاغذي یا برېښنايي تذکرې شمېره",
            hintEnglish = "Paper or e-Tazkira number",
        ),
        ConsularFieldSpec(
            key = "mobile_number",
            labelDari = "شماره موبایل (افغانستان / ایران)",
            labelPashto = "د موبایل شمېره (افغانستان / ایران)",
            labelEnglish = "Mobile Number (Afghanistan / Iran)",
            hintDari = "09123456789 یا 07XXXXXXXX",
            hintPashto = "09123456789 یا 07XXXXXXXX",
            hintEnglish = "09123456789 or 07XXXXXXXX",
            fieldType = ConsularFieldType.PHONE,
        ),
        ConsularFieldSpec(
            key = "mission_location",
            labelDari = "نمایندگی / سفارت مربوطه",
            labelPashto = "اړوند سفارت / قونسلګري",
            labelEnglish = "Embassy / Consulate Mission",
            hintDari = "مثلاً سفارت افغانستان در تهران",
            hintPashto = "لکه په تهران کې د افغانستان سفارت",
            hintEnglish = "e.g. Afghan Embassy in Tehran",
        ),
    )

    val services: List<ConsularServiceSpec> = listOf(
        ConsularServiceSpec(
            id = ConsularServiceId.PASSPORT,
            titleDari = "امور پاسپورت (صدور و تمدید)",
            titlePashto = "د پاسپورټ چارې (صدور او تمدید)",
            titleEnglish = "Passport Services (New & Extension)",
            summaryDari = "ثبت‌نام پاسپورت ماشین‌خوان جدید، تمدید اعتبار (استیکر) و پیگیری نتیجه صدور",
            summaryPashto = "د نوي ماشیني پاسپورټ نوم لیکنه، تمدید (سټېکر) او د پایلې تعقیب",
            summaryEnglish = "New machine-readable passport, validity sticker extension, and status check",
            attendanceNoteDari = "ثبت‌نام اولیه آنلاین؛ حضور متقاضی برای عکس بیومتریک، اثر انگشت و مصاحبه کوتاه کنسولی الزامی است (ویدئوی آموزشی و فرم در سایت رسمی سفارت).",
            attendanceNotePashto = "لومړنۍ نوم لیکنه آنلاین ده؛ د بایومټریک انځور او ګوتو نښې لپاره حضوري شتون اړین دی.",
            attendanceNoteEnglish = "Pre-registration is online; in-person attendance for biometric photo, fingerprints, and verification is required.",
            officialUrl = OFFICIAL_CONSULAR_PORTAL_URL,
            requirementsDari = listOf(
                "اصل و کاپی تذکره تاییدشده (کاغذی یا الکترونیکی)",
                "اصل پاسپورت قبلی (در صورت تمدید یا تعویض)",
                "مدرک اقامتی معتبر در کشور میزبان (مثلاً کارت آمایش یا اقامت معتبر در ایران)",
                "۲ تا ۴ قطعه عکس بیومتریک جدید با پس‌زمینه سفید",
                "تکمیل فورم درخواست پاسپورت و برگه نوبت اینترنتی سفارت",
                "پرداخت تعرفه رسمی کنسولی طبق جدول اعلام‌شده سفارت",
            ),
            requirementsPashto = listOf(
                "د تایید شوې تذکرې اصل او کاپي (کاغذي یا برېښنايي)",
                "د مخکیني پاسپورټ اصل (د تمدید یا بدلولو په صورت کې)",
                "د کوربه هېواد معتبر د استوګنې سند (لکه په ایران کې آمایش یا اقامت کارت)",
                "۲ تر ۴ پورې نوي بایومټریک انځورونه له سپین شالید سره",
                "د پاسپورټ غوښتنلیک فورم او د نوبت پاڼه",
                "د سفارت د رسمي تعرفې مطابق د فیس تادیه",
            ),
            requirementsEnglish = listOf(
                "Original and copy of verified Tazkira (paper or e-Tazkira)",
                "Original previous Afghan passport (for renewal or extension)",
                "Valid host-country residency card/permit (e.g., Amayesh or residence permit)",
                "2–4 recent biometric passport photos with white background",
                "Completed passport application form and online appointment slip",
                "Official consular fee payment receipt",
            ),
            extraFields = listOf(
                ConsularFieldSpec(
                    key = "passport_request_type",
                    labelDari = "نوع درخواست پاسپورت",
                    labelPashto = "د پاسپورټ غوښتنې ډول",
                    labelEnglish = "Passport Request Type",
                    hintDari = "صدور جدید / تمدید استیکر / مفقودی",
                    hintPashto = "نوی صدور / تمدید / ورک شوی",
                    hintEnglish = "New Issue / Sticker Extension / Lost",
                ),
                ConsularFieldSpec(
                    key = "previous_passport_no",
                    labelDari = "شماره پاسپورت قبلی (در صورت وجود)",
                    labelPashto = "د مخکیني پاسپورټ شمېره (که وي)",
                    labelEnglish = "Previous Passport Number (if any)",
                    hintDari = "مثلاً P01234567",
                    hintPashto = "لکه P01234567",
                    hintEnglish = "e.g. P01234567",
                    required = false,
                ),
            ),
        ),
        ConsularServiceSpec(
            id = ConsularServiceId.TAZKIRA,
            titleDari = "امور تذکره (تثبیت هویت و تذکره غیابی)",
            titlePashto = "د تذکرې چارې (د هویت تثبیت او غیابي تذکره)",
            titleEnglish = "Tazkira Services (Verification & Absentee ID)",
            summaryDari = "تایید صحت تذکره‌های کاغذی، فورم تثبیت هویت و درخواست تذکره غیابی برای مقیمان خارج",
            summaryPashto = "د کاغذي تذکرو تایید، د هویت تثبیت او د بهر مېشتو لپاره غیابي تذکره",
            summaryEnglish = "Paper Tazkira verification, identity confirmation, and absentee Tazkira for abroad citizens",
            attendanceNoteDari = "حضور متقاضی در بخش کنسولی و معرفی یک خویشاوند نزدیک (پدر، برادر یا کاکا) در کابل برای پیگیری در اداره احصائیه و معلومات ضروری است.",
            attendanceNotePashto = "په قونسلګرۍ کې حضوري شتون او په کابل کې د نږدې خپلوان (پلار، ورور یا تره) معرفي کول اړین دي.",
            attendanceNoteEnglish = "In-person visit at the consulate plus a close relative in Afghanistan (father/brother/uncle) to follow up with NSIA.",
            officialUrl = OFFICIAL_CONSULAR_PORTAL_URL,
            requirementsDari = listOf(
                "تکمیل فورم رسمی تثبیت هویت یا تذکره غیابی",
                "کاپی تذکره پدر، برادر یا یکی از اقارب نزدیک ذکور",
                "مدرک اقامتی یا پاسپورت کشور میزبان",
                "۴ قطعه عکس معیاری جدید",
                "مشخصات کامل وکیل یا پیگیری‌کننده در افغانستان (نام، شماره تماس و تذکره)",
            ),
            requirementsPashto = listOf(
                "د هویت تثبیت یا غیابي تذکرې رسمي فورم ډکول",
                "د پلار، ورور یا نږدې خپلوان د تذکرې کاپي",
                "د استوګنې سند یا معتبر پاسپورټ",
                "۴ قطعه نوي معیاري انځورونه",
                "په افغانستان کې د تعقیب کوونکي خپلوان بشپړ معلومات",
            ),
            requirementsEnglish = listOf(
                "Completed identity verification or absentee Tazkira form",
                "Copy of father's, brother's, or close paternal relative's Tazkira",
                "Valid residency card or travel document",
                "4 recent standard ID photographs",
                "Full details of designated relative following up in Kabul (NSIA)",
            ),
            extraFields = listOf(
                ConsularFieldSpec(
                    key = "tazkira_service_type",
                    labelDari = "نوع خدمت تذکره",
                    labelPashto = "د تذکرې خدمت ډول",
                    labelEnglish = "Tazkira Service Type",
                    hintDari = "تایید تذکره / تثبیت هویت / تذکره غیابی",
                    hintPashto = "تذکرې تایید / هویت تثبیت / غیابي تذکره",
                    hintEnglish = "Verification / ID Confirmation / Absentee Tazkira",
                ),
                ConsularFieldSpec(
                    key = "kabul_representative",
                    labelDari = "نام و شماره تذکره خویشاوند پیگیری‌کننده در افغانستان",
                    labelPashto = "په افغانستان کې د تعقیب کوونکي خپلوان نوم او تذکره",
                    labelEnglish = "Relative in Afghanistan (Name & Tazkira)",
                    hintDari = "برای پیگیری اداری در اداره احصائیه",
                    hintPashto = "د احصائیې په اداره کې د تعقیب لپاره",
                    hintEnglish = "Required for NSIA follow-up",
                    required = false,
                ),
            ),
        ),
        ConsularServiceSpec(
            id = ConsularServiceId.POWER_OF_ATTORNEY,
            titleDari = "وکالت‌نامه (ملکی، حقوقی، ازدواج و طلاق)",
            titlePashto = "وکالت‌نامه (ملکي، حقوقي، واده او طلاق)",
            titleEnglish = "Power of Attorney (Wakalatnama)",
            summaryDari = "تنظیم وکالت‌نامه‌های رسمی جهت انجام امور ملکی، بانکی، محاکم و احوال شخصیه در افغانستان",
            summaryPashto = "په افغانستان کې د ملکي، بانکي، محاکمو او شخصي چارو لپاره رسمي وکالت‌نامه",
            summaryEnglish = "Official legal representation documents for property, court, banking, and family matters",
            attendanceNoteDari = "حضور شخص موکل به همراه دو نفر شاهد واجد شرایط (دارای تذکره یا پاسپورت معتبر افغانستان) در سفارت کاملاً الزامی است؛ درخواست پستی پذیرفته نمی‌شود.",
            attendanceNotePashto = "د موکل حضوري شتون له دوو شاهدانو (چې معتبره افغاني تذکره یا پاسپورټ ولري) سره اړین دی.",
            attendanceNoteEnglish = "Strictly in person at the embassy with two adult Afghan witnesses holding valid Tazkira or passports.",
            officialUrl = OFFICIAL_CONSULAR_PORTAL_URL,
            requirementsDari = listOf(
                "حضور شخص موکل با اصل تذکره یا پاسپورت معتبر افغانستان",
                "حضور دو نفر شاهد دارای تذکره یا پاسپورت معتبر",
                "کاپی تذکره، عکس و مشخصات کامل وکیل در افغانستان",
                "متن واضح موضوع وکالت (فروش ملک، پیگیری محکمه، نکاح/طلاق، امور بانکی)",
                "اسناد پشتیبان (قباله ملک در وکالت ملکی یا مدارک مربوطه)",
                "تایید نهایی وکالت‌نامه پس از صدور در ریاست امور قونسلی وزارت خارجه در کابل",
            ),
            requirementsPashto = listOf(
                "د موکل حضوري شتون له اصلي تذکرې یا پاسپورټ سره",
                "د دوو شاهدانو شتون له معتبرې تذکرې یا پاسپورټ سره",
                "په افغانستان کې د وکیل د تذکرې کاپي، انځور او پوره پته",
                "د وکالت د موضوع روښانه متن (ملکیت، محکمه، نکاح یا بانک)",
                "اړوند اسناد (لکه د ملکیت قباله)",
                "د صادرېدو وروسته په کابل کې د بهرنیو چارو وزارت لخوا وروستی تصدیق",
            ),
            requirementsEnglish = listOf(
                "In-person appearance of principal with original Tazkira or valid passport",
                "Two adult witnesses in person with valid Afghan Tazkira or passport",
                "Copy of attorney's (Wakil) Tazkira, photo, and full address in Afghanistan",
                "Clear scope of authority (property, court case, banking, marriage/divorce)",
                "Supporting ownership or legal case documents",
                "Subsequent certification at MFA Consular Department in Kabul",
            ),
            extraFields = listOf(
                ConsularFieldSpec(
                    key = "poa_subject",
                    labelDari = "موضوع وکالت‌نامه",
                    labelPashto = "د وکالت‌نامې موضوع",
                    labelEnglish = "Power of Attorney Subject",
                    hintDari = "ملکی / حقوقی / بانکی / نکاح و طلاق",
                    hintPashto = "ملکي / حقوقي / بانکي / نکاح",
                    hintEnglish = "Property / Legal / Banking / Family",
                ),
                ConsularFieldSpec(
                    key = "wakil_full_name",
                    labelDari = "نام و تخلص وکیل در افغانستان",
                    labelPashto = "په افغانستان کې د وکیل بشپړ نوم",
                    labelEnglish = "Attorney (Wakil) Full Name",
                    hintDari = "نام کامل و شماره تذکره وکیل",
                    hintPashto = "د وکیل بشپړ نوم او تذکره",
                    hintEnglish = "Full name & Tazkira of representative",
                ),
                ConsularFieldSpec(
                    key = "witnesses_info",
                    labelDari = "مشخصات دو نفر شاهد",
                    labelPashto = "د دوو شاهدانو معلومات",
                    labelEnglish = "Two Witnesses Details",
                    hintDari = "نام و شماره تذکره شاهد اول و دوم",
                    hintPashto = "د لومړي او دویم شاهد نوم او تذکره",
                    hintEnglish = "Names & Tazkira numbers of 2 witnesses",
                ),
            ),
        ),
        ConsularServiceSpec(
            id = ConsularServiceId.DOCUMENT_LEGALIZATION,
            titleDari = "تایید و تصدیق اسناد رسمی",
            titlePashto = "د رسمي اسنادو تایید او تصدیق",
            titleEnglish = "Document Legalization & Attestation",
            summaryDari = "تصدیق مدارک تحصیلی، اسناد تجاری، نکاح‌خط، اسناد سجلی و ترجمه‌های رسمی",
            summaryPashto = "د تحصیلي، سوداګریزو، نکاح خط او نورو رسمي اسنادو تصدیق",
            summaryEnglish = "Attestation of academic diplomas, civil certificates, commercial contracts, and translations",
            attendanceNoteDari = "اسناد باید قبلاً توسط وزارت خارجه کشور صادرکننده یا ریاست قونسلی وزارت امور خارجه در کابل مهر و تایید شده باشند.",
            attendanceNotePashto = "اسناد باید مخکې د اړوند هېواد یا د کابل د بهرنیو چارو وزارت لخوا مهر شوي وي.",
            attendanceNoteEnglish = "Documents must bear prior authentication from the issuing country's MFA or MFA Kabul Consular Affairs.",
            officialUrl = OFFICIAL_CONSULAR_PORTAL_URL,
            requirementsDari = listOf(
                "اصل سند رسمی و کاپی واضح آن",
                "تاییدیه قبلی وزارت امور خارجه کشور میزبان یا وزارت خارجه افغانستان",
                "اصل مدرک شناسایی متقاضی (تذکره یا پاسپورت)",
                "ترجمه رسمی به زبان مورد نظر (در صورت نیاز)",
                "تکمیل فورم تصدیق اسناد و رسید تعرفه کنسولی",
            ),
            requirementsPashto = listOf(
                "د رسمي سند اصل او روښانه کاپي",
                "د کوربه هېواد یا د افغانستان د بهرنیو چارو وزارت مخکینی تصدیق",
                "د غوښتونکي اصلي پېژندپاڼه (تذکره یا پاسپورټ)",
                "رسمي ژباړه (که اړتیا وي)",
                "د اسنادو تصدیق فورم او د فیس رسید",
            ),
            requirementsEnglish = listOf(
                "Original document and clear photocopy",
                "Prior authentication stamp from host MFA or MFA Kabul",
                "Applicant's original Tazkira or passport",
                "Certified translation (if applicable)",
                "Completed legalization form and consular fee receipt",
            ),
            extraFields = listOf(
                ConsularFieldSpec(
                    key = "document_category",
                    labelDari = "نوع سند جهت تصدیق",
                    labelPashto = "د تصدیق وړ سند ډول",
                    labelEnglish = "Document Type",
                    hintDari = "تحصیلی / نکاح‌خط / تجاری / ترجمه رسمی",
                    hintPashto = "تحصیلي / نکاح خط / سوداګریز / ژباړه",
                    hintEnglish = "Academic / Marriage / Commercial / Translation",
                ),
                ConsularFieldSpec(
                    key = "document_serial",
                    labelDari = "شماره ثبت یا سریال سند",
                    labelPashto = "د سند د ثبت یا سریال شمېره",
                    labelEnglish = "Document Serial / Registration No.",
                    hintDari = "شماره مندرج در بالای سند",
                    hintPashto = "په سند کې لیکل شوې شمېره",
                    hintEnglish = "Serial number printed on document",
                ),
            ),
        ),
        ConsularServiceSpec(
            id = ConsularServiceId.CIVIL_REGISTRATION,
            titleDari = "ثبت ولادت، نکاح‌خط و احوال شخصیه",
            titlePashto = "د زېږون، نکاح خط او شخصي احوالو ثبت",
            titleEnglish = "Birth, Marriage & Civil Certificates",
            summaryDari = "صدور گواهی ولادت نوزادان، ثبت ازدواج (نکاح‌خط کنسولی) و گواهی تجرد یا فوت",
            summaryPashto = "د نوي زېږېدلي ماشوم تصدیق، د نکاح ثبت او د تجرد یا مړینې تصدیق",
            summaryEnglish = "Issuance of birth certificates, marriage registration, and single-status or death certificates",
            attendanceNoteDari = "برای ثبت ازدواج و ولادت، حضور والدین یا زوجین همراه با اسناد شفاخانه و شهود در بخش قونسلی الزامی است.",
            attendanceNotePashto = "د واده او زېږون د ثبت لپاره د والدینو یا زوجینو حضوري شتون او د روغتون اسناد اړین دي.",
            attendanceNoteEnglish = "Requires in-person attendance of parents or spouses with hospital records and witnesses.",
            officialUrl = OFFICIAL_CONSULAR_PORTAL_URL,
            requirementsDari = listOf(
                "اصل تذکره و پاسپورت پدر و مادر (یا زوج و زوجه)",
                "گواهی ولادت شفاخانه یا ثبت احوال کشور میزبان (برای صدور گواهی ولادت)",
                "نکاح‌نامه شرعی و حضور دو شاهد (برای نکاح‌خط کنسولی)",
                "مدارک اقامتی معتبر در کشور محل سکونت",
                "تکمیل فورم احوال شخصیه و ۲ قطعه عکس",
            ),
            requirementsPashto = listOf(
                "د مور او پلار (یا مېړه او مېرمنې) اصلي تذکره او پاسپورټ",
                "د روغتون د زېږون تصدیق (د ماشوم د تصدیق لپاره)",
                "شرعي نکاح نامه او دوه شاهدان (د نکاح خط لپاره)",
                "د اوسېدو معتبر سندونه",
                "د شخصي احوالو فورم او ۲ قطعه انځورونه",
            ),
            requirementsEnglish = listOf(
                "Original Tazkiras and passports of both parents or spouses",
                "Hospital birth record / local birth extract (for birth certificate)",
                "Religious marriage contract and two witnesses (for marriage registration)",
                "Valid host-country residency permit",
                "Completed civil registration form and 2 photos",
            ),
            extraFields = listOf(
                ConsularFieldSpec(
                    key = "civil_event_type",
                    labelDari = "نوع گواهی احوال شخصیه",
                    labelPashto = "د شخصي احوالو سند ډول",
                    labelEnglish = "Certificate Type",
                    hintDari = "گواهی ولادت / نکاح‌خط / گواهی تجرد / گواهی فوت",
                    hintPashto = "د زېږون تصدیق / نکاح خط / تجرد / مړینه",
                    hintEnglish = "Birth / Marriage / Single Status / Death",
                ),
                ConsularFieldSpec(
                    key = "event_date_place",
                    labelDari = "تاریخ و محل واقعه",
                    labelPashto = "د پېښې نېټه او ځای",
                    labelEnglish = "Event Date & Place",
                    hintDari = "مثلاً ۱۴۰۵/۰۴/۱۲ - تهران",
                    hintPashto = "لکه ۱۴۰۵/۰۴/۱۲ - تهران",
                    hintEnglish = "e.g. 2026-07-03, Tehran",
                    fieldType = ConsularFieldType.DATE,
                ),
            ),
        ),
        ConsularServiceSpec(
            id = ConsularServiceId.LAISSEZ_PASSER,
            titleDari = "برگه عبور اضطراری (لسه پاسه)",
            titlePashto = "د بېړني سفر سند (لیسه پاسه)",
            titleEnglish = "Emergency Travel Document (Laissez-Passer)",
            summaryDari = "صدور سند موقت بازگشت به افغانستان برای شهروندانی که پاسپورت معتبر ندارند یا مفقود شده است",
            summaryPashto = "هغو وګړو ته افغانستان ته د ستنېدو لنډمهاله سند چې پاسپورټ نلري یا ورک شوی وي",
            summaryEnglish = "Temporary one-way travel letter for Afghan citizens returning to Afghanistan without a passport",
            attendanceNoteDari = "حضور متقاضی جهت مصاحبه تثبیت هویت و دریافت اثر انگشت در بخش قونسلی سفارت ضروری است.",
            attendanceNotePashto = "د هویت تصدیق مرکې او ګوتو نښې لپاره د غوښتونکي حضوري شتون اړین دی.",
            attendanceNoteEnglish = "In-person attendance at the embassy for identity interview and biometrics is required.",
            officialUrl = OFFICIAL_CONSULAR_PORTAL_URL,
            requirementsDari = listOf(
                "اصل یا کاپی تذکره (یا اسناد تثبیت هویت تابعیت افغانستان)",
                "گزارش پولیس محلی (در صورت مفقودی یا سرقت پاسپورت)",
                "۴ قطعه عکس جدید با پس‌زمینه سفید",
                "بلیط یا برنامه سفر بازگشت به افغانستان",
                "تکمیل فورم درخواست برگه عبور (لسه پاسه)",
            ),
            requirementsPashto = listOf(
                "د تذکرې اصل یا کاپي (یا د افغاني تابعیت تثبیت اسناد)",
                "د سیمه‌ییزو پولیسو راپور (که پاسپورټ ورک یا غلا شوی وي)",
                "۴ قطعه نوي انځورونه له سپین شالید سره",
                "افغانستان ته د سفر ټکټ یا پلان",
                "د لېسه پاسه غوښتنلیک فورم ډکول",
            ),
            requirementsEnglish = listOf(
                "Original or copy of Tazkira (or Afghan citizenship confirmation records)",
                "Local police report (if passport was lost or stolen)",
                "4 recent passport photographs with white background",
                "Confirmed travel itinerary / ticket to Afghanistan",
                "Completed Laissez-Passer application form",
            ),
            extraFields = listOf(
                ConsularFieldSpec(
                    key = "travel_reason",
                    labelDari = "علت درخواست برگه عبور",
                    labelPashto = "د بېړني سفر سند دلیل",
                    labelEnglish = "Reason for Travel Document",
                    hintDari = "مفقودی پاسپورت / انقضای پاسپورت / بازگشت اضطراری",
                    hintPashto = "د پاسپورټ ورکېدل / پای ته رسېدل / بېړنی ستنېدل",
                    hintEnglish = "Lost passport / Expired passport / Urgent return",
                ),
                ConsularFieldSpec(
                    key = "planned_departure_date",
                    labelDari = "تاریخ احتمالی سفر",
                    labelPashto = "د سفر اټکلي نېټه",
                    labelEnglish = "Planned Departure Date",
                    hintDari = "مثلاً ۱۴۰۵/۰۹/۲۵",
                    hintPashto = "لکه ۱۴۰۵/۰۹/۲۵",
                    hintEnglish = "e.g. 2026-12-16",
                    fieldType = ConsularFieldType.DATE,
                ),
            ),
        ),
        ConsularServiceSpec(
            id = ConsularServiceId.VISA,
            titleDari = "امور ویزا (ورود به افغانستان)",
            titlePashto = "د ویزې چارې (افغانستان ته ننوتل)",
            titleEnglish = "Afghanistan Entry Visa Services",
            summaryDari = "ثبت درخواست ویزای سیاحتی، تجاری، کاری یا رسمی برای اتباع خارجی متقاضی سفر به افغانستان",
            summaryPashto = "افغانستان ته د بهرنیو وګړو لپاره د سیاحتي، سوداګریزې، کاري او رسمي ویزې غوښتنه",
            summaryEnglish = "Tourist, business, work, and official entry visa applications for foreign nationals",
            attendanceNoteDari = "پس از بررسی اولیه مدارک، ممکن است مصاحبه کوتاه کنسولی یا ارائه معرفی‌نامه نهاد میزبان در کابل درخواست شود.",
            attendanceNotePashto = "د اسنادو له لومړنۍ ارزونې وروسته، د قونسلي مرکې یا په کابل کې د بلنلیک اړتیا شته.",
            attendanceNoteEnglish = "After initial review, a brief consular interview or host invitation letter in Afghanistan may be required.",
            officialUrl = OFFICIAL_CONSULAR_PORTAL_URL,
            requirementsDari = listOf(
                "پاسپورت معتبر با حداقل ۶ ماه اعتبار باقی‌مانده",
                "تکمیل دقیق فورم درخواست ویزای امارت اسلامی افغانستان",
                "۲ قطعه عکس جدید با پس‌زمینه سفید",
                "دعوت‌نامه معتبر یا نامه معرفی شرکت/نهاد همکار در افغانستان (برای ویزای کاری یا تجاری)",
                "رسید پرداخت تعرفه ویزا مطابق نوع ویزا",
            ),
            requirementsPashto = listOf(
                "معتبر پاسپورټ چې لږ تر لږه ۶ میاشتې اعتبار ولري",
                "د افغانستان اسلامي امارت د ویزې غوښتنلیک فورم",
                "۲ قطعه نوي انځورونه له سپین شالید سره",
                "په افغانستان کې د کوربه ادارې یا شرکت بلنلیک (د کاري/سوداګریزې ویزې لپاره)",
                "د ویزې د فیس رسید",
            ),
            requirementsEnglish = listOf(
                "Valid foreign passport with at least 6 months remaining validity",
                "Completed official Afghanistan visa application form",
                "2 recent white-background passport photos",
                "Official invitation / sponsor letter from Afghanistan (for work/business visas)",
                "Applicable visa fee payment receipt",
            ),
            extraFields = listOf(
                ConsularFieldSpec(
                    key = "visa_category",
                    labelDari = "نوع ویزا و تابعیت",
                    labelPashto = "د ویزې ډول او تابعیت",
                    labelEnglish = "Visa Type & Nationality",
                    hintDari = "مثلاً تجاری - تابعیت ایران",
                    hintPashto = "لکه سوداګریزه - د ایران تابعیت",
                    hintEnglish = "e.g. Business - Iranian National",
                ),
                ConsularFieldSpec(
                    key = "foreign_passport_no",
                    labelDari = "شماره پاسپورت و تاریخ ورود",
                    labelPashto = "د پاسپورټ شمېره او د ننوتلو نېټه",
                    labelEnglish = "Passport Number & Entry Date",
                    hintDari = "شماره پاسپورت و مدت اقامت",
                    hintPashto = "د پاسپورټ شمېره او د پاتې کېدو موده",
                    hintEnglish = "Passport No. and intended stay",
                ),
            ),
        ),
    )

    fun byId(id: ConsularServiceId): ConsularServiceSpec =
        services.firstOrNull { it.id == id } ?: services.first()
}
