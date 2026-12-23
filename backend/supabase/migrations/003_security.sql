-- Row Level Security: customers read only their own rows; all writes go
-- through the Worker using the service_role key (RLS bypassed server-side).
alter table public.profiles enable row level security;
alter table public.wallets enable row level security;
alter table public.kyc_requests enable row level security;
alter table public.kyc_documents enable row level security;
alter table public.channels enable row level security;
alter table public.fee_rules enable row level security;
alter table public.operations enable row level security;
alter table public.transfer_intents enable row level security;
alter table public.ledger_entries enable row level security;
alter table public.deposits enable row level security;
alter table public.withdrawal_destinations enable row level security;
alter table public.withdrawals enable row level security;
alter table public.products enable row level security;
alter table public.product_codes enable row level security;
alter table public.price_offers enable row level security;
alter table public.orders enable row level security;
alter table public.order_items enable row level security;
alter table public.notifications enable row level security;
alter table public.support_tickets enable row level security;
alter table public.ticket_messages enable row level security;
alter table public.audit_log enable row level security;

create policy "profiles self" on public.profiles
  for select using (auth.uid() = id);
create policy "wallets self" on public.wallets
  for select using (auth.uid() = user_id);
create policy "kyc_requests self" on public.kyc_requests
  for select using (auth.uid() = user_id);
create policy "kyc_documents self" on public.kyc_documents
  for select using (auth.uid() = user_id);
create policy "channels read" on public.channels
  for select using (true);
create policy "fee_rules read" on public.fee_rules
  for select using (is_active);
create policy "operations self" on public.operations
  for select using (auth.uid() = actor_id);
create policy "transfer_intents self" on public.transfer_intents
  for select using (auth.uid() = sender_id);
create policy "ledger_entries self" on public.ledger_entries
  for select using (auth.uid() = user_id);
create policy "deposits self" on public.deposits
  for select using (auth.uid() = user_id);
create policy "withdrawal_destinations self" on public.withdrawal_destinations
  for select using (auth.uid() = user_id);
create policy "withdrawals self" on public.withdrawals
  for select using (auth.uid() = user_id);
create policy "products read" on public.products
  for select using (is_active);
create policy "product_codes none" on public.product_codes
  for select using (false);
create policy "price_offers self" on public.price_offers
  for select using (auth.uid() = user_id);
create policy "orders self" on public.orders
  for select using (auth.uid() = user_id);
create policy "order_items self" on public.order_items
  for select using (exists (select 1 from public.orders o where o.id = order_id and o.user_id = auth.uid()));
create policy "notifications self" on public.notifications
  for select using (auth.uid() = user_id);
create policy "support_tickets self" on public.support_tickets
  for select using (auth.uid() = user_id);
create policy "ticket_messages self" on public.ticket_messages
  for select using (exists (select 1 from public.support_tickets t where t.id = ticket_id and t.user_id = auth.uid()));
create policy "audit_log none" on public.audit_log
  for select using (false);

-- Private Storage buckets (documents & proofs). No public URLs; only the
-- Worker (service_role) uploads, and signed URLs are issued by the owner.
insert into storage.buckets (id, name, public)
  values ('kyc-documents', 'kyc-documents', false),
         ('deposit-proofs', 'deposit-proofs', false)
  on conflict (id) do nothing;

create policy "kyc storage owner upload" on storage.objects
  for insert to authenticated with check (
    bucket_id = 'kyc-documents' and auth.uid()::text = (storage.foldername(name))[1]
  );
create policy "deposit proofs owner upload" on storage.objects
  for insert to authenticated with check (
    bucket_id = 'deposit-proofs' and auth.uid()::text = (storage.foldername(name))[1]
  );
create policy "kyc storage owner read" on storage.objects
  for select to authenticated using (
    bucket_id = 'kyc-documents' and auth.uid()::text = (storage.foldername(name))[1]
  );

-- Safe demo seed: no balances, only disabled channels and zero fees.
insert into public.channels (code, name_ar, name_en, kind, is_enabled, sort_order)
  values
    ('cash_deposit', 'إيداع نقدي', 'Cash deposit', 'deposit', false, 1),
    ('bank_transfer', 'تحويل مصرفي', 'Bank transfer', 'deposit', false, 2),
    ('ibn_laith', 'شباك إبن ليث', 'Ibn Laith window', 'withdrawal', false, 1),
    ('bank_payout', 'حوالة مصرفية', 'Bank payout', 'withdrawal', false, 2)
  on conflict (code) do nothing;

insert into public.fee_rules (service, kind, is_active)
  values ('transfer', 'zero', true),
         ('deposit', 'zero', true),
         ('withdrawal', 'zero', true),
         ('order', 'zero', true);
