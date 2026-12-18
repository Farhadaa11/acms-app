# راهنمای اتصال اپلیکیشن شهروند به ACMS

این راهنما برای توسعه‌دهندهٔ اپ شهروند است. همهٔ نمونه‌ها به بک‌اند Laravel متصل می‌شوند. نشانی واقعی سرور باید در تنظیمات محیط اپ تعیین شود. هیچ رمز، توکن یا دادهٔ واقعی در فایل‌های نمونه قرار نگرفته است.

## ۱. از کدام صفحه شروع کنیم؟

| صفحه | ترتیب درخواست‌ها |
| --- | --- |
| اجرای اپ | سلامت با `GET /mobile/health`، سپس در صورت داشتن نشست `GET /mobile/auth/me` |
| ورود | `POST /mobile/auth/login` و فقط در صورت دریافت `mfaRequired` تأیید کد در `POST /mobile/auth/mfa/verify` |
| ثبت‌نام | چالش چهره، سه مرحله، ثبت مشخصات، تأیید ایمیل، سپس ورود موبایل |
| خانه | `GET /account`، `GET /my/applications`، `GET /mobile/messages` و `GET /announcements` |
| انتخاب خدمت | پروفایل و مدارک هویتی، سپس `GET /services` با توکن کاربر |
| درخواست عادی | ارسال فرم به `POST /requests`، ذخیرهٔ شناسه و کد رهگیری، سپس فهرست مدارک و پیشرفت |
| پاسپورت | ابتدا `GET /passport/applications` و انتخاب مسیر، ساخت پیش‌نویس، تکمیل مدارک و ارسال نهایی با PATCH |
| جزئیات پرونده | پیشرفت، مدارک، اصلاح فایل ردشده، تکمیل فرم رسمی، فاکتور و آخرین پرداخت |
| امور مالی | استعلام روش پرداخت، صدور فاکتور، رسید دستی یا درگاه، سپس استعلام مجدد |
| نوبت | دریافت شعبه از پرونده، بازه‌های آزاد، رزرو، بازخوانی فهرست و برگهٔ نوبت |
| امنیت حساب | دستگاه‌ها، لغو دستگاه، تغییر رمز، خروج از یک یا همهٔ دستگاه‌ها |

## ۲. قرارداد عمومی و شناسه‌ها

مقدار `baseUrl` شامل `/api` و بدون اسلش انتهایی است. در این سند آدرس‌های کوتاه به همین پایه اضافه می‌شوند. برای مثال نشانی کامل سلامت روی کامپیوتر توسعه `http://127.0.0.1:8000/api/mobile/health` است. در شبیه‌ساز استاندارد اندروید برای دسترسی به همان کامپیوتر از `10.0.2.2` استفاده کنید. روی گوشی واقعی نشانی قابل دسترس سرور لازم است. در انتشار، فقط اتصال HTTPS مجاز باشد.

- هدر عمومی `Accept: application/json` است. برای بدنهٔ JSON از `Content-Type: application/json` استفاده کنید. در آپلود، کتابخانهٔ HTTP باید boundary را برای multipart/form-data بسازد.
- در عملیات با دسترسی «توکن»، هدر `Authorization: Bearer {{accessToken}}` لازم است. برای عملیات عمومی این هدر را حذف کنید. صفحه‌های HTML و فایل خصوصی نیز با همان هدر درخواست می‌شوند. توکن را داخل URL یا لینک دانلود نگذارید.
- آدرس‌های برگشتی مثل `/api/requests/form?id=...` را روی مبدأ سرور resolve کنید. دوباره `/api` اضافه نکنید. هدر نشست را فقط به همان مبدأ بفرستید.
- کد رهگیری و شناسه‌ها رشته‌اند. شمارهٔ تلفن، شماره مدرک، کد یک‌بارمصرف و کد پستی را نیز رشته نگه دارید. تاریخ روز با قالب `YYYY-MM-DD` و زمان با ISO 8601 و منطقهٔ زمانی ارسال شود. برای زمان نوبت، تاریخ دریافتی را در منطقهٔ زمانی شعبه نمایش دهید.
- اپ از مسیرهای `/mobile/auth/...` استفاده می‌کند. مسیرهای `/auth/login`، `/auth/mfa/...` و `/auth/face/verify` برای ورود وب مبتنی بر کوکی هستند. مسیرهای ادمین، دستگاه گیت، cron و callback بانک برای فراخوانی از اپ طراحی نشده‌اند.

| شناسه | از کجا می‌آید؟ | محل مصرف |
| --- | --- | --- |
| `deviceId` | در نصب اول ۳۲ بایت تصادفی با Base64URL بدون padding بسازید. طول مجاز ۲۲ تا ۶۴ و کاراکترهای مجاز حروف لاتین، عدد، خط تیره و زیرخط هستند | این شناسه به مالک وصل است. هنگام ورود با حساب دیگری روی همان نصب یک شناسهٔ جدا برای همان حساب نگه دارید |
| `userId` | `/account.userId` یا فیلد `user.id` در پاسخ me | عکس صاحب حساب |
| `serviceId` | فیلد `id` از آرایهٔ خدمات | ایجاد درخواست و نوبت. مقدار `code` مثل OTHER برای فیلتر است |
| `requestId` | پاسخ ساخت پرونده یا `items[].id` در فهرست پرونده‌ها | مدارک، فرم، پیشرفت و رزرو. فیلد هم‌نام در پاسخ ورود صرفاً شناسهٔ فنی همان فراخوانی است |
| `trackingCode` | پاسخ ساخت پرونده | پیگیری، فاکتور و پرداخت |
| `consulateId` | پرونده، `account.requests[]` یا `account.consulates[].id` | بازه‌های شعبه. در صورت ارجاع‌نشدن پرونده ممکن است خالی باشد |
| `slotId` و `appointmentId` | به‌ترتیب id بازه و id نوبت رزروشده | اولی در بدنهٔ رزرو و دومی در مسیر تغییر و لغو استفاده می‌شود |
| `challengeId` | پاسخ آغاز همان فرایند | کد ورود، ایمیل، بازیابی، چهره و بیومتریک را جدا ذخیره کنید و بین جریان‌ها جابه‌جا نکنید |

