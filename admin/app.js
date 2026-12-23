// WASLAYN Admin PWA — owner-only, protected by Cloudflare Access + MFA.
// The browser sends the Access session cookie automatically (credentials:
// "include"); the Worker verifies the Cf-Access-Jwt-Assertion server-side.
// All financial state changes go through the Worker admin API and D1
// transactions — the PWA never touches balances directly.
const API_BASE = window.WASLAYN_API_BASE ?? "";

const $ = (id) => document.getElementById(id);
const fmt = (n) => Number(n ?? 0).toLocaleString("en-US");

async function api(path, options = {}) {
  const res = await fetch(`${API_BASE}${path}`, {
    credentials: "include",
    ...options,
    headers: { "Content-Type": "application/json", ...(options.headers || {}) },
  });
  if (res.status === 401 || res.status === 403) {
    showGate("غير مصرّح — سجّل الدخول عبر Cloudflare Access أولاً.");
    throw new Error("Access required");
  }
  const json = await res.json().catch(() => ({}));
  if (!res.ok) throw new Error(json?.error?.message || `HTTP ${res.status}`);
  return json;
}

function toast(msg) {
  const el = $("toast"); el.textContent = msg; el.hidden = false;
  setTimeout(() => (el.hidden = true), 3000);
}

function showGate(message) {
  $("view-dashboard").hidden = true;
  $("view-gate").hidden = false;
  $("owner-badge").classList.add("hidden");
  if (message) { $("gate-error").textContent = message; $("gate-error").hidden = false; }
}

async function showDashboard() {
  $("view-gate").hidden = true;
  $("view-dashboard").hidden = false;
  $("owner-badge").classList.remove("hidden");
  await refreshAll();
}

$("retry-btn").addEventListener("click", () => {
  $("gate-error").hidden = true;
  // Probe the API; Access will redirect the browser to login if needed.
  api("/admin/dashboard").then(showDashboard).catch(() => undefined);
});

document.querySelectorAll(".tabs button").forEach((btn) => {
  btn.addEventListener("click", () => {
    document.querySelectorAll(".tabs button").forEach((b) => b.classList.remove("active"));
    btn.classList.add("active");
    document.querySelectorAll("[data-panel]").forEach((p) => (p.hidden = p.dataset.panel !== btn.dataset.tab));
    refreshAll();
  });
});

async function refreshAll() {
  const tasks = [loadOverview, loadKyc, loadDeposits, loadWithdrawals, loadUsers, loadProducts, loadFees, loadSupport, loadAudit];
  await Promise.allSettled(tasks.map((t) => t()));
}

async function loadOverview() {
  const d = await api("/admin/dashboard");
  $("overview-cards").innerHTML = [
    ["المحافظ", fmt(d.wallets.count)],
    ["متاح (د.ع)", fmt(d.wallets.total_available)],
    ["محجوز (د.ع)", fmt(d.wallets.total_reserved)],
    ["طلبات التوثيق", fmt(d.queues.pending_kyc)],
    ["إيداعات معلقة", fmt(d.queues.pending_deposits)],
    ["سحوبات معلقة", fmt(d.queues.pending_withdrawals)],
    ["عمليات مكتملة", fmt(d.completed_operations)],
    ["العمليات المالية", d.financial_enabled ? "مفعّلة" : "معطّلة"],
  ].map(([label, value]) => `<div class="stat"><b>${value}</b><span>${label}</span></div>`).join("");
  $("recon").innerHTML = `<div class="row"><span>مدين/دائن</span><b>${fmt(d.ledger_debits)} / ${fmt(d.ledger_credits)}</b></div>
    <div class="row"><span>متوازن</span><b>${d.ledger_balanced ? "نعم" : "لا"}</b></div>`;
}

async function loadKyc() {
  const { requests } = await api("/admin/kyc/queue");
  $("kyc-list").innerHTML = requests.length ? requests.map((r) => `
    <div class="row">
      <div><b>${r.profiles?.full_name ?? ""}</b><div class="meta">${r.profiles?.email ?? ""} • ${new Date(r.created_at).toLocaleString()}</div></div>
      <div>
        <button class="btn primary sm" onclick="kycAction('${r.id}','approve')">موافقة</button>
        <button class="btn danger sm" onclick="kycAction('${r.id}','reject')">رفض</button>
        <button class="btn sm" onclick="kycAction('${r.id}','request-correction')">طلب تصحيح</button>
      </div>
    </div>`).join("") : '<p class="muted">لا طلبات معلّقة.</p>';
}
window.kycAction = async (id, action) => {
  const reason = action === "approve" ? "" : prompt("سبب القرار (إلزامي):") || "";
  if (action !== "approve" && !reason) return;
  try { await api(`/admin/kyc/${id}/${action}`, { method: "POST", body: JSON.stringify({ reason }) }); toast("تم"); refreshAll(); }
  catch (e) { toast(e.message); }
};

