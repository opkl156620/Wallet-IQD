-- Safe seed: no balances, no users. Channels stay disabled until the owner
-- enables them from the admin PWA. Fees are zero by default.
INSERT OR IGNORE INTO channels (id, code, name_ar, name_en, kind, is_enabled, sort_order, created_at) VALUES
  ('ch_cash_deposit', 'cash_deposit', 'إيداع نقدي', 'Cash deposit', 'deposit', 0, 1, '2026-01-01T00:00:00.000Z'),
  ('ch_bank_transfer', 'bank_transfer', 'تحويل مصرفي', 'Bank transfer', 'deposit', 0, 2, '2026-01-01T00:00:00.000Z'),
  ('ch_ibn_laith', 'ibn_laith', 'شباك إبن ليث', 'Ibn Laith window', 'withdrawal', 0, 1, '2026-01-01T00:00:00.000Z'),
  ('ch_bank_payout', 'bank_payout', 'حوالة مصرفية', 'Bank payout', 'withdrawal', 0, 2, '2026-01-01T00:00:00.000Z');

INSERT OR IGNORE INTO fee_rules (id, service, kind, is_active, created_at) VALUES
  ('fee_transfer_zero', 'transfer', 'zero', 1, '2026-01-01T00:00:00.000Z'),
  ('fee_deposit_zero', 'deposit', 'zero', 1, '2026-01-01T00:00:00.000Z'),
  ('fee_withdrawal_zero', 'withdrawal', 'zero', 1, '2026-01-01T00:00:00.000Z'),
  ('fee_order_zero', 'order', 'zero', 1, '2026-01-01T00:00:00.000Z');
