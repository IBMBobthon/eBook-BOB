-- =====================================================================
-- E-Bookstore: PostgreSQL seed data (PostgreSQL 13+)
--
--   5 categories | 10 authors | 25 books | 10 users | 11 addresses
--   15 orders (23 order items) | 20 payments
--
-- Target:  an EMPTY database that already has the schema from
--          src/main/resources/db/migration/V1__init_schema.sql (or db/schema.sql
--          without its sample-data section).
-- Do NOT run this on top of the dev seed (V2__sample_data.sql): ids would clash.
--          To reload, un-comment the reset block below first.
--
-- Run:     psql -d ebookstore -v ON_ERROR_STOP=1 -f db/seed_data.sql
-- Login:   every user has the password  Password@123  (BCrypt hash below)
-- Dates:   relative to now(), so "recent" orders stay recent when you load the file.
-- =====================================================================

BEGIN;

-- ---------------------------------------------------------------------
-- OPTIONAL RESET (destructive!) - removes ALL data and restarts ids at 1
-- ---------------------------------------------------------------------
-- TRUNCATE recommendations, payments, order_items, orders, cart_items, carts,
--          book_authors, books, authors, categories, addresses, users
--          RESTART IDENTITY CASCADE;
-- ALTER SEQUENCE order_number_seq RESTART WITH 1;

-- ---------------------------------------------------------------------
-- 1. USERS (10)  id 1 = ADMIN, ids 2-10 = CUSTOMER, id 9 is disabled
-- ---------------------------------------------------------------------
INSERT INTO users (id, email, password_hash, first_name, last_name, phone, role, enabled, last_login_at, created_by) VALUES
 (1,  'admin@ebookstore.example',  '$2a$10$tvYT2gWrtMg3ASNULxbYC.3bQ0ZrEIbdphqUuk20WP6QfSIC/ToXC', 'Store',   'Admin',     NULL,            'ADMIN',    TRUE,  now() - INTERVAL '1 hour',   'seed'),
 (2,  'asha.rao@example.com',      '$2a$10$tvYT2gWrtMg3ASNULxbYC.3bQ0ZrEIbdphqUuk20WP6QfSIC/ToXC', 'Asha',    'Rao',       '+919800000002', 'CUSTOMER', TRUE,  now() - INTERVAL '2 days',   'seed'),
 (3,  'vikram.nair@example.com',   '$2a$10$tvYT2gWrtMg3ASNULxbYC.3bQ0ZrEIbdphqUuk20WP6QfSIC/ToXC', 'Vikram',  'Nair',      '+919800000003', 'CUSTOMER', TRUE,  now() - INTERVAL '5 days',   'seed'),
 (4,  'meera.iyer@example.com',    '$2a$10$tvYT2gWrtMg3ASNULxbYC.3bQ0ZrEIbdphqUuk20WP6QfSIC/ToXC', 'Meera',   'Iyer',      '+919800000004', 'CUSTOMER', TRUE,  now() - INTERVAL '1 day',    'seed'),
 (5,  'rohan.mehta@example.com',   '$2a$10$tvYT2gWrtMg3ASNULxbYC.3bQ0ZrEIbdphqUuk20WP6QfSIC/ToXC', 'Rohan',   'Mehta',     '+919800000005', 'CUSTOMER', TRUE,  now() - INTERVAL '9 hours',  'seed'),
 (6,  'sneha.kulkarni@example.com','$2a$10$tvYT2gWrtMg3ASNULxbYC.3bQ0ZrEIbdphqUuk20WP6QfSIC/ToXC', 'Sneha',   'Kulkarni',  '+919800000006', 'CUSTOMER', TRUE,  now() - INTERVAL '3 days',   'seed'),
 (7,  'arjun.singh@example.com',   '$2a$10$tvYT2gWrtMg3ASNULxbYC.3bQ0ZrEIbdphqUuk20WP6QfSIC/ToXC', 'Arjun',   'Singh',     '+919800000007', 'CUSTOMER', TRUE,  now() - INTERVAL '20 minutes','seed'),
 (8,  'divya.menon@example.com',   '$2a$10$tvYT2gWrtMg3ASNULxbYC.3bQ0ZrEIbdphqUuk20WP6QfSIC/ToXC', 'Divya',   'Menon',     '+919800000008', 'CUSTOMER', TRUE,  now() - INTERVAL '2 hours',  'seed'),
 (9,  'karan.shah@example.com',    '$2a$10$tvYT2gWrtMg3ASNULxbYC.3bQ0ZrEIbdphqUuk20WP6QfSIC/ToXC', 'Karan',   'Shah',      '+919800000009', 'CUSTOMER', FALSE, now() - INTERVAL '120 days', 'seed'),
 (10, 'lakshmi.pillai@example.com','$2a$10$tvYT2gWrtMg3ASNULxbYC.3bQ0ZrEIbdphqUuk20WP6QfSIC/ToXC', 'Lakshmi', 'Pillai',    '+919800000010', 'CUSTOMER', TRUE,  now() - INTERVAL '1 hour',   'seed');

