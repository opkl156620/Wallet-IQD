# دليل الإعداد — وصلين / Wallet-IQD (من هاتف أندرويد)

هذا الدليل يشرح بالضبط ما يجب إعداده في **Supabase** و **Cloudflare** قبل تفعيل أي
عمليات مالية حقيقية. كل خطوة قابلة للتنفيذ من متصفح هاتف أندرويد. لا تفعّل
`FINANCIAL_OPERATIONS_ENABLED` إلا بعد إكمال كل الخطوات واختبارها.

---

## 1) إنشاء حساب Supabase وإعداد المشروع

1. افتح متصفح الهاتف: <https://supabase.com> ثم **Sign up** (بريد + كلمة مرور).
2. **New project**: اسم المشروع `waslayn`، اختر إقليماً قريباً (مثل `eu-west` أو الأقرب)،
   وحدّد كلمة مرور قاعدة البيانات واحفظها في مدير كلمات المرور — لن تراها مجدداً.
3. انتظر جاهزية المشروع (دقيقتان تقريباً).

### 1.1 تطبيق مخطط قاعدة البيانات

1. من لوحة المشروع: **SQL Editor** ← **New query**.
2. انسخ محتوى `backend/supabase/migrations/001_initial.sql` والصقه ثم **Run**.
3. كرر الأمر مع `002_rpc.sql` ثم `003_security.sql` بنفس الترتيب.
4. يجب ألا تظهر أخطاء. (هذه الملفات موجودة في المستودع.)

### 1.2 إعدادات المصادقة

1. **Authentication** ← **Providers** ← **Email**: فعّل **Enable email provider**.
2. فعّل **Confirm email** (التأكيد الإلزامي قبل الدخول).
3. **Authentication** ← **Sign In Providers**: تأكد أن التسجيل المفتوح مفعّل.
4. **Authentication** ← **Policies**: لا تغيّر سياسات RLS التي أضفناها.

### 1.3 تفعيل MFA (للملاك فقط)

1. **Authentication** ← **Sign In Providers** ← **Phone** غير مطلوب.
2. **Authentication** ← **MFA**: فعّل **TOTP** (البرامج المصادقة).
3. هذا مطلوب فقط لحساب المالك — التطبيق العادي لا يستخدم MFA.

### 1.4 مفاتيح API

1. **Project Settings** ← **API**: انسخ:
   - `Project URL` ← هذا هو `SUPABASE_URL`.
   - `anon public` key ← هذا هو `SUPABASE_ANON_KEY` (عام، آمن للنشر في التطبيق).
   - `service_role` key ← **سري جداً**: استخدمه فقط في Cloudflare Workers، ولا تضعه في Git أو في APK.

---

## 2) إنشاء حساب المالك وتوثيقه

1. من الهاتف: افتح التطبيق بعد بنائه (أو صفحة التسجيل في لوحة Supabase:
   **Authentication** ← **Users** ← **Add user** ← أنشئ حساب المالك بنفسك).
2. سجّل دخول المالك من PWA الإدارة (خطوة 5) وفعّل TOTP من **Account** ← **MFA** ←
   **Enroll** ثم امسح رمز QR بتطبيق مصادقة (Google Authenticator أو Authy).
3. في **SQL Editor** نفّذ:

```sql
update public.profiles
   set role = 'owner', status = 'verified', is_activated = true
 where email = 'owner@example.com';
```

4. انسخ `id` (UUID) لحساب المالك من **Authentication** ← **Users** — هذا هو
   `OWNER_USER_ID` الذي سيُضبط في Cloudflare (خطوة 3.2).

---

## 3) Cloudflare Workers — نشر الـ API

1. افتح <https://dash.cloudflare.com> و أنشئ حساباً.
2. **Workers & Pages** ← **Create** ← **Create Worker** باسم `waslayn-api`.
3. في محرر الويب: احذف المحتوى الافتراضي والصق ملفات `backend/src/**` يدوياً **أو**
   (الأفضل) ارفع المشروع من GitHub: **Workers & Pages** ← **Create** ← **Pages/Workers from Git**
   واربط مستودع `Wallet-IQD` مع مجلد `backend`.
