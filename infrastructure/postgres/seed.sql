-- ═══════════════════════════════════════════════════════════════════════════
--  MarketWave · Sample Seed Data
--  Apply: docker exec -i mw-postgres psql -U mw_user marketwave < infrastructure/postgres/seed.sql
--
--  All sample user passwords: Password123!
--  Re-runnable: every INSERT uses ON CONFLICT DO NOTHING
-- ═══════════════════════════════════════════════════════════════════════════

-- ─── Sample Users ───────────────────────────────────────────────────────────
-- Fixed UUIDs for idempotency:
--   admin:   00000000-0000-0000-0000-000000000001
--   seller1: 00000000-0000-0000-0000-000000000002  (Rajiv Perera, LK)
--   seller2: 00000000-0000-0000-0000-000000000003  (Sarah Johnson, US)
--   buyer1:  00000000-0000-0000-0000-000000000004  (Ahmed Hassan, LK)
--   buyer2:  00000000-0000-0000-0000-000000000005  (Emma Wilson, AU)

INSERT INTO users (id, email, password_hash, role, status, first_name, last_name, phone, country, city, created_at, updated_at)
VALUES
  ('00000000-0000-0000-0000-000000000001',
   'admin@marketwave.com',
   crypt('Password123!', gen_salt('bf', 10)),
   'ADMIN', 'ACTIVE', 'Admin', 'MarketWave', '+1-555-000-0001', 'US', 'New York',
   NOW() - INTERVAL '180 days', NOW()),

  ('00000000-0000-0000-0000-000000000002',
   'rajiv@example.com',
   crypt('Password123!', gen_salt('bf', 10)),
   'SELLER', 'ACTIVE', 'Rajiv', 'Perera', '+94-77-100-2000', 'LK', 'Colombo',
   NOW() - INTERVAL '120 days', NOW()),

  ('00000000-0000-0000-0000-000000000003',
   'sarah@example.com',
   crypt('Password123!', gen_salt('bf', 10)),
   'SELLER', 'ACTIVE', 'Sarah', 'Johnson', '+1-310-555-3000', 'US', 'Los Angeles',
   NOW() - INTERVAL '90 days', NOW()),

  ('00000000-0000-0000-0000-000000000004',
   'ahmed@example.com',
   crypt('Password123!', gen_salt('bf', 10)),
   'BUYER', 'ACTIVE', 'Ahmed', 'Hassan', '+94-71-400-4000', 'LK', 'Kandy',
   NOW() - INTERVAL '60 days', NOW()),

  ('00000000-0000-0000-0000-000000000005',
   'emma@example.com',
   crypt('Password123!', gen_salt('bf', 10)),
   'BUYER', 'ACTIVE', 'Emma', 'Wilson', '+61-4-5500-5000', 'AU', 'Sydney',
   NOW() - INTERVAL '30 days', NOW())
ON CONFLICT (email) DO NOTHING;

-- Mark sample users as email-verified
-- (is_email_verified column is added by auth-service on first startup via ddl-auto=update)
DO $$
BEGIN
  IF EXISTS (
    SELECT 1 FROM information_schema.columns
    WHERE table_name = 'users' AND column_name = 'is_email_verified'
  ) THEN
    UPDATE users SET is_email_verified = true
    WHERE email IN (
      'admin@marketwave.com', 'rajiv@example.com', 'sarah@example.com',
      'ahmed@example.com', 'emma@example.com'
    );
  END IF;
END $$;

-- ─── User Settings ──────────────────────────────────────────────────────────
INSERT INTO user_settings (user_id, language, currency, dark_mode, email_notifications_enabled)
SELECT id, 'en', CASE WHEN country = 'LK' THEN 'LKR' WHEN country = 'AU' THEN 'AUD' ELSE 'USD' END, false, true
FROM users
WHERE email IN ('admin@marketwave.com','rajiv@example.com','sarah@example.com','ahmed@example.com','emma@example.com')
ON CONFLICT (user_id) DO NOTHING;

-- ─── Stores ─────────────────────────────────────────────────────────────────
INSERT INTO stores (id, owner_id, name, slug, description, country, city, address, latitude, longitude, status, views, created_at, updated_at)
VALUES
  ('00000000-0000-0000-0001-000000000001',
   '00000000-0000-0000-0000-000000000002',
   'Perera Motors',
   'perera-motors',
   'Premium pre-owned vehicles in the heart of Colombo. Specializing in Japanese and Korean imports with full service history. All vehicles undergo a 150-point inspection before listing.',
   'LK', 'Colombo', '45 Galle Road, Colombo 03',
   6.895990, 79.856880,
   'ACTIVE', 1420,
   NOW() - INTERVAL '115 days', NOW()),

  ('00000000-0000-0000-0001-000000000002',
   '00000000-0000-0000-0000-000000000003',
   'Johnson Auto Gallery',
   'johnson-auto-gallery',
   'Family-owned dealership serving the greater Los Angeles area since 2010. We carry a curated selection of luxury and performance vehicles with competitive financing options.',
   'US', 'Los Angeles', '8801 Sunset Blvd, West Hollywood, CA 90069',
   34.090280, -118.385690,
   'ACTIVE', 3180,
   NOW() - INTERVAL '85 days', NOW())
ON CONFLICT (id) DO NOTHING;

-- ─── Store Page Configs ──────────────────────────────────────────────────────
INSERT INTO store_page_configs (store_id, meta_title, meta_description, theme_name, theme_version,
  colors, buttons, typography, layout, pages, sections)
VALUES
  ('00000000-0000-0000-0001-000000000001',
   'Perera Motors – Quality Pre-Owned Vehicles in Colombo',
   'Browse our premium selection of pre-owned Japanese and Korean vehicles. Trusted dealer in Colombo with 150-point inspected stock.',
   'modern', '1.0',
   '{"primary":"#1a56db","secondary":"#0f172a","accent":"#f59e0b","background":"#ffffff","text":"#111827"}'::jsonb,
   '{"radius":"8px","style":"filled"}'::jsonb,
   '{"fontFamily":"Inter","headingSize":"2xl","bodySize":"base"}'::jsonb,
   '{"headerStyle":"default","footerStyle":"default","sidebarEnabled":false}'::jsonb,
   '{}'::jsonb, '[]'::jsonb),

  ('00000000-0000-0000-0001-000000000002',
   'Johnson Auto Gallery – Luxury Vehicles Los Angeles',
   'Discover our hand-picked selection of luxury and performance vehicles. Family-owned dealership serving Los Angeles since 2010.',
   'luxury', '1.0',
   '{"primary":"#0f172a","secondary":"#1e293b","accent":"#d97706","background":"#f8fafc","text":"#0f172a"}'::jsonb,
   '{"radius":"4px","style":"outlined"}'::jsonb,
   '{"fontFamily":"Playfair Display","headingSize":"3xl","bodySize":"base"}'::jsonb,
   '{"headerStyle":"transparent","footerStyle":"minimal","sidebarEnabled":false}'::jsonb,
   '{}'::jsonb, '[]'::jsonb)
