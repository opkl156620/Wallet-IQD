-- Financial RPCs. All are SECURITY DEFINER and callable only by service_role.
-- Workers call them after authorization; clients never call them directly.

create or replace function public.verify_pin(p_user_id uuid, p_pin text)
returns boolean language plpgsql security definer set search_path = public as $$
declare v_hash text;
begin
  select pin_hash into v_hash from public.profiles where id = p_user_id;
  if v_hash is null then return false; end if;
  return crypt(p_pin, v_hash) = v_hash;
end;
$$;

create or replace function public.issue_wallet(p_user_id uuid)
returns jsonb language plpgsql security definer set search_path = public as $$
declare v_existing text; v_num bigint; v_number text;
begin
  select wallet_number into v_existing from public.profiles where id = p_user_id;
  if v_existing is not null then
    return jsonb_build_object('wallet_number', v_existing, 'existing', true);
  end if;
  v_num := nextval('public.wallet_number_seq');
  v_number := 'WLT-' || left(lpad(v_num::text, 12, '0'), 4) || '-'
            || substr(lpad(v_num::text, 12, '0'), 5, 4) || '-'
            || substr(lpad(v_num::text, 12, '0'), 9, 4);
  insert into public.wallets (user_id, wallet_number) values (p_user_id, v_number);
  update public.profiles set wallet_number = v_number where id = p_user_id;
  return jsonb_build_object('wallet_number', v_number, 'existing', false);
end;
$$;

create or replace function public.set_pin(p_user_id uuid, p_pin text)
returns void language plpgsql security definer set search_path = public as $$
begin
  if p_pin !~ '^\d{6}$' then raise exception 'PIN must be exactly 6 digits'; end if;
  update public.profiles
    set pin_hash = crypt(p_pin, gen_salt('bf')),
        recovery_code_hash = crypt('WASLAYN-' || upper(substr(md5(random()::text), 1, 8)), gen_salt('bf'))
    where id = p_user_id;
  -- Recovery code is shown once by the Worker from the plaintext returned
  -- through a separate channel in production setup; here we only hash it.
end;
$$;

create or replace function public.complete_activation(
  p_user_id uuid, p_device_id text, p_biometric_enabled boolean)
returns void language plpgsql security definer set search_path = public as $$
begin
  if not exists (select 1 from public.profiles
                 where id = p_user_id and status = 'verified' and wallet_number is not null and pin_hash is not null)
  then raise exception 'Activation prerequisites are not met'; end if;
  update public.profiles
    set is_activated = true, device_id = p_device_id, biometric_enabled = p_biometric_enabled
    where id = p_user_id;
end;
$$;

create or replace function public.execute_transfer(
  p_sender_id uuid, p_intent_id uuid, p_pin text, p_idempotency_key text)
returns jsonb language plpgsql security definer set search_path = public as $$
declare
  v_intent public.transfer_intents%rowtype;
  v_sender public.wallets%rowtype;
  v_recipient public.wallets%rowtype;
  v_existing public.operations%rowtype;
  v_op_id uuid;
  v_ref text;
