-- MarketWave Database Initialization
-- PostgreSQL 16 + pgvector

CREATE EXTENSION IF NOT EXISTS "pgcrypto";
CREATE EXTENSION IF NOT EXISTS "vector";
CREATE EXTENSION IF NOT EXISTS "pg_trgm";

-- ─── Users ─────────────────────────────────────────────────────────────────
CREATE TABLE IF NOT EXISTS users (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  email VARCHAR(255) UNIQUE NOT NULL,
  password_hash VARCHAR(255) NOT NULL,
  role VARCHAR(30) NOT NULL DEFAULT 'BUYER',
  status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
  first_name VARCHAR(100),
  last_name VARCHAR(100),
  phone VARCHAR(50),
  country VARCHAR(2),
  address VARCHAR(255),
  city VARCHAR(100),
  avatar_url TEXT,
  created_at TIMESTAMP NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS user_settings (
  user_id UUID PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE,
  language VARCHAR(10) DEFAULT 'en',
  currency VARCHAR(10) DEFAULT 'USD',
  dark_mode BOOLEAN NOT NULL DEFAULT FALSE,
  email_notifications_enabled BOOLEAN NOT NULL DEFAULT TRUE,
  sms_notifications_enabled BOOLEAN NOT NULL DEFAULT FALSE
);

CREATE TABLE IF NOT EXISTS user_tokens (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  token TEXT NOT NULL,
  type VARCHAR(30) NOT NULL,
  expires_at TIMESTAMP NOT NULL,
  used BOOLEAN NOT NULL DEFAULT FALSE,
  created_at TIMESTAMP NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_user_tokens_token ON user_tokens(token);
CREATE INDEX IF NOT EXISTS idx_user_tokens_user_type ON user_tokens(user_id, type);

-- ─── Stores ────────────────────────────────────────────────────────────────
CREATE TABLE IF NOT EXISTS stores (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  owner_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  name VARCHAR(255) NOT NULL,
  slug VARCHAR(255) NOT NULL UNIQUE,
  description TEXT,
  country VARCHAR(2) NOT NULL,
  city VARCHAR(100),
  latitude NUMERIC(10,6),
  longitude NUMERIC(10,6),
  address VARCHAR(255),
  status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
  views INT NOT NULL DEFAULT 0,
  created_at TIMESTAMP NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMP NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_stores_country_city ON stores(country, city);
CREATE INDEX IF NOT EXISTS idx_stores_owner ON stores(owner_id);

CREATE TABLE IF NOT EXISTS store_page_configs (
  store_id UUID PRIMARY KEY REFERENCES stores(id) ON DELETE CASCADE,
  favicon_url TEXT,
  logo_url TEXT,
  banner_url TEXT,
  thumbnail_url TEXT,
  meta_title VARCHAR(255),
  meta_description TEXT,
  theme_name VARCHAR(100) DEFAULT 'default',
  theme_version VARCHAR(50) DEFAULT '1.0',
  colors JSONB NOT NULL DEFAULT '{"primary":"#1a56db","secondary":"#6b7280","accent":"#f59e0b","background":"#ffffff","text":"#111827"}'::jsonb,
  buttons JSONB NOT NULL DEFAULT '{"radius":"8px","style":"filled"}'::jsonb,
  typography JSONB NOT NULL DEFAULT '{"fontFamily":"Inter","headingSize":"2xl","bodySize":"base"}'::jsonb,
  layout JSONB NOT NULL DEFAULT '{"headerStyle":"default","footerStyle":"default","sidebarEnabled":false}'::jsonb,
  pages JSONB NOT NULL DEFAULT '{}'::jsonb,
  sections JSONB NOT NULL DEFAULT '[]'::jsonb,
  custom_css TEXT,
  custom_js TEXT,
  created_at TIMESTAMP NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS store_media (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  store_id UUID NOT NULL REFERENCES stores(id) ON DELETE CASCADE,
  url TEXT NOT NULL,
  media_type VARCHAR(30) NOT NULL DEFAULT 'IMAGE',
  media_view VARCHAR(50) NOT NULL,
  sort_order INT NOT NULL DEFAULT 0,
  created_at TIMESTAMP NOT NULL DEFAULT NOW(),
  CONSTRAINT chk_store_media_view CHECK (media_view IN (
    'favicon','logo','banner','thumbnail',
    'gallery-1','gallery-2','gallery-3','gallery-4','gallery-5',
    'extra-1','extra-2','extra-3','extra-4','extra-5'
  ))
);
CREATE INDEX IF NOT EXISTS idx_store_media_store_sort ON store_media(store_id, sort_order);

-- ─── Vehicle Reference Data ─────────────────────────────────────────────────
CREATE TABLE IF NOT EXISTS vehicle_brands (
  id SERIAL PRIMARY KEY,
  name VARCHAR(100) UNIQUE NOT NULL,
  logo_url TEXT,
  country_of_origin VARCHAR(2)
);

CREATE TABLE IF NOT EXISTS vehicle_models (
  id SERIAL PRIMARY KEY,
  brand_id INT NOT NULL REFERENCES vehicle_brands(id),
  name VARCHAR(100) NOT NULL,
  UNIQUE (brand_id, name)
);

CREATE TABLE IF NOT EXISTS body_types (
  id SERIAL PRIMARY KEY,
  name VARCHAR(100) UNIQUE NOT NULL,
  icon_name VARCHAR(50)
);

CREATE TABLE IF NOT EXISTS ad_categories (
  id SERIAL PRIMARY KEY,
  name VARCHAR(100) UNIQUE NOT NULL,
  icon_name VARCHAR(50),
  sort_order INT NOT NULL DEFAULT 0
);

-- ─── Vehicle Ads ────────────────────────────────────────────────────────────
CREATE TABLE IF NOT EXISTS vehicle_ads (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  owner_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  store_id UUID REFERENCES stores(id) ON DELETE SET NULL,
  title VARCHAR(255) NOT NULL,
  description TEXT,
  brand_id INT NOT NULL REFERENCES vehicle_brands(id),
  model_id INT NOT NULL REFERENCES vehicle_models(id),
  body_type_id INT REFERENCES body_types(id),
  category_id INT REFERENCES ad_categories(id),
  year INT NOT NULL,
  mileage INT,
  fuel_type VARCHAR(30),
  transmission VARCHAR(30),
  condition VARCHAR(30) NOT NULL DEFAULT 'USED',
  price NUMERIC(15,2) NOT NULL,
  currency VARCHAR(10) NOT NULL DEFAULT 'USD',
  country VARCHAR(2) NOT NULL,
  city VARCHAR(100),
  latitude NUMERIC(10,6),
  longitude NUMERIC(10,6),
  address VARCHAR(255),
  status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
  is_bidding_enabled BOOLEAN NOT NULL DEFAULT FALSE,
  is_preorder_enabled BOOLEAN NOT NULL DEFAULT FALSE,
  views INT NOT NULL DEFAULT 0,
  created_at TIMESTAMP NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMP NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_vehicle_ads_country_city ON vehicle_ads(country, city);
CREATE INDEX IF NOT EXISTS idx_vehicle_ads_location ON vehicle_ads(latitude, longitude);
CREATE INDEX IF NOT EXISTS idx_vehicle_ads_brand_model ON vehicle_ads(brand_id, model_id);
CREATE INDEX IF NOT EXISTS idx_vehicle_ads_price ON vehicle_ads(price);
CREATE INDEX IF NOT EXISTS idx_vehicle_ads_store_id ON vehicle_ads(store_id);
CREATE INDEX IF NOT EXISTS idx_vehicle_ads_owner_status ON vehicle_ads(owner_id, status);
CREATE INDEX IF NOT EXISTS idx_vehicle_ads_status_created ON vehicle_ads(status, created_at DESC);

CREATE TABLE IF NOT EXISTS vehicle_media (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  ad_id UUID NOT NULL REFERENCES vehicle_ads(id) ON DELETE CASCADE,
  url TEXT NOT NULL,
  media_type VARCHAR(30) NOT NULL DEFAULT 'IMAGE',
  media_view VARCHAR(50) NOT NULL,
  sort_order INT NOT NULL DEFAULT 0,
  CONSTRAINT chk_vehicle_media_view CHECK (media_view IN (
    'front','back','left','right',
    'interior-front','interior-back','interior-left','interior-right',
    'interior-top','interior-bottom',
    'extra-1','extra-2','extra-3','extra-4','extra-5'
  ))
);
CREATE INDEX IF NOT EXISTS idx_vehicle_media_ad_sort ON vehicle_media(ad_id, sort_order);

CREATE TABLE IF NOT EXISTS vehicle_ad_likes (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  ad_id UUID NOT NULL REFERENCES vehicle_ads(id) ON DELETE CASCADE,
  created_at TIMESTAMP NOT NULL DEFAULT NOW(),
  UNIQUE (user_id, ad_id)
);
CREATE INDEX IF NOT EXISTS idx_vehicle_ad_likes_ad ON vehicle_ad_likes(ad_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_vehicle_ad_likes_user ON vehicle_ad_likes(user_id, created_at DESC);

-- ─── Quota & Pricing ────────────────────────────────────────────────────────
CREATE TABLE IF NOT EXISTS user_ad_quota (
  id SERIAL PRIMARY KEY,
  user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  period_start DATE NOT NULL,
  period_end DATE NOT NULL,
  free_ads_limit INT NOT NULL DEFAULT 3,
  free_ads_used INT NOT NULL DEFAULT 0,
  UNIQUE (user_id, period_start, period_end)
);

CREATE TABLE IF NOT EXISTS pricing_rules (
  id SERIAL PRIMARY KEY,
  country VARCHAR(2) NOT NULL,
  category_id INT NOT NULL REFERENCES ad_categories(id),
  month DATE NOT NULL,
  base_price NUMERIC(15,2) NOT NULL,
  extra_ad_price NUMERIC(15,2) NOT NULL,
  store_subscription_price NUMERIC(15,2) NOT NULL,
  currency VARCHAR(10) NOT NULL DEFAULT 'USD',
  UNIQUE (country, category_id, month)
);

-- ─── Order Requests (Match System) ─────────────────────────────────────────
CREATE TABLE IF NOT EXISTS order_requests (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  category_id INT REFERENCES ad_categories(id),
  brand_id INT REFERENCES vehicle_brands(id),
  model_id INT REFERENCES vehicle_models(id),
  year_min INT,
  year_max INT,
  budget_min NUMERIC(15,2),
  budget_max NUMERIC(15,2),
  currency VARCHAR(10),
  country VARCHAR(2),
  city VARCHAR(100),
  latitude NUMERIC(10,6),
  longitude NUMERIC(10,6),
  description TEXT,
  status VARCHAR(30) NOT NULL DEFAULT 'OPEN',
  created_at TIMESTAMP NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMP NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_order_requests_user ON order_requests(user_id);
CREATE INDEX IF NOT EXISTS idx_order_requests_status ON order_requests(status, created_at DESC);

CREATE TABLE IF NOT EXISTS order_matches (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  order_request_id UUID NOT NULL REFERENCES order_requests(id) ON DELETE CASCADE,
  ad_id UUID NOT NULL REFERENCES vehicle_ads(id) ON DELETE CASCADE,
  match_score NUMERIC(5,2),
  created_at TIMESTAMP NOT NULL DEFAULT NOW(),
  notified BOOLEAN NOT NULL DEFAULT FALSE,
  UNIQUE (order_request_id, ad_id)
);

-- ─── Bidding / Auctions ─────────────────────────────────────────────────────
CREATE TABLE IF NOT EXISTS bidding_events (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  ad_id UUID NOT NULL UNIQUE REFERENCES vehicle_ads(id) ON DELETE CASCADE,
  seller_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  start_price NUMERIC(15,2) NOT NULL,
  reserve_price NUMERIC(15,2),
  min_increment NUMERIC(15,2) NOT NULL DEFAULT 100.00,
  currency VARCHAR(10) NOT NULL,
  start_time TIMESTAMP NOT NULL,
  end_time TIMESTAMP NOT NULL,
  status VARCHAR(30) NOT NULL DEFAULT 'SCHEDULED',
  winner_id UUID REFERENCES users(id),
  winning_bid NUMERIC(15,2),
  created_at TIMESTAMP NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS bids (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  event_id UUID NOT NULL REFERENCES bidding_events(id) ON DELETE CASCADE,
  bidder_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  amount NUMERIC(15,2) NOT NULL,
  created_at TIMESTAMP NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_bids_event_created_at ON bids(event_id, created_at DESC);

-- ─── Chat ──────────────────────────────────────────────────────────────────
CREATE TABLE IF NOT EXISTS conversations (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  ad_id UUID REFERENCES vehicle_ads(id) ON DELETE SET NULL,
  order_request_id UUID REFERENCES order_requests(id) ON DELETE SET NULL,
  buyer_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  seller_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  last_message TEXT,
  last_message_at TIMESTAMP,
  buyer_unread INT NOT NULL DEFAULT 0,
  seller_unread INT NOT NULL DEFAULT 0,
  created_at TIMESTAMP NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_conversations_buyer ON conversations(buyer_id, last_message_at DESC);
CREATE INDEX IF NOT EXISTS idx_conversations_seller ON conversations(seller_id, last_message_at DESC);

CREATE TABLE IF NOT EXISTS messages (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  conversation_id UUID NOT NULL REFERENCES conversations(id) ON DELETE CASCADE,
  sender_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  content TEXT NOT NULL,
  message_type VARCHAR(20) NOT NULL DEFAULT 'TEXT',
  attachment_url TEXT,
  created_at TIMESTAMP NOT NULL DEFAULT NOW(),
  is_read BOOLEAN NOT NULL DEFAULT FALSE
);
CREATE INDEX IF NOT EXISTS idx_messages_conversation_created_at ON messages(conversation_id, created_at);

-- ─── Garage ─────────────────────────────────────────────────────────────────
CREATE TABLE IF NOT EXISTS garage_items (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  brand_id INT REFERENCES vehicle_brands(id),
  model_id INT REFERENCES vehicle_models(id),
  year INT,
  mileage INT,
  color VARCHAR(50),
  vin VARCHAR(50),
  notes TEXT,
  estimated_price NUMERIC(15,2),
  currency VARCHAR(10),
  last_estimated_at TIMESTAMP,
  created_at TIMESTAMP NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_garage_items_user ON garage_items(user_id);

-- ─── Blog ──────────────────────────────────────────────────────────────────
CREATE TABLE IF NOT EXISTS blog_posts (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  author_id UUID REFERENCES users(id) ON DELETE SET NULL,
  title VARCHAR(255) NOT NULL,
  slug VARCHAR(255) NOT NULL UNIQUE,
  excerpt TEXT,
  content TEXT NOT NULL,
  cover_image_url TEXT,
  status VARCHAR(30) NOT NULL DEFAULT 'DRAFT',
  published_at TIMESTAMP,
  views INT NOT NULL DEFAULT 0,
  created_at TIMESTAMP NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMP NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_blog_posts_status_published ON blog_posts(status, published_at DESC);

CREATE TABLE IF NOT EXISTS blog_tags (
  id SERIAL PRIMARY KEY,
  name VARCHAR(100) UNIQUE NOT NULL,
  slug VARCHAR(100) UNIQUE NOT NULL
);

CREATE TABLE IF NOT EXISTS blog_post_tags (
  post_id UUID NOT NULL REFERENCES blog_posts(id) ON DELETE CASCADE,
  tag_id INT NOT NULL REFERENCES blog_tags(id) ON DELETE CASCADE,
  PRIMARY KEY (post_id, tag_id)
);

-- ─── Payments ──────────────────────────────────────────────────────────────
CREATE TABLE IF NOT EXISTS payments (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  purpose VARCHAR(50) NOT NULL,
  reference_id UUID,
  amount NUMERIC(15,2) NOT NULL,
  currency VARCHAR(10) NOT NULL,
  gateway VARCHAR(30) NOT NULL DEFAULT 'PAYHERE',
  gateway_payment_id VARCHAR(255),
  status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
  raw_request JSONB,
  raw_response JSONB,
  created_at TIMESTAMP NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMP NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_payments_user_created_at ON payments(user_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_payments_gateway_id ON payments(gateway_payment_id);

-- ─── Notifications ─────────────────────────────────────────────────────────
CREATE TABLE IF NOT EXISTS notifications (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  type VARCHAR(50) NOT NULL,
  title VARCHAR(255),
  message TEXT,
  data JSONB,
  action_url TEXT,
  is_read BOOLEAN NOT NULL DEFAULT FALSE,
  created_at TIMESTAMP NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_notifications_user_created_at ON notifications(user_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_notifications_user_unread ON notifications(user_id, is_read) WHERE is_read = FALSE;

-- ─── Preorders ─────────────────────────────────────────────────────────────
CREATE TABLE IF NOT EXISTS preorders (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  ad_id UUID NOT NULL REFERENCES vehicle_ads(id) ON DELETE CASCADE,
  customer_id UUID REFERENCES users(id) ON DELETE SET NULL,
  customer_name VARCHAR(200),
  customer_email VARCHAR(255),
  customer_phone VARCHAR(50),
  message TEXT,
  budget_min NUMERIC(15,2),
  budget_max NUMERIC(15,2),
  currency VARCHAR(10),
  note TEXT,
  available_from DATE,
  deposit_amount NUMERIC(15,2),
  deposit_currency VARCHAR(10),
  payment_id UUID REFERENCES payments(id) ON DELETE SET NULL,
  status VARCHAR(30) NOT NULL DEFAULT 'NEW',
  created_at TIMESTAMP NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMP NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_preorders_ad_created_at ON preorders(ad_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_preorders_customer_created_at ON preorders(customer_id, created_at DESC);

CREATE TABLE IF NOT EXISTS preorder_messages (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  preorder_id UUID NOT NULL REFERENCES preorders(id) ON DELETE CASCADE,
  sender_user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  message TEXT NOT NULL,
  created_at TIMESTAMP NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_preorder_messages_preorder ON preorder_messages(preorder_id, created_at);

-- ─── AI Vector Search ──────────────────────────────────────────────────────
CREATE TABLE IF NOT EXISTS vehicle_ad_embeddings (
  ad_id UUID PRIMARY KEY REFERENCES vehicle_ads(id) ON DELETE CASCADE,
  embedding vector(1536) NOT NULL,
  country VARCHAR(2),
  city VARCHAR(100),
  category_id INT REFERENCES ad_categories(id),
  price NUMERIC(15,2),
  currency VARCHAR(10),
  updated_at TIMESTAMP NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_vehicle_ad_embeddings_vector
  ON vehicle_ad_embeddings USING ivfflat (embedding vector_cosine_ops) WITH (lists = 100);
CREATE INDEX IF NOT EXISTS idx_vehicle_ad_embeddings_filters
  ON vehicle_ad_embeddings(country, city, category_id, price);

-- ─── Seed Data ──────────────────────────────────────────────────────────────
INSERT INTO vehicle_brands (name, country_of_origin) VALUES
  ('Toyota', 'JP'), ('Honda', 'JP'), ('Nissan', 'JP'), ('Mitsubishi', 'JP'),
  ('Suzuki', 'JP'), ('Mazda', 'JP'), ('Subaru', 'JP'),
  ('BMW', 'DE'), ('Mercedes-Benz', 'DE'), ('Audi', 'DE'), ('Volkswagen', 'DE'),
  ('Ford', 'US'), ('Chevrolet', 'US'), ('Tesla', 'US'),
  ('Hyundai', 'KR'), ('Kia', 'KR'), ('Lexus', 'JP'),
  ('Land Rover', 'GB'), ('Jeep', 'US'), ('Volvo', 'SE')
ON CONFLICT (name) DO NOTHING;

INSERT INTO vehicle_models (brand_id, name) VALUES
  (1, 'Camry'), (1, 'Corolla'), (1, 'Prado'), (1, 'Hilux'), (1, 'Fortuner'), (1, 'RAV4'), (1, 'Land Cruiser'), (1, 'Yaris'),
  (2, 'Civic'), (2, 'CR-V'), (2, 'Accord'), (2, 'HR-V'), (2, 'Fit'),
  (3, 'X-Trail'), (3, 'Navara'), (3, 'Pathfinder'), (3, 'Qashqai'),
  (4, 'Montero'), (4, 'L200'), (4, 'Eclipse Cross'),
  (5, 'Swift'), (5, 'Vitara'), (5, 'Jimny'),
  (6, 'CX-5'), (6, 'Mazda3'), (6, 'BT-50'),
  (7, 'Forester'), (7, 'Outback'), (7, 'XV'),
  (8, 'X5'), (8, '3 Series'), (8, '5 Series'), (8, 'X3'),
  (9, 'C-Class'), (9, 'E-Class'), (9, 'GLC'), (9, 'S-Class'),
  (10, 'A4'), (10, 'Q5'), (10, 'Q7'), (10, 'A6'),
  (11, 'Golf'), (11, 'Tiguan'), (11, 'Polo'),
  (12, 'F-150'), (12, 'Explorer'), (12, 'Ranger'),
  (13, 'Silverado'), (13, 'Tahoe'),
  (14, 'Model 3'), (14, 'Model Y'), (14, 'Model X'), (14, 'Cybertruck'),
  (15, 'Tucson'), (15, 'Santa Fe'), (15, 'Elantra'),
  (16, 'Sportage'), (16, 'Sorento'), (16, 'Stinger'),
  (17, 'RX'), (17, 'LX'), (17, 'NX'),
  (18, 'Defender'), (18, 'Discovery'), (18, 'Range Rover'),
  (19, 'Wrangler'), (19, 'Grand Cherokee'),
  (20, 'XC90'), (20, 'XC60'), (20, 'S60')
ON CONFLICT (brand_id, name) DO NOTHING;

INSERT INTO body_types (name) VALUES
  ('Sedan'), ('SUV'), ('Pickup Truck'), ('Hatchback'), ('Coupe'),
  ('Van'), ('Minivan'), ('Wagon'), ('Convertible'), ('Off-Road')
ON CONFLICT (name) DO NOTHING;

INSERT INTO ad_categories (name, sort_order) VALUES
  ('Cars', 1), ('SUVs & 4x4s', 2), ('Trucks & Pickups', 3),
  ('Vans & Minivans', 4), ('Motorcycles', 5), ('Buses & Minibuses', 6),
  ('Heavy Machinery', 7), ('Boats & Marine', 8), ('Parts & Accessories', 9)
ON CONFLICT (name) DO NOTHING;

ANALYZE;