ON CONFLICT (store_id) DO NOTHING;

-- ─── Store Media ─────────────────────────────────────────────────────────────
INSERT INTO store_media (id, store_id, url, media_type, media_view, sort_order)
VALUES
  ('00000000-0000-0000-0003-000000000001',
   '00000000-0000-0000-0001-000000000001',
   'https://images.unsplash.com/photo-1625047509248-ec889cbff17f?w=400&h=400&fit=crop&auto=format',
   'IMAGE', 'logo', 0),

  ('00000000-0000-0000-0003-000000000002',
   '00000000-0000-0000-0001-000000000001',
   'https://images.unsplash.com/photo-1503376780353-7e6692767b70?w=1400&h=400&fit=crop&auto=format',
   'IMAGE', 'banner', 0),

  ('00000000-0000-0000-0003-000000000003',
   '00000000-0000-0000-0001-000000000002',
   'https://images.unsplash.com/photo-1599901860904-17e6ed7083a0?w=400&h=400&fit=crop&auto=format',
   'IMAGE', 'logo', 0),

  ('00000000-0000-0000-0003-000000000004',
   '00000000-0000-0000-0001-000000000002',
   'https://images.unsplash.com/photo-1555215695-3004980ad54e?w=1400&h=400&fit=crop&auto=format',
   'IMAGE', 'banner', 0)
ON CONFLICT (id) DO NOTHING;

-- ─── Vehicle Ads ─────────────────────────────────────────────────────────────
-- Perera Motors (LK) — 5 ads
-- Johnson Auto Gallery (US) — 5 ads

