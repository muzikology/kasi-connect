-- LOCAL DEVELOPMENT ONLY: made-up businesses so the app has something to show. Never run elsewhere.
-- Run from the repository root:
--   Get-Content scripts\demo-data.sql | docker compose exec -T db psql -U kasiconnect -d kasiconnect

BEGIN;

DELETE FROM businesses WHERE owner_phone = '+27800000000';

CREATE TEMP TABLE demo (
    id uuid DEFAULT gen_random_uuid(), name text, about text, slug text, suburb text, lat float8, lng float8,
    landmark text, home boolean, delivery boolean, opens time, closes time, item1 text, price1 numeric,
    item2 text, price2 numeric
) ON COMMIT DROP;

INSERT INTO demo (name, about, slug, suburb, lat, lng, landmark, home, delivery, opens, closes, item1, price1,
                  item2, price2) VALUES
 ('Mama Joy''s Kota Spot', 'Kotas made to order, with real chips.', 'kota', 'Soweto', -26.2480, 27.8550,
  'Opposite the Vilakazi Street taxi stop', false, true, '09:00', '20:00', 'Quarter kota', 35, 'Full house kota', 65),
 ('Gogo Thandi Bakes', 'Fresh vetkoek and scones from my kitchen.', 'baking', 'Soweto', -26.2520, 27.8600,
  NULL, true, false, '07:00', '15:00', 'Vetkoek (6)', 30, 'Scones (dozen)', 60),
 ('Sipho Cuts', 'Fades, shaves and line-ups. Walk in any time.', 'barber', 'Alexandra', -26.1035, 28.0960,
  'Next to the community hall', false, false, '08:00', '19:00', 'Haircut', 60, 'Beard trim', 30),
 ('Zanele Braids Studio', 'Box braids, cornrows and twists.', 'salon', 'Tembisa', -25.9965, 28.2265,
  'Blue container near the clinic', false, false, '09:00', '18:00', 'Cornrows', 150, 'Box braids', 450),
 ('Ekasi Shisanyama', 'Wood fire braai until late.', 'shisanyama', 'Mamelodi', -25.7175, 28.3965,
  'Corner by the big marula tree', false, true, '12:00', '02:00', 'Braai plate', 90, 'Boerewors roll', 35),
 ('Quick Fix Phones', 'Screens, batteries and charging ports.', 'phone-repair', 'Braamfontein', -26.1932, 28.0345,
  'Shop 4, ground floor', false, false, '08:30', '17:30', 'Screen replacement', NULL, 'Battery', 250),
 ('Shine Bright Car Wash', 'Hand wash and valet.', 'car-wash', 'Katlehong', -26.3335, 28.1505,
  'Behind the filling station', false, false, '08:00', '17:00', 'Exterior wash', 50, 'Full valet', 200),
 ('Nomsa Home Meals', 'Plates of home-cooked food, delivered nearby.', 'home-cooking', 'Soshanguve', -25.4735, 28.1005,
  NULL, true, true, '11:00', '19:00', 'Pap, stew and greens', 55, 'Sunday seven colours', 80);

INSERT INTO businesses (id, owner_phone, name, description, phone, whatsapp, status, offers_delivery,
    offers_collection, home_based, published_at, details_confirmed_at, created_at, updated_at, version)
SELECT id, '+27800000000', name, about, '+27800000000', '+27800000000', 'PUBLISHED', delivery, true, home,
    now(), now(), now(), now(), 0
FROM demo;

INSERT INTO business_locations (business_id, latitude, longitude, public_latitude, public_longitude, suburb, landmark)
SELECT id, lat, lng,
    CASE WHEN home THEN (floor(lat / 0.005) + 0.5) * 0.005 ELSE lat END,
    CASE WHEN home THEN (floor(lng / 0.005) + 0.5) * 0.005 ELSE lng END,
    suburb, landmark
FROM demo;

INSERT INTO business_categories (business_id, category_id, pending)
SELECT demo.id, c.id, false FROM demo JOIN categories c ON c.slug = demo.slug;

INSERT INTO business_hours (business_id, day_of_week, opens, closes)
SELECT demo.id, day, opens, closes FROM demo CROSS JOIN generate_series(1, 7) AS day;

INSERT INTO catalogue_items (id, business_id, type, name, price, currency, available, created_at, updated_at)
SELECT gen_random_uuid(), demo.id, 'PRODUCT', item.name, item.price, 'ZAR', true, now(), now()
FROM demo CROSS JOIN LATERAL (VALUES (item1, price1), (item2, price2)) AS item (name, price);

COMMIT;