-- ---------------------------------------------------------------------
-- 2. ADDRESSES (11) - needed because every order references an address
-- ---------------------------------------------------------------------
INSERT INTO addresses (id, user_id, label, full_name, phone, line1, line2, landmark, city, state, postal_code, is_default, created_by) VALUES
 (1,  2,  'Home',   'Asha Rao',        '+919800000002', '12 Lake View Road',   'Apt 4B',   'Near City Park',   'Bengaluru',         'Karnataka',   '560001', TRUE,  'seed'),
 (2,  2,  'Office', 'Asha Rao',        '+919800000002', '88 Tech Park',        NULL,       NULL,               'Bengaluru',         'Karnataka',   '560103', FALSE, 'seed'),
 (3,  3,  'Home',   'Vikram Nair',     '+919800000003', '7 Marine Drive',      NULL,       'Opp. Beach',       'Kochi',             'Kerala',      '682001', TRUE,  'seed'),
 (4,  4,  'Home',   'Meera Iyer',      '+919800000004', '21 Anna Salai',       'Floor 2',  NULL,               'Chennai',           'Tamil Nadu',  '600002', TRUE,  'seed'),
 (5,  5,  'Home',   'Rohan Mehta',     '+919800000005', '14 Hill Road',        'Flat 9',   'Near Bandstand',   'Mumbai',            'Maharashtra', '400050', TRUE,  'seed'),
 (6,  6,  'Home',   'Sneha Kulkarni',  '+919800000006', '5 Koregaon Park',     NULL,       NULL,               'Pune',              'Maharashtra', '411001', TRUE,  'seed'),
 (7,  7,  'Home',   'Arjun Singh',     '+919800000007', '31 Connaught Place',  'Block C',  NULL,               'New Delhi',         'Delhi',       '110001', TRUE,  'seed'),
 (8,  8,  'Home',   'Divya Menon',     '+919800000008', '9 Jubilee Hills',     NULL,       'Behind Metro',     'Hyderabad',         'Telangana',   '500033', TRUE,  'seed'),
 (9,  9,  'Home',   'Karan Shah',      '+919800000009', '66 CG Road',          NULL,       NULL,               'Ahmedabad',         'Gujarat',     '380009', TRUE,  'seed'),
 (10, 10, 'Home',   'Lakshmi Pillai',  '+919800000010', '3 Kowdiar Gardens',   NULL,       'Near Palace',      'Thiruvananthapuram','Kerala',      '695003', TRUE,  'seed'),
 (11, 5,  'Office', 'Rohan Mehta',     '+919800000005', '102 BKC One',         'Tower B',  NULL,               'Mumbai',            'Maharashtra', '400051', FALSE, 'seed');

-- ---------------------------------------------------------------------
-- 3. CATEGORIES (5)  1 Fiction > 4 Mystery & Thriller,  2 Non-Fiction > 5 Self-Help,  3 Science & Technology
-- ---------------------------------------------------------------------
INSERT INTO categories (id, parent_id, name, slug, description, created_by) VALUES
 (1, NULL, 'Fiction',               'fiction',             'Novels and short stories',                     'seed'),
 (2, NULL, 'Non-Fiction',           'non-fiction',         'History, society and real-world topics',       'seed'),
 (3, NULL, 'Science & Technology',  'science-technology',  'Software engineering, data and science',       'seed'),
 (4, 1,    'Mystery & Thriller',    'mystery-thriller',    'Crime, suspense and detective fiction',        'seed'),
 (5, 2,    'Self-Help',             'self-help',           'Habits, focus and personal finance',           'seed');

