# دليل الإعداد والنشر — وصلين (WASLAYN) · مجاني بالكامل

> **القرار النهائي**: الباك إند بالكامل على Cloudflare مجاناً — Workers Free +
> D1 + Durable Objects (SQLite-backed). لا بطاقة دفع، لا دومين مدفوع، لا R2 ولا
> Email Sending إجباريّين. لا Supabase ولا Firebase ولا أي مزود خارجي.

## الخدمات المستخدمة والتكلفة

| الخدمة | الاستخدام | التكلفة |
|---|---|---|
| **Workers Free** | الـ API (`waslayn-api` على `workers.dev`) | مجاني — 100 ألف طلب/يوم |
| **D1** | قاعدة البيانات `waslayn-db` (معرّف: `d55c965a-5574-45d5-9440-9995e7be09ee`) | مجاني ضمن الحدود اليومية |
| **Durable Objects (SQLite-backed)** | حدّ الطلبات RateLimiter | مجاني ضمن Workers Free |
| R2 (اختياري لاحقاً) | مستندات KYC وإثباتات الإيداع | معطّل افتراضياً — يعود بدونه وبشكل آمن |
| Email Sending (اختياري لاحقاً) | تأكيد البريد | معطّل افتراضياً — لا يُتخطّى التحقق |

## 1) إعداد D1

1. من لوحة Cloudflare: **Workers & Pages ← D1 ← Create database**، الاسم
   `waslayn-db`. يجب أن يكون المعرّف مطابقاً للمعرّف في `backend/wrangler.toml`.
2. طبّق الهجرات من مجلد `backend` (أو من Cloudflare Git integration عند النشر):
   `0001_schema.sql`، `0002_indexes.sql`، `0003_seed.sql`، `0004_admin.sql`.

## 2) النشر عبر Cloudflare Git Integration

1. اربط المستودع في **Workers & Pages ← Create ← Pages/Workers ← Connect Git**.
2. Root directory: `backend` · Build command: `npm ci` (أو فارغ) ·
   Deploy command: `npx wrangler deploy`.
3. ربط D1: في إعدادات الـ Worker ← **Bindings ← D1 Database**، الاسم `DB` ومصدره
   `waslayn-db` (المعرّف أعلاه).
4. ربط Durable Object: عند أول نشر ينشئ `wrangler deploy` الـ DO تلقائياً
   (`RateLimiter`، SQLite-backed).

## 3) الأسرار (لا تُشارك في المحادثة)

في **Workers & Pages ← waslayn-api ← Settings ← Variables and Secrets**:

- `JWT_SECRET` (غير موثّق — يبقى فارغاً في الإصدار المجاني؛ التوكنات معتمدة على
  جلسات D1 معتمدة تشفيرياً).
- `OWNER_EMAIL` — بريد المالك فقط (يُستخدم للبوتستراب حساب المالك).
- `FINANCIAL_OPERATIONS_ENABLED=false` — تبقى العمليات المالية معطّلة حتى التحقق
  الكامل.
- `SITE_URL` — اختياري (رابط التطبيق).

## 4) تفعيل حساب المالك + MFA

1. سجّل حساباً جديداً من تطبيق العميل بالبريد `OWNER_EMAIL` — يحصل تلقائياً على
   دور `owner`.
2. افتح **تطبيق الإدارة الأصلي** (`admin-android`) وادخل بالبريد وكلمة المرور.
3. أكمل تفعيل **TOTP** (امسح رمز QR بتطبيق مصادقة)، ثم سجّل الدخول مجدداً مع
   رمز التحقق — لا دخول بدون رمز بعد التفعيل.
4. لا يوجد موقع إدارة ولا WebView — الإدارة من APK الأصلي فقط.

## 5) بناء APKs

- GitHub Actions: **Build Phase 1 Debug APK** (العميل) و**Build Admin APK**
  (الإدارة). كلاهما يبني `API_BASE_URL` من سرّ المستودع `API_BASE_URL`
  (قيمة `https://waslayn-api.<account>.workers.dev/`).
- بعد النشر، أعد بناء APKs ليتضمّن الرابط الصحيح ثم ركّبها على الأجهزة.

## 6) اختبار سريع

- `https://waslayn-api.<account>.workers.dev/health` → `{"ok":true,...}`
- تسجيل دخول المالك من تطبيق الإدارة بدون TOTP → يجب رفضه (401).
- مع TOTP → نجاح، و`/admin/dashboard` يعيد 200.

## ملاحظات حدودية (متبقية)

- التفعيل الكامل للعمليات المالية، إرسال البريد، ورفع الملفات يتطلب تقييماً
  منفصلاً (قد يحتاج خطة مدفوعة لاحقاً) — وتبقى معطّلة بشكل آمن حتى ذلك الحين.
- الأداء: التطبيق يستخدم Compose + Hilt + OkHttp، وتُبنى نسخ Release
  مستقبلاً بـ R8/ProGuard.
