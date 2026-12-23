// WASLAYN Admin PWA — owner-only. Talks to the Cloudflare Worker admin API
// with the owner's Supabase access token. All financial state changes are
// executed server-side via RPCs; the PWA never touches balances directly.
const SUPABASE_URL = window.WASLAYN_SUPABASE_URL;
const SUPABASE_ANON_KEY = window.WASLAYN_SUPABASE_ANON_KEY;
const API_BASE = window.WASLAYN_API_BASE ?? "";
const supabaseClient = window.supabase.createClient(SUPABASE_URL, SUPABASE_ANON_KEY);

const $ = (id) => document.getElementById(id);
const fmt = (n) => Number(n ?? 0).toLocaleString("en-US");

async function api(path, options = {}) {
  const { data } = await supabaseClient.auth.getSession();
  const token = data.session?.access_token;
  if (!token) throw new Error("Session expired");
  const res = await fetch(`${API_BASE}${path}`, {
    ...options,
    headers: { Authorization: `Bearer ${token}`, "Content-Type": "application/json", ...(options.headers || {}) },
  });
  const json = await res.json().catch(() => ({}));
  if (!res.ok) throw new Error(json?.error?.message || `HTTP ${res.status}`);
  return json;
}

function toast(msg) {
  const el = $("toast"); el.textContent = msg; el.hidden = false;
  setTimeout(() => (el.hidden = true), 3000);
}

async function showDashboard() {
  $("view-login").hidden = true;
  $("view-dashboard").hidden = false;
  $("logout-btn").classList.remove("hidden");
  $("owner-badge").classList.remove("hidden");
  await refreshAll();
}

async function checkSession() {
  const { data } = await supabaseClient.auth.getSession();
  if (!data.session) return;
  // MFA is mandatory: aal must be aal2 before the dashboard opens.
  if (data.session.user?.aal !== "aal2") {
    $("mfa-block").hidden = false;
    return;
  }
  showDashboard();
}

$("login-form").addEventListener("submit", async (e) => {
  e.preventDefault();
  $("login-error").hidden = true;
  const { data, error } = await supabaseClient.auth.signInWithPassword({
    email: $("email").value, password: $("password").value,
  });
  if (error) { $("login-error").textContent = error.message; $("login-error").hidden = false; return; }
  if (data.session?.user?.aal !== "aal2") {
    $("mfa-block").hidden = false;
    return;
  }
  showDashboard();
});

$("mfa-form").addEventListener("submit", async (e) => {
  e.preventDefault();
  $("mfa-error").hidden = true;
  const { data: factors } = await supabaseClient.auth.mfa.listFactors();
  const totp = factors?.totp?.find((f) => f.status === "verified");
  if (!totp) { $("mfa-error").textContent = "لم يتم تفعيل TOTP بعد."; $("mfa-error").hidden = false; return; }
  const { data: challenge } = await supabaseClient.auth.mfa.challenge({ factorId: totp.id });
  const { data, error } = await supabaseClient.auth.mfa.verify({
    factorId: totp.id, challengeId: challenge.id, code: $("mfa-code").value.trim(),
  });
  if (error || data.session?.user?.aal !== "aal2") {
    $("mfa-error").textContent = "رمز غير صحيح."; $("mfa-error").hidden = false; return;
  }
  showDashboard();
});

$("logout-btn").addEventListener("click", async () => {
  await supabaseClient.auth.signOut();
  location.reload();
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
  const tasks = [loadOverview, loadKyc, loadDeposits, loadWithdrawals, loadProducts, loadFees, loadSupport, loadAudit];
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

checkSession();
