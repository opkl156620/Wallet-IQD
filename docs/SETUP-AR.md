# دليل الإعداد — وصلين / Wallet-IQD (Cloudflare فقط، من هاتف أندرويد)

> **القرار النهائي**: الباك إند بالكامل على Cloudflare — Workers + D1 + R2 + Durable
> Objects + Cloudflare Access (MFA). لا Supabase ولا Firebase ولا أي مزود خارجي.
> لا تفعّل `FINANCIAL_OPERATIONS_ENABLED` إلا بعد إكمال كل الخطوات واختبارها.
> لا تشارك أي أسرار (API Tokens، كلمات مرور) في المحادثة أبداً — أدخلها فقط في
> لوحة Cloudflare أو في أسرار المستودع.

---

## 1) الخدمات المطلوبة والتكاليف التقريبية

| الخدمة | الاستخدام في وصلين | التكلفة التقريبية |
|---|---|---|
| **Workers** | الـ API كاملاً | مجاني: 100 ألف طلب/يوم. الخطة المدفوعة $5/شهر (موصى بها للاستقرار) |
| **D1** | قاعدة البيانات والحسابات | مجاني: 5GB تخزين + قراءات يومية سخية. مدفوع: $0.001 لكل 1000 صف مقروء فوق الحد المجاني |
| **R2** | مستندات KYC وإثباتات الإيداع (خاصة) | $0.015/GB/شهر تخزين، **مخرجات مجانية**، 1M عملية Class A و10M Class B مجاناً شهرياً |
| **Durable Objects** | الحد من محاولات المصادقة (Rate Limiting) | يتطلب Workers Paid ($5/شهر): $0.15 لكل مليون طلب + $12.50 لكل مليون GB-ثانية |
| **Email Sending** | تأكيد البريد وآلية استرجاع كلمة المرور | مجاني حتى 3000 بريد/يوم (حسب الأسعار المعلنة) |
| **Zero Trust Access** | حماية PWA الإدارة + MFA | مجاني حتى 50 مستخدماً |
| **DNS / Pages** | نطاقات `api.` و `admin.` | مجاني |

*الأسعار من لوحات أسعار Cloudflare وقت كتابة الدليل؛ قد تتغير — تحقق منها قبل الدفع.*

---

## 2) إنشاء الحساب وربط النطاق

1. افتح <https://dash.cloudflare.com> من هاتفك وأنشئ حساباً.
2. أضف النطاق (مثل `waslayn.com`) وفعّل الـ DNS. إذا كان النطاق موجوداً لدى موفّر آخر،
   غيّر السجلات (NS) إلى سجلات Cloudflare التي تظهر لك — ستصلك رسالة تأكيد.
3. من القائمة الجانبية: **Workers & Pages** — هذه هي نقطة الدخول لكل ما يلي.

---

## 3) إنشاء قاعدة البيانات D1

1. **Workers & Pages** ← **D1** ← **Create database**: الاسم `waslayn-db`.
2. انسخ `Database ID` — ستحتاجه في `backend/wrangler.toml` (سطر `database_id`).
3. لا تطبّق الهجرات يدوياً من الهاتف؛ استخدم **GitHub Actions** (الخطوة 7) أو أوامر
   `wrangler` من جهاز كمبيوتر لاحقاً. الهجرات موجودة في `backend/migrations/`.

---

## 4) إنشاء Bucket التخزين R2

1. **Workers & Pages** ← **R2** ← **Create bucket**: الاسم `waslayn-files`.
2. اتركه **خاصاً** (لا تفعّل Public Access) — الملفات تُقرأ فقط عبر الـ Worker بعد
   التحقق من الصلاحيات.

---

## 5) نشر الـ API (Worker)

### 5.1 إعداد `wrangler.toml`

في مستودع المشروع، ملف `backend/wrangler.toml` يحتوي كل ما يلزم. عدّل فقط:
- `database_id` بقيمة الخطوة 3.
- `OWNER_EMAIL` ببريدك (المالك الوحيد).
- `SITE_URL` بالرابط العام للتطبيق.
- `ACCESS_TEAM_DOMAIN` و `ACCESS_AUD` (من الخطوة 6).

### 5.2 النشر من GitHub Actions (من الهاتف)

1. في GitHub ← المستودع ← **Settings** ← **Secrets and variables** ← **Actions** ←
   **New repository secret**:
   - `CLOUDFLARE_ACCOUNT_ID`: من لوحة Cloudflare (أعلى اليمين ← Account ID).
   - `CLOUDFLARE_API_TOKEN`: من <https://dash.cloudflare.com/profile/api-tokens> ←
     أنشئ **Custom token** بصلاحيات: `Account → Workers Scripts: Edit`،
     `Account → D1: Edit`، `Account → R2: Edit`، `User → User Details: Read`.