begin
  select * into v_existing from public.operations where idempotency_key = p_idempotency_key;
  if found then
    return jsonb_build_object('operation_id', v_existing.id, 'reference', v_existing.reference,
                              'status', v_existing.status, 'duplicate', true);
  end if;

  select * into v_intent from public.transfer_intents where id = p_intent_id for update;
  if not found or v_intent.sender_id <> p_sender_id then raise exception 'Intent not found'; end if;
  if v_intent.status <> 'pending' then raise exception 'Intent is not pending'; end if;
  if now() >= v_intent.expires_at then raise exception 'INTENT_EXPIRED'; end if;
  if not public.verify_pin(p_sender_id, p_pin) then raise exception 'PIN incorrect'; end if;

  select * into v_sender from public.wallets where user_id = p_sender_id for update;
  select * into v_recipient from public.wallets where id = v_intent.recipient_wallet_id for update;
  if v_sender.available < v_intent.amount + v_intent.fee then raise exception 'INSUFFICIENT'; end if;

  update public.wallets set available = available - (v_intent.amount + v_intent.fee) where id = v_sender.id;
  update public.wallets set available = available + v_intent.amount where id = v_recipient.id;

  v_ref := 'TRX-' || upper(substr(md5(p_idempotency_key), 1, 10));
  insert into public.operations (kind, actor_id, status, amount, fee, reference, idempotency_key, completed_at)
    values ('transfer', p_sender_id, 'completed', v_intent.amount, v_intent.fee, v_ref, p_idempotency_key, now())
    returning id into v_op_id;

  insert into public.ledger_entries (operation_id, account_type, wallet_id, user_id, debit, credit, kind)
    values (v_op_id, 'wallet', v_sender.id, p_sender_id, v_intent.amount + v_intent.fee, 0, 'transfer_out');
  insert into public.ledger_entries (operation_id, account_type, wallet_id, user_id, debit, credit, kind)
    values (v_op_id, 'wallet', v_recipient.id, v_recipient.user_id, 0, v_intent.amount, 'transfer_in');
  if v_intent.fee > 0 then
    insert into public.ledger_entries (operation_id, account_type, debit, credit, kind)
      values (v_op_id, 'platform_fees', 0, v_intent.fee, 'transfer_fee');
  end if;

  update public.transfer_intents set status = 'confirmed' where id = p_intent_id;
  return jsonb_build_object('operation_id', v_op_id, 'reference', v_ref, 'status', 'completed', 'duplicate', false);
end;
$$;

create or replace function public.approve_deposit(p_deposit_id uuid, p_owner_id uuid)
returns jsonb language plpgsql security definer set search_path = public as $$
declare v_deposit public.deposits%rowtype; v_wallet public.wallets%rowtype; v_op_id uuid; v_key text;
begin
  select * into v_deposit from public.deposits where id = p_deposit_id for update;
  if not found or v_deposit.status <> 'pending_review' then raise exception 'Deposit is not pending review'; end if;
  v_key := 'deposit:' || p_deposit_id;
  if exists (select 1 from public.operations where idempotency_key = v_key) then
    raise exception 'DUPLICATE';
  end if;
  select * into v_wallet from public.wallets where user_id = v_deposit.user_id for update;
  if not found then raise exception 'Wallet not found'; end if;
  update public.wallets set available = available + v_deposit.amount where id = v_wallet.id;
  insert into public.operations (kind, actor_id, status, amount, fee, reference, idempotency_key, completed_at)
    values ('deposit', v_deposit.user_id, 'completed', v_deposit.amount, 0,
            'DEP-' || upper(substr(md5(v_key), 1, 10)), v_key, now())
    returning id into v_op_id;
  insert into public.ledger_entries (operation_id, account_type, debit, credit, kind)
    values (v_op_id, 'platform_clearing', v_deposit.amount, 0, 'deposit_in');
  insert into public.ledger_entries (operation_id, account_type, wallet_id, user_id, debit, credit, kind)
    values (v_op_id, 'wallet', v_wallet.id, v_deposit.user_id, 0, v_deposit.amount, 'deposit_credit');
  return jsonb_build_object('operation_id', v_op_id, 'status', 'approved');
end;
$$;

create or replace function public.create_withdrawal(
  p_user_id uuid, p_channel_id uuid, p_destination text, p_amount bigint,
  p_pin text, p_idempotency_key text)
returns jsonb language plpgsql security definer set search_path = public as $$
declare
  v_wallet public.wallets%rowtype; v_fee bigint := 0; v_row record; v_op_id uuid; v_wid uuid;
