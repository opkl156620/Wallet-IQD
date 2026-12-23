# حالة الإنتاج — وصلين / Wallet-IQD (V3.1)

آخر تحديث: 23 ديسمبر 2026. الفرع: `arena/1d76861e-wallet-iqd`.

> **المعمارية الحالية: Cloudflare فقط** (Workers + D1 + R2 + Durable Objects +
> Cloudflare Access). أُزيل Supabase بالكامل (لا اعتماديات، لا هجرات PostgreSQL،
> لا مفاتيح). المصادقة المخصّصة تعمل على Cloudflare: PBKDF2 + جلسات D1 + بريد
> تأكيد/استرجاع عبر Email Sending. الإدارة محمية بـ Access + MFA.

## ما تم بناؤه

### الباك إند (Cloudflare Workers)
- بوابة Hono (`backend/`) — `tsc` نظيف، 14 اختباراً ناجحاً، `wrangler deploy --dry-run` ناجح.
- مخطط D1 (SQLite) في `backend/migrations/` — تم التحقق منه فعلياً عبر `wrangler d1 execute --local`.
- اختبار محلي حي (`wrangler dev`): تسجيل → تأكيد بريد → دخول → `/profile/me` محمي،
  و`/admin/dashboard` مرفوض بدون Access JWT.
- محرك مالي على D1: معاملة واحدة (batch) لكل عملية، دفتر مزدوج، إيديومبوتينسي،
  فحوصات الرصيد المتاح فقط. Durable Object للحدّ من المحاولات.

### PWA الإدارة
- `admin/` — بوابة Cloudflare Access + MFA، بلا أي مكتبة خارجية. نظرة عامة وتوافق
  دفتر الأستاذ، التوثيق، الإيداعات، السحوبات، المستخدمون، المنتجات، الرسوم، الدعم، التدقيق.
- ملفات KYC تُبث من R2 عبر الـ Worker فقط (لا روابط عامة).

### تطبيق الأندرويد
- بلا أي إعدادات Supabase؛ يعتمد فقط على `API_BASE_URL`.
- إعادة تصميم إنتاجية كاملة (شاشات حقيقية عبر الـ API، رصيد متحرك، QR استلام).
- CI: بناء APK ناجح (run 51423165266) وBackend CI أخضر.

## ما لم يُختبر بعد (يتطلب حساب Cloudflare حقيقي)

- لم يُنشر Worker فعلياً بعد، ولم تُطبَّق الهجرات على D1 بعيد.
- لم تُختبر Cloudflare Access + MFA فعلياً، ولا Email Sending.
- `FINANCIAL_OPERATIONS_ENABLED=false` — لا عمليات مالية حية مفعّلة.
- قنوات الإيداع والسحب معطّلة افتراضياً (يُفعّلها المالك من لوحة الإدارة).
- الأداء على جهاز فعلي (60/120Hz) لم يُقَس بعد.

## خطوات المالك التالية

راجع `docs/SETUP-AR.md` خطوة بخطوة من الهاتف: حساب Cloudflare ← D1 ← R2 ←
النشر عبر GitHub Actions ← Access + MFA ← البريد ← PWA الإدارة ← APK ←
اختبارات التحقق ثم تفعيل العمليات المالية فقط بعد اجتياز قائمة التحقق.
