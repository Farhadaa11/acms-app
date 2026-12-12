<div align="center">

# اپلیکیشن شهروندی ACMS | ACMS Citizen

**سامانه خدمات قونسلی شهروندان — امارت اسلامی افغانستان**  
**Consular Services Mobile Portal — Islamic Emirate of Afghanistan**

[![Download APK](https://img.shields.io/badge/Download-APK%20(Android)-1B5E20?style=for-the-badge&logo=android&logoColor=white)](https://github.com/Farhadaa11/acms-app/raw/HEAD/assets/ACMS-Citizen.apk)
[![View Assets](https://img.shields.io/badge/APK%20Folder-assets%2F-0D47A1?style=for-the-badge&logo=github&logoColor=white)](./assets/ACMS-Citizen.apk)

**طراحی و توسعه / Developed by:** **مهندس فرهاد علیزهی (Eng. Farhad Alizahi)**

</div>

---

## 📥 دانلود مستقیم اپلیکیشن (Download APK)

فایل نصبی اپلیکیشن به‌صورت مستقیم در پوشه `assets/` قرار دارد و با کلیک روی لینک زیر بلافاصله دانلود می‌شود:

- **دانلود مستقیم فایل APK (Direct Download):**  
  👉 [ACMS-Citizen.apk](https://github.com/Farhadaa11/acms-app/raw/HEAD/assets/ACMS-Citizen.apk)
- **مشاهده فایل در مخزن:**  
  👉 [assets/ACMS-Citizen.apk](./assets/ACMS-Citizen.apk)

> **نحوه نصب روی اندروید:** پس از دانلود `ACMS-Citizen.apk`، فایل را باز کرده و در صورت درخواست سیستم، گزینه **Install from Unknown Sources** (نصب از منابع ناشناس) را تأیید کنید.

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