## ۳. ورود، تمدید و خروج

چهار مسیر ورود، تأیید MFA، تمدید و خروج تک‌نشست فقط شیء JSON با حداکثر ۴۰۹۶ بایت می‌پذیرند. برای ورود چنین شیئی بفرستید.

```json
{
  "username": "sample_user",
  "password": "{{password}}",
  "deviceId": "{{deviceId}}",
  "deviceLabel": "Personal phone",
  "platform": "android",
  "appVersion": "1.0.0"
}
```

نام کاربری ۳ تا ۶۴ و رمز ۸ تا ۱۲۸ نویسه است. سه مشخصهٔ آخر اختیاری‌اند. سرور طول آن‌ها را به ۸۰، ۲۰ و ۲۰ نویسه محدود می‌کند. اگر پاسخ زیر آمد، هنوز نشست ساخته نشده است.

```json
{"mfaRequired":true,"challengeId":"{{otpChallenge}}","requestId":"{{traceId}}"}
```

کد شش‌رقمی از ایمیل تأییدشده یا روبیکای متصل ارسال می‌شود. پنج دقیقه اعتبار و حداکثر پنج تلاش دارد. برای بررسی، `challengeId` و `code` را به صورت رشته بفرستید. پاسخ نهایی ورود یا تمدید چنین شکلی دارد.

```json
{"accessToken":"{{accessToken}}","refreshToken":"{{refreshToken}}","expiresIn":600,"requestId":"{{traceId}}"}
```

زمان `expiresIn` بر حسب ثانیه است. پیش‌فرض نشست ۱۴ روز عدم فعالیت و حداکثر ۳۰ روز عمر است. مقادیر قابل تنظیم‌اند. توکن‌ها را در Keychain یا فضای رمزگذاری‌شدهٔ متکی بر Android Keystore نگه دارید. توکن، عکس، شماره مدرک و پاسخ پروفایل را لاگ نکنید.

۱. برای ۴۰۱ روی یک مسیر محافظت‌شده، فقط یک درخواست تمدید هم‌زمان مجاز باشد. بقیه منتظر نتیجه بمانند. روی خود login یا refresh این منطق را اجرا نکنید.

۲. بعد از موفقیت، هر دو توکن را اتمی عوض کنید. توکن دسترسی قبلی هم از کار می‌افتد. ارسال دوبارهٔ refreshToken قبلی رد می‌شود و بعد از مهلت پیش‌فرض ۱۰ ثانیه می‌تواند کل همان زنجیرهٔ نشست را باطل کند.

۳. اگر تمدید ۴۰۱ داد، اعتبارنامه‌ها را پاک و صفحهٔ ورود را باز کنید. در خطای شبکه از تکرار خودکار پرداخت، رزرو یا ارسال فایل خودداری کنید. ابتدا وضعیت را از سرور بخوانید.

۴. پس از خروج محلی، توکن‌ها و کش داده‌های همان حساب را حذف کنید. لغو یک دستگاه نشست‌های موجود آن را باطل می‌کند. مالک می‌تواند با ورود کامل دستگاه را دوباره فعال کند.

## ۴. ثبت‌نام، چهره و بازیابی

برای حساب جدید ابتدا `POST /auth/face/challenge` را با `{}` بزنید. پاسخ شامل challengeId، steps و expiresAt است. سه بار `POST /auth/face/step` را به ترتیب FACE، YAW و PITCH انجام دهید. تا دریافت `ok=true` به مرحلهٔ بعد نروید. دو حرکت اول steps برای YAW و دو حرکت بعدی برای PITCH هستند. این جریان نیازمند خروجی واقعی ماژول دوربین است.

| فیلد مرحله | قرارداد |
| --- | --- |
| `challengeId, stage, clientMs` | شناسه، مرحله و مدت همان مرحله به میلی‌ثانیه. حداقل ۱۲۰۰ برای FACE و ۲۰۰۰ برای حرکت |
| `consent, camera, multiFace` | در FACE رضایت صریح true، مشخصات دوربین از جمله label و webdriver و تعداد موارد چندچهره |
| `descriptors` | آرایهٔ بردارهای عددی ۱۲۸ عضوی. در FACE سه تا شش نمونه و در هر حرکت یک تا سه نمونه |
| `frames` | ۶ تا ۷۰۰ ردیف با ۱۱ عدد به ترتیب زیر. زمان‌ها باید افزایشی باشند |
| `prompts` | در دو مرحلهٔ حرکت، دو شیء با کلیدهای step و t، مطابق ترتیب دستور سرور و زمان نمایش به میلی‌ثانیه |

```text
[timeMs, yaw, pitch, roll, w, mar, lum, sharp, diff, bg, fc]
```

**بازیابی مرحلهٔ چهره**

- برای ۴۲۲ با `soft=true`، پیام را نشان دهید و همان مرحله را دوباره از ابتدا ثبت کنید. زمان مرحله را از نو محاسبه کنید.
- برای ۴۰۱ همراه `session.steps`، همان challengeId و ترتیب جدید حرکت‌ها را نگه دارید، شواهد قبلی را کنار بگذارید و از FACE شروع کنید. این خطا به تمدید توکن مربوط نیست.
- برای ۴۰۹ با `INVALID_OR_BUSY` ارسال‌های هم‌زمان را متوقف کنید. اگر چالش منقضی یا مصرف شده است چالش تازه بگیرید. برای ۴۲۳ یا `locked=true` تلاش خودکار را متوقف کنید.
- دادهٔ آزمایشی Postman جای تصویر و خروجی واقعی دوربین را نمی‌گیرد. اطلاعات چهره و کدهای یک‌بارمصرف را در گزارش خطا، تحلیل رفتار یا حافظهٔ ماندگار اپ ذخیره نکنید.

