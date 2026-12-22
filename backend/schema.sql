-- ============================================================================
-- IB DATA (Nigeria VTU & Bill Payment Platform)
-- Complete PostgreSQL / Supabase Database Schema + Row Level Security (RLS)
-- ============================================================================

CREATE EXTENSION IF NOT EXISTS "pgcrypto";

-- 1. Users
CREATE TABLE IF NOT EXISTS users (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  auth_uid TEXT UNIQUE NOT NULL,
  email TEXT UNIQUE NOT NULL,
  password_hash TEXT,
  email_verified BOOLEAN NOT NULL DEFAULT FALSE,
  phone_verified BOOLEAN NOT NULL DEFAULT FALSE,
  account_status TEXT NOT NULL DEFAULT 'ACTIVE' CHECK (account_status IN ('ACTIVE', 'SUSPENDED')),
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 2. User Profiles
CREATE TABLE IF NOT EXISTS user_profiles (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id UUID UNIQUE NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  full_name TEXT NOT NULL,
  phone_number TEXT NOT NULL,
  referral_code TEXT UNIQUE NOT NULL,
  referred_by_code TEXT,
  dark_mode_preferred BOOLEAN NOT NULL DEFAULT FALSE,
  notifications_enabled BOOLEAN NOT NULL DEFAULT TRUE,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 3. Wallets (amounts stored in kobo: 100 kobo = 1 Naira)
CREATE TABLE IF NOT EXISTS wallets (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id UUID UNIQUE NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  balance_kobo BIGINT NOT NULL DEFAULT 0 CHECK (balance_kobo >= 0),
  referral_earnings_kobo BIGINT NOT NULL DEFAULT 0 CHECK (referral_earnings_kobo >= 0),
  total_spent_kobo BIGINT NOT NULL DEFAULT 0 CHECK (total_spent_kobo >= 0),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 4. Wallet Transactions (Immutable Ledger)
CREATE TABLE IF NOT EXISTS wallet_transactions (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  wallet_id UUID NOT NULL REFERENCES wallets(id) ON DELETE CASCADE,
  user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  reference TEXT UNIQUE NOT NULL,
  entry_type TEXT NOT NULL CHECK (entry_type IN ('CREDIT', 'DEBIT', 'REFUND', 'COMMISSION')),
  amount_kobo BIGINT NOT NULL CHECK (amount_kobo > 0),
  balance_before_kobo BIGINT NOT NULL,
  balance_after_kobo BIGINT NOT NULL,
  description TEXT NOT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 5. Data Plans (Admin & Provider Synced)
CREATE TABLE IF NOT EXISTS data_plans (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  provider TEXT NOT NULL CHECK (provider IN ('MTN', 'AIRTEL', 'GLO', '9MOBILE')),
  category TEXT NOT NULL CHECK (category IN ('DAILY', 'WEEKLY', 'MONTHLY', 'SME', 'GIFTING', 'CORPORATE')),
  plan_name TEXT NOT NULL,
  allowance TEXT NOT NULL,
  validity TEXT NOT NULL,
  base_cost_kobo BIGINT NOT NULL CHECK (base_cost_kobo > 0),
  selling_price_kobo BIGINT NOT NULL CHECK (selling_price_kobo > 0),
  provider_plan_code TEXT UNIQUE NOT NULL,
  active BOOLEAN NOT NULL DEFAULT TRUE,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 6. Airtime Transactions
CREATE TABLE IF NOT EXISTS airtime_transactions (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  reference TEXT UNIQUE NOT NULL,
  network TEXT NOT NULL,
  phone_number TEXT NOT NULL,
  amount_kobo BIGINT NOT NULL CHECK (amount_kobo > 0),
  status TEXT NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'SUCCESSFUL', 'FAILED', 'REFUNDED')),
  provider_ref TEXT,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 7. Data Transactions
CREATE TABLE IF NOT EXISTS data_transactions (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  plan_id UUID REFERENCES data_plans(id),
  reference TEXT UNIQUE NOT NULL,
  network TEXT NOT NULL,
  phone_number TEXT NOT NULL,
  plan_code TEXT NOT NULL,
  amount_kobo BIGINT NOT NULL CHECK (amount_kobo > 0),
  status TEXT NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'SUCCESSFUL', 'FAILED', 'REFUNDED')),
  provider_ref TEXT,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 8. Recharge PINs (Authorized Provider Issued Only)
CREATE TABLE IF NOT EXISTS recharge_pins (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  reference TEXT UNIQUE NOT NULL,
  network TEXT NOT NULL,
  denomination_kobo BIGINT NOT NULL CHECK (denomination_kobo > 0),
  quantity INT NOT NULL CHECK (quantity BETWEEN 1 AND 20),
  total_amount_kobo BIGINT NOT NULL CHECK (total_amount_kobo > 0),
  pins_payload JSONB,
  status TEXT NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'SUCCESSFUL', 'FAILED', 'REFUNDED')),
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 9. Electricity Transactions
CREATE TABLE IF NOT EXISTS electricity_transactions (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  reference TEXT UNIQUE NOT NULL,
  disco TEXT NOT NULL,
  meter_type TEXT NOT NULL CHECK (meter_type IN ('PREPAID', 'POSTPAID')),
  meter_number TEXT NOT NULL,
  customer_name TEXT,
  amount_kobo BIGINT NOT NULL CHECK (amount_kobo > 0),
  token TEXT,
  units TEXT,
  status TEXT NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'SUCCESSFUL', 'FAILED', 'REFUNDED')),
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 10. Cable TV Transactions
CREATE TABLE IF NOT EXISTS cable_tv_transactions (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  reference TEXT UNIQUE NOT NULL,
  provider TEXT NOT NULL CHECK (provider IN ('DSTV', 'GOTV', 'STARTIMES')),
  smartcard_number TEXT NOT NULL,
  customer_name TEXT,
  package_code TEXT NOT NULL,
  package_name TEXT NOT NULL,
  amount_kobo BIGINT NOT NULL CHECK (amount_kobo > 0),
  status TEXT NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'SUCCESSFUL', 'FAILED', 'REFUNDED')),
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 11. Payment Records (Paystack / Flutterwave Gateway Records)
CREATE TABLE IF NOT EXISTS payment_records (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  reference TEXT UNIQUE NOT NULL,
  gateway TEXT NOT NULL CHECK (gateway IN ('PAYSTACK', 'FLUTTERWAVE')),
  amount_kobo BIGINT NOT NULL CHECK (amount_kobo > 0),
  gateway_status TEXT NOT NULL DEFAULT 'PENDING',
  webhook_verified BOOLEAN NOT NULL DEFAULT FALSE,
  raw_event JSONB,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 12. Referrals
CREATE TABLE IF NOT EXISTS referrals (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  referrer_user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  referred_user_id UUID UNIQUE NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  commission_kobo BIGINT NOT NULL DEFAULT 0,
  status TEXT NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'CREDITED')),
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 13. Notifications
CREATE TABLE IF NOT EXISTS notifications (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  title TEXT NOT NULL,
  message TEXT NOT NULL,
  category TEXT NOT NULL DEFAULT 'SYSTEM',
  is_read BOOLEAN NOT NULL DEFAULT FALSE,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 14. Admin Accounts (RBAC)
CREATE TABLE IF NOT EXISTS admin_accounts (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id UUID UNIQUE NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  role TEXT NOT NULL CHECK (role IN ('SUPER_ADMIN', 'ADMIN', 'SUPPORT')),
  active BOOLEAN NOT NULL DEFAULT TRUE,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 15. API Provider Settings (Non-secret metadata; secrets stay in backend env)
CREATE TABLE IF NOT EXISTS api_provider_settings (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  provider_name TEXT UNIQUE NOT NULL,
  environment TEXT NOT NULL CHECK (environment IN ('SANDBOX', 'LIVE')),
  profit_margin_percent NUMERIC(5,2) NOT NULL DEFAULT 3.50,
  referral_commission_percent NUMERIC(5,2) NOT NULL DEFAULT 2.00,
  min_funding_kobo BIGINT NOT NULL DEFAULT 50000,
  max_funding_kobo BIGINT NOT NULL DEFAULT 50000000,
  active BOOLEAN NOT NULL DEFAULT TRUE,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 16. Audit Logs (Immutable)
CREATE TABLE IF NOT EXISTS audit_logs (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  admin_user_id UUID NOT NULL REFERENCES users(id),
  action TEXT NOT NULL,
  target_table TEXT NOT NULL,
  target_id TEXT NOT NULL,
  details JSONB,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- Performance Indexes
CREATE INDEX IF NOT EXISTS idx_wallet_tx_user ON wallet_transactions(user_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_data_tx_user ON data_transactions(user_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_airtime_tx_user ON airtime_transactions(user_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_electricity_tx_user ON electricity_transactions(user_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_cable_tx_user ON cable_tv_transactions(user_id, created_at DESC);

-- Enable Row Level Security on sensitive financial & PII tables
ALTER TABLE users ENABLE ROW LEVEL SECURITY;
ALTER TABLE user_profiles ENABLE ROW LEVEL SECURITY;
ALTER TABLE wallets ENABLE ROW LEVEL SECURITY;
ALTER TABLE wallet_transactions ENABLE ROW LEVEL SECURITY;
ALTER TABLE payment_records ENABLE ROW LEVEL SECURITY;
ALTER TABLE audit_logs ENABLE ROW LEVEL SECURITY;

-- Example Supabase RLS Policies (auth.uid() mapped to users.auth_uid)
CREATE POLICY users_self_select ON users FOR SELECT USING (auth_uid = auth.uid()::text);
CREATE POLICY profiles_self_select ON user_profiles FOR SELECT USING (
  user_id IN (SELECT id FROM users WHERE auth_uid = auth.uid()::text)
);
CREATE POLICY wallets_self_select ON wallets FOR SELECT USING (
  user_id IN (SELECT id FROM users WHERE auth_uid = auth.uid()::text)
);
CREATE POLICY wallet_tx_self_select ON wallet_transactions FOR SELECT USING (
  user_id IN (SELECT id FROM users WHERE auth_uid = auth.uid()::text)
);
