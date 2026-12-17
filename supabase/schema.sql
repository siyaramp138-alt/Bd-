-- BD Enterprises Indore — Supabase PostgreSQL Schema (Lifetime Free, Zero Firebase Limits)
-- Paste and run this script once in your Supabase Dashboard -> SQL Editor.

CREATE TABLE IF NOT EXISTS public.bd_parties (
  id TEXT PRIMARY KEY,
  created_by_uid TEXT NOT NULL DEFAULT '',
  created_by_name TEXT NOT NULL DEFAULT '',
  name TEXT NOT NULL,
  mobile TEXT NOT NULL DEFAULT '',
  gst_or_address TEXT NOT NULL DEFAULT '',
  city TEXT NOT NULL DEFAULT '',
  transport_name TEXT NOT NULL DEFAULT '',
  party_type TEXT NOT NULL DEFAULT 'CUSTOMER',
  opening_balance DOUBLE PRECISION NOT NULL DEFAULT 0,
  created_at_millis BIGINT NOT NULL DEFAULT 0,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS public.bd_products (
  id TEXT PRIMARY KEY,
  created_by_uid TEXT NOT NULL DEFAULT '',
  name TEXT NOT NULL,
  sku TEXT NOT NULL DEFAULT '',
  unit TEXT NOT NULL DEFAULT 'Pcs',
  category TEXT NOT NULL DEFAULT '',
  sub_group TEXT NOT NULL DEFAULT '',
  location TEXT NOT NULL DEFAULT '',
  purchase_rate DOUBLE PRECISION NOT NULL DEFAULT 0,
  selling_rate DOUBLE PRECISION NOT NULL DEFAULT 0,
  gst_percent DOUBLE PRECISION NOT NULL DEFAULT 0,
  stock_qty DOUBLE PRECISION NOT NULL DEFAULT 0,
  min_alert_level DOUBLE PRECISION NOT NULL DEFAULT 5,
  description TEXT NOT NULL DEFAULT '',
  photo_base64 TEXT NOT NULL DEFAULT '',
  created_at_millis BIGINT NOT NULL DEFAULT 0,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS public.bd_price_list_items (
  id TEXT PRIMARY KEY,
  created_by_uid TEXT NOT NULL DEFAULT '',
  name TEXT NOT NULL,
  name_key TEXT NOT NULL DEFAULT '',
  category TEXT NOT NULL DEFAULT '',
  sub_group TEXT NOT NULL DEFAULT '',
  unit TEXT NOT NULL DEFAULT 'Pcs',
  rate DOUBLE PRECISION NOT NULL DEFAULT 0,
  gst_percent DOUBLE PRECISION NOT NULL DEFAULT 0,
  mrp DOUBLE PRECISION NOT NULL DEFAULT 0,
  min_order_qty TEXT NOT NULL DEFAULT '',
  description TEXT NOT NULL DEFAULT '',
  photo_base64 TEXT NOT NULL DEFAULT '',
  created_at_millis BIGINT NOT NULL DEFAULT 0,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS public.bd_orders (
  id TEXT PRIMARY KEY,
  created_by_uid TEXT NOT NULL DEFAULT '',
  created_by_name TEXT NOT NULL DEFAULT '',
  order_number TEXT NOT NULL,
  document_type TEXT NOT NULL DEFAULT 'ORDER',
  party_id TEXT NOT NULL DEFAULT '',
  party_name TEXT NOT NULL DEFAULT '',
  party_mobile TEXT NOT NULL DEFAULT '',
  party_gst_or_address TEXT NOT NULL DEFAULT '',
  order_location TEXT NOT NULL DEFAULT '',
  transport_name TEXT NOT NULL DEFAULT '',
  order_date_millis BIGINT NOT NULL DEFAULT 0,
  status TEXT NOT NULL DEFAULT 'PENDING',
  items JSONB NOT NULL DEFAULT '[]'::jsonb,
  subtotal DOUBLE PRECISION NOT NULL DEFAULT 0,
  tax_percent DOUBLE PRECISION NOT NULL DEFAULT 0,
  tax_amount DOUBLE PRECISION NOT NULL DEFAULT 0,
  gst_inclusive BOOLEAN NOT NULL DEFAULT FALSE,
  discount_amount DOUBLE PRECISION NOT NULL DEFAULT 0,
  grand_total DOUBLE PRECISION NOT NULL DEFAULT 0,
  advance_paid DOUBLE PRECISION NOT NULL DEFAULT 0,
  notes TEXT NOT NULL DEFAULT '',
  photo_base64 TEXT NOT NULL DEFAULT '',
  photo_base64_list JSONB NOT NULL DEFAULT '[]'::jsonb,
  created_at_millis BIGINT NOT NULL DEFAULT 0,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS public.bd_payments (
  id TEXT PRIMARY KEY,
  created_by_uid TEXT NOT NULL DEFAULT '',
  created_by_name TEXT NOT NULL DEFAULT '',
  party_id TEXT NOT NULL DEFAULT '',
  party_name TEXT NOT NULL DEFAULT '',
  order_id TEXT NOT NULL DEFAULT '',
  order_number TEXT NOT NULL DEFAULT '',
  amount DOUBLE PRECISION NOT NULL DEFAULT 0,
  payment_mode TEXT NOT NULL DEFAULT 'UPI',
  payment_date_millis BIGINT NOT NULL DEFAULT 0,
  reference_note TEXT NOT NULL DEFAULT '',
  created_at_millis BIGINT NOT NULL DEFAULT 0,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS public.bd_staff (
  email TEXT PRIMARY KEY,
  name TEXT NOT NULL,
  role TEXT NOT NULL DEFAULT 'EMPLOYEE',
  active BOOLEAN NOT NULL DEFAULT TRUE,
  permissions JSONB NOT NULL DEFAULT '{}'::jsonb,
  added_by_email TEXT NOT NULL DEFAULT '',
  created_at_millis BIGINT NOT NULL DEFAULT 0,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS public.bd_item_group_photos (
  id TEXT PRIMARY KEY,
  group_name TEXT NOT NULL,
  photo_base64 TEXT NOT NULL DEFAULT '',
  updated_by_uid TEXT NOT NULL DEFAULT '',
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS public.bd_stock_movements (
  id TEXT PRIMARY KEY,
  product_id TEXT NOT NULL DEFAULT '',
  product_name TEXT NOT NULL DEFAULT '',
  sku TEXT NOT NULL DEFAULT '',
  unit TEXT NOT NULL DEFAULT 'Pcs',
  change_qty DOUBLE PRECISION NOT NULL DEFAULT 0,
  movement_type TEXT NOT NULL DEFAULT 'AUDIT_ADJUST',
  reason TEXT NOT NULL DEFAULT '',
  performed_by_uid TEXT NOT NULL DEFAULT '',
  performed_by_name TEXT NOT NULL DEFAULT '',
  created_at_millis BIGINT NOT NULL DEFAULT 0,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS public.bd_chat_messages (
  id TEXT PRIMARY KEY,
  sender_uid TEXT NOT NULL DEFAULT '',
  sender_email TEXT NOT NULL DEFAULT '',
  sender_name TEXT NOT NULL DEFAULT '',
  sender_role TEXT NOT NULL DEFAULT 'EMPLOYEE',
  text TEXT NOT NULL DEFAULT '',
  photo_base64 TEXT NOT NULL DEFAULT '',
  audio_base64 TEXT NOT NULL DEFAULT '',
  audio_duration_sec INTEGER NOT NULL DEFAULT 0,
  reply_to_id TEXT NOT NULL DEFAULT '',
  reply_to_sender_name TEXT NOT NULL DEFAULT '',
  reply_to_text TEXT NOT NULL DEFAULT '',
  order_id TEXT NOT NULL DEFAULT '',
  order_number TEXT NOT NULL DEFAULT '',
  order_party_name TEXT NOT NULL DEFAULT '',
  seen_by_uids JSONB NOT NULL DEFAULT '[]'::jsonb,
  seen_by_names JSONB NOT NULL DEFAULT '[]'::jsonb,
  created_at_millis BIGINT NOT NULL DEFAULT 0,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- Safely add created_at_millis if upgrading from an earlier schema
ALTER TABLE public.bd_parties ADD COLUMN IF NOT EXISTS created_at_millis BIGINT NOT NULL DEFAULT 0;
ALTER TABLE public.bd_products ADD COLUMN IF NOT EXISTS created_at_millis BIGINT NOT NULL DEFAULT 0;
ALTER TABLE public.bd_price_list_items ADD COLUMN IF NOT EXISTS created_at_millis BIGINT NOT NULL DEFAULT 0;
ALTER TABLE public.bd_orders ADD COLUMN IF NOT EXISTS created_at_millis BIGINT NOT NULL DEFAULT 0;
ALTER TABLE public.bd_payments ADD COLUMN IF NOT EXISTS created_at_millis BIGINT NOT NULL DEFAULT 0;
ALTER TABLE public.bd_staff ADD COLUMN IF NOT EXISTS created_at_millis BIGINT NOT NULL DEFAULT 0;

-- Indexes for fast lookups and incremental sync
CREATE INDEX IF NOT EXISTS idx_bd_parties_updated_at ON public.bd_parties (updated_at DESC);
CREATE INDEX IF NOT EXISTS idx_bd_products_category ON public.bd_products (category);
CREATE INDEX IF NOT EXISTS idx_bd_products_updated_at ON public.bd_products (updated_at DESC);
CREATE INDEX IF NOT EXISTS idx_bd_price_list_category ON public.bd_price_list_items (category);
CREATE INDEX IF NOT EXISTS idx_bd_orders_party_id ON public.bd_orders (party_id);
CREATE INDEX IF NOT EXISTS idx_bd_orders_date ON public.bd_orders (order_date_millis DESC);
CREATE INDEX IF NOT EXISTS idx_bd_orders_updated_at ON public.bd_orders (updated_at DESC);
CREATE INDEX IF NOT EXISTS idx_bd_payments_party_id ON public.bd_payments (party_id);
CREATE INDEX IF NOT EXISTS idx_bd_stock_movements_created ON public.bd_stock_movements (created_at_millis DESC);
CREATE INDEX IF NOT EXISTS idx_bd_chat_order_id ON public.bd_chat_messages (order_id);
CREATE INDEX IF NOT EXISTS idx_bd_chat_created ON public.bd_chat_messages (created_at_millis DESC);

-- Row Level Security (RLS)
-- NOTE: For production deployments, replace these prototype policies with Supabase Auth JWT
-- or Edge Function checks so only verified company staff tokens can read/write rows.
ALTER TABLE public.bd_parties ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.bd_products ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.bd_price_list_items ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.bd_orders ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.bd_payments ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.bd_staff ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.bd_item_group_photos ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.bd_stock_movements ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.bd_chat_messages ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "bd_parties_app_access" ON public.bd_parties;
CREATE POLICY "bd_parties_app_access" ON public.bd_parties FOR ALL USING (true) WITH CHECK (true);

DROP POLICY IF EXISTS "bd_products_app_access" ON public.bd_products;
CREATE POLICY "bd_products_app_access" ON public.bd_products FOR ALL USING (true) WITH CHECK (true);

DROP POLICY IF EXISTS "bd_price_list_app_access" ON public.bd_price_list_items;
CREATE POLICY "bd_price_list_app_access" ON public.bd_price_list_items FOR ALL USING (true) WITH CHECK (true);

DROP POLICY IF EXISTS "bd_orders_app_access" ON public.bd_orders;
CREATE POLICY "bd_orders_app_access" ON public.bd_orders FOR ALL USING (true) WITH CHECK (true);

DROP POLICY IF EXISTS "bd_payments_app_access" ON public.bd_payments;
CREATE POLICY "bd_payments_app_access" ON public.bd_payments FOR ALL USING (true) WITH CHECK (true);

DROP POLICY IF EXISTS "bd_staff_app_access" ON public.bd_staff;
CREATE POLICY "bd_staff_app_access" ON public.bd_staff FOR ALL USING (true) WITH CHECK (true);

DROP POLICY IF EXISTS "bd_group_photos_app_access" ON public.bd_item_group_photos;
CREATE POLICY "bd_group_photos_app_access" ON public.bd_item_group_photos FOR ALL USING (true) WITH CHECK (true);

DROP POLICY IF EXISTS "bd_stock_movements_app_access" ON public.bd_stock_movements;
CREATE POLICY "bd_stock_movements_app_access" ON public.bd_stock_movements FOR ALL USING (true) WITH CHECK (true);

DROP POLICY IF EXISTS "bd_chat_messages_app_access" ON public.bd_chat_messages;
CREATE POLICY "bd_chat_messages_app_access" ON public.bd_chat_messages FOR ALL USING (true) WITH CHECK (true);

-- Enable Supabase Realtime live streaming on all 9 tables (idempotent)
DO $$
DECLARE
  tbl TEXT;
BEGIN
  FOREACH tbl IN ARRAY ARRAY[
    'bd_parties',
    'bd_products',
    'bd_price_list_items',
    'bd_orders',
    'bd_payments',
    'bd_staff',
    'bd_item_group_photos',
    'bd_stock_movements',
    'bd_chat_messages'
  ]
  LOOP
    BEGIN
      EXECUTE format('ALTER TABLE public.%I REPLICA IDENTITY FULL', tbl);
    EXCEPTION
      WHEN undefined_table THEN NULL;
    END;
    BEGIN
      EXECUTE format('ALTER PUBLICATION supabase_realtime ADD TABLE public.%I', tbl);
    EXCEPTION
      WHEN duplicate_object THEN NULL;
      WHEN undefined_object THEN NULL;
    END;
  END LOOP;
END $$;