بعد از `done=true` در پایان PITCH، داده‌های کامل پروفایل بخش بعد را با این فیلدها در ریشهٔ یک شیء به `POST /auth/register` بفرستید.

- `track` برابر AFGHAN یا NON_AFGHAN و هماهنگ با تابعیت باشد. همراه آن username، email، password و confirmPassword لازم است. نام کاربری ۳ تا ۴۰ نویسه از حروف لاتین، عدد، نقطه یا زیرخط و رمز شامل حرف و عدد با حداقل ۱۰ نویسه و حداکثر ۷۲ بایت باشد.
- `challengeId` مربوط به چالش تکمیل‌شده، `consent=true` و `photoFeeConsent=true` بعد از رضایت واقعی کاربر ارسال شوند.
- `photo` رشتهٔ data URL از نوع JPEG یا PNG با نسبت ۳ به ۴، حداقل ۴۵۰ در ۶۰۰ و حداکثر ۱٬۵۰۰٬۰۰۰ بایت قبل از Base64 است. `photoDescriptor` بردار ۱۲۸ عددی عکس است. با تنظیم پیش‌فرض برای متقاضی افغان `docDescriptor` استخراج‌شده از تصویر مدرک هم لازم است.

پاسخ ۲۰۱ با `status=pending_email` نشان‌دهندهٔ انتظار برای تأیید ایمیل است. challengeId جدید را با email و code به مسیر تأیید ایمیل بدهید. اگر کد دریافت نشد از ارسال مجدد استفاده کنید. در پاسخ موفق `emailVerified=true` و `next=biometric_enrollment` را بررسی کنید. برای درخواست‌های محافظت‌شده بعد از فعال‌سازی، ورود موبایل لازم است. تا تأیید سازگاری ماژول دوربین اپ، ثبت‌نام را در صفحهٔ رسمی وب انجام دهید و سپس در اپ وارد شوید.

بازیابی رمز سه گام دارد. ابتدا با identifier و channel درخواست دهید. پاسخ عمومی وجود حساب را تضمین نمی‌کند. بعد از تأیید کد، resetToken ده دقیقه معتبر است. رمز تازه باید حرف بزرگ، حرف کوچک، رقم و نشانه داشته باشد. پس از بازنشانی یا تغییر رمز وارد حساب شوید.

## ۵. پروفایل، هویت و خانواده

برای ویرایش ابتدا GET حساب بزنید. این نمونه برای PATCH است. مقدار expectedUpdatedAt را بدون تبدیل یا گرد کردن، از profileVersion پاسخ قبلی بگیرید. برای ثبت‌نام فیلد نسخه را حذف کنید.

```json
{
  "expectedUpdatedAt":"{{profileVersion}}",
  "fullName":"علی نمونه",
  "fatherName":"احمد",
  "phone":"09120000000",
  "dateOfBirth":"1990-01-01",
  "gender":"MALE",
  "nationality":"AF",
  "residenceCountry":"ایران",
  "residenceCity":"مشهد",
  "address":"نشانی نمونه",
  "postalCode":"1234567890",
  "identityDocumentType":"PASSPORT",
  "identityDocumentNumber":"P1234567"
}
```

جنسیت MALE یا FEMALE است. شماره تلفن ۸ تا ۱۵ رقم با + اختیاری، کد پستی ۴ تا ۱۲ رقم و شماره مدرک ۴ تا ۴۰ نویسه از حروف لاتین، ارقام، / یا خط تیره است. نوع مدرک پروفایل TAZKIRA، PASSPORT یا AMAYESH است. برای خطای نسخهٔ ۴۲۸ یا تعارض ۴۰۹، پروفایل تازه را بخوانید و تغییرات کاربر را پیش از ارسال مجدد تطبیق دهید.

- مدارک هویتی حساب و مدارک پرونده دو فهرست مستقل‌اند. پیش از آپلود هویتی، allowed و requirements و missing را بخوانید. برای AF یکی از تذکره، پاسپورت یا آمایش، برای IR هم پاسپورت و هم کارت ملی ایران و برای سایرین پاسپورت لازم است. سمت فایل FRONT، BACK یا VISA_PAGE است.
- برای حساب افغان، نوع خانوار SOLO یا FAMILY است. تغییر ممکن است با ۴۰۹ متوقف شود. برای عضو، fullName، relationship، identityDocumentType و identityDocumentNumber لازم‌اند. گزینه‌های نسبت SPOUSE، CHILD، FATHER، MOTHER، SIBLING و OTHER هستند. fatherName، dateOfBirth، phone و gender اختیاری‌اند.
- عکس عضو با photo، descriptor، consent و photoFeeConsent دریافت می‌شود. مراحل چهرهٔ عضو مانند ثبت‌نام است و در انتها مسیر verify همان عضو با challengeId فراخوانی می‌شود. احراز خودکار جای تأیید کارشناس را نمی‌گیرد.

## ۶. انتخاب خدمت و ساخت پرونده

پاسخ خدمات یک آرایه است. بعد از ورود دوباره آن را با توکن بخوانید، چون تابعیت روی فهرست اثر دارد. برای ساخت فرم، رشتهٔ JSON موجود در `formSchema` را یک بار parse کنید. key نام فیلد، label متن نمایشی و type نوع کنترل است. برای select از options و برای الزام شرطی از requiredWhen.key و requiredWhen.in استفاده کنید. در پاسخ، priceAvailable را بررسی کنید. نبود قیمت به معنی رایگان بودن خدمت نیست.

نمونهٔ ثبت خدمت OTHER را با id واقعی همان خدمت بفرستید. اطلاعات هویتی و نام از پروفایل خوانده می‌شود. در هدر `Idempotency-Key` یک UUID تازه برای هر ثبت مستقل قرار دهید. طول مجاز کلید ۱۶ تا ۱۲۸ نویسه از حروف لاتین، عدد، خط تیره و زیرخط است.

