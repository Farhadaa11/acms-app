package com.example.localization

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf

val LocalFormLanguage = compositionLocalOf { AcmsLanguage.DARI }

object RequestLocale {
    @Volatile var current = AcmsLanguage.DARI
}

enum class FormText(private val en: String, private val dari: String, private val ps: String, private val iran: String = dari) {
    validUntil("Valid until", "معتبر تا", "تر دې نېټې معتبر"),
    payment("Payment", "پرداخت", "تادیه"),
    receipt("Receipt", "رسید", "رسید"),
    refresh("Refresh", "تازه‌سازی", "تازه کول"),
    blocked("Blocked", "مسدود", "بند شوي"),
    x("Horizontal offset", "فاصله افقی", "افقي واټن"),
    y("Vertical offset", "فاصله عمودی", "عمودي واټن"),
    w("Width", "عرض", "سور"),
    h("Height", "ارتفاع", "لوړوالی"),
    session("Session ID", "شناسه نشست", "د ناستې پېژند"),
    expires("Expires", "انقضا", "پای"),
    face("Face check ID", "شناسه بررسی چهره", "د مخ کتنې پېژند"),
    voice("Voice check ID", "شناسه بررسی صدا", "د غږ کتنې پېژند"),
    request("Request ID (required for requests)", "شناسه درخواست (برای درخواست‌ها الزامی است)", "د غوښتنې پېژند (د غوښتنو لپاره اړین دی)"),
    biometric("Biometric ID", "شناسه بایومتریک", "بایومټریک پېژند", "شناسه زیست‌سنجی"),
    phrase("Phrase", "عبارت", "عبارت"),
    status("Status", "وضعیت", "حالت"),
    rate("Rate", "نرخ", "نرخ"),
    fee("Fee", "کارمزد", "فیس"),
    receive("Receive", "مبلغ دریافتی", "ترلاسه کېدونکې پیسې"),
    remaining("Remaining", "باقی‌مانده", "پاتې"),
    relationship("Relationship", "نسبت", "خپلوي"),
    identifier("ID", "شناسه", "پېژند"),
    webPortal("Web Portal (Test WebView)", "پورتال وب آزمایشی", "ازمایښتي وېب پورټال", "درگاه وب آزمایشی"),
    amount("Amount must be greater than zero", "مبلغ باید بیشتر از صفر باشد", "مبلغ باید له صفر څخه زیات وي"),
    confirm("Please confirm to continue", "برای ادامه تأیید کنید", "د دوام لپاره تایید وکړئ"),
    serviceConsent("Select a service and confirm your consent", "خدمت را انتخاب و رضایت خود را تأیید کنید", "خدمت وټاکئ او خپل رضایت تایید کړئ"),
    consent("Your consent is required", "رضایت شما الزامی است", "ستاسو رضایت اړین دی"),
    signatureConfirm("Confirm your signature", "امضای خود را تأیید کنید", "خپل لاسلیک تایید کړئ"),
    image("Select a JPEG or PNG of at most 5 MB", "عکس JPEG یا PNG حداکثر ۵ مگابایت انتخاب کنید", "د JPEG یا PNG انځور تر ۵ مېګابایټ پورې وټاکئ"),
    crop("Invalid crop bounds", "محدوده برش نامعتبر است", "د پرېکولو حدود ناسم دي"),
    file("Invalid file type or size over 5 MiB", "نوع فایل نامعتبر یا حجم آن بیشتر از ۵ مگابایت است", "د فایل ډول ناسم دی یا اندازه یې له ۵ مېګابایټ څخه زیاته ده"),
    date("Enter a valid payment date with time zone (ISO 8601)", "تاریخ پرداخت را همراه منطقه زمانی به فرمت ISO 8601 وارد کنید", "د تادیې نېټه له وخت زون سره په ISO 8601 بڼه ولیکئ"),
    receiptRef("Invalid receipt reference", "شماره رسید نامعتبر است", "د رسید شمېره ناسمه ده"),
    service("Invalid service or request identifier", "شناسه خدمت یا درخواست نامعتبر است", "د خدمت یا غوښتنې پېژند ناسم دی"),
    signature("Invalid signature", "امضا نامعتبر است", "لاسلیک ناسم دی"),
    days("Choose between 1 and 31 days", "بین ۱ تا ۳۱ روز انتخاب کنید", "له ۱ څخه تر ۳۱ ورځو وټاکئ"),
    transfer("Invalid transfer details", "مشخصات حواله نامعتبر است", "د حوالې معلومات ناسم دي"),
    descriptor("Consent and valid face data are required", "رضایت و اطلاعات معتبر چهره لازم است", "رضایت او د مخ سم معلومات اړین دي"),
    audio("Choose a valid recording of at most 2 MB", "صدای معتبر حداکثر ۲ مگابایت انتخاب کنید", "تر ۲ مېګابایټ پورې سم غږ وټاکئ"),
    table("Table exceeds row or character limit", "تعداد ردیف‌ها یا نویسه‌ها بیش از حد مجاز است", "د قطارونو یا تورو شمېر له حده زیات دی"),
    bank("Bank name is required", "نام بانک الزامی است", "د بانک نوم اړین دی"),
    copies("Enter 0 to 100 copies", "تعداد نسخه‌ها باید بین ۰ تا ۱۰۰ باشد", "د نسخو شمېر له ۰ تر ۱۰۰ پورې ولیکئ"),
    requestRequired("Request ID is required", "شناسه درخواست الزامی است", "د غوښتنې پېژند اړین دی"),
    SUBMITTED("Submitted", "ثبت‌شده", "ثبت شوی"),
    DOCUMENTS_RECEIVED("Documents received", "مدارک دریافت شد", "اسناد ترلاسه شول"),
    UNDER_REVIEW("Under review", "در حال بررسی", "تر کتنې لاندې"),
    NEEDS_CORRECTION("Needs correction", "نیاز به اصلاح", "سمون ته اړتیا لري"),
    DOCUMENTS_COMPLETED("Documents complete", "مدارک کامل", "اسناد بشپړ دي"),
    EXPERT_APPROVED("Expert approved", "تأیید کارشناس", "د کارپوه تایید"),
    MANAGER_APPROVED("Manager approved", "تأیید مدیر", "د مدیر تایید"),
    IN_PROGRESS("In progress", "در حال انجام", "د کار په حال کې"),
    ARCHIVED("Archived", "بایگانی‌شده", "آرشیف شوی"),
    ISSUED("Issued", "صادر شده", "صادر شوی"),
    READY_FOR_PICKUP("Ready for collection", "آماده تحویل", "سپارلو ته چمتو"),
    COMPLETED("Completed", "تکمیل‌شده", "بشپړ شوی"),
    REJECTED("Rejected", "رد شده", "رد شوی"),
    UNPAID("Unpaid", "پرداخت‌نشده", "نه دی ورکړل شوی"),
    PENDING_APPROVAL("Awaiting approval", "در انتظار تأیید", "د تایید په تمه"),
    PAID("Paid", "پرداخت‌شده", "ورکړل شوی"),
    APPROVED("Approved", "تأیید شده", "تایید شوی"),
    PENDING("Pending", "در انتظار", "په تمه"),
    CANCELLED("Cancelled", "لغو شده", "لغوه شوی"),
    EXPIRED("Expired", "منقضی", "وخت تېر"),
    DRAFT("Draft", "پیش‌نویس", "مسوده"),
    FAILED("Failed", "ناموفق", "ناکام"),
    SUCCESS("Successful", "موفق", "بریالی"),
    CONFIRMED("Confirmed", "تأیید شده", "تایید شوی"),
    BOOKED("Booked", "رزرو شده", "ساتل شوی"),
    VERIFIED("Verified", "تأیید شده", "تایید شوی"),
    UPLOADED("Uploaded", "بارگذاری شده", "پورته شوی"),
    MISSING("Missing", "موجود نیست", "نشته"),
    OPEN("Open", "باز", "خلاص"),
    CLOSED("Closed", "بسته", "تړلی");

    fun inLanguage(language: AcmsLanguage): String = when (language) {
        AcmsLanguage.DARI -> dari
        AcmsLanguage.IRAN -> iran
        AcmsLanguage.PASHTO -> ps
        AcmsLanguage.ENGLISH -> en
    }

    @Composable fun text() = inLanguage(LocalFormLanguage.current)
}

@Composable
fun statusText(code: String?): String =
    FormText.entries.firstOrNull { it.name == code }?.text() ?: code.orEmpty()