INSERT INTO vehicle_ads (
  id, owner_id, store_id, title, description,
  brand_id, model_id, body_type_id, category_id,
  year, mileage, fuel_type, transmission, condition,
  price, currency, country, city, status,
  is_bidding_enabled, is_preorder_enabled, views,
  created_at, updated_at
)
VALUES
  -- ── LK ads ──────────────────────────────────────────────────────────────
  ('00000000-0000-0000-0002-000000000001',
   '00000000-0000-0000-0000-000000000002',
   '00000000-0000-0000-0001-000000000001',
   '2020 Toyota Corolla X – Full Option, Low Mileage',
   E'Pristine 2020 Toyota Corolla X with only 28,000 km on the clock. This single-owner vehicle has been maintained exclusively at Toyota Lanka authorized service centres. Full option spec includes push-start, reversing camera, dual-zone climate control, and 16" alloys.\n\nHighlights:\n• Engine: 1.8L DOHC (140 hp)\n• Fuel economy: 16 km/L (city)\n• Full service history available\n• First registration: March 2020\n\nPrice is negotiable for genuine buyers. Trade-ins welcome. Finance through National Development Bank available.',
   (SELECT id FROM vehicle_brands WHERE name = 'Toyota'),
   (SELECT id FROM vehicle_models WHERE name = 'Corolla' AND brand_id = (SELECT id FROM vehicle_brands WHERE name = 'Toyota')),
   (SELECT id FROM body_types WHERE name = 'Sedan'),
   (SELECT id FROM ad_categories WHERE name = 'Cars'),
   2020, 28000, 'Petrol', 'Automatic', 'Used',
   6950000, 'LKR', 'LK', 'Colombo', 'ACTIVE',
   false, false, 312,
   NOW() - INTERVAL '45 days', NOW() - INTERVAL '2 days'),

  ('00000000-0000-0000-0002-000000000002',
   '00000000-0000-0000-0000-000000000002',
   '00000000-0000-0000-0001-000000000001',
   '2019 Honda CR-V 2.0 i-MMD Hybrid – Colombo Registered',
   E'Exceptional condition Honda CR-V Hybrid, Colombo registered, one careful owner. The i-MMD hybrid system delivers outstanding fuel efficiency of 21 km/L. Equipped with Honda Sensing safety suite, panoramic sunroof, and leather seats.\n\nKey specs:\n• Engine: 2.0L i-MMD Hybrid (184 hp combined)\n• Transmission: e-CVT\n• Colour: Lunar Silver Metallic\n• Sunroof, heated seats, wireless charging\n\nFull option with genuine Honda floor mats and trunk liner. Recent 60,000 km major service completed.',
   (SELECT id FROM vehicle_brands WHERE name = 'Honda'),
   (SELECT id FROM vehicle_models WHERE name = 'CR-V' AND brand_id = (SELECT id FROM vehicle_brands WHERE name = 'Honda')),
   (SELECT id FROM body_types WHERE name = 'SUV'),
   (SELECT id FROM ad_categories WHERE name = 'SUVs & 4x4s'),
   2019, 61000, 'Hybrid', 'Automatic', 'Used',
   11200000, 'LKR', 'LK', 'Colombo', 'ACTIVE',
   false, true, 487,
   NOW() - INTERVAL '38 days', NOW() - INTERVAL '5 days'),

  ('00000000-0000-0000-0002-000000000003',
   '00000000-0000-0000-0000-000000000002',
   '00000000-0000-0000-0001-000000000001',
   '2021 Suzuki Jimny Sierra – Brand New Condition',
   E'Iconic 2021 Suzuki Jimny Sierra in Kinetic Yellow. Barely used with only 8,500 km. This is the new-generation Jimny with the ALLGRIP PRO 4WD system, perfect for Sri Lanka''s varied terrain.\n\nFeatures:\n• 1.5L K15B petrol engine (102 hp)\n• Part-time 4WD with low-range transfer\n• 7-inch Apple CarPlay/Android Auto\n• Front/rear diff lock\n• Ground clearance: 210 mm\n\nRare opportunity to own the most sought-after compact 4x4 in the country. No accidents, never off-road.',
   (SELECT id FROM vehicle_brands WHERE name = 'Suzuki'),
   (SELECT id FROM vehicle_models WHERE name = 'Jimny' AND brand_id = (SELECT id FROM vehicle_brands WHERE name = 'Suzuki')),
   (SELECT id FROM body_types WHERE name = 'Off-Road'),
   (SELECT id FROM ad_categories WHERE name = 'SUVs & 4x4s'),
   2021, 8500, 'Petrol', 'Manual', 'Used',
   8750000, 'LKR', 'LK', 'Colombo', 'ACTIVE',
   false, false, 891,
   NOW() - INTERVAL '22 days', NOW() - INTERVAL '1 day'),

  ('00000000-0000-0000-0002-000000000004',
   '00000000-0000-0000-0000-000000000002',
   '00000000-0000-0000-0001-000000000001',
   '2018 Toyota Hilux Revo Double Cab – Work-Ready',
   E'Reliable 2018 Toyota Hilux Revo 2.8G 4x4 Double Cab in solid condition. Used for light commercial duties, always serviced at Toyota Lanka. Bull bar, tow hitch, and bed liner included.\n\nSpecs:\n• 2.8L GD-6 diesel turbo (177 hp / 450 Nm)\n• 6-speed manual, 4WD with low-range\n• 97,000 km (mixed city/highway)\n• Load capacity: 1 tonne\n• Roof rack, LED driving lights\n\nIdeal for construction, agriculture, or dual-purpose family/work use. Timing belt replaced at 80,000 km.',
   (SELECT id FROM vehicle_brands WHERE name = 'Toyota'),
   (SELECT id FROM vehicle_models WHERE name = 'Hilux' AND brand_id = (SELECT id FROM vehicle_brands WHERE name = 'Toyota')),
   (SELECT id FROM body_types WHERE name = 'Pickup Truck'),
   (SELECT id FROM ad_categories WHERE name = 'Trucks & Pickups'),
   2018, 97000, 'Diesel', 'Manual', 'Used',
   9400000, 'LKR', 'LK', 'Colombo', 'ACTIVE',
   false, false, 234,
   NOW() - INTERVAL '60 days', NOW() - INTERVAL '10 days'),

  ('00000000-0000-0000-0002-000000000005',
   '00000000-0000-0000-0000-000000000002',
   '00000000-0000-0000-0001-000000000001',
   '2022 Hyundai Tucson 2.0 GLS – Showroom Condition',
   E'2022 Hyundai Tucson 2.0L GLS in Phantom Black Pearl. Owner emigrating — must sell. This is the third-generation Tucson with a bold parametric design and comprehensive safety tech.\n\nEquipment:\n• 2.0L MPI (156 hp) + 6-speed AT\n• Bluelink connected car technology\n• 10.25" touchscreen, Bose sound system\n• SmartSense ADAS suite\n• Wireless phone charging, ventilated front seats\n\nServiced every 5,000 km without fail. All receipts available. 3-year remaining factory warranty.',
   (SELECT id FROM vehicle_brands WHERE name = 'Hyundai'),
   (SELECT id FROM vehicle_models WHERE name = 'Tucson' AND brand_id = (SELECT id FROM vehicle_brands WHERE name = 'Hyundai')),
   (SELECT id FROM body_types WHERE name = 'SUV'),
   (SELECT id FROM ad_categories WHERE name = 'SUVs & 4x4s'),
   2022, 19500, 'Petrol', 'Automatic', 'Used',
   13800000, 'LKR', 'LK', 'Colombo', 'ACTIVE',
   false, true, 653,
   NOW() - INTERVAL '15 days', NOW() - INTERVAL '3 days'),

  -- ── US ads ───────────────────────────────────────────────────────────────
  ('00000000-0000-0000-0002-000000000006',
   '00000000-0000-0000-0000-000000000003',
   '00000000-0000-0000-0001-000000000002',
   '2021 Tesla Model Y Long Range AWD – Full Self-Driving',
   E'Stunning 2021 Tesla Model Y Long Range AWD in Midnight Silver Metallic. This lightly used EV comes with the Full Self-Driving (FSD) Capability package valued at $15,000.\n\nHighlights:\n• Range: 330 miles EPA estimated\n• 0–60 mph in 4.4 seconds\n• Dual motor AWD, 384 hp combined\n• Premium white interior with heated rear seats\n• 21" Überturbine wheels\n• FSD beta enabled, Navigate on Autopilot active\n\nHome charging equipment included (NEMA 14-50 adapter). 7-seat configuration. No accidents, clean Carfax. Remaining warranty transferable.',
   (SELECT id FROM vehicle_brands WHERE name = 'Tesla'),
   (SELECT id FROM vehicle_models WHERE name = 'Model Y' AND brand_id = (SELECT id FROM vehicle_brands WHERE name = 'Tesla')),
   (SELECT id FROM body_types WHERE name = 'SUV'),
   (SELECT id FROM ad_categories WHERE name = 'SUVs & 4x4s'),
   2021, 18400, 'Electric', 'Automatic', 'Used',
   42900, 'USD', 'US', 'Los Angeles', 'ACTIVE',
   false, false, 1243,
   NOW() - INTERVAL '20 days', NOW() - INTERVAL '1 day'),

  ('00000000-0000-0000-0002-000000000007',
   '00000000-0000-0000-0000-000000000003',
   '00000000-0000-0000-0001-000000000002',
   '2020 BMW X5 xDrive40i – M Sport Package',
   E'Immaculate 2020 BMW X5 xDrive40i finished in Mineral White Metallic over cognac Vernasca leather. Loaded with the M Sport package and executive options.\n\nNotable features:\n• 3.0L B58 turbocharged inline-six (335 hp)\n• xDrive AWD with air suspension\n• M Sport exterior: 22" wheels, sport exhaust\n• Bowers & Wilkins Diamond surround sound\n• Panoramic Sky Lounge LED roof\n• Heads-Up Display, Night Vision\n• Rear seat entertainment screens\n\nOne owner, dealer-maintained, clean title. BMW Premium Care warranty valid through 2025.',
   (SELECT id FROM vehicle_brands WHERE name = 'BMW'),
   (SELECT id FROM vehicle_models WHERE name = 'X5' AND brand_id = (SELECT id FROM vehicle_brands WHERE name = 'BMW')),
   (SELECT id FROM body_types WHERE name = 'SUV'),
   (SELECT id FROM ad_categories WHERE name = 'SUVs & 4x4s'),
   2020, 32000, 'Petrol', 'Automatic', 'Used',
   58500, 'USD', 'US', 'Los Angeles', 'ACTIVE',
   false, false, 876,
   NOW() - INTERVAL '35 days', NOW() - INTERVAL '4 days'),

  ('00000000-0000-0000-0002-000000000008',
   '00000000-0000-0000-0000-000000000003',
   '00000000-0000-0000-0001-000000000002',
   '2022 Mercedes-Benz GLC 300 4MATIC – AMG Line',
   E'One of the finest pre-owned GLC 300 4MATICs available in Southern California. AMG Line exterior with Obsidian Black metallic paint and AMG Night Package.\n\nStandard and optional features:\n• 2.0L turbocharged 4-cylinder (255 hp)\n• 9G-TRONIC automatic, 4MATIC AWD\n• AMG sport steering wheel with Touch Controls\n• MBUX infotainment with 10.25" dual screens\n• Burmester surround sound\n• Active Brake Assist, Blind Spot, Lane Keeping\n• Memory seats, ambient lighting (64 colors)\n\nCertified Pre-Owned eligible. Two key fobs, all books and manuals included.',
   (SELECT id FROM vehicle_brands WHERE name = 'Mercedes-Benz'),
   (SELECT id FROM vehicle_models WHERE name = 'GLC' AND brand_id = (SELECT id FROM vehicle_brands WHERE name = 'Mercedes-Benz')),
   (SELECT id FROM body_types WHERE name = 'SUV'),
   (SELECT id FROM ad_categories WHERE name = 'SUVs & 4x4s'),
   2022, 14200, 'Petrol', 'Automatic', 'Used',
   54900, 'USD', 'US', 'Los Angeles', 'ACTIVE',
   false, true, 542,
   NOW() - INTERVAL '12 days', NOW() - INTERVAL '2 days'),

  ('00000000-0000-0000-0002-000000000009',
   '00000000-0000-0000-0000-000000000003',
   '00000000-0000-0000-0001-000000000002',
   '2019 Ford F-150 Lariat SuperCrew – Towing Package',
   E'Ready-to-work 2019 Ford F-150 Lariat SuperCrew 4x4 in Agate Black. This well-optioned truck is fitted with the Heavy-Duty Trailer Tow package (11,600 lb capacity).\n\nConfiguration:\n• 5.0L Ti-VCT V8 (395 hp / 400 lb-ft)\n• SelectShift 10-speed auto\n• SYNC 3 with 8" screen, navigation\n• FX4 Off-Road Package\n• Power running boards, spray-in bedliner\n• 360° camera system\n• Pro Trailer Backup Assist\n\nUsed for towing a fifth-wheel RV. All maintenance performed at Ford dealer. Extended warranty to 100,000 miles available.',
   (SELECT id FROM vehicle_brands WHERE name = 'Ford'),
   (SELECT id FROM vehicle_models WHERE name = 'F-150' AND brand_id = (SELECT id FROM vehicle_brands WHERE name = 'Ford')),
   (SELECT id FROM body_types WHERE name = 'Pickup Truck'),
   (SELECT id FROM ad_categories WHERE name = 'Trucks & Pickups'),
   2019, 54000, 'Petrol', 'Automatic', 'Used',
   38800, 'USD', 'US', 'Los Angeles', 'ACTIVE',
   false, false, 398,
   NOW() - INTERVAL '50 days', NOW() - INTERVAL '7 days'),

  ('00000000-0000-0000-0002-000000000010',
   '00000000-0000-0000-0000-000000000003',
   '00000000-0000-0000-0001-000000000002',
   '2023 Audi Q5 Prestige 55 TFSI e – Plug-In Hybrid',
   E'Nearly new 2023 Audi Q5 55 TFSI e Prestige in Navarra Blue with Valcona leather/Alcantara interior. This plug-in hybrid covers up to 29 miles on electric power alone.\n\nPrestige equipment includes:\n• 2.0L TFSI + electric motor (362 hp combined)\n• Quattro AWD with sport differential\n• Bang & Olufsen 3D Premium Sound (19 speakers)\n• MMI Navigation Plus, virtual cockpit plus\n• Panoramic sunroof, adaptive air suspension\n• Matrix LED headlights\n• 21" 5-arm Rotor design wheels\n\nUnder full Audi factory warranty (4yr/50k). Charging cable (Level 1 + Level 2) included.',
   (SELECT id FROM vehicle_brands WHERE name = 'Audi'),
   (SELECT id FROM vehicle_models WHERE name = 'Q5' AND brand_id = (SELECT id FROM vehicle_brands WHERE name = 'Audi')),
   (SELECT id FROM body_types WHERE name = 'SUV'),
   (SELECT id FROM ad_categories WHERE name = 'SUVs & 4x4s'),
   2023, 9200, 'Hybrid', 'Automatic', 'Like New',
   67500, 'USD', 'US', 'Los Angeles', 'ACTIVE',
   false, true, 721,
   NOW() - INTERVAL '8 days', NOW())
