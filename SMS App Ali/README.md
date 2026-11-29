# پیام‌گارد (PayamGuard — نسخه آماده انتشار در فروشگاه‌ها)

اپلیکیشن پیامک پیش‌فرض و ضداسپم هوشمند فارسی و انگلیسی برای اندروید — **۱۰۰٪ آفلاین و بدون مجوز اینترنت**.

## آماده برای انتشار در گوگل پلی، کافه‌بازار و مایکت
- بدون `activity-alias` و بدون `SmsFallbackReceiver` (کاملاً منطبق با سیاست Default SMS Handler گوگل پلی و مارکت‌های ایرانی).
- فعال بودن `Minify` و `ShrinkResources` در نسخه Release.
- دارای **آیکون تطبیقی (Adaptive Icon)** با کیفیت بالا، فایل `store-assets/play-icon-512x512.png` و بنر `store-assets/feature-graphic-1024x500.png`.
- دارای صفحه حریم خصوصی دوزبانه در مسیر `docs/privacy-policy.html` (آماده فعال‌سازی روی GitHub Pages).

## راهنمای ساخت نسخه امضاشده Release (فایل AAB و APK) در گیت‌هاب
1. روی کامپیوتر یک کلید امضا بسازید:
   ```bash
   keytool -genkey -v -keystore release-keystore.jks -keyalg RSA -keysize 2048 -validity 10000 -alias payamguard
   ```
2. فایل کلید را به Base64 تبدیل کنید:
   - در لینوکس/مک: `base64 -w 0 release-keystore.jks`
   - در ویندوز (PowerShell): `[Convert]::ToBase64String([IO.File]::ReadAllBytes("release-keystore.jks"))`
3. در مخزن گیت‌هاب خود به مسیر **Settings > Secrets and variables > Actions** بروید و این ۴ مقدار را اضافه کنید:
   - `KEYSTORE_BASE64`
   - `KEYSTORE_PASSWORD`
   - `KEY_ALIAS` (مثلاً `payamguard`)
   - `KEY_PASSWORD`
4. پس از هر Push یا اجرای دستی در تب **Actions**، دو فایل خروجی آماده دانلود می‌شوند:
   - **`PayamGuard-GooglePlay-AAB`** (فایل `.aab` برای آپلود در Google Play Console)
   - **`PayamGuard-Store-Release-APK`** (فایل `.apk` امضاشده برای آپلود در کافه‌بازار و مایکت)
   *(اگر هنوز کلید امضا نساخته‌اید، ورک‌فلو به‌صورت خودکار `PayamGuard-Debug-APK` می‌سازد تا بتوانید سریع تست کنید.)*