2. **Actions** ← **Deploy Backend (Cloudflare Workers)** ← **Run workflow**.
3. اختبر: افتح `https://waslayn-api.<account>.workers.dev/health` — يجب أن يعيد `{"ok":true,...}`.
4. (اختياري) ربط النطاق: فعّل `[[routes]]` في `wrangler.toml` بنمط `api.waslayn.com`
   ثم أعد النشر.

### 5.3 إعدادات الـ Worker المطلوبة

- `FINANCIAL_OPERATIONS_ENABLED = "false"` — إبقائه معطّلاً حتى الاختبار الكامل.
- `KYC_ENABLED = "true"`، `REGISTRATION_ENABLED = "true"`.
- لا أسرار في الملف — كل الربط عبر Bindings (D1/R2/DO/Email).

---

## 6) Cloudflare Access + MFA (للوحة الإدارة)

1. **Zero Trust** ← **Access** ← **Applications** ← **Add application** ← **Self-hosted**:
   - الاسم: `WASLAYN Admin`، النطاق: `admin.waslayn.com/*`.
   - Policy: **Email** (أو One-Time PIN) + فعّل **MFA** (Additional authentication):
     اختر **One-time PIN** أو مزود OIDC يدعم MFA.
   - انسخ **Application Audience Tag (AUD)** وضعها في `ACCESS_AUD`.
2. أعد نفس الشيء للنطاق `api.waslayn.com/admin/*` بنفس السياسة (حتى تصل كوكي Access
   و `Cf-Access-Jwt-Assertion` إلى الـ API).
3. انسخ **Team Domain** (مثل `waslayn.cloudflareaccess.com`) وضعها في `ACCESS_TEAM_DOMAIN`.
4. أعد نشر الـ Worker. الدخول إلى PWA الإدارة سيعيدك إلى صفحة Access؛ بعد التحقق
   بخطوتين، ستظهر اللوحة.
5. **تأكيد حساب المالك**: من تطبيق الأندرويد سجّل حساباً ببريد `OWNER_EMAIL`، أكّد
   البريد، ثم من **Zero Trust** ← **Users** تأكد أن الحساب مسجّل. دور `owner` يُمنح
   من لوحة الإدارة بعد أول دخول (أو عبر تعديل مباشر في D1 من جهاز كمبيوتر).

---

## 7) تفعيل البريد (Email Sending)

1. **Workers & Pages** ← **Email Sending** ← فعّل الخدمة وربط النطاق `waslayn.com`.
2. أضف سجل SPF/DKIM الذي يعرضه Cloudflare.
3. في `wrangler.toml` ربط `[[send_email]]` موجود مسبقاً — أعد النشر.
4. تأكيد البريد وآلية الاسترجاع ستعملان تلقائياً. قبل تفعيل البريد، يمكنك تأكيد
   حسابات الاختبار يدوياً من لوحة الإدارة (زر «تأكيد البريد»).

---

## 8) نشر PWA الإدارة

1. في ملف `admin/config.js` ضع `WASLAYN_API_BASE` برابط الـ API.
2. **Workers & Pages** ← **Pages** ← **Create project** ← ارفع مجلد `admin`
   (Direct Upload). النطاق: `admin.waslayn.com`.
3. افتح الرابط من الهاتف ← **إضافة إلى الشاشة الرئيسية**.

---

## 9) بناء تطبيق الأندرويد

1. في جذر المشروع أنشئ ملف `local.properties` (لا يُرفع إلى Git):

```
sdk.dir=/path/to/sdk
apiBaseUrl=https://api.waslayn.com
```

2. **Actions** ← **Build Debug APK** ← **Run workflow** أو ادفع أي تغيير.
3. نزّل الـ artifact `WASLAYN-debug-APK` وثبّته من الهاتف.
4. التدفق: تسجيل ← تأكيد البريد ← رفع مستندات التوثيق ← موافقة من لوحة الإدارة ←
   تفعيل الحساب برقم سري PIN.

---

## 10) قبل تفعيل العمليات المالية (قائمة تحقق)

- [ ] كل الربط عبر Bindings؛ لا أسرار في Git أو في APK.
- [ ] `FINANCIAL_OPERATIONS_ENABLED=false` حتى إتمام الاختبارات.
- [ ] اختبار تحويل: رصيد كافٍ/غير كافٍ، انتهاء النية بعد 120 ثانية، منع التكرار، PIN خاطئ.
- [ ] اختبار إيداع: رفع إثبات + موافقة مالك تُحاسب المحفظة مرة واحدة.
- [ ] اختبار سحب: احتجاز، إلغاء قبل الصرف، تسوية نجاح/فشل.
- [ ] `ledger_debits == ledger_credits` في لوحة الإدارة.
- [ ] Access + MFA مفعّلان على `admin.` و `api./admin/*`.
- [ ] Durable Objects مفعّلة (Workers Paid) وRate Limiting يعمل.

عند التأكد فقط: غيّر `FINANCIAL_OPERATIONS_ENABLED` إلى `true` في `wrangler.toml`
وأعد النشر من GitHub Actions.