ON CONFLICT (id) DO NOTHING;

-- ─── Vehicle Media ───────────────────────────────────────────────────────────
INSERT INTO vehicle_media (id, ad_id, url, media_type, media_view, sort_order)
VALUES
  -- Toyota Corolla (ad 001)
  ('00000000-0000-0000-0004-000000000001', '00000000-0000-0000-0002-000000000001',
   'https://images.unsplash.com/photo-1494976689811-9ccb87ab6b8a?w=1200&h=800&fit=crop&auto=format',
   'IMAGE', 'front', 0),
  ('00000000-0000-0000-0004-000000000002', '00000000-0000-0000-0002-000000000001',
   'https://images.unsplash.com/photo-1494976689811-9ccb87ab6b8a?w=1200&h=800&fit=crop&auto=format&sat=-20',
   'IMAGE', 'back', 1),
  ('00000000-0000-0000-0004-000000000003', '00000000-0000-0000-0002-000000000001',
   'https://images.unsplash.com/photo-1503376780353-7e6692767b70?w=1200&h=800&fit=crop&auto=format',
   'IMAGE', 'interior-front', 2),

  -- Honda CR-V (ad 002)
  ('00000000-0000-0000-0004-000000000004', '00000000-0000-0000-0002-000000000002',
   'https://images.unsplash.com/photo-1519641471654-ac9f31ae2044?w=1200&h=800&fit=crop&auto=format',
   'IMAGE', 'front', 0),
  ('00000000-0000-0000-0004-000000000005', '00000000-0000-0000-0002-000000000002',
   'https://images.unsplash.com/photo-1519641471654-ac9f31ae2044?w=1200&h=800&fit=crop&auto=format&hue=20',
   'IMAGE', 'left', 1),
  ('00000000-0000-0000-0004-000000000006', '00000000-0000-0000-0002-000000000002',
   'https://images.unsplash.com/photo-1503376780353-7e6692767b70?w=1200&h=800&fit=crop&auto=format&brightness=10',
   'IMAGE', 'interior-front', 2),

  -- Suzuki Jimny (ad 003)
  ('00000000-0000-0000-0004-000000000007', '00000000-0000-0000-0002-000000000003',
   'https://images.unsplash.com/photo-1570733117311-d990c3816c47?w=1200&h=800&fit=crop&auto=format',
   'IMAGE', 'front', 0),
  ('00000000-0000-0000-0004-000000000008', '00000000-0000-0000-0002-000000000003',
   'https://images.unsplash.com/photo-1570733117311-d990c3816c47?w=1200&h=800&fit=crop&auto=format&sat=10',
   'IMAGE', 'right', 1),
  ('00000000-0000-0000-0004-000000000009', '00000000-0000-0000-0002-000000000003',
   'https://images.unsplash.com/photo-1549317661-bd32c8ce0db2?w=1200&h=800&fit=crop&auto=format',
   'IMAGE', 'extra-1', 2),

  -- Toyota Hilux (ad 004)
  ('00000000-0000-0000-0004-000000000010', '00000000-0000-0000-0002-000000000004',
   'https://images.unsplash.com/photo-1580274455191-1c2c5f2a68f5?w=1200&h=800&fit=crop&auto=format',
   'IMAGE', 'front', 0),
  ('00000000-0000-0000-0004-000000000011', '00000000-0000-0000-0002-000000000004',
   'https://images.unsplash.com/photo-1580274455191-1c2c5f2a68f5?w=1200&h=800&fit=crop&auto=format&sat=-10',
   'IMAGE', 'back', 1),
  ('00000000-0000-0000-0004-000000000012', '00000000-0000-0000-0002-000000000004',
   'https://images.unsplash.com/photo-1614028674026-a65e31bfd27c?w=1200&h=800&fit=crop&auto=format',
   'IMAGE', 'interior-front', 2),

  -- Hyundai Tucson (ad 005)
  ('00000000-0000-0000-0004-000000000013', '00000000-0000-0000-0002-000000000005',
   'https://images.unsplash.com/photo-1549317661-bd32c8ce0db2?w=1200&h=800&fit=crop&auto=format',
   'IMAGE', 'front', 0),
  ('00000000-0000-0000-0004-000000000014', '00000000-0000-0000-0002-000000000005',
   'https://images.unsplash.com/photo-1549317661-bd32c8ce0db2?w=1200&h=800&fit=crop&auto=format&hue=-10',
   'IMAGE', 'left', 1),
  ('00000000-0000-0000-0004-000000000015', '00000000-0000-0000-0002-000000000005',
   'https://images.unsplash.com/photo-1503376780353-7e6692767b70?w=1200&h=800&fit=crop&auto=format&contrast=10',
   'IMAGE', 'interior-front', 2),

  -- Tesla Model Y (ad 006)
  ('00000000-0000-0000-0004-000000000016', '00000000-0000-0000-0002-000000000006',
   'https://images.unsplash.com/photo-1617788138017-80ad40651399?w=1200&h=800&fit=crop&auto=format',
   'IMAGE', 'front', 0),
  ('00000000-0000-0000-0004-000000000017', '00000000-0000-0000-0002-000000000006',
   'https://images.unsplash.com/photo-1617788138017-80ad40651399?w=1200&h=800&fit=crop&auto=format&sat=-20',
   'IMAGE', 'back', 1),
  ('00000000-0000-0000-0004-000000000018', '00000000-0000-0000-0002-000000000006',
   'https://images.unsplash.com/photo-1539786774582-0707555f1f72?w=1200&h=800&fit=crop&auto=format',
   'IMAGE', 'interior-front', 2),

  -- BMW X5 (ad 007)
  ('00000000-0000-0000-0004-000000000019', '00000000-0000-0000-0002-000000000007',
   'https://images.unsplash.com/photo-1555215695-3004980ad54e?w=1200&h=800&fit=crop&auto=format',
   'IMAGE', 'front', 0),
  ('00000000-0000-0000-0004-000000000020', '00000000-0000-0000-0002-000000000007',
   'https://images.unsplash.com/photo-1555215695-3004980ad54e?w=1200&h=800&fit=crop&auto=format&sat=10',
   'IMAGE', 'left', 1),
  ('00000000-0000-0000-0004-000000000021', '00000000-0000-0000-0002-000000000007',
   'https://images.unsplash.com/photo-1503376780353-7e6692767b70?w=1200&h=800&fit=crop&auto=format&sat=20',
   'IMAGE', 'interior-front', 2),

  -- Mercedes GLC (ad 008)
  ('00000000-0000-0000-0004-000000000022', '00000000-0000-0000-0002-000000000008',
   'https://images.unsplash.com/photo-1618843479313-40f8afb4b4d8?w=1200&h=800&fit=crop&auto=format',
   'IMAGE', 'front', 0),
  ('00000000-0000-0000-0004-000000000023', '00000000-0000-0000-0002-000000000008',
   'https://images.unsplash.com/photo-1618843479313-40f8afb4b4d8?w=1200&h=800&fit=crop&auto=format&hue=15',
   'IMAGE', 'right', 1),
  ('00000000-0000-0000-0004-000000000024', '00000000-0000-0000-0002-000000000008',
   'https://images.unsplash.com/photo-1503376780353-7e6692767b70?w=1200&h=800&fit=crop&auto=format&hue=30',
   'IMAGE', 'interior-front', 2),

  -- Ford F-150 (ad 009)
  ('00000000-0000-0000-0004-000000000025', '00000000-0000-0000-0002-000000000009',
   'https://images.unsplash.com/photo-1558618666-fcd25c85cd64?w=1200&h=800&fit=crop&auto=format',
   'IMAGE', 'front', 0),
  ('00000000-0000-0000-0004-000000000026', '00000000-0000-0000-0002-000000000009',
   'https://images.unsplash.com/photo-1558618666-fcd25c85cd64?w=1200&h=800&fit=crop&auto=format&sat=-10',
   'IMAGE', 'back', 1),
  ('00000000-0000-0000-0004-000000000027', '00000000-0000-0000-0002-000000000009',
   'https://images.unsplash.com/photo-1614028674026-a65e31bfd27c?w=1200&h=800&fit=crop&auto=format&sat=10',
   'IMAGE', 'extra-1', 2),

  -- Audi Q5 (ad 010)
  ('00000000-0000-0000-0004-000000000028', '00000000-0000-0000-0002-000000000010',
   'https://images.unsplash.com/photo-1606152421802-db97b9c7a11b?w=1200&h=800&fit=crop&auto=format',
   'IMAGE', 'front', 0),
  ('00000000-0000-0000-0004-000000000029', '00000000-0000-0000-0002-000000000010',
   'https://images.unsplash.com/photo-1606152421802-db97b9c7a11b?w=1200&h=800&fit=crop&auto=format&hue=20',
   'IMAGE', 'left', 1),
  ('00000000-0000-0000-0004-000000000030', '00000000-0000-0000-0002-000000000010',
   'https://images.unsplash.com/photo-1539786774582-0707555f1f72?w=1200&h=800&fit=crop&auto=format&sat=5',
   'IMAGE', 'interior-front', 2)