```http
POST /api/requests HTTP/1.1
Authorization: Bearer {{accessToken}}
Content-Type: application/json
Idempotency-Key: {{submissionKey}}

{
  "serviceId": "{{serviceId}}",
  "notes": "توضیح اختیاری",
  "formData": {"subject":"سؤال", "details":"شرح درخواست"}
}
```

تمام مقادیر formData را به صورت رشته بفرستید. کلیدهای شروع‌شده با دو زیرخط داخلی هستند. اگر ارتباط قطع شد، همان کلید و همان داده‌ها را دوباره بفرستید. اولین ثبت ۲۰۱ و پاسخ تکراری ۲۰۰ است. تعارض ۴۰۹ با کد IDEMPOTENCY_KEY_REUSED یعنی محتوای همان ثبت تغییر کرده است. قبل از ایجاد پروندهٔ تازه، فهرست پرونده‌ها را بررسی کنید.

```json
{
  "requestId":"{{requestId}}",
  "trackingCode":"{{trackingCode}}",
  "consulateId":"{{consulateId}}",
  "identityReview":"PENDING",
  "fee":0
}
```

این پاسخ صرفاً نمونهٔ ساختار است. مبلغ نهایی را از فاکتور جاری بخوانید. در فهرست، فیلترهای page، pageSize حداکثر ۵۰، q برای کد رهگیری، service برای کد خدمت، status، pay و sort=old قابل استفاده‌اند. پیش‌فرض ۱۰ ردیف با ترتیب جدیدترین است. پاسخ شامل items، page، pageSize، pages و total است.

| مقدار nextAction | رفتار صفحه |
| --- | --- |
| FIX_DOCUMENTS | چک‌لیست و یادداشت کارشناس را نمایش دهید و نسخهٔ جدید مدرک بگیرید |
| CONTINUE_PAYMENT یا REISSUE_INVOICE | پیش‌نیاز مدارک و فاکتور جاری را بررسی کنید |
| WAIT_FINANCE یا WAIT_REVIEW | وضعیت انتظار را نشان دهید و پرداخت دوباره ثبت نکنید |
| PICKUP | اطلاعات تحویل و رویدادهای پرونده را نشان دهید |
| DONE یا NONE | نتیجه و سابقه را نشان دهید. برای علت رد، رویدادها را بخوانید |

**پاسپورت** کلیدهای `passportPath`، `passportDraft`، `passportPathCode` و `passportWorkflow` را در formData نفرستید. سرور این مقادیر را می‌سازد. در مسیر اختصاصی، path را از paths بگیرید. مقدار path با pathCode متفاوت است. برای پیش‌نویس POST و برای ذخیره یا ارسال PATCH با submit برابر false یا true بزنید. خطاهای هر فیلد در errors و کمبود مدارک در missingDocuments است. اعضای خانواده در formData.familyMembersJson به شکل رشتهٔ JSON آرایه فرستاده می‌شوند. در پروندهٔ خانوادگی برای هر عضو یک RESIDENCE_DOC لازم است. پس از ساخت این پرونده، دوباره درخواست عادی نسازید.

## ۷. مدارک و فرم رسمی

برای هر پرونده ابتدا `GET /documents?requestId=...` را فراخوانی کنید. docs نسخه‌ها، checklist اقلام موردنیاز، ready.finance و ready.staff وضعیت بررسی را برمی‌گردانند. برای هر category آخرین version را نمایش دهید. برای REJECTED یا NEEDS_CORRECTION متن reviewNote و دکمهٔ بارگذاری دوباره را نشان دهید. سقف فعلی پرونده ۴۰ مدرک با احتساب نسخه‌هاست.

فایل‌های عادی در فیلد file، رسید بانکی در receipt و رسانهٔ بیومتریک در face یا phrase ارسال می‌شوند. مدرک عادی باید JPEG، PNG یا PDF معتبر و حداکثر ۵ مگابایت دودویی باشد. برای پیش‌نمایش، بایت‌ها را با توکن بگیرید. اگر پاسخ خطا JSON بود، آن را به عنوان تصویر یا فایل ذخیره نکنید.

```bash
curl -H "Authorization: Bearer $ACCESS_TOKEN" -H 'Accept: application/json' \
  -F "requestId=$REQUEST_ID" -F 'category=PHOTO' -F 'file=@portrait.jpg' \
  "$BASE_URL/documents"
```

**ترتیب فرم رسمی**

۱. ابتدا با id و status=1 وضعیت را بخوانید. اگر supported برابر false بود، مسیر فرم عادی را نشان دهید. گزینه‌های زبان از langs و جدول‌ها از tables خوانده می‌شوند.

۲. اگر photo برابر REQUIRED است، مدرک PHOTO را آپلود و آخرین photoDocId را دریافت کنید. در عمل photo، documentId را همراه confirm واقعی بفرستید. حداقل اندازهٔ عکس ۳۰۰ در ۳۷۵ است. crop اختیاری شامل x، y، w و h نرمال‌شده بین صفر و یک است. نسبت برش در پیکسل ۴ به ۵ و حداقل ۲۴۰ در ۳۰۰ است. در صورت حذف crop، سرور برش مرکزی می‌سازد.

۳. برای جدول، کلیدهای هر سطر را از tables و cols همان فرم بگیرید. حداکثر ۵۰ سطر و هر خانه ۲۰۰ نویسه است. مثال زیر برای جدول خانوادهٔ تذکره است.

```json
{"action":"rows","requestId":"{{requestId}}","rows":{"family":[{"name":"نمونه"}]}}
```

۴. برای امضا، حرکت دست کاربر را در مختصات ۴۰۰ در ۱۶۰ به صورت `strokes` ذخیره کنید. ساختار، آرایه‌ای از خط‌هاست و هر خط آرایه‌ای از نقاط `[x,y]` است. سقف ۴۰ خط، ۶۰۰ نقطه در هر خط و جمعاً ۱۲ تا ۴۰۰۰ نقطه است. فقط بعد از تأیید کاربر، عمل sign با confirm=true را بفرستید. فایل SVG را سرور تولید می‌کند. عمل unsign امضا را حذف می‌کند.

