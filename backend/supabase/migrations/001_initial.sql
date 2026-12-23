-- WASLAYN / Wallet-IQD — initial schema (V3.1).
-- Apply in the Supabase SQL editor, in order. No real data is seeded.
create extension if not exists pgcrypto;
create extension if not exists "uuid-ossp";

create type profile_role as enum ('customer', 'owner');
create type profile_status as enum ('pending_kyc', 'verified', 'rejected', 'suspended');
create type kyc_status as enum ('pending', 'under_review', 'approved', 'rejected', 'correction_requested');
create type channel_kind as enum ('deposit', 'withdrawal');
create type fee_kind as enum ('zero', 'fixed', 'percent');
create type operation_kind as enum ('transfer', 'deposit', 'withdrawal', 'order');
create type operation_status as enum ('pending', 'completed', 'failed', 'cancelled');
create type deposit_status as enum ('awaiting_proof', 'pending_review', 'approved', 'rejected');
create type withdrawal_status as enum ('held', 'payout_in_progress', 'settled', 'failed_released', 'cancelled');
create type product_type as enum ('code', 'manual_service');
create type order_status as enum ('paid', 'fulfilled', 'failed');

create sequence if not exists wallet_number_seq start 100000000001;

create table public.profiles (
  id uuid primary key references auth.users (id) on delete cascade,
  email text not null,
  full_name text not null,
  role profile_role not null default 'customer',
  status profile_status not null default 'pending_kyc',
  wallet_number text unique,
  is_activated boolean not null default false,
  pin_hash text,
  recovery_code_hash text,
  biometric_enabled boolean not null default false,
  device_id text,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create table public.wallets (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null unique references public.profiles (id) on delete cascade,
  wallet_number text not null unique,
  available bigint not null default 0 check (available >= 0),
  reserved bigint not null default 0 check (reserved >= 0),
  currency text not null default 'IQD',
  updated_at timestamptz not null default now()
);

create table public.kyc_requests (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references public.profiles (id) on delete cascade,
  status kyc_status not null default 'pending',
  submitted_at timestamptz,
  reviewed_at timestamptz,
  reviewed_by uuid,
  rejection_reason text,
  created_at timestamptz not null default now()
);

create table public.kyc_documents (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references public.profiles (id) on delete cascade,
  kind text not null check (kind in ('id_front', 'id_back', 'selfie')),
  storage_path text not null,
  mime_type text not null,
  created_at timestamptz not null default now()
);

create table public.channels (
  id uuid primary key default gen_random_uuid(),
  code text not null unique,
  name_ar text not null,
  name_en text not null,
  kind channel_kind not null,
  is_enabled boolean not null default false,
  min_amount bigint,
  max_amount bigint,
  instructions text,
  sort_order int not null default 0,
  created_at timestamptz not null default now()
);

create table public.fee_rules (
  id uuid primary key default gen_random_uuid(),
  service text not null check (service in ('transfer', 'deposit', 'withdrawal', 'order')),
  kind fee_kind not null default 'zero',
  fixed_amount bigint default 0,
  percent numeric(6, 2) default 0,
  is_active boolean not null default true,
  created_at timestamptz not null default now()
);

create table public.operations (
  id uuid primary key default gen_random_uuid(),
  kind operation_kind not null,
  actor_id uuid not null references public.profiles (id),
  status operation_status not null default 'pending',
  amount bigint not null check (amount > 0),
  fee bigint not null default 0 check (fee >= 0),
  reference text not null unique,
  idempotency_key text not null unique,
  payload jsonb not null default '{}'::jsonb,
  created_at timestamptz not null default now(),
  completed_at timestamptz
);

create table public.transfer_intents (
  id uuid primary key default gen_random_uuid(),
  sender_id uuid not null references public.profiles (id),
  recipient_wallet_id uuid not null references public.wallets (id),
  recipient_number text not null,
  amount bigint not null check (amount > 0),
  fee bigint not null default 0,
  status text not null default 'pending' check (status in ('pending', 'confirmed', 'expired', 'cancelled')),
  expires_at timestamptz not null default (now() + interval '120 seconds'),
  created_at timestamptz not null default now()
);

create table public.ledger_entries (
  id uuid primary key default gen_random_uuid(),
  operation_id uuid not null references public.operations (id),
  account_type text not null check (account_type in ('wallet', 'platform_fees', 'platform_clearing')),
  wallet_id uuid references public.wallets (id),
  user_id uuid references public.profiles (id),
  debit bigint not null default 0 check (debit >= 0),
  credit bigint not null default 0 check (credit >= 0),
  kind text not null,
  created_at timestamptz not null default now()
);

create table public.deposits (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references public.profiles (id),
  channel_id uuid not null references public.channels (id),
  amount bigint not null check (amount > 0),
  status deposit_status not null default 'awaiting_proof',
  reference text,
  proof_path text,
  reviewed_at timestamptz,
  reviewed_by uuid,
  rejection_reason text,
  created_at timestamptz not null default now()
);

create table public.withdrawal_destinations (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references public.profiles (id),
  channel_id uuid not null references public.channels (id),
  destination text not null,
  verified boolean not null default false,
  created_at timestamptz not null default now(),
  unique (user_id, channel_id, destination)
);

create table public.withdrawals (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references public.profiles (id),
  channel_id uuid not null references public.channels (id),
  destination text not null,
  amount bigint not null check (amount > 0),
  fee bigint not null default 0,
  status withdrawal_status not null default 'held',
  idempotency_key text not null unique,
  operation_id uuid references public.operations (id),
  created_at timestamptz not null default now(),
  settled_at timestamptz
);

create table public.products (
  id uuid primary key default gen_random_uuid(),
  title_ar text not null,
  title_en text not null,
  type product_type not null default 'code',
  price bigint not null check (price > 0),
  currency text not null default 'IQD',
  category text,
  description_ar text,
  description_en text,
  image_path text,
  is_active boolean not null default true,
  max_per_order int,
  sort_order int not null default 0,
  created_at timestamptz not null default now()
);

create table public.product_codes (
  id uuid primary key default gen_random_uuid(),
  product_id uuid not null references public.products (id),
  code text not null,
  status text not null default 'available' check (status in ('available', 'reserved', 'delivered', 'refunded')),
  batch_id text,
  cost bigint,
  supplier text,
  expires_at timestamptz,
  created_at timestamptz not null default now()
);

create table public.price_offers (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references public.profiles (id),
  product_id uuid not null references public.products (id),
  quantity int not null check (quantity > 0),
  unit_price bigint not null,
  total bigint not null,
  expires_at timestamptz not null default (now() + interval '300 seconds'),
  status text not null default 'open' check (status in ('open', 'paid', 'expired')),
  created_at timestamptz not null default now()
);

create table public.orders (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references public.profiles (id),
  offer_id uuid not null references public.price_offers (id),
  total bigint not null,
  status order_status not null default 'paid',
  idempotency_key text not null unique,
  created_at timestamptz not null default now()
);

create table public.order_items (
  id uuid primary key default gen_random_uuid(),
  order_id uuid not null references public.orders (id),
  product_id uuid not null references public.products (id),
  quantity int not null,
  status text not null default 'pending' check (status in ('pending', 'delivered', 'failed')),
  code_id uuid references public.product_codes (id),
  fields jsonb not null default '{}'::jsonb,
  delivered_at timestamptz
);

create table public.notifications (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references public.profiles (id),
  title_ar text not null,
  title_en text not null,
  body_ar text not null,
  body_en text not null,
  type text not null default 'general',
  is_read boolean not null default false,
  created_at timestamptz not null default now()
);

create table public.support_tickets (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references public.profiles (id),
  title text not null,
  category text not null default 'other',
  status text not null default 'open' check (status in ('open', 'answered', 'closed')),
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create table public.ticket_messages (
  id uuid primary key default gen_random_uuid(),
  ticket_id uuid not null references public.support_tickets (id) on delete cascade,
  sender_id uuid not null references public.profiles (id),
  body text not null,
  is_owner_reply boolean not null default false,
  created_at timestamptz not null default now()
);

create table public.audit_log (
  id uuid primary key default gen_random_uuid(),
  actor_id uuid,
  action text not null,
  target_type text,
  target_id text,
  metadata jsonb not null default '{}'::jsonb,
  created_at timestamptz not null default now()
);

create index if not exists idx_operations_actor on public.operations (actor_id, created_at desc);
create index if not exists idx_ledger_operation on public.ledger_entries (operation_id);
create index if not exists idx_kyc_user on public.kyc_requests (user_id, created_at desc);
create index if not exists idx_deposits_status on public.deposits (status, created_at);
create index if not exists idx_withdrawals_status on public.withdrawals (status, created_at);
create index if not exists idx_products_active on public.products (is_active, sort_order);
create index if not exists idx_codes_available on public.product_codes (product_id, status);

-- updated_at trigger
create or replace function public.touch_updated_at() returns trigger as $$
begin new.updated_at = now(); return new; end;
$$ language plpgsql;

create trigger profiles_touch before update on public.profiles
  for each row execute function public.touch_updated_at();
create trigger wallets_touch before update on public.wallets
  for each row execute function public.touch_updated_at();