ON CONFLICT (id) DO NOTHING;

-- ─── Blog Tags ───────────────────────────────────────────────────────────────
INSERT INTO blog_tags (name, slug)
VALUES
  ('Buying Guide', 'buying-guide'),
  ('Market News',  'market-news'),
  ('Electric Vehicles', 'electric-vehicles'),
  ('SUVs', 'suvs'),
  ('Maintenance Tips', 'maintenance-tips'),
  ('Luxury Cars', 'luxury-cars'),
  ('Sri Lanka Market', 'sri-lanka-market')
ON CONFLICT (slug) DO NOTHING;

-- ─── Blog Posts ──────────────────────────────────────────────────────────────
INSERT INTO blog_posts (id, author_id, title, slug, excerpt, content, cover_image_url, status, published_at, views, created_at, updated_at)
VALUES
  ('00000000-0000-0000-0005-000000000001',
   '00000000-0000-0000-0000-000000000001',
   '10 Things to Check Before Buying a Used Car in Sri Lanka',
   '10-things-to-check-before-buying-used-car-sri-lanka',
   'Buying a used car is one of the biggest financial decisions you will make. Here are the ten most critical checks you must perform before handing over any money.',
   E'## Why Due Diligence Matters\n\nThe Sri Lanka used car market is vibrant but can be tricky for first-time buyers. With import duties pushing prices high, a bad purchase can cost you millions in unexpected repairs.\n\n## 1. Check the Revenue Licence & Registration\n\nThe CR (Certificate of Registration) should match the engine number, chassis number, and the seller''s NIC. Obtain a certified extract from the DMT to verify there are no encumbrances.\n\n## 2. Verify No Outstanding Finance\n\nCall the vehicle''s bank or leasing company to confirm it''s fully settled. Do NOT proceed if the seller cannot produce a letter of clearance.\n\n## 3. Inspect the Body Panels Under Good Light\n\nUse a magnet on body panels. A weak magnetic pull indicates filler (Bondo) — a sign of hidden accident damage. Panel gaps should be uniform.\n\n## 4. Check the Engine Bay\n\nLook for oil leaks around gaskets, fresh paint (accident repair), mismatched bolts, and the condition of belts and hoses.\n\n## 5. Run a Cold Start\n\nAlways see the car started cold. Smoke on startup, rough idling, or warning lights that clear after a few seconds are red flags.\n\n## 6. Test Drive at Highway Speed\n\nTake it above 80 km/h. Vibrations suggest wheel balancing or suspension issues. Let go of the steering briefly — the car should track straight.\n\n## 7. Check Tyre Wear Patterns\n\nUneven tyre wear reveals alignment or suspension problems. All four tyres should show similar wear depth.\n\n## 8. Verify Service History\n\nA full stamped service book is gold. Even better: call the dealership directly with the registration number to verify service records.\n\n## 9. Run an Emissions Test\n\nBroken emission standards mean the car will fail the annual Revenue Licence renewal. Insist on a recent emission test certificate.\n\n## 10. Get an Independent Pre-Purchase Inspection\n\nPay a qualified mechanic (not one recommended by the seller) Rs. 3,000–5,000 for a thorough pre-purchase inspection. It''s the best money you''ll spend.\n\n## Final Thoughts\n\nPatience pays in the used car market. Never feel rushed. A legitimate seller will always accommodate a proper inspection.',
   'https://images.unsplash.com/photo-1487754180451-c456f719a1fc?w=1200&h=630&fit=crop&auto=format',
   'PUBLISHED', NOW() - INTERVAL '30 days', 2840,
   NOW() - INTERVAL '35 days', NOW() - INTERVAL '30 days'),

  ('00000000-0000-0000-0005-000000000002',
   '00000000-0000-0000-0000-000000000001',
   'Are Electric Vehicles Worth It in 2025? A Sri Lanka Perspective',
   'are-electric-vehicles-worth-it-2025-sri-lanka',
   'EV adoption is accelerating globally, but does it make financial sense in Sri Lanka given the current electricity tariffs and charging infrastructure?',
   E'## The EV Revolution Reaches Sri Lanka\n\nElectric vehicles are no longer a novelty. With import duty revisions and CEB''s expanding charging network, 2025 may be the turning point for EV adoption in Sri Lanka.\n\n## Total Cost of Ownership\n\nLet''s compare a 2022 Toyota Corolla Hybrid vs a comparable EV:\n\n| | Hybrid | EV |\n|---|---|---|\n| Purchase price | Rs. 7.5M | Rs. 11M |\n| Fuel/energy per 100 km | Rs. 650 | Rs. 280 |\n| Annual maintenance | Rs. 45,000 | Rs. 12,000 |\n| Break-even point | — | ~6 years |\n\n## Charging Infrastructure Reality\n\nAs of early 2025, CEB operates 87 public DC fast chargers islandwide, primarily in Colombo, Galle, and Kandy. However, 68% of EV owners in Sri Lanka charge exclusively at home overnight — the most cost-effective option.\n\n## Range Anxiety in a Small Island\n\nSri Lanka''s longest major route (Colombo to Kataragama) is approximately 300 km. Modern EVs like the Nissan Leaf e+ (226 km WLTP) may struggle, but the BYD Atto 3 (420 km) handles it comfortably.\n\n## Import Duty Structure\n\nThe 2024 budget introduced a reduced import duty structure for BEVs with a battery capacity under 40 kWh. This has made sub-compact EVs like the Kia Niro EV significantly more accessible.\n\n## Our Verdict\n\nFor Colombo residents who drive under 60 km per day and can charge at home: **EVs are now financially compelling**. For those in outstation areas without reliable charging: stick with hybrids for now.',
   'https://images.unsplash.com/photo-1617788138017-80ad40651399?w=1200&h=630&fit=crop&auto=format',
   'PUBLISHED', NOW() - INTERVAL '14 days', 1560,
   NOW() - INTERVAL '18 days', NOW() - INTERVAL '14 days'),

  ('00000000-0000-0000-0005-000000000003',
   '00000000-0000-0000-0000-000000000001',
   'Understanding Vehicle Financing Options in Sri Lanka (2025)',
   'vehicle-financing-options-sri-lanka-2025',
   'Navigating leasing versus bank loans, interest rate comparison, and everything you need to know about financing your next vehicle purchase.',
   E'## Leasing vs Bank Loan: What''s the Difference?\n\nThis is one of the most common questions from first-time buyers. Both allow you to spread payments over time, but the ownership structure differs significantly.\n\n**Bank Loan:** You own the vehicle outright from day one. The bank holds a mortgage over it until the loan is settled.\n\n**Leasing:** The leasing company owns the vehicle. You are paying for the right to use it. Ownership transfers only after the final payment and any residual fee.\n\n## Current Interest Rates (May 2025)\n\n| Institution | Type | Rate (p.a.) |\n|---|---|---|\n| People''s Bank | Loan | 12.5% |\n| Commercial Bank | Loan | 13.2% |\n| LOLC Finance | Lease | 15.8% |\n| Seylan Bank | Loan | 13.5% |\n\n*Rates vary by customer profile, LTV ratio, and vehicle age.*\n\n## How Much Can You Borrow?\n\nMost institutions offer 70–80% LTV (loan-to-value). This means for a Rs. 7,000,000 vehicle, you need a minimum deposit of Rs. 1,400,000–2,100,000.\n\n## Hidden Costs to Watch\n\n- Stamp duty on the loan agreement\n- Valuation fees (Rs. 3,000–7,000)\n- Insurance (mandatory, bundled by some lenders)\n- Processing fees (0.5–1% of loan value)\n\n## Tips for Getting a Better Rate\n\n1. **Compare at least 3 institutions** before accepting any offer\n2. **Bring a guarantor** if your income is borderline\n3. **Higher deposit = lower interest** — often negotiable\n4. **Ask for a fixed rate** during high-inflation periods\n\n## Use Our Pre-Order Feature\n\nIf you''ve seen a vehicle on MarketWave that you want but need time to arrange financing, use the Pre-Order feature to hold it while you secure your loan.',
   'https://images.unsplash.com/photo-1554224155-8d04cb21cd6c?w=1200&h=630&fit=crop&auto=format',
   'PUBLISHED', NOW() - INTERVAL '7 days', 890,
   NOW() - INTERVAL '10 days', NOW() - INTERVAL '7 days')