-- ---------------------------------------------------------------------
-- 4. AUTHORS (10) - books need authors for the "browse by author" feature
-- ---------------------------------------------------------------------
INSERT INTO authors (id, name, bio, created_by) VALUES
 (1,  'Marina Voss',      'Novelist known for atmospheric literary fiction.',               'seed'),
 (2,  'Tomas Ebert',      'Writes sweeping sea-faring historical fiction.',                 'seed'),
 (3,  'Priya Venkat',     'Author of warm family and small-town stories.',                  'seed'),
 (4,  'Rafael Duarte',    'Former journalist turned crime and thriller writer.',            'seed'),
 (5,  'Ingrid Solberg',   'Nordic-noir author with a background in forensic science.',      'seed'),
 (6,  'Kavita Menon',     'Historian specialising in trade routes and empires.',            'seed'),
 (7,  'Henry Okafor',     'Writer on politics, economics and personal finance.',            'seed'),
 (8,  'Arun Krishnan',    'Principal engineer and author of software architecture books.',  'seed'),
 (9,  'Sofia Lindqvist',  'Data scientist and popular-science author.',                     'seed'),
 (10, 'Neha Kapoor',      'Coach and bestselling author on habits and focus.',              'seed');

-- ---------------------------------------------------------------------
-- 5. BOOKS (25) - 5 per category; book 10 is out of stock on purpose
-- ---------------------------------------------------------------------
INSERT INTO books (id, isbn, title, description, category_id, publisher, language, format, pages,
                   published_on, mrp, sale_price, stock_qty, avg_rating, rating_count, sales_count, created_by) VALUES
 -- Fiction (1)
 (1,  '978-1-10000-001-0', 'The Lantern Keeper',                'A lighthouse keeper guards a secret that the sea keeps returning.',          1, 'Harbor Lane Press', 'English', 'PAPERBACK', 328, DATE '2023-02-14', 399.00, 319.00, 120, 4.40, 540, 1820, 'seed'),
 (2,  '978-1-10000-002-7', 'Salt and Silver Skies',             'Three generations of sailors chase one impossible voyage.',                  1, 'Harbor Lane Press', 'English', 'HARDCOVER', 412, DATE '2022-10-03', 599.00, 479.00,  45, 4.60, 410, 1330, 'seed'),
 (3,  '978-1-10000-003-4', 'A Garden of Small Rebellions',      'A quiet neighbourhood is changed by one stubborn gardener.',                 1, 'Pepperfield Books', 'English', 'PAPERBACK', 276, DATE '2024-04-22', 349.00, 279.00,  88, 4.10, 230,  760, 'seed'),
 (4,  '978-1-10000-004-1', 'The Clockmaker''s Daughter',        'A mechanical heart, a vanished father and a city that never keeps time.',    1, 'Pepperfield Books', 'English', 'EBOOK',     301, DATE '2021-07-19', 299.00, 199.00, 500, 4.30, 690, 2210, 'seed'),
 (5,  '978-1-10000-005-8', 'Monsoon Letters',                   'Letters across one rainy season reunite two estranged sisters.',             1, 'Harbor Lane Press', 'English', 'PAPERBACK', 254, DATE '2025-01-09', 329.00, 269.00,  64, 3.90,  85,  240, 'seed'),
 -- Mystery & Thriller (4)
 (6,  '978-1-10000-006-5', 'Dead Air at Midnight',              'A radio host hears a confession on live air and the clock starts.',          4, 'Nightshade',        'English', 'PAPERBACK', 362, DATE '2024-09-12', 379.00, 299.00,  76, 4.20, 380, 1190, 'seed'),
 (7,  '978-1-10000-007-2', 'The Ninth Witness',                 'A detective must find the one witness the court never called.',              4, 'Nightshade',        'English', 'HARDCOVER', 420, DATE '2023-05-30', 549.00, 439.00,  38, 4.50, 465, 1410, 'seed'),
 (8,  '978-1-10000-008-9', 'Cold Harbor Protocol',              'A fishing town, a frozen body and a secret research station.',               4, 'Nightshade',        'English', 'PAPERBACK', 388, DATE '2022-03-11', 399.00, 319.00,  52, 4.00, 295,  970, 'seed'),
 (9,  '978-1-10000-009-6', 'Whispers in Room 12',               'Every guest who stays in room twelve leaves a different story.',             4, 'Cedar & Quill',     'English', 'EBOOK',     290, DATE '2025-03-04', 249.00, 179.00, 400, 4.30, 120,  410, 'seed'),
 (10, '978-1-10000-010-2', 'The Quiet Informant',               'An accountant becomes the most dangerous person in the city.',               4, 'Cedar & Quill',     'English', 'PAPERBACK', 344, DATE '2021-11-23', 359.00, 289.00,   0, 3.80, 210,  880, 'seed'),
 -- Non-Fiction (2)
 (11, '978-1-10000-011-9', 'Rivers of Empire',                  'How great rivers shaped trade, war and the rise of empires.',                2, 'Meridian House',    'English', 'HARDCOVER', 480, DATE '2022-08-17', 699.00, 559.00,  33, 4.50, 310,  880, 'seed'),
 (12, '978-1-10000-012-6', 'The Salt Merchant''s Ledger',       'The accounts of a merchant family reveal a hidden economic history.',        2, 'Meridian House',    'English', 'PAPERBACK', 352, DATE '2023-09-05', 449.00, 359.00,  57, 4.20, 175,  520, 'seed'),
 (13, '978-1-10000-013-3', 'Voices of the Republic',            'First-hand accounts of the first decades of a young democracy.',             2, 'Meridian House',    'English', 'PAPERBACK', 400, DATE '2020-01-26', 499.00, 399.00,  41, 4.00, 140,  450, 'seed'),
 (14, '978-1-10000-014-0', 'Atlas of Forgotten Cities',         'Maps and stories of cities that vanished from the record.',                  2, 'Cedar & Quill',     'English', 'HARDCOVER', 296, DATE '2024-11-08', 799.00, 639.00,  25, 4.70, 205,  640, 'seed'),
 (15, '978-1-10000-015-7', 'Letters from the Frontier',         'Dispatches from the edge of an expanding empire.',                           2, 'Cedar & Quill',     'English', 'EBOOK',     260, DATE '2023-12-01', 299.00, 199.00, 300, 3.90,  60,  190, 'seed'),
 -- Science & Technology (3)
 (16, '978-1-10000-016-4', 'Designing Resilient Systems',       'Patterns for building software that survives failure.',                      3, 'Binary Bridge',     'English', 'PAPERBACK', 520, DATE '2024-02-15', 899.00, 719.00,  70, 4.60, 520, 1650, 'seed'),
 (17, '978-1-10000-017-1', 'Learning PostgreSQL the Hard Way',  'Indexes, query plans and transactions explained through real mistakes.',     3, 'Binary Bridge',     'English', 'PAPERBACK', 448, DATE '2023-06-20', 799.00, 639.00,  90, 4.50, 480, 1520, 'seed'),
 (18, '978-1-10000-018-8', 'Practical Machine Learning Patterns','Reusable solutions for taking machine learning models to production.',        3, 'Binary Bridge',     'English', 'PAPERBACK', 476, DATE '2024-07-30', 849.00, 679.00,  62, 4.40, 330, 1040, 'seed'),
 (19, '978-1-10000-019-5', 'Cosmos in a Teacup',                'Big ideas in physics explained with everyday kitchen experiments.',          3, 'Meridian House',    'English', 'HARDCOVER', 310, DATE '2022-05-12', 549.00, 439.00,  48, 4.30, 270,  810, 'seed'),
 (20, '978-1-10000-020-1', 'Cloud Native Java',                 'Building and operating Spring Boot services in the cloud.',                  3, 'Binary Bridge',     'English', 'EBOOK',     410, DATE '2025-02-10', 699.00, 499.00, 250, 4.20, 150,  520, 'seed'),
 -- Self-Help (5)
 (21, '978-1-10000-021-8', 'Small Habits, Big Shifts',          'Tiny daily changes that compound into a different life.',                    5, 'Pepperfield Books', 'English', 'PAPERBACK', 232, DATE '2023-01-17', 349.00, 279.00, 150, 4.50, 780, 3100, 'seed'),
 (22, '978-1-10000-022-5', 'The Calm Mind Method',              'A practical routine for stress, sleep and clear thinking.',                  5, 'Pepperfield Books', 'English', 'PAPERBACK', 214, DATE '2022-04-05', 299.00, 239.00, 130, 4.30, 640, 2450, 'seed'),
 (23, '978-1-10000-023-2', 'Focus Is a Superpower',             'Deep work and attention training for a distracted world.',                   5, 'Pepperfield Books', 'English', 'HARDCOVER', 268, DATE '2024-10-01', 449.00, 359.00,  85, 4.40, 390, 1260, 'seed'),
 (24, '978-1-10000-024-9', 'Money Without Fear',                'Plain-language personal finance for first-time investors.',                  5, 'Meridian House',    'English', 'PAPERBACK', 288, DATE '2021-09-14', 399.00, 319.00,  95, 4.10, 360, 1180, 'seed'),
 (25, '978-1-10000-025-6', 'Morning Pages for Makers',          'A daily writing practice for creators and builders.',                        5, 'Cedar & Quill',     'English', 'EBOOK',     198, DATE '2025-04-18', 249.00, 179.00, 350, 4.00,  90,  300, 'seed');