۵. پس از تغییر محتوا، وضعیت را دوباره بخوانید. STALE نیازمند امضای دوباره است. برای generate باید امضا VALID باشد و جز FORM_NOT_GENERATED مانعی باقی نماند. پاسخ شامل documentId، language و bytes است. برای دریافت PDF از مسیر دانلود مدارک استفاده کنید. پیش‌نمایش بدون status خروجی HTML می‌دهد.

## ۸. فاکتور و پرداخت

- قیمت کاتالوگ با priceToman و واحد IRT نشان داده می‌شود. priceUsdCents سنت دلار است. در فاکتور عمومی، convertedRial مبلغ ریال و currency برابر IRR است. برای سوابق از واحد هر رکورد استفاده کنید. تاریخ validUntil و وضعیت فاکتور را بررسی کنید.
- برای صدور یا استفادهٔ دوباره از فاکتور، کد رهگیری پروندهٔ خود را بفرستید. copies عدد صحیح ۰ تا ۱۰۰ و اختیاری است. با تغییر تعداد کپی، فاکتور قبلی ممکن است باطل شود. فیلد تخفیف در اختیار کارمند مجاز است.
- در `GET /pay` بدون پارامتر، mode و bank و gatewayAvailable را بخوانید. برای OFF دکمهٔ پرداخت را غیرفعال کنید. در MANUAL یا BOTH از مشخصات حساب و مسیر ارسال رسید استفاده کنید. در GATEWAY یا BOTH فقط در صورت فعال بودن درگاه، درخواست پرداخت آنلاین بفرستید. DEMO مختص محیط آزمایش است.
- برای رسید دستی، فیلدهای trackingCode، receiptRef، paidAt، bankName و فایل receipt لازم‌اند. note اختیاری است. کد مرجع ۴ تا ۴۰ نویسه با حروف لاتین، عدد، خط تیره، زیرخط یا / است و باید حداقل چهار حرف یا رقم داشته باشد. زمان پرداخت را با منطقهٔ زمانی بفرستید. مبلغ را سرور از فاکتور می‌خواند.
- بعد از ارسال رسید، PENDING_APPROVAL را به عنوان انتظار بررسی مالی نمایش دهید. در درگاه، redirectUrl را در مرورگر امن باز کنید. بازگشت مرورگر مدرک پرداخت قطعی نیست. نتیجه را با GET پرداخت و فهرست فاکتورها بخوانید. VERIFIED نشان‌دهندهٔ بررسی درگاه است و ممکن است تأیید مالی پرونده هنوز تمام نشده باشد.
- در صورت قطع ارتباط، قبل از تلاش دوباره، `GET /pay?trackingCode=...` را بخوانید. پاسخ payment می‌تواند null باشد. فهرست ۵۰ پرداخت آخر حساب در `GET /account` با payments برمی‌گردد. مسیر receipt فقط مشخصات رسید را می‌دهد. محتوای رسید را با شناسهٔ مدرک و توکن مالک دانلود کنید. رسید درگاه می‌تواند JSON باشد.

## ۹. نوبت، پیام‌ها و بیومتریک

درخواست نوبت وابسته به پرونده برای وضعیت‌های DOCUMENTS_COMPLETED، EXPERT_APPROVED، MANAGER_APPROVED و IN_PROGRESS بررسی می‌شود. شناسهٔ نمایندگی و خدمت را از پرونده بخوانید. اگر شعبه مشخص نشده، از فهرست فعال حساب برای انتخاب مجاز استفاده کنید. بازهٔ جست‌وجو حداکثر ۳۱ روز است. پیشنهادها تا ۵ مورد هستند و امتیاز صبح یا بعدازظهر با ساعت UTC محاسبه می‌شود.

برای رزرو slotId و در صورت وابستگی به پرونده requestId را بفرستید. پاسخ ۲۰۱ شامل reference و زمان‌هاست. برای به‌دست‌آوردن id واقعی نوبت لیست را دوباره بگیرید. حداکثر سه نوبت فعال، حداقل یک ساعت فاصله تا شروع و برای تغییر یا لغو حداقل چهار ساعت فاصله لازم است. در تعارض ظرفیت، بازه‌ها را بازخوانی کنید.

در پیام‌ها items را با ترتیب سرور نمایش دهید. requestId یا trackingCode می‌تواند null باشد. برای اتصال روبیکا، enabled و linked را بررسی و سپس کد موقت را به کاربر نشان دهید. کد را اپ از طرف کاربر برای ربات ارسال نکند.

**بیومتریک دو جریان مجزا دارد.** برای enrollment یا request از خانوادهٔ مسیرهای v1 استفاده کنید. در حالت request شناسهٔ پرونده ضروری است. پاسخ شامل nonce، phrase، challengeId و expiresAt است. برای PUT رسانه از multipart واقعی استفاده کنید. سقف face دقیقاً ۵٬۰۰۰٬۰۰۰ و phrase دقیقاً ۲٬۰۰۰٬۰۰۰ بایت است. پاسخ ۲۰۲ فقط پذیرش درخواست را اعلام می‌کند. ارائه‌دهندهٔ پیش‌فرض در این نسخه pending_provider می‌دهد. تا اتصال سرویس واقعی، وضعیت موفق نمایش ندهید. اگر وضعیت failed و دلیل expired بود، چالش را ببندید. به صورت نامحدود درخواست وضعیت نفرستید.

برای احراز مرتبط با انتخاب خدمت از `/requests/verification/session` بعد از تأیید مدارک هویتی و از `/requests/verification/challenge` با sessionId همان جریان استفاده کنید. صدور چالش جدید از همان نوع چالش قبلی را باطل می‌کند. این دو مسیر در این نسخه عملیات دریافت چالش هستند. checkId، challengeToken و sessionId را با شناسه‌های v1 تبادل نکنید.

## ۱۰. مدیریت خطا و تست در Postman