ON CONFLICT (id) DO NOTHING;

-- ─── Blog Post Tags ───────────────────────────────────────────────────────────
INSERT INTO blog_post_tags (post_id, tag_id)
SELECT '00000000-0000-0000-0005-000000000001', id FROM blog_tags WHERE slug IN ('buying-guide', 'sri-lanka-market')
ON CONFLICT DO NOTHING;

INSERT INTO blog_post_tags (post_id, tag_id)
SELECT '00000000-0000-0000-0005-000000000002', id FROM blog_tags WHERE slug IN ('electric-vehicles', 'market-news', 'sri-lanka-market')
ON CONFLICT DO NOTHING;

INSERT INTO blog_post_tags (post_id, tag_id)
SELECT '00000000-0000-0000-0005-000000000003', id FROM blog_tags WHERE slug IN ('buying-guide', 'sri-lanka-market')
ON CONFLICT DO NOTHING;

-- ─── Pricing Rules ───────────────────────────────────────────────────────────
-- LK (Sri Lanka) — per category for the current month
INSERT INTO pricing_rules (country, category_id, month, base_price, extra_ad_price, store_subscription_price, currency)
SELECT 'LK', id, DATE_TRUNC('month', NOW())::DATE, 990, 490, 4900, 'LKR'
FROM ad_categories WHERE name IN ('Cars', 'SUVs & 4x4s', 'Trucks & Pickups')
ON CONFLICT (country, category_id, month) DO NOTHING;