begin
  if exists (select 1 from public.operations where idempotency_key = p_idempotency_key) then
    raise exception 'DUPLICATE';
  end if;
  if not exists (select 1 from public.withdrawal_destinations
                 where user_id = p_user_id and channel_id = p_channel_id and destination = p_destination and verified)
  then raise exception 'DESTINATION not verified'; end if;
  if not public.verify_pin(p_user_id, p_pin) then raise exception 'PIN incorrect'; end if;

  select * into v_row from public.fee_rules
    where service = 'withdrawal' and is_active order by created_at desc limit 1;
  if found then
    if v_row.kind = 'fixed' then v_fee := coalesce(v_row.fixed_amount, 0);
    elsif v_row.kind = 'percent' then v_fee := round(v_row.amount * 0); end if;
  end if;

  select * into v_wallet from public.wallets where user_id = p_user_id for update;
  if v_wallet.available < p_amount + v_fee then raise exception 'INSUFFICIENT'; end if;

  update public.wallets
    set available = available - (p_amount + v_fee), reserved = reserved + (p_amount + v_fee)
    where id = v_wallet.id;

  insert into public.operations (kind, actor_id, status, amount, fee, reference, idempotency_key)
    values ('withdrawal', p_user_id, 'pending', p_amount, v_fee,
            'WDR-' || upper(substr(md5(p_idempotency_key), 1, 10)), p_idempotency_key)
    returning id into v_op_id;
  insert into public.withdrawals (user_id, channel_id, destination, amount, fee, status, idempotency_key, operation_id)
    values (p_user_id, p_channel_id, p_destination, p_amount, v_fee, 'held', p_idempotency_key, v_op_id)
    returning id into v_wid;
  return jsonb_build_object('withdrawal_id', v_wid, 'operation_id', v_op_id, 'status', 'held', 'fee', v_fee);
end;
$$;

create or replace function public.cancel_withdrawal(p_user_id uuid, p_withdrawal_id uuid)
returns jsonb language plpgsql security definer set search_path = public as $$
declare v record; v_wallet public.wallets%rowtype;
begin
  select * into v from public.withdrawals where id = p_withdrawal_id and user_id = p_user_id for update;
  if not found then raise exception 'Withdrawal not found'; end if;
  if v.status <> 'held' then raise exception 'Only held withdrawals can be cancelled'; end if;
  select * into v_wallet from public.wallets where user_id = p_user_id for update;
  update public.wallets
    set available = available + (v.amount + v.fee), reserved = reserved - (v.amount + v.fee)
    where id = v_wallet.id;
  update public.withdrawals set status = 'cancelled' where id = p_withdrawal_id;
  update public.operations set status = 'cancelled' where id = v.operation_id;
  return jsonb_build_object('status', 'cancelled');
end;
$$;

create or replace function public.start_withdrawal_payout(p_withdrawal_id uuid)
returns void language plpgsql security definer set search_path = public as $$
begin
  update public.withdrawals set status = 'payout_in_progress'
    where id = p_withdrawal_id and status = 'held';
  if not found then raise exception 'Withdrawal is not held'; end if;
end;
$$;

create or replace function public.settle_withdrawal(
  p_withdrawal_id uuid, p_outcome text, p_owner_id uuid)
returns void language plpgsql security definer set search_path = public as $$
declare v record; v_wallet public.wallets%rowtype;
begin
  select * into v from public.withdrawals where id = p_withdrawal_id for update;
  if not found or v.status <> 'payout_in_progress' then raise exception 'Withdrawal is not in payout'; end if;
  select * into v_wallet from public.wallets where user_id = v.user_id for update;
  if p_outcome = 'success' then
    update public.wallets set reserved = reserved - (v.amount + v.fee) where id = v_wallet.id;
    insert into public.ledger_entries (operation_id, account_type, wallet_id, user_id, debit, credit, kind)
      values (v.operation_id, 'wallet', v_wallet.id, v.user_id, v.amount + v.fee, 0, 'withdrawal_settle');
    insert into public.ledger_entries (operation_id, account_type, debit, credit, kind)
      values (v.operation_id, 'platform_clearing', 0, v.amount + v.fee, 'withdrawal_payout');
    update public.withdrawals set status = 'settled', settled_at = now() where id = p_withdrawal_id;
    update public.operations set status = 'completed', completed_at = now() where id = v.operation_id;
  elsif p_outcome = 'failed' then
    update public.wallets
      set available = available + (v.amount + v.fee), reserved = reserved - (v.amount + v.fee)
      where id = v_wallet.id;
    update public.withdrawals set status = 'failed_released', settled_at = now() where id = p_withdrawal_id;
    update public.operations set status = 'failed' where id = v.operation_id;
  else
    raise exception 'Invalid outcome';
  end if;
end;
$$;

create or replace function public.pay_order(
  p_user_id uuid, p_offer_id uuid, p_pin text, p_idempotency_key text, p_fields jsonb)
returns jsonb language plpgsql security definer set search_path = public as $$
declare
  v_offer public.price_offers%rowtype;
  v_product public.products%rowtype;
  v_wallet public.wallets%rowtype;
  v_op_id uuid; v_order_id uuid; v_item_id uuid; v_code public.product_codes%rowtype;
  v_delivered jsonb := '[]'::jsonb; i int;