| وضعیت | اقدام اپ |
| --- | --- |
| ۴۰۰ یا ۴۲۲ | پیام و فیلدهای errors یا errorsList را نمایش دهید. در بیومتریک کد داخل error.code است |
| ۴۰۱ | روی مسیر محافظت‌شده فقط یک بار تمدید کنید. INVALID_CREDENTIALS، MFA_INVALID و MFA_CHALLENGE_EXPIRED مربوط به خود مرحلهٔ ورودند |
| ۴۰۳ | مجوز، نوع حساب یا پیش‌نیاز ورود را بررسی کنید. برای MFA_SETUP_REQUIRED راه ارتباط با پشتیبانی بدهید |
| ۴۰۴ | شناسه و مالکیت را بررسی و فهرست را تازه کنید |
| ۴۰۹ یا ۴۲۸ | وضعیت، نسخه و موانع را بخوانید. بدون بررسی دوباره ارسال نکنید |
| ۴۱۳ یا ۴۱۵ | حجم فایل، Content-Type و ساختار بدنه را اصلاح کنید |
| ۴۲۹ | به اندازهٔ Retry-After بر حسب ثانیه صبر کنید. ارسال کد ورود حداکثر سه بار در ده دقیقه است |
| ۵۰۲ یا ۵۰۳ | خطای سرویس یا پیکربندی را نشان دهید و عملیات مالی را تکرار نکنید |

در ورود، error متن و code کد ماشینی است. برای پیگیری خطا فقط X-Request-Id یا requestId فنی را به پشتیبانی بدهید. در سایر مسیرها پاسخ ممکن است شامل message، error، errors، code یا blocked باشد. برای تصمیم‌گیری به متن فارسی وابسته نشوید.

**اجرای نمونه‌ها** مجموعهٔ Postman همراه راهنما را Import کنید. متغیر baseUrl را برای محیط آزمایشی تعیین کنید. مقادیر محرمانه را فقط در محیط محلی خودتان نگه دارید. accessToken، refreshToken، شناسه‌ها و کدهای یک‌بارمصرف را از پاسخ مرحلهٔ قبلی بردارید. کلید submissionKey را فقط برای ثبت تازه تغییر دهید. نمونه‌های دوربین و امضا عمداً دادهٔ بیومتریک ندارند. برای multipart فایل تست را دستی انتخاب کنید. درخواست‌های تغییر، حذف، پرداخت و لغو را گروهی اجرا نکنید.

## ۱۱. مرجع صفحه‌به‌صفحهٔ درخواست‌ها

همهٔ مسیرها نسبت به baseUrl هستند. در ستون بدنه، نام فیلدهای نمونه آمده است. برای نوع و شرط فیلدها به بخش مرتبط و بدنهٔ نمونه در Postman مراجعه کنید. در رضایت‌نامه‌ها مقدار false و در داده‌های دوربین آرایهٔ خالی عمداً نامعتبر است. فقط پس از دریافت داده و رضایت واقعی آن‌ها را جایگزین کنید.


### نشست موبایل

| کاربرد | درخواست | دسترسی | بدنه | نتیجه |
| --- | --- | --- | --- | --- |
| سلامت برنامه | `GET /mobile/health` | عمومی | `—` | ok |
| شروع ورود | `POST /mobile/auth/login` | عمومی | `username, password, deviceId, deviceLabel, platform, appVersion` | توکن‌ها یا mfaRequired و challengeId |
| تأیید کد ورود | `POST /mobile/auth/mfa/verify` | عمومی | `challengeId, code` | accessToken و refreshToken و expiresIn |
| تعویض هر دو توکن | `POST /mobile/auth/refresh` | عمومی | `refreshToken` | جفت تازه و expiresIn |
| خروج از یک نشست | `POST /mobile/auth/logout` | عمومی | `refreshToken` | ok |
| خروج از همهٔ دستگاه‌ها | `POST /mobile/auth/logout-all` | توکن | `{}` | ok |
| هویت نشست | `GET /mobile/auth/me` | توکن | `—` | user شامل id و username و fullName و role و active |
| مدیریت دستگاه‌ها | `GET /mobile/devices` | توکن | `—` | devices با lastSeenAt و revokedAt |
| لغو دستگاه منتخب | `DELETE /mobile/devices?deviceId={{deviceId}}` | توکن | `—` | ok و revoked |
| صندوق پیام | `GET /mobile/messages` | توکن | `—` | items با id و requestId و trackingCode و body و createdAt |

### ایجاد حساب و بازیابی

| کاربرد | درخواست | دسترسی | بدنه | نتیجه |
| --- | --- | --- | --- | --- |
| ایجاد چالش ثبت‌نام | `POST /auth/face/challenge` | عمومی | `{}` | challengeId و steps و expiresAt |
| ارسال یک مرحلهٔ دوربین | `POST /auth/face/step` | عمومی | `challengeId, stage, clientMs, frames, descriptors, camera, consent, multiFace` | ok و next و done |
| ثبت‌نام بعد از چالش | `POST /auth/register` | عمومی | `fullName, fatherName, phone, dateOfBirth, gender, nationality, residenceCountry, residenceCity, address, postalCode, identityDocumentType, identityDocumentNumber, track, username, password, confirmPassword, email, photo, photoDescriptor, docDescriptor, consent, photoFeeConsent, challengeId` | ۲۰۱ و pending_email و challengeId تازه |
| درخواست کد ایمیل تازه | `POST /auth/email/resend` | عمومی | `email` | challengeId |
| فعال کردن حساب | `POST /auth/email/verify` | عمومی | `email, challengeId, code` | emailVerified و next |
| شروع بازیابی | `POST /auth/password-recovery/start` | عمومی | `identifier, channel` | challengeId |
| بررسی کد بازیابی | `POST /auth/password-recovery/verify` | عمومی | `challengeId, code` | resetToken و expiresInSeconds |
| ثبت رمز تازه | `POST /auth/password-recovery/reset` | عمومی | `resetToken, password, confirmPassword` | ok |
| ارسال به موبایل پروفایل | `POST /auth/phone-verification/start` | توکن | `{}` | challengeId یا alreadyVerified |
| تأیید شماره | `POST /auth/phone-verification/verify` | توکن | `challengeId, code` | ok |