INSERT INTO pricing_rules (country, category_id, month, base_price, extra_ad_price, store_subscription_price, currency)
SELECT 'LK', id, DATE_TRUNC('month', NOW())::DATE, 490, 290, 2900, 'LKR'
FROM ad_categories WHERE name IN ('Motorcycles', 'Parts & Accessories')
ON CONFLICT (country, category_id, month) DO NOTHING;

-- US (United States)
INSERT INTO pricing_rules (country, category_id, month, base_price, extra_ad_price, store_subscription_price, currency)
SELECT 'US', id, DATE_TRUNC('month', NOW())::DATE, 9.99, 4.99, 49.99, 'USD'
FROM ad_categories WHERE name IN ('Cars', 'SUVs & 4x4s', 'Trucks & Pickups')
ON CONFLICT (country, category_id, month) DO NOTHING;

INSERT INTO pricing_rules (country, category_id, month, base_price, extra_ad_price, store_subscription_price, currency)
SELECT 'US', id, DATE_TRUNC('month', NOW())::DATE, 4.99, 2.99, 29.99, 'USD'
FROM ad_categories WHERE name IN ('Motorcycles', 'Parts & Accessories')
ON CONFLICT (country, category_id, month) DO NOTHING;

-- ─── Preorders ────────────────────────────────────────────────────────────────
-- Buyer Ahmed Hassan has placed a preorder on the Honda CR-V (ad 002)
INSERT INTO preorders (id, ad_id, customer_id, customer_name, customer_email, customer_phone, message, budget_max, currency, available_from, status, created_at, updated_at)
VALUES
  ('00000000-0000-0000-0006-000000000001',
   '00000000-0000-0000-0002-000000000002',
   '00000000-0000-0000-0000-000000000004',
   'Ahmed Hassan',
   'ahmed@example.com',
   '+94-71-400-4000',
   'Very interested in this CR-V. I have financing pre-approved from People''s Bank. Can we arrange a test drive this weekend? I can make a decision quickly if the vehicle is as described.',
   11500000, 'LKR',
   (NOW() + INTERVAL '3 days')::DATE,
   'NEW',
   NOW() - INTERVAL '2 days', NOW() - INTERVAL '2 days'),

  -- Emma Wilson has preordered the Audi Q5 (ad 010)
  ('00000000-0000-0000-0006-000000000002',
   '00000000-0000-0000-0002-000000000010',
   '00000000-0000-0000-0000-000000000005',
   'Emma Wilson',
   'emma@example.com',
   '+61-4-5500-5000',
   'Relocating from Sydney to LA next month. This Q5 fits exactly what I need. Happy to put down a deposit to hold it. Please confirm if the Level 2 EVSE charger is included.',
   70000, 'USD',
   (NOW() + INTERVAL '14 days')::DATE,
   'NEW',
   NOW() - INTERVAL '1 day', NOW() - INTERVAL '1 day')