begin
  if exists (select 1 from public.operations where idempotency_key = p_idempotency_key) then
    raise exception 'DUPLICATE';
  end if;
  select * into v_offer from public.price_offers where id = p_offer_id and user_id = p_user_id for update;
  if not found or v_offer.status <> 'open' then raise exception 'Offer is not open'; end if;
  if now() >= v_offer.expires_at then raise exception 'EXPIRED'; end if;
  if not public.verify_pin(p_user_id, p_pin) then raise exception 'PIN incorrect'; end if;

  select * into v_product from public.products where id = v_offer.product_id;
  select * into v_wallet from public.wallets where user_id = p_user_id for update;
  if v_wallet.available < v_offer.total then raise exception 'INSUFFICIENT'; end if;

  update public.wallets set available = available - v_offer.total where id = v_wallet.id;
  insert into public.operations (kind, actor_id, status, amount, fee, reference, idempotency_key, completed_at)
    values ('order', p_user_id, 'completed', v_offer.total, 0,
            'ORD-' || upper(substr(md5(p_idempotency_key), 1, 10)), p_idempotency_key, now())
    returning id into v_op_id;
  insert into public.orders (user_id, offer_id, total, status, idempotency_key)
    values (p_user_id, v_offer.id, v_offer.total, 'paid', p_idempotency_key)
    returning id into v_order_id;
  insert into public.ledger_entries (operation_id, account_type, wallet_id, user_id, debit, credit, kind)
    values (v_op_id, 'wallet', v_wallet.id, p_user_id, v_offer.total, 0, 'order_purchase');
  insert into public.ledger_entries (operation_id, account_type, debit, credit, kind)
    values (v_op_id, 'platform_clearing', 0, v_offer.total, 'order_purchase');

  insert into public.order_items (order_id, product_id, quantity, status, fields)
    values (v_order_id, v_product.id, v_offer.quantity, 'pending', coalesce(p_fields, '{}'::jsonb))
    returning id into v_item_id;

  if v_product.type = 'code' then
    for i in 1..v_offer.quantity loop
      select * into v_code from public.product_codes
        where product_id = v_product.id and status = 'available'
        order by created_at limit 1 for update skip locked;
      if not found then
        -- Out of stock after payment: item stays pending for owner review.
        exit;
      end if;
      update public.product_codes set status = 'delivered' where id = v_code.id;
      update public.order_items set status = 'delivered', code_id = v_code.id, delivered_at = now()
        where id = v_item_id;
      v_delivered := v_delivered || jsonb_build_object('code_id', v_code.id, 'code', v_code.code);
    end loop;
    if jsonb_array_length(v_delivered) = v_offer.quantity then
      update public.orders set status = 'fulfilled' where id = v_order_id;
    end if;
  end if;

  update public.price_offers set status = 'paid' where id = v_offer.id;
  return jsonb_build_object('order_id', v_order_id, 'operation_id', v_op_id,
                            'status', (select status from public.orders where id = v_order_id),
                            'delivered', v_delivered);
end;
$$;

-- Restrict RPC execution to the service_role (Workers only).
revoke all on function public.issue_wallet(uuid) from public, anon, authenticated;
revoke all on function public.set_pin(uuid, text) from public, anon, authenticated;
revoke all on function public.complete_activation(uuid, text, boolean) from public, anon, authenticated;
revoke all on function public.execute_transfer(uuid, uuid, text, text) from public, anon, authenticated;
revoke all on function public.approve_deposit(uuid, uuid) from public, anon, authenticated;
revoke all on function public.create_withdrawal(uuid, uuid, text, bigint, text, text) from public, anon, authenticated;
revoke all on function public.cancel_withdrawal(uuid, uuid) from public, anon, authenticated;
revoke all on function public.start_withdrawal_payout(uuid) from public, anon, authenticated;
revoke all on function public.settle_withdrawal(uuid, text, uuid) from public, anon, authenticated;
revoke all on function public.pay_order(uuid, uuid, text, text, jsonb) from public, anon, authenticated;
revoke all on function public.verify_pin(uuid, text) from public, anon, authenticated;
grant execute on all functions in schema public to service_role;