INSERT INTO book_authors (book_id, author_id) VALUES
 (1, 1), (2, 2), (3, 3), (4, 1), (5, 3),
 (6, 4), (7, 4), (7, 5), (8, 5), (9, 5), (10, 4),
 (11, 6), (12, 6), (13, 7), (14, 7), (15, 6),
 (16, 8), (17, 8), (18, 9), (19, 9), (20, 8),
 (21, 10), (22, 10), (23, 10), (23, 9), (24, 7), (25, 10);

-- ---------------------------------------------------------------------
-- 6. ORDERS (15)
--    Status mix: 6 DELIVERED, 2 SHIPPED, 3 CONFIRMED, 2 CANCELLED, 1 PENDING_PAYMENT, 1 PAYMENT_FAILED.
--    Rules mirrored from the app: shipping 40.00 when subtotal < 500.00, otherwise 0;
--    cancellable_until = placed_at + 48 hours; shipping_address is a JSON snapshot.
-- ---------------------------------------------------------------------
INSERT INTO orders (id, order_number, user_id, address_id, shipping_address, status,
                    subtotal, discount_amount, tax_amount, shipping_amount, total_amount,
                    placed_at, cancellable_until, cancelled_at, cancel_reason,
                    idempotency_key, created_at, created_by)
SELECT v.id, v.order_number, v.user_id, v.address_id,
       jsonb_strip_nulls(jsonb_build_object(
           'full_name', a.full_name, 'line1', a.line1, 'line2', a.line2,
           'city', a.city, 'state', a.state, 'postal_code', a.postal_code,
           'country_code', a.country_code)),
       v.status, v.subtotal, v.discount_amount, 0.00, v.shipping_amount, v.total_amount,
       v.placed_at, v.placed_at + INTERVAL '48 hours', v.cancelled_at::timestamptz, v.cancel_reason::varchar,
       v.idempotency_key, v.placed_at, 'seed'
