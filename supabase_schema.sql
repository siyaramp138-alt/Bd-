-- BD Enterprises Indore — Supabase PostgreSQL Schema
-- Matches the exact snake_case JSON schema in CloudJsonCodec.kt & SupabaseSyncBridge.kt.
-- Paste this into Supabase Dashboard -> SQL Editor -> Run.

CREATE TABLE IF NOT EXISTS public.parties (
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
  updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS public.products (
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
  updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS public.price_list_items (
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
  updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS public.item_group_photos (
  id TEXT PRIMARY KEY,
  group_name TEXT NOT NULL,
  photo_base64 TEXT NOT NULL,
  updated_by_uid TEXT NOT NULL DEFAULT '',
  updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS public.stock_movements (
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
  updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS public.orders (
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
  gst_inclusive BOOLEAN NOT NULL DEFAULT false,
  discount_amount DOUBLE PRECISION NOT NULL DEFAULT 0,
  grand_total DOUBLE PRECISION NOT NULL DEFAULT 0,
  advance_paid DOUBLE PRECISION NOT NULL DEFAULT 0,
  notes TEXT NOT NULL DEFAULT '',
  photo_base64 TEXT NOT NULL DEFAULT '',
  photo_base64_list JSONB NOT NULL DEFAULT '[]'::jsonb,
  delivery_boy_id TEXT NOT NULL DEFAULT '',
  delivery_boy_name TEXT NOT NULL DEFAULT '',
  delivery_boy_phone TEXT NOT NULL DEFAULT '',
  delivery_assignment_status TEXT NOT NULL DEFAULT '',
  delivery_assigned_at_millis BIGINT NOT NULL DEFAULT 0,
  delivery_notes TEXT NOT NULL DEFAULT '',
  created_at_millis BIGINT NOT NULL DEFAULT 0,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS public.payments (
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
  updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS public.staff (
  email TEXT PRIMARY KEY,
  name TEXT NOT NULL DEFAULT '',
  role TEXT NOT NULL DEFAULT 'EMPLOYEE',
  active BOOLEAN NOT NULL DEFAULT true,
  permissions JSONB NOT NULL DEFAULT '{}'::jsonb,
  added_by_email TEXT NOT NULL DEFAULT '',
  created_at_millis BIGINT NOT NULL DEFAULT 0,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS public.chat_messages (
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
  updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- Indexes for fast delta sync & role filtering
CREATE INDEX IF NOT EXISTS idx_orders_updated_at ON public.orders (updated_at DESC);
CREATE INDEX IF NOT EXISTS idx_orders_created_by_uid ON public.orders (created_by_uid);
CREATE INDEX IF NOT EXISTS idx_orders_delivery_boy_id ON public.orders (delivery_boy_id);
CREATE INDEX IF NOT EXISTS idx_payments_created_by_uid ON public.payments (created_by_uid);
CREATE INDEX IF NOT EXISTS idx_payments_date ON public.payments (payment_date_millis DESC);
CREATE INDEX IF NOT EXISTS idx_stock_movements_created ON public.stock_movements (created_at_millis DESC);
CREATE INDEX IF NOT EXISTS idx_chat_messages_created ON public.chat_messages (created_at_millis DESC);

-- Enable Row Level Security (RLS) on every table.
-- NOTE: Because this Android app authenticates users via Firebase Google Sign-In rather than
-- Supabase Auth JWT, tighten these policies with Firebase Third-Party Auth JWT validation
-- in Supabase Authentication before exposing the anon key in a public/production release.
ALTER TABLE public.parties ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.products ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.price_list_items ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.item_group_photos ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.stock_movements ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.orders ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.payments ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.staff ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.chat_messages ENABLE ROW LEVEL SECURITY;

-- Add tables to Supabase Realtime publication so live WebSocket updates fire immediately
DO $$
DECLARE
  t TEXT;
BEGIN
  FOREACH t IN ARRAY ARRAY[
    'parties', 'products', 'price_list_items', 'item_group_photos',
    'stock_movements', 'orders', 'payments', 'staff', 'chat_messages'
  ]
  LOOP
    EXECUTE format('ALTER TABLE public.%I REPLICA IDENTITY FULL', t);
    IF NOT EXISTS (
      SELECT 1 FROM pg_publication_tables
      WHERE pubname = 'supabase_realtime' AND schemaname = 'public' AND tablename = t
    ) THEN
      EXECUTE format('ALTER PUBLICATION supabase_realtime ADD TABLE public.%I', t);
    END IF;
  END LOOP;
END $$;