async function loadDeposits() {
  const { deposits } = await api("/admin/deposits/queue");
  $("deposit-list").innerHTML = deposits.length ? deposits.map((d) => `
    <div class="row">
      <div><b>${fmt(d.amount)} د.ع</b><div class="meta">${d.profiles?.email ?? ""} • ${new Date(d.created_at).toLocaleString()}</div></div>
      <div>
        <button class="btn primary sm" onclick="depositAction('${d.id}','approve')">موافقة</button>
        <button class="btn danger sm" onclick="depositAction('${d.id}','reject')">رفض</button>
      </div>
    </div>`).join("") : '<p class="muted">لا إيداعات معلّقة.</p>';
}
window.depositAction = async (id, action) => {
  const reason = action === "approve" ? "" : prompt("سبب الرفض (إلزامي):") || "";
  if (action !== "approve" && !reason) return;
  try { await api(`/admin/deposits/${id}/${action}`, { method: "POST", body: JSON.stringify({ reason }) }); toast("تم"); refreshAll(); }
  catch (e) { toast(e.message); }
};

async function loadWithdrawals() {
  const { withdrawals } = await api("/admin/withdrawals/queue");
  $("withdrawal-list").innerHTML = withdrawals.length ? withdrawals.map((w) => `
    <div class="row">
      <div><b>${fmt(w.amount)} د.ع</b><div class="meta">${w.destination} • ${w.status} • ${new Date(w.created_at).toLocaleString()}</div></div>
      <div>
        <button class="btn sm" onclick="payoutStart('${w.id}')">بدء الصرف</button>
        <button class="btn primary sm" onclick="settle('${w.id}','success')">نجاح</button>
        <button class="btn danger sm" onclick="settle('${w.id}','failed')">فشل</button>
      </div>
    </div>`).join("") : '<p class="muted">لا سحوبات معلّقة.</p>';
}
window.payoutStart = async (id) => { try { await api(`/admin/withdrawals/${id}/start-payout`, { method: "POST" }); toast("بدأ الصرف"); refreshAll(); } catch (e) { toast(e.message); } };
window.settle = async (id, outcome) => { try { await api(`/admin/withdrawals/${id}/settle`, { method: "POST", body: JSON.stringify({ outcome }) }); toast("تم التسوية"); refreshAll(); } catch (e) { toast(e.message); } };

async function loadUsers() {
  const { users } = await api("/admin/users");
  $("user-list").innerHTML = users.map((u) => `
    <div class="row">
      <div><b>${u.full_name}</b><div class="meta">${u.email} • ${u.status} ${u.wallet_number ? "• " + u.wallet_number : ""}</div></div>
      <div>
        <button class="btn sm" onclick="userAction('${u.id}','verify-email')">تأكيد البريد</button>
        <button class="btn sm" onclick="userStatus('${u.id}')">تعليق/تفعيل</button>
      </div>
    </div>`).join("") || '<p class="muted">لا مستخدمين.</p>';
}
window.userAction = async (id, action) => { try { await api(`/admin/users/${id}/${action}`, { method: "POST" }); toast("تم"); refreshAll(); } catch (e) { toast(e.message); } };
window.userStatus = async (id) => {
  const next = confirm("تعليق الحساب؟ (إلغاء = تفعيل)") ? "suspended" : "verified";
  try { await api(`/admin/users/${id}`, { method: "PATCH", body: JSON.stringify({ status: next }) }); toast("تم"); refreshAll(); }
  catch (e) { toast(e.message); }
};

async function loadProducts() {
  const { products } = await api("/admin/products");
  $("product-list").innerHTML = products.map((p) => `
    <div class="row"><div><b>${p.title_ar}</b><div class="meta">${p.type} • ${fmt(p.price)} د.ع</div></div>
    <label style="margin:0"><input type="checkbox" ${p.is_active ? "checked" : ""} onchange="toggleProduct('${p.id}', this.checked)" style="width:auto" /> مفعّل</label></div>`).join("");
}
window.toggleProduct = async (id, active) => { try { await api(`/admin/products/${id}`, { method: "PATCH", body: JSON.stringify({ is_active: active }) }); toast("تم"); } catch (e) { toast(e.message); } };

async function loadFees() {
  const { fees } = await api("/admin/fees");
  $("fee-list").innerHTML = fees.map((f) => `<div class="row"><span>${f.service} — ${f.kind} ${f.fixed_amount ? `(${fmt(f.fixed_amount)})` : ""}${f.percent ? `(${f.percent}%)` : ""}</span><span>${f.is_active ? "مفعّلة" : "معطّلة"}</span></div>`).join("") || '<p class="muted">لا رسوم.</p>';
}

async function loadSupport() {
  const { tickets } = await api("/admin/support/tickets");
  $("support-list").innerHTML = tickets.map((t) => `
    <div class="row"><div><b>${t.title}</b><div class="meta">${t.category} • ${t.status}</div></div>
    <button class="btn sm" onclick="replyTicket('${t.id}')">رد</button></div>`).join("") || '<p class="muted">لا تذاكر.</p>';
}
window.replyTicket = async (id) => {
  const message = prompt("نص الرد:") || "";
  if (!message) return;
  try { await api(`/admin/support/tickets/${id}/reply`, { method: "POST", body: JSON.stringify({ message }) }); toast("أُرسل الرد"); refreshAll(); }
  catch (e) { toast(e.message); }
};

async function loadAudit() {
  const { audit } = await api("/admin/audit");
  $("audit-list").innerHTML = audit.map((a) => `<div class="row"><span>${a.action}</span><span class="meta">${new Date(a.created_at).toLocaleString()}</span></div>`).join("") || '<p class="muted">فارغ.</p>';
}

// Boot: try the API; Access redirects the browser if unauthenticated.
api("/admin/dashboard").then(showDashboard).catch(() => showGate());