FROM (VALUES
 -- id, order_number,      user, addr, status,            subtotal, discount, shipping, total,   placed_at,                           cancelled_at,                                        cancel_reason,                idempotency_key
 (1,  'EB-2026-000001',  2,  1,  'DELIVERED',       998.00,   0.00,    0.00,  998.00, now() - INTERVAL '60 days',                  NULL,                                                NULL,                         'seed-idem-0001'),
 (2,  'EB-2026-000002',  2,  2,  'DELIVERED',       738.00,  50.00,    0.00,  688.00, now() - INTERVAL '35 days',                  NULL,                                                NULL,                         'seed-idem-0002'),
 (3,  'EB-2026-000003',  3,  3,  'DELIVERED',       319.00,   0.00,   40.00,  359.00, now() - INTERVAL '45 days',                  NULL,                                                NULL,                         'seed-idem-0003'),
 (4,  'EB-2026-000004',  4,  4,  'SHIPPED',         639.00,   0.00,    0.00,  639.00, now() - INTERVAL '3 days',                   NULL,                                                NULL,                         'seed-idem-0004'),
 (5,  'EB-2026-000005',  5,  5,  'CONFIRMED',      1318.00, 100.00,    0.00, 1218.00, now() - INTERVAL '10 hours',                 NULL,                                                NULL,                         'seed-idem-0005'),
 (6,  'EB-2026-000006',  6,  6,  'CANCELLED',       558.00,   0.00,    0.00,  558.00, now() - INTERVAL '5 days',                   now() - INTERVAL '5 days' + INTERVAL '4 hours',      'Ordered the wrong edition',  'seed-idem-0006'),
 (7,  'EB-2026-000007',  7,  7,  'PENDING_PAYMENT', 418.00,   0.00,   40.00,  458.00, now() - INTERVAL '20 minutes',               NULL,                                                NULL,                         'seed-idem-0007'),
 (8,  'EB-2026-000008',  8,  8,  'PAYMENT_FAILED',  439.00,   0.00,   40.00,  479.00, now() - INTERVAL '2 hours',                  NULL,                                                NULL,                         'seed-idem-0008'),
 (9,  'EB-2026-000009', 10, 10,  'DELIVERED',       748.00,   0.00,    0.00,  748.00, now() - INTERVAL '20 days',                  NULL,                                                NULL,                         'seed-idem-0009'),
 (10, 'EB-2026-000010',  3,  3,  'DELIVERED',       558.00,   0.00,    0.00,  558.00, now() - INTERVAL '90 days',                  NULL,                                                NULL,                         'seed-idem-0010'),
 (11, 'EB-2026-000011',  4,  4,  'CONFIRMED',       498.00,   0.00,   40.00,  538.00, now() - INTERVAL '30 hours',                 NULL,                                                NULL,                         'seed-idem-0011'),
 (12, 'EB-2026-000012',  5, 11,  'CANCELLED',       359.00,   0.00,   40.00,  399.00, now() - INTERVAL '8 days',                   now() - INTERVAL '8 days' + INTERVAL '10 hours',     'Found a better price',       'seed-idem-0012'),
 (13, 'EB-2026-000013',  6,  6,  'DELIVERED',       818.00,  80.00,    0.00,  738.00, now() - INTERVAL '25 days',                  NULL,                                                NULL,                         'seed-idem-0013'),
 (14, 'EB-2026-000014',  7,  7,  'SHIPPED',         958.00,   0.00,    0.00,  958.00, now() - INTERVAL '2 days',                   NULL,                                                NULL,                         'seed-idem-0014'),
 (15, 'EB-2026-000015', 10, 10,  'CONFIRMED',       359.00,   0.00,   40.00,  399.00, now() - INTERVAL '1 hour',                   NULL,                                                NULL,                         'seed-idem-0015')
) AS v(id, order_number, user_id, address_id, status, subtotal, discount_amount, shipping_amount, total_amount,
       placed_at, cancelled_at, cancel_reason, idempotency_key)