### پروفایل و مدارک هویتی

| کاربرد | درخواست | دسترسی | بدنه | نتیجه |
| --- | --- | --- | --- | --- |
| خانه و داشبورد | `GET /account` | توکن | `—` | user و userId و profile و profileVersion و requests و payments و messages و familyMembers و consulates |
| ذخیرهٔ پروفایل کامل | `PATCH /account` | توکن | `expectedUpdatedAt, fullName, fatherName, phone, dateOfBirth, gender, nationality, residenceCountry, residenceCity, address, postalCode, identityDocumentType, identityDocumentNumber` | ok و profileVersion تازه |
| تغییر رمز | `POST /account/password` | توکن | `current, next` | ok، سپس ورود دوباره در اپ |
| اقلام لازم و وضعیت | `GET /account/identity-docs` | توکن | `—` | requirements و allowed و missing و documents |
| بارگذاری هویتی | `POST /account/identity-docs` | توکن | `multipart file, documentType, side` | ۲۰۱ و document |
| مشاهدهٔ مدرک هویتی | `GET /account/identity-docs/{{identityId}}` | توکن | `—` | فایل خصوصی |
| حذف مدرک مجاز | `DELETE /account/identity-docs/{{identityId}}` | توکن | `—` | ok |
| نمایش عکس صاحب حساب | `GET /face/photo/{{userId}}` | توکن | `—` | تصویر خصوصی |
| پس‌گرفتن رضایت بیومتریک | `DELETE /account/biometric` | توکن | `—` | ok و warning احتمالی |
| وضعیت اتصال روبیکا | `GET /messenger/link` | توکن | `—` | enabled و linked و botUsername |
| ایجاد کد اتصال | `POST /messenger/link` | توکن | `{}` | code و expiresAt و botUsername |
| قطع اتصال | `DELETE /messenger/link` | توکن | `—` | ok |

### خانواده

| کاربرد | درخواست | دسترسی | بدنه | نتیجه |
| --- | --- | --- | --- | --- |
| انتخاب نوع داشبورد | `PATCH /account/household` | توکن | `householdType` | householdType |
| افزودن عضو | `POST /account/family` | توکن | `fullName, relationship, identityDocumentType, identityDocumentNumber` | ۲۰۱ و member.id |
| حذف عضو | `DELETE /account/family?id={{memberId}}` | توکن | `—` | ok |
| فهرست مدارک عضو | `GET /account/family/{{memberId}}/documents` | توکن | `—` | documents |
| ارسال مدرک عضو | `POST /account/family/{{memberId}}/documents` | توکن | `multipart file, documentType, side` | ۲۰۱ و document |
| مشاهدهٔ فایل عضو | `GET /account/family/{{memberId}}/documents/{{familyDocId}}` | توکن | `—` | فایل خصوصی |
| ثبت عکس عضو | `POST /account/family/{{memberId}}/photo` | توکن | `photo, descriptor, consent, photoFeeConsent` | ok و status |
| نمایش عکس عضو | `GET /account/family/{{memberId}}/photo` | توکن | `—` | تصویر |
| آغاز چالش عضو | `POST /account/family/{{memberId}}/face/challenge` | توکن | `{}` | challengeId و steps |
| مرحلهٔ چهرهٔ عضو | `POST /account/family/{{memberId}}/face/step` | توکن | `challengeId, stage, clientMs, frames, descriptors, camera, consent, multiFace` | next و done |
| نتیجهٔ چهرهٔ عضو | `POST /account/family/{{memberId}}/face/verify` | توکن | `challengeId` | status و manualReviewRequired |
| لغو رضایت عضو | `DELETE /account/family/{{memberId}}/biometric` | توکن | `—` | ok |

### خانه و اطلاعات عمومی

| کاربرد | درخواست | دسترسی | بدنه | نتیجه |
| --- | --- | --- | --- | --- |
| اطلاعیه‌ها | `GET /announcements` | عمومی | `—` | آرایهٔ حداکثر شش اطلاعیه |
| تنظیمات منتشرشده | `GET /theme` | عمومی | `—` | theme و version |
| تصویر عمومی | `GET /media/{{mediaId}}` | عمومی | `—` | بایت‌های تصویر |
| رفع مسیر پیوند قدیمی سایت | `GET /seo/redirect?path=/history` | عمومی | `—` | to و در صورت وجود code |
| فهرست عمومی | `GET /services` | عمومی | `—` | آرایهٔ خدمات عمومی |
| خدمات متناسب با تابعیت | `GET /services` | توکن | `—` | آرایه شامل id و code و formSchema و priceToman |
| تعرفه‌ها | `GET /tariffs` | عمومی | `—` | rate و rateReason و items |
| نرخ ارز | `GET /rate` | عمومی | `—` | available و در صورت وجود rate و stale |
| ثبت شکایت | `POST /complaints` | عمومی | `subject, message` | ۲۰۱ و trackingCode شکایت |
| پیگیری پرونده | `GET /track?code={{trackingCode}}` | عمومی | `—` | status و paymentStatus و events |
| استعلام سند امضاشده | `GET /verify?t={{signedToken}}` | عمومی | `—` | valid و دادهٔ مجاز یا علت خطا |

### پرونده و پاسپورت