4. **Settings** ← **Variables and Secrets** أضف:

| الاسم | القيمة | نوعها |
|---|---|---|
| `SUPABASE_URL` | رابط المشروع من 1.4 | Variable |
| `SUPABASE_ANON_KEY` | مفتاح anon | Variable |
| `SUPABASE_SERVICE_ROLE_KEY` | مفتاح service_role | **Secret** |
| `OWNER_USER_ID` | UUID المالك من 2.4 | **Secret** |
| `APP_ENV` | `production` | Variable |
| `FINANCIAL_OPERATIONS_ENABLED` | `false` (إبقائه معطّلاً حتى الاختبار) | Variable |
| `KYC_ENABLED` | `true` | Variable |
| `REGISTRATION_ENABLED` | `true` | Variable |

5. **Deploy**. اختبر: افتح `https://waslayn-api.<account>.workers.dev/health` — يجب أن يعيد `{"ok":true,...}`.
6. (اختياري) ربط نطاق: **Workers & Pages** ← **Domains** ← أضف `api.waslayn.com`
   ثم فعّل `[[routes]]` في `wrangler.toml` واحذف التعليق.

> ⚠️ لا تضع أي سر في ملف `wrangler.toml` أو في Git. كل الأسرار عبر **Secret** فقط.

---

## 4) بناء التطبيق الأندرويد

1. في جذر المشروع أنشئ ملف `local.properties` (لا يُرفع إلى Git):

```
sdk.dir=/path/to/sdk
apiBaseUrl=https://waslayn-api.<account>.workers.dev
supabaseUrl=https://<project-ref>.supabase.co
supabaseAnonKey=<مفتاح anon>
```

2. شغّل GitHub Actions: **Actions** ← **Build Debug APK** ← **Run workflow** —
   أو ادفع أي تغيير على الفرع وسيُبنى تلقائياً.
3. نزّل الـ artifact `WASLAYN-debug-APK` وافتح ملف APK من الهاتف لتثبيته.
4. أول دخول: سجّل حساباً ← أكّد البريد ← ارفع مستندات التوثيق ← انتظر الموافقة
   من لوحة الإدارة ← فعّل الحساب برقم سري PIN.

---

## 5) نشر PWA الإدارة

1. افتح ملف `admin/config.js` في المستودع (عدّل محلياً فقط):

```js
window.WASLAYN_SUPABASE_URL = "https://<project-ref>.supabase.co";
window.WASLAYN_SUPABASE_ANON_KEY = "<مفتاح anon>";
window.WASLAYN_API_BASE = "https://waslayn-api.<account>.workers.dev";
```

2. **Workers & Pages** ← **Create** ← **Pages** ← ارفع مجلد `admin` كـ Direct Upload.
3. افتح الرابط من الهاتف ← **إضافة إلى الشاشة الرئيسية** (PWA).
4. سجّل دخول المالك ← أدخل رمز TOTP. إذا لم يظهر الشاشة، فالمستخدم ليس مالكاً
   أو لم يفعّل MFA — راجع خطوة 2.

---

## 6) قبل تفعيل العمليات المالية (قائمة تحقق أمان)

- [ ] كل الأسرار في Cloudflare Secrets فقط (وليس في Git أو APK).
- [ ] `FINANCIAL_OPERATIONS_ENABLED=false` حتى إتمام الاختبارات.
- [ ] اختبار التحويل على حسابات اختبار: رصيد كافٍ/غير كافٍ، انتهاء النية بعد 120 ثانية،
      منع التكرار بنفس المفتاح، PIN خاطئ.
- [ ] اختبار إيداع: رفع إثبات + موافقة مالك تُحاسب المحفظة مرة واحدة فقط.
- [ ] اختبار سحب: احتجاز، إلغاء قبل الصرف، تسوية نجاح/فشل.
- [ ] تأكد أن `ledger_debits == ledger_credits` في لوحة الإدارة.
- [ ] تفعيل MFA للمالك + مراجعة سجل التدقيق بانتظام.

عند التأكد فقط: غيّر `FINANCIAL_OPERATIONS_ENABLED` إلى `true` في Cloudflare ← **Deploy**.