JOIN addresses a ON a.id = v.address_id;

-- Prices and titles are snapshots of the book at purchase time
INSERT INTO order_items (id, order_id, book_id, title_snapshot, unit_price, quantity, line_total) VALUES
 (1,  1,  16, 'Designing Resilient Systems',        719.00, 1, 719.00),
 (2,  1,  21, 'Small Habits, Big Shifts',           279.00, 1, 279.00),
 (3,  2,   6, 'Dead Air at Midnight',               299.00, 1, 299.00),
 (4,  2,   7, 'The Ninth Witness',                  439.00, 1, 439.00),
 (5,  3,   1, 'The Lantern Keeper',                 319.00, 1, 319.00),
 (6,  4,  14, 'Atlas of Forgotten Cities',          639.00, 1, 639.00),
 (7,  5,  17, 'Learning PostgreSQL the Hard Way',   639.00, 1, 639.00),
 (8,  5,  18, 'Practical Machine Learning Patterns',679.00, 1, 679.00),
 (9,  6,   3, 'A Garden of Small Rebellions',       279.00, 2, 558.00),
 (10, 7,  22, 'The Calm Mind Method',               239.00, 1, 239.00),
 (11, 7,  25, 'Morning Pages for Makers',           179.00, 1, 179.00),
 (12, 8,  19, 'Cosmos in a Teacup',                 439.00, 1, 439.00),
 (13, 9,   2, 'Salt and Silver Skies',              479.00, 1, 479.00),
 (14, 9,   5, 'Monsoon Letters',                    269.00, 1, 269.00),
 (15, 10, 21, 'Small Habits, Big Shifts',           279.00, 2, 558.00),
 (16, 11,  9, 'Whispers in Room 12',                179.00, 1, 179.00),
 (17, 11, 24, 'Money Without Fear',                 319.00, 1, 319.00),
 (18, 12, 12, 'The Salt Merchant''s Ledger',        359.00, 1, 359.00),
 (19, 13, 20, 'Cloud Native Java',                  499.00, 1, 499.00),
 (20, 13,  8, 'Cold Harbor Protocol',               319.00, 1, 319.00),
 (21, 14, 13, 'Voices of the Republic',             399.00, 1, 399.00),
 (22, 14, 11, 'Rivers of Empire',                   559.00, 1, 559.00),
 (23, 15, 23, 'Focus Is a Superpower',              359.00, 1, 359.00);