ON CONFLICT (id) DO NOTHING;

-- ─── Garage Items ─────────────────────────────────────────────────────────────
-- Ahmed Hassan has his current car in the garage
INSERT INTO garage_items (id, user_id, brand_id, model_id, year, mileage, color, notes, estimated_price, currency, created_at)
VALUES
  ('00000000-0000-0000-0007-000000000001',
   '00000000-0000-0000-0000-000000000004',
   (SELECT id FROM vehicle_brands WHERE name = 'Toyota'),
   (SELECT id FROM vehicle_models WHERE name = 'Yaris' AND brand_id = (SELECT id FROM vehicle_brands WHERE name = 'Toyota')),
   2017, 82000, 'Silver',
   'Current daily driver. Considering trading in when I buy the CR-V. AC compressor replaced 2024.',
   2800000, 'LKR',
   NOW() - INTERVAL '10 days'),

  -- Emma Wilson has a car she is selling
  ('00000000-0000-0000-0007-000000000002',
   '00000000-0000-0000-0000-000000000005',
   (SELECT id FROM vehicle_brands WHERE name = 'Subaru'),
   (SELECT id FROM vehicle_models WHERE name = 'Outback' AND brand_id = (SELECT id FROM vehicle_brands WHERE name = 'Subaru')),
   2018, 74000, 'Wilderness Green',
   'Selling before moving to LA. Great condition, all service done at Subaru dealer.',
   22500, 'USD',
   NOW() - INTERVAL '5 days')
ON CONFLICT (id) DO NOTHING;

-- ─── Notifications ───────────────────────────────────────────────────────────
INSERT INTO notifications (id, user_id, type, title, message, action_url, is_read, created_at)
VALUES
  ('00000000-0000-0000-0008-000000000001',
   '00000000-0000-0000-0000-000000000002',
   'PREORDER_NEW',
   'New Pre-Order Request',
   'Ahmed Hassan has placed a pre-order on your Honda CR-V listing.',
   '/seller/preorders',
   false,
   NOW() - INTERVAL '2 days'),

  ('00000000-0000-0000-0008-000000000002',
   '00000000-0000-0000-0000-000000000003',
   'PREORDER_NEW',
   'New Pre-Order Request',
   'Emma Wilson has placed a pre-order on your Audi Q5 Prestige listing.',
   '/seller/preorders',
   false,
   NOW() - INTERVAL '1 day'),

  ('00000000-0000-0000-0008-000000000003',
   '00000000-0000-0000-0000-000000000004',
   'AD_VIEW_MILESTONE',
   'Your Saved Ad is Popular',
   'The Honda CR-V you are interested in has received 487 views. Act fast!',
   '/vehicles/00000000-0000-0000-0002-000000000002',
   true,
   NOW() - INTERVAL '5 days'),

  ('00000000-0000-0000-0008-000000000004',
   '00000000-0000-0000-0000-000000000002',
   'AD_VIEW_MILESTONE',
   'Listing Hit 500 Views',
   'Your Suzuki Jimny listing has reached 500 views. Consider featuring it for more exposure.',
   '/seller/ads',
   false,
   NOW() - INTERVAL '3 days'),

  ('00000000-0000-0000-0008-000000000005',
   '00000000-0000-0000-0000-000000000001',
   'SYSTEM',
   'Welcome to MarketWave Admin',
   'The platform has 5 registered users and 10 active listings. Check the dashboard for full stats.',
   '/admin',
   true,
   NOW() - INTERVAL '1 day')
ON CONFLICT (id) DO NOTHING;

-- ─── Order Requests (Buyer Wish-list) ────────────────────────────────────────
-- Ahmed Hassan is looking for a specific type of vehicle
INSERT INTO order_requests (id, user_id, category_id, brand_id, year_min, year_max, budget_min, budget_max, currency, country, city, description, status, created_at, updated_at)
VALUES
  ('00000000-0000-0000-0009-000000000001',
   '00000000-0000-0000-0000-000000000004',
   (SELECT id FROM ad_categories WHERE name = 'SUVs & 4x4s'),
   (SELECT id FROM vehicle_brands WHERE name = 'Honda'),
   2018, 2023,
   8000000, 13000000,
   'LKR', 'LK', 'Colombo',
   'Looking for a Honda CR-V or similar Japanese SUV, hybrid preferred. Must have full service history. Willing to consider Colombo and suburbs within 30 km.',
   'OPEN',
   NOW() - INTERVAL '7 days', NOW() - INTERVAL '7 days')
ON CONFLICT (id) DO NOTHING;

-- ─── Refresh statistics ──────────────────────────────────────────────────────
ANALYZE users, stores, vehicle_ads, vehicle_media, blog_posts, notifications, preorders;