| کاربرد | درخواست | دسترسی | بدنه | نتیجه |
| --- | --- | --- | --- | --- |
| ثبت خدمت عادی با هدر Idempotency-Key | `POST /requests` | توکن | `serviceId, formData` | requestId و trackingCode و consulateId |
| پرونده‌های من | `GET /my/applications?page=1&pageSize=10` | توکن | `—` | items و total و pages |
| خط زمان پرونده | `GET /requests/progress?id={{requestId}}` | توکن | `—` | stages و percent و currentKey و events و missingDocs و pdfs و canProceedToPayment |
| چاپ پرونده | `GET /requests/form?id={{requestId}}` | توکن | `—` | HTML |
| چاپ فاکتور | `GET /requests/form?id={{requestId}}&part=invoice` | توکن | `—` | HTML |
| مسیرهای پاسپورت | `GET /passport/applications` | توکن | `—` | paths |
| پیش‌نویس پاسپورت | `POST /passport/applications` | توکن | `path, formData` | ۲۰۱ و id و trackingCode و missingDocuments و errors |
| تکمیل یا ارسال | `PATCH /passport/applications/{{requestId}}` | توکن | `formData, submit` | id و status یا نواقص |
| مدارک پرونده | `GET /documents?requestId={{requestId}}` | توکن | `—` | docs و checklist و ready |
| ارسال نسخهٔ جدید مدرک | `POST /documents` | توکن | `multipart file, requestId, category` | ۲۰۱ و id و version |
| مشاهده یا دانلود با حذف view | `GET /documents/{{documentId}}?view=1` | توکن | `—` | فایل |

### فرم رسمی

| کاربرد | درخواست | دسترسی | بدنه | نتیجه |
| --- | --- | --- | --- | --- |
| وضعیت فرم | `GET /requests/official?id={{requestId}}&status=1` | توکن | `—` | supported و photo و signature و blocked و tables و langs و formDocumentId |
| پیش‌نمایش زبان انتخابی | `GET /requests/official?id={{requestId}}&lang=dari` | توکن | `—` | HTML |
| تأیید عکس | `POST /requests/official` | توکن | `requestId, action, documentId, confirm` | ok |
| ثبت جدول | `POST /requests/official` | توکن | `requestId, action, rows` | ok |
| ثبت امضای دستی | `POST /requests/official` | توکن | `requestId, action, strokes, confirm` | ok و signedAt |
| پاک کردن امضا | `POST /requests/official` | توکن | `requestId, action` | ok |
| تولید PDF رسمی | `POST /requests/official` | توکن | `requestId, action, lang` | documentId و language و bytes |

### فاکتور و پرداخت

| کاربرد | درخواست | دسترسی | بدنه | نتیجه |
| --- | --- | --- | --- | --- |
| فهرست فاکتورها | `GET /invoices?trackingCode={{trackingCode}}` | عمومی | `—` | invoices |
| صدور یا استفادهٔ مجدد | `POST /invoices` | توکن | `trackingCode` | ۲۰۰ یا ۲۰۱ و number و convertedRial و lineItems و validUntil |
| قابلیت‌های پرداخت | `GET /pay` | عمومی | `—` | mode و bank و gatewayAvailable |
| اطلاعات حساب رسمی | `GET /pay/manual` | عمومی | `—` | enabled و bankName و accountNumber و iban |
| ثبت رسید دستی | `POST /pay/manual` | توکن | `multipart receipt, trackingCode, receiptRef, paidAt, bankName` | ۲۰۱ و reference و status و amountRial |
| پرداخت آنلاین | `POST /pay` | توکن | `trackingCode, paymentMethod` | reference و redirectUrl |
| آخرین نتیجه | `GET /pay?trackingCode={{trackingCode}}` | عمومی | `—` | payment یا null |
| مشخصات رسید | `GET /receipt?trackingCode={{trackingCode}}` | عمومی | `—` | receipt و payment و invoice |

### نوبت

| کاربرد | درخواست | دسترسی | بدنه | نتیجه |
| --- | --- | --- | --- | --- |
| نوبت‌های فعال | `GET /appointments` | توکن | `—` | آرایهٔ نوبت‌ها با id و reference |
| زمان آزاد | `GET /appointments/slots?consulateId={{consulateId}}&serviceId={{serviceId}}&days=7` | توکن | `—` | آرایهٔ بازه با id و remaining و startsAt و endsAt |
| پیشنهاد نوبت | `GET /appointments/recommend?consulateId={{consulateId}}&serviceId={{serviceId}}&period=ANY` | توکن | `—` | recommendations و امکان فیلتر preferredDate |
| رزرو برای پرونده | `POST /appointments` | توکن | `slotId, requestId` | ۲۰۱ و reference و startsAt و endsAt |
| جابه‌جایی در همان شعبه | `PATCH /appointments/{{appointmentId}}` | توکن | `slotId` | ok و زمان‌های تازه |
| لغو نوبت | `DELETE /appointments/{{appointmentId}}` | توکن | `—` | ok |
| برگهٔ امضاشده | `GET /appointments/{{appointmentId}}/slip` | توکن | `—` | HTML |

### احراز خدمت و بیومتریک

| کاربرد | درخواست | دسترسی | بدنه | نتیجه |
| --- | --- | --- | --- | --- |
| شروع احراز خدمت | `POST /requests/verification/session` | توکن | `serviceId, consent` | ۲۰۱ و sessionId و expiresAt |
| چالش FACE یا VOICE | `POST /requests/verification/challenge` | توکن | `sessionId, kind` | ۲۰۱ و checkId و challengeToken و prompt |
| شروع enrollment یا request | `POST /v1/biometric/challenges` | توکن | `purpose, consent` | ۲۰۱ و challengeId و phrase و nonce |
| ارسال تصویر | `PUT /v1/biometric/challenges/{{biometricId}}/face` | توکن | `multipart face` | ۲۰۲ و status |
| ارسال فایل صوتی | `PUT /v1/biometric/challenges/{{biometricId}}/phrase` | توکن | `multipart phrase` | ۲۰۲ و status |
| وضعیت ارائه‌دهنده | `GET /v1/biometric/challenges/{{biometricId}}` | توکن | `—` | status و در صورت انقضا reason |

### انتقال وجه

| کاربرد | درخواست | دسترسی | بدنه | نتیجه |
| --- | --- | --- | --- | --- |
| محاسبهٔ پیشنهادی | `GET /transfers?from=IRT&to=AFN&amount={{amount}}` | عمومی | `—` | fee و receive و rate |
| ثبت حواله برای بررسی | `POST /transfers` | توکن | `sendCur, receiveCur, amount, direction, idemKey, receiver, source, purpose` | ref و status |