-- ---------------------------------------------------------------------
-- 7. PAYMENTS (20)
--    13 final payments (SUCCESS or REFUNDED), one per paid order, plus
--    6 FAILED attempts (orders 5, 8 x2, 10, 11, 13) and 1 INITIATED (order 7).
-- ---------------------------------------------------------------------
INSERT INTO payments (id, order_id, method, amount, currency, status, gateway_txn_id, card_last4,
                      failure_reason, paid_at, refunded_at, created_at, created_by) VALUES
 (1,  1,  'CREDIT_CARD', 998.00,  'INR', 'SUCCESS',   'txn_2001', '4242', NULL,
      now() - INTERVAL '60 days' + INTERVAL '3 minutes', NULL,
      now() - INTERVAL '60 days' + INTERVAL '3 minutes', 'asha.rao@example.com'),
 (2,  2,  'UPI',         688.00,  'INR', 'SUCCESS',   'txn_2002', NULL,   NULL,
      now() - INTERVAL '35 days' + INTERVAL '2 minutes', NULL,
      now() - INTERVAL '35 days' + INTERVAL '2 minutes', 'asha.rao@example.com'),
 (3,  3,  'DEBIT_CARD',  359.00,  'INR', 'SUCCESS',   'txn_2003', '1111', NULL,
      now() - INTERVAL '45 days' + INTERVAL '4 minutes', NULL,
      now() - INTERVAL '45 days' + INTERVAL '4 minutes', 'vikram.nair@example.com'),
 (4,  4,  'NET_BANKING', 639.00,  'INR', 'SUCCESS',   'txn_2004', NULL,   NULL,
      now() - INTERVAL '3 days' + INTERVAL '5 minutes',  NULL,
      now() - INTERVAL '3 days' + INTERVAL '5 minutes',  'meera.iyer@example.com'),
 -- Order 5: first attempt fails (3-D Secure), customer retries with UPI
 (5,  5,  'CREDIT_CARD', 1218.00, 'INR', 'FAILED',    'txn_2005', '4005', '3-D Secure authentication failed',
      NULL, NULL,
      now() - INTERVAL '9 hours 58 minutes',             'rohan.mehta@example.com'),
 (6,  5,  'UPI',         1218.00, 'INR', 'SUCCESS',   'txn_2006', NULL,   NULL,
      now() - INTERVAL '9 hours 55 minutes', NULL,
      now() - INTERVAL '9 hours 55 minutes',             'rohan.mehta@example.com'),
 -- Order 6: paid, then cancelled within 48 hours and refunded
 (7,  6,  'UPI',         558.00,  'INR', 'REFUNDED',  'txn_2007', NULL,   NULL,
      now() - INTERVAL '5 days' + INTERVAL '2 minutes',
      now() - INTERVAL '5 days' + INTERVAL '4 hours 10 minutes',
      now() - INTERVAL '5 days' + INTERVAL '2 minutes',  'sneha.kulkarni@example.com'),
 -- Order 7: payment started, not yet completed
 (8,  7,  'CREDIT_CARD', 458.00,  'INR', 'INITIATED', NULL,       '1881', NULL,
      NULL, NULL,
      now() - INTERVAL '19 minutes',                     'arjun.singh@example.com'),
 -- Order 8: two failed attempts, order is PAYMENT_FAILED and can be retried
 (9,  8,  'CREDIT_CARD', 479.00,  'INR', 'FAILED',    'txn_2009', '1881', 'Insufficient funds',
      NULL, NULL,
      now() - INTERVAL '1 hour 58 minutes',              'divya.menon@example.com'),
 (10, 8,  'DEBIT_CARD',  479.00,  'INR', 'FAILED',    'txn_2010', '0005', 'Card declined by issuer',
      NULL, NULL,
      now() - INTERVAL '1 hour 50 minutes',              'divya.menon@example.com'),
 (11, 9,  'WALLET',      748.00,  'INR', 'SUCCESS',   'txn_2011', NULL,   NULL,
      now() - INTERVAL '20 days' + INTERVAL '3 minutes', NULL,
      now() - INTERVAL '20 days' + INTERVAL '3 minutes', 'lakshmi.pillai@example.com'),
 -- Order 10: failed once, retried successfully
 (12, 10, 'CREDIT_CARD', 558.00,  'INR', 'FAILED',    'txn_2012', '4242', 'Card declined',
      NULL, NULL,
      now() - INTERVAL '90 days' + INTERVAL '2 minutes', 'vikram.nair@example.com'),
 (13, 10, 'CREDIT_CARD', 558.00,  'INR', 'SUCCESS',   'txn_2013', '4242', NULL,
      now() - INTERVAL '90 days' + INTERVAL '6 minutes', NULL,
      now() - INTERVAL '90 days' + INTERVAL '6 minutes', 'vikram.nair@example.com'),
 -- Order 11: failed once, retried with UPI
 (14, 11, 'DEBIT_CARD',  538.00,  'INR', 'FAILED',    'txn_2014', '1111', 'Card declined',
      NULL, NULL,
      now() - INTERVAL '29 hours 55 minutes',            'meera.iyer@example.com'),
 (15, 11, 'UPI',         538.00,  'INR', 'SUCCESS',   'txn_2015', NULL,   NULL,
      now() - INTERVAL '29 hours 50 minutes', NULL,
      now() - INTERVAL '29 hours 50 minutes',            'meera.iyer@example.com'),
 -- Order 12: paid, then cancelled and refunded
 (16, 12, 'NET_BANKING', 399.00,  'INR', 'REFUNDED',  'txn_2016', NULL,   NULL,
      now() - INTERVAL '8 days' + INTERVAL '3 minutes',
      now() - INTERVAL '8 days' + INTERVAL '10 hours 15 minutes',
      now() - INTERVAL '8 days' + INTERVAL '3 minutes',  'rohan.mehta@example.com'),
 -- Order 13: failed once, retried successfully
 (17, 13, 'CREDIT_CARD', 738.00,  'INR', 'FAILED',    'txn_2017', '5100', 'Bank declined the transaction',
      NULL, NULL,
      now() - INTERVAL '25 days' + INTERVAL '2 minutes', 'sneha.kulkarni@example.com'),
 (18, 13, 'CREDIT_CARD', 738.00,  'INR', 'SUCCESS',   'txn_2018', '5100', NULL,
      now() - INTERVAL '25 days' + INTERVAL '7 minutes', NULL,
      now() - INTERVAL '25 days' + INTERVAL '7 minutes', 'sneha.kulkarni@example.com'),
 (19, 14, 'DEBIT_CARD',  958.00,  'INR', 'SUCCESS',   'txn_2019', '2222', NULL,
      now() - INTERVAL '2 days' + INTERVAL '4 minutes',  NULL,
      now() - INTERVAL '2 days' + INTERVAL '4 minutes',  'arjun.singh@example.com'),
 (20, 15, 'UPI',         399.00,  'INR', 'SUCCESS',   'txn_2020', NULL,   NULL,
      now() - INTERVAL '58 minutes', NULL,
      now() - INTERVAL '58 minutes',                     'lakshmi.pillai@example.com');

-- ---------------------------------------------------------------------
-- 8. Explicit ids were inserted: move every identity sequence past them
-- ---------------------------------------------------------------------
DO $$
DECLARE t text;
BEGIN
    FOREACH t IN ARRAY ARRAY['users', 'addresses', 'categories', 'authors', 'books',
                             'orders', 'order_items', 'payments']
    LOOP
        EXECUTE format(
            'SELECT setval(pg_get_serial_sequence(%L, ''id''), (SELECT max(id) FROM %I))', t, t);
    END LOOP;
END $$;

-- The next order created through the API becomes EB-<year>-000016
SELECT setval('order_number_seq', 15);

COMMIT;

-- ---------------------------------------------------------------------
-- Quick check (expected: 5 / 10 / 25 / 10 / 15 / 20)
-- ---------------------------------------------------------------------
SELECT (SELECT count(*) FROM categories) AS categories,
       (SELECT count(*) FROM authors)    AS authors,
       (SELECT count(*) FROM books)      AS books,
       (SELECT count(*) FROM users)      AS users,
       (SELECT count(*) FROM orders)     AS orders,
       (SELECT count(*) FROM payments)   AS payments;
