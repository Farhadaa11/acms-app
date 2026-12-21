<div align="center">

# اپلیکیشن شهروندی ACMS | ACMS Citizen

**سامانه جامع خدمات قونسلی شهروندان — امارت اسلامی افغانستان**  
**Afghan Consular Management System (ACMS) Mobile Portal — Islamic Emirate of Afghanistan**

[![Download APK](https://img.shields.io/badge/Download-ACMS--Citizen.apk-1B5E20?style=for-the-badge&logo=android&logoColor=white)](https://github.com/Farhadaa11/acms-app/raw/HEAD/assets/ACMS-Citizen.apk)
[![View Assets](https://img.shields.io/badge/APK%20Folder-assets%2F-0D47A1?style=for-the-badge&logo=github&logoColor=white)](./assets/ACMS-Citizen.apk)
[![Android CI](https://github.com/Farhadaa11/acms-app/actions/workflows/build-apk.yml/badge.svg)](https://github.com/Farhadaa11/acms-app/actions/workflows/build-apk.yml)

**طراحی و توسعه / Developed by:** **مهندس فرهاد علیزهی (Eng. Farhad Alizahi)**

</div>

---

## 📥 دانلود مستقیم اپلیکیشن (Download APK)

فایل نصبی به‌روزشده اپلیکیشن به‌صورت مستقیم در پوشه `assets/` قرار دارد و با کلیک روی لینک زیر بلافاصله از گیت‌هاب دانلود می‌شود:

- **دانلود مستقیم فایل APK (Direct Download):**  
  👉 [ACMS-Citizen.apk](https://github.com/Farhadaa11/acms-app/raw/HEAD/assets/ACMS-Citizen.apk)
- **مشاهده فایل در مخزن:**  
  👉 [assets/ACMS-Citizen.apk](./assets/ACMS-Citizen.apk)
- **بیلدهای خودکار گیت‌هاب (GitHub Actions CI & Releases):**  
  👉 [Android CI & Gated Release](https://github.com/Farhadaa11/acms-app/actions/workflows/build-apk.yml)

**اطلاعات فایل فعلی (`assets/ACMS-Citizen.apk`):**
- **شناسه برنامه (`applicationId`):** `com.aistudio.applet.kyluqn`
- **حداقل اندروید:** Android 7.0 (API 24) — **هدف:** Android 16 (API 36)
- **SHA-256:** `8c7434a398c1b4201860159ec76a6410bee7f3e462cea82d671dc9fed74cac22`

> **نحوه نصب روی اندروید:** پس از دانلود `ACMS-Citizen.apk`، فایل را باز کرده و در صورت درخواست سیستم، گزینه **Install from Unknown Sources** (نصب از منابع ناشناس) را تأیید کنید.

---

## 📱 معرفی برنامه (Overview)

اپلیکیشن **ACMS Citizen** یک برنامه بومی اندروید مبتنی بر **Kotlin**، **Jetpack Compose** و **Material Design 3** است که برای اتصال امن شهروندان به سامانه متمرکز قونسلی ACMS (`/api`) طراحی شده است.

### ✨ ویژگی‌ها و ماژول‌های پیاده‌سازی‌شده (Features)

- **پشتیبانی سه‌زبانه و راست‌به‌چپ/چپ‌به‌راست (Multilingual RTL/LTR):**
  - **دری (`fa-AF`)** با چیدمان RTL
  - **پښتو (`ps-AF`)** با چیدمان RTL
  - **English (`en`)** با چیدمان LTR
- **ورود، امنیت نشست و دستگاه‌ها (`auth/`, `ui/login/`):**
  - ورود موبایلی با اعتبارسنجی MFA/OTP، تمدید خودکار توکن (Single-Flight Refresh)، بررسی وضعیت سرور (`/mobile/health`)، بازیابی سه‌مرحله‌ای رمز عبور، تأیید شماره موبایل و مدیریت/لغو نشست دستگاه‌های فعال.
- **ثبت‌نام نیتیو شهروند**
  - اطلاعات هویتی و تاریخ شمسی، حساب، مدارک، دوربین جلو و تأیید ایمیل در Jetpack Compose اجرا می‌شوند. راهنمای صوتی فارسی، پشتو و انگلیسی همراه اپ است.
  - CameraX فریم‌های دوربین را به مدل‌های ONNX محلی می‌دهد. سرور ترتیب حرکت سر را تعیین و نتیجه را ارزیابی می‌کند. ارسال واقعی کد ایمیل به سرویس ایمیل فعال نیاز دارد.
- **حساب کاربری، مدارک هویتی، روبیکا و خانواده (`account/`, `ui/account/`):**
  - ویرایش پروفایل با کنترل نسخه (`409` / `428`)، تغییر رمز عبور، آپلود و پیش‌نمایش امن مدارک (`<= 5 MiB` JPEG/PNG/PDF)، اتصال دستی پیام‌رسان روبیکا، نوع خانوار (`SOLO`/`FAMILY`) و مدیریت اعضا/مدارک خانواده.
- **خدمات قونسلی، پرونده‌ها، پاسپورت و ابزارهای عمومی (`cases/`, `ui/cases/`):**
  - کاتالوگ خدمات و رندر پویای `formSchema` (همراه با `requiredWhen`)، ثبت پرونده با `Idempotency-Key`، پیگیری پیشرفت و چک‌لیست مدارک پرونده، جریان اختصاصی پیش‌نویس/ارسال پاسپورت، تعرفه‌ها، نرخ ارز، رهگیری عمومی، استعلام سند امضاشده و ثبت شکایت.
- **فرم رسمی، بوم امضای دیجیتال، PDF، فاکتور و پرداخت (`billing/`, `ui/billing/`):**
  - تأیید عکس فرم رسمی (با برش اختیاری ۴:۵)، ویرایشگر جدول‌ها، بوم امضای `400×160` (`SignatureCanvas`) و کنترل وضعیت `STALE`، تولید و دانلود PDF رسمی، صدور/بازخوانی فاکتور (`IRT`/`IRR`)، پرداخت دستی با ارسال رسید بانکی و انتقال امن HTTPS به درگاه پرداخت.
- **نوبت‌گیری، صندوق پیام، حواله و چالش‌های بیومتریک (`portal/`, `ui/portal/`):**
  - اطلاعیه‌ها و خلاصه داشبورد، رزرو/جابه‌جایی/لغو نوبت قونسلی (حداکثر ۳ نوبت فعال، قانون ۴ ساعت و برگه نوبت)، صندوق پیام با ترتیب سرور، ماشین‌حساب و ثبت حواله، و جداسازی کامل جریان `/requests/verification/*` از `/v1/biometric/challenges/*`.
- **امنیت و حریم خصوصی (`core/`, `AndroidManifest.xml`):**
  - ذخیره‌سازی سخت‌افزاری توکن‌ها با **Android Keystore (`AES-256-GCM`)**، مسدودسازی ترافیک غیرامن (`usesCleartextTraffic="false"` و `allowBackup="false"`)، ارسال توکن `Bearer` محدود به مبدا و استفاده از `PickVisualMedia` / SAF بدون مجوزهای گسترده حافظه.

---

## 🛠 مشخصات فنی (Tech Stack)

- **زبان برنامه‌نویسی:** Kotlin
- **رابط کاربری:** Jetpack Compose + Material 3 (Edge-to-Edge)
- **معماری:** MVVM (`ViewModel`, `StateFlow`, Constructor Injection via `AcmsAppContainer`) + Jetpack Navigation Compose
- **شبکه و سریالایزیشن:** Retrofit 2, OkHttp 4, Moshi Codegen (KSP)
- **حداقل نسخه اندروید:** Android 7.0 (API 24)
- **نسخه هدف (Target SDK):** Android 16 (API 36)

---

## 🚀 ساخت پروژه از سورس (Build from Source)

```bash
git clone https://github.com/Farhadaa11/acms-app.git
cd acms-app
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

فایل خروجی APK در مسیر زیر ساخته می‌شود:  
`app/build/outputs/apk/debug/app-debug.apk` (و نسخه منتشرشده در `assets/ACMS-Citizen.apk`)

---

## 👤 توسعه‌دهنده (Developer)

**مهندس فرهاد علیزهی — Eng. Farhad Alizahi**  
مخزن رسمی پروژه: [https://github.com/Farhadaa11/acms-app](https://github.com/Farhadaa11/acms-app)

### انتشار نسخهٔ اجباری اندروید

از نسخهٔ ۱٫۴ برنامه پیش از ورود فایل `/downloads/android/latest.json` را با HTTPS می‌خواند. اگر نسخهٔ سرور جدیدتر باشد، دانلود به‌صورت خودکار شروع می‌شود. در صورت قطع ارتباط یا خطا در اعتبارسنجی، کاربر باید دوباره تلاش کند. نصب نیازمند تأیید کاربر در اندروید است. نسخه‌های قدیمی‌تر ابتدا باید از لینک سایت به‌روز شوند.

برای انتشار بعدی، `versionCode` و `versionName` را افزایش دهید و APK انتشار را با کلید قبلی امضا کنید. اسکریپت زیر پس از بررسی امضا، شناسهٔ برنامه و نسخه، نسخهٔ فعلی سایت را پشتیبان می‌گیرد و فایل برنامه و سپس مشخصات نسخه را منتشر می‌کند. اجرای موفق آن به‌روزرسانی را برای کاربران نسخه‌های پایین‌تر مجهز به این قابلیت الزامی می‌کند.

```bash
scripts/publish-android.sh app/build/outputs/apk/release/app-release.apk SERVER_SSH_ALIAS
```

ابزارهای اندروید از `ANDROID_HOME` یا مسیر `ANDROID_BUILD_TOOLS` خوانده می‌شوند. برای کلید SSH اختصاصی می‌توان `DEPLOY_KEY` را تنظیم کرد. مسیرهای سرور در ابتدای اسکریپت آمده‌اند.

### سازگاری نسخهٔ ۱٫۵

یک APK مستقل برای Android 7.0 (API 24) به بالا منتشر می‌شود. اسکریپت انتشار امضاهای v1، v2 و v3، هم‌ترازی فایل و وجود کتابخانه‌های بومی برای armeabi-v7a، arm64-v8a، x86 و x86_64 را کنترل می‌کند. نسخه‌های رسمی ۱٫۱ تا ۱٫۴ کلید انتشار مشترک دارند. نسخهٔ ۱٫۰ سایت با کلید دیگری امضا شده است. پیش از حذف آن، دسترسی به حساب و حفظ اطلاعات محلی را بررسی کنید.

برای Android 7، گواهی عمومی ISRG Root X1 فقط برای آدرس سرور ACMS به ریشه‌های معتبر سیستم اضافه می‌شود. در صورت تغییر آدرس، فایل network_security_config.xml را هم بررسی کنید. اندروید ۸ به بالا از ریشه‌های سیستم استفاده می‌کند. در سرور، گواهی‌های RSA و ECDSA و تمدید خودکار هر دو را حفظ کنید. پس از تغییرات TLS، دریافت latest.json را روی اندروید ۷ هم امتحان کنید.
