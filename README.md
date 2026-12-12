<div align="center">

# اپلیکیشن شهروندی ACMS | ACMS Citizen

**سامانه خدمات قونسلی شهروندان — امارت اسلامی افغانستان**  
**Consular Services Mobile Portal — Islamic Emirate of Afghanistan**

[![Download APK](https://img.shields.io/badge/Download-APK%20(Android)-1B5E20?style=for-the-badge&logo=android&logoColor=white)](https://github.com/Farhadaa11/acms-app/releases/latest/download/ACMS-Citizen.apk)
[![GitHub Releases](https://img.shields.io/badge/GitHub-Releases-0D47A1?style=for-the-badge&logo=github&logoColor=white)](https://github.com/Farhadaa11/acms-app/releases)

**طراحی و توسعه / Developed by:** **مهندس فرهاد علیزهی (Eng. Farhad Alizahi)**

</div>

---

## 📥 دانلود مستقیم اپلیکیشن (Download APK)

برای نصب مستقیم اپلیکیشن روی گوشی اندروید خود، از لینک زیر استفاده کنید:

- **دانلود مستقیم آخرین نسخه (Direct APK Download):**  
  👉 [ACMS-Citizen.apk](https://github.com/Farhadaa11/acms-app/releases/latest/download/ACMS-Citizen.apk)
- **صفحه تمامی نسخه‌ها (All Releases):**  
  👉 [github.com/Farhadaa11/acms-app/releases](https://github.com/Farhadaa11/acms-app/releases)

> **نکته نصب:** پس از دانلود فایل `ACMS-Citizen.apk`، در صورت نیاز گزینه **Install from Unknown Sources** (نصب از منابع ناشناس) را در تنظیمات گوشی اندروید فعال کرده و فایل را نصب کنید.  
> *(اگر هنوز فایل APK در بخش Releases ظاهر نشده است، چند دقیقه پس از Push شدن کد به گیت‌هاب صبر کنید تا GitHub Actions به‌صورت خودکار فایل APK را بسازد و منتشر کند.)*

---

## 📱 معرفی برنامه (Overview)

اپلیکیشن **ACMS Citizen** یک برنامه موبایل اندرویدی مدرن مبتنی بر **Jetpack Compose** و **Material Design 3** برای دسترسی امن شهروندان به خدمات قونسلی است. این برنامه با هویت بصری بومی و پشتیبانی کامل از سه زبان طراحی شده است.

### ✨ ویژگی‌ها و امکانات کلیدی (Features)

- **پشتیبانی از سه زبان (Multilingual & RTL/LTR):**
  - **دری (Dari)** با چیدمان راست‌به‌چپ (RTL)
  - **پښتو (Pashto)** با چیدمان راست‌به‌چپ (RTL)
  - **English** با چیدمان چپ‌به‌راست (LTR)
- **صفحات کامل کاربری (Screens):**
  - **صفحه خوش‌آمدگویی (`AcmsWelcomeScreen`):** نمایش هویت بصری، تغییر سریع زبان و ورود به بخش ثبت‌نام یا ورود.
  - **صفحه ورود و ثبت‌نام (`AcmsLoginScreen`):** ورود با ایمیل یا شماره تذکره/پاسپورت، ثبت‌نام کاربر جدید، نمایش/عدم نمایش رمز عبور و گزینه «مرا به خاطر بسپار».
  - **بازیابی رمز عبور (`ForgotPasswordScreen`):** درخواست ارسال کد بازیابی رمز عبور.
  - **پورتال شهروند (`PortalHomeScreen`):** نمایش وضعیت احراز هویت شده و خروج امن از حساب.
- **امنیت و معماری (Security & Architecture):**
  - ذخیره‌سازی امن نشست کاربری (`EncryptedSessionStore`)
  - اعتبارسنجی دقیق ورودی‌ها (`InputValidator`)
  - ارتباط شبکه با سرور احراز هویت از طریق `Retrofit`، `OkHttp` و `Moshi` (`AuthApiService` و `AuthRepository`)
  - معماری **MVVM** همراه با `StateFlow` و ناوبری استاندارد Jetpack Navigation Compose
  - پشتیبانی از نمایش تمام‌صفحه (**Edge-to-Edge**)

---

## 🛠 مشخصات فنی (Tech Stack)

- **زبان برنامه‌نویسی:** Kotlin
- **رابط کاربری:** Jetpack Compose + Material 3
- **معماری:** MVVM (`ViewModel`, `StateFlow`)
- **شبکه و سریالایزیشن:** Retrofit 2, OkHttp, Moshi
- **حداقل نسخه اندروید:** Android 7.0 (API 24)
- **نسخه هدف (Target SDK):** Android 16 (API 36)

---

## 🚀 ساخت پروژه از سورس (Build from Source)

```bash
git clone https://github.com/Farhadaa11/acms-app.git
cd acms-app
./gradlew assembleDebug
```

فایل خروجی APK در مسیر زیر ساخته می‌شود:
`app/build/outputs/apk/debug/app-debug.apk`

---

## 👤 توسعه‌دهنده (Developer)

**مهندس فرهاد علیزهی — Eng. Farhad Alizahi**  
مخزن رسمی پروژه: [https://github.com/Farhadaa11/acms-app](https://github.com/Farhadaa11/acms-app)
