-- =====================================================================
-- Sample data for the "dev" profile only (classpath:db/seed).
-- All sample users have the password:  Password@123
-- =====================================================================

INSERT INTO users (id, email, password_hash, first_name, last_name, phone, role, created_by) VALUES
 (1, 'asha.rao@example.com',    '$2a$10$tvYT2gWrtMg3ASNULxbYC.3bQ0ZrEIbdphqUuk20WP6QfSIC/ToXC', 'Asha',   'Rao',   '+919800000001', 'CUSTOMER', 'system'),
 (2, 'vikram.nair@example.com', '$2a$10$tvYT2gWrtMg3ASNULxbYC.3bQ0ZrEIbdphqUuk20WP6QfSIC/ToXC', 'Vikram', 'Nair',  '+919800000002', 'CUSTOMER', 'system'),
 (3, 'meera.iyer@example.com',  '$2a$10$tvYT2gWrtMg3ASNULxbYC.3bQ0ZrEIbdphqUuk20WP6QfSIC/ToXC', 'Meera',  'Iyer',  '+919800000003', 'CUSTOMER', 'system'),
 (4, 'admin@ebookstore.example','$2a$10$tvYT2gWrtMg3ASNULxbYC.3bQ0ZrEIbdphqUuk20WP6QfSIC/ToXC', 'Store',  'Admin', NULL,           'ADMIN',    'system');

INSERT INTO addresses (id, user_id, label, full_name, phone, line1, line2, landmark, city, state, postal_code, is_default, created_by) VALUES
 (1, 1, 'Home',   'Asha Rao',    '+919800000001', '12 Lake View Road', 'Apt 4B',  'Near City Park', 'Bengaluru', 'Karnataka',  '560001', TRUE,  'asha.rao@example.com'),
 (2, 1, 'Office', 'Asha Rao',    '+919800000001', '88 Tech Park',      NULL,      NULL,             'Bengaluru', 'Karnataka',  '560103', FALSE, 'asha.rao@example.com'),
 (3, 2, 'Home',   'Vikram Nair', '+919800000002', '7 Marine Drive',    NULL,      'Opp. Beach',     'Kochi',     'Kerala',     '682001', TRUE,  'vikram.nair@example.com'),
 (4, 3, 'Home',   'Meera Iyer',  '+919800000003', '21 Anna Salai',     'Floor 2', NULL,             'Chennai',   'Tamil Nadu', '600002', TRUE,  'meera.iyer@example.com');

INSERT INTO categories (id, parent_id, name, slug, description, created_by) VALUES
 (1, NULL, 'Non-Fiction', 'non-fiction', 'Real-world topics',            'system'),
 (2, 1,    'Self-Help',   'self-help',   'Personal growth and habits',   'system'),
 (3, 1,    'Lifestyle',   'lifestyle',   'Minimalism, wellness, living', 'system'),
 (4, NULL, 'Fiction',     'fiction',     'Novels and stories',           'system'),
 (5, 4,    'Mystery',     'mystery',     'Mystery and thrillers',        'system'),
 (6, 4,    'Romance',     'romance',     'Romance novels',               'system');

INSERT INTO authors (id, name, bio, created_by) VALUES
 (1, 'Daniel Reed',   'Writer on minimalism and intentional living.',        'system'),
 (2, 'Lena Hartmann', 'Researcher and author on attention and learning.',    'system'),
 (3, 'Arjun Mehta',   'Business coach and bestselling author.',              'system'),
 (4, 'Clara Wells',   'Author of atmospheric mystery and romance novels.',   'system');

INSERT INTO books (id, isbn, title, description, category_id, publisher, language, format, pages,
                   published_on, mrp, sale_price, stock_qty, avg_rating, rating_count, sales_count, created_by) VALUES
 (1, '978-1-00000-001-1', 'The Joy of Minimalism', 'Declutter your home and mind.',             3, 'Clearwater Press', 'English', 'PAPERBACK', 224, DATE '2024-03-10', 199.00, 149.00, 120, 4.50, 210,  940, 'system'),
 (2, '978-1-00000-002-8', 'The Path to Success',   'Habits and mindset for lasting success.',   2, 'Summit Books',     'English', 'PAPERBACK', 288, DATE '2023-11-05', 299.00, 239.00,  80, 4.20, 150,  760, 'system'),
 (3, '978-1-00000-003-5', 'The Art of Focus',      'Deep work in a distracted world.',          2, 'Summit Books',     'English', 'HARDCOVER', 256, DATE '2024-06-18', 249.00, 199.00,  60, 4.70, 320, 1210, 'system'),
 (4, '978-1-00000-004-2', 'The Art of Learning',   'Learn anything faster.',                    2, 'Clearwater Press', 'English', 'PAPERBACK', 240, DATE '2022-09-01', 279.00, 229.00,  95, 4.30, 180,  680, 'system'),
 (5, '978-1-00000-005-9', 'The Midnight Hour',     'A detective chases a case that never ends.',5, 'Nightshade',       'English', 'PAPERBACK', 340, DATE '2025-01-20', 220.00, 179.00,  70, 4.10,  95,  410, 'system'),
 (6, '978-1-00000-006-6', 'Beneath the Stars',     'A slow-burn romance under open skies.',     6, 'Nightshade',       'English', 'PAPERBACK', 312, DATE '2025-05-12', 199.00, 159.00,  55, 4.00,  60,  230, 'system');

INSERT INTO book_authors (book_id, author_id) VALUES
 (1, 1), (2, 3), (3, 2), (3, 3), (4, 2), (5, 4), (6, 4);

INSERT INTO orders (id, order_number, user_id, address_id, shipping_address, status,
                    subtotal, discount_amount, tax_amount, shipping_amount, total_amount,
                    placed_at, cancellable_until, cancelled_at, cancel_reason, idempotency_key, created_by) VALUES
 (1, 'EB-2026-000001', 1, 1,
  '{"full_name":"Asha Rao","line1":"12 Lake View Road","line2":"Apt 4B","city":"Bengaluru","state":"Karnataka","postal_code":"560001","country_code":"IN"}',
  'DELIVERED', 388.00, 0.00, 0.00, 40.00, 428.00,
  now() - INTERVAL '10 days', now() - INTERVAL '8 days', NULL, NULL, 'idem-0001', 'asha.rao@example.com'),
 (2, 'EB-2026-000002', 1, 2,
  '{"full_name":"Asha Rao","line1":"88 Tech Park","city":"Bengaluru","state":"Karnataka","postal_code":"560103","country_code":"IN"}',
  'CONFIRMED', 398.00, 50.00, 0.00, 0.00, 348.00,
  now() - INTERVAL '6 hours', now() + INTERVAL '42 hours', NULL, NULL, 'idem-0002', 'asha.rao@example.com'),
 (3, 'EB-2026-000003', 2, 3,
  '{"full_name":"Vikram Nair","line1":"7 Marine Drive","city":"Kochi","state":"Kerala","postal_code":"682001","country_code":"IN"}',
  'CANCELLED', 179.00, 0.00, 0.00, 40.00, 219.00,
  now() - INTERVAL '3 days', now() - INTERVAL '1 day', now() - INTERVAL '3 days' + INTERVAL '5 hours',
  'Ordered by mistake', 'idem-0003', 'vikram.nair@example.com'),
 (4, 'EB-2026-000004', 2, 3,
  '{"full_name":"Vikram Nair","line1":"7 Marine Drive","city":"Kochi","state":"Kerala","postal_code":"682001","country_code":"IN"}',
  'PENDING_PAYMENT', 229.00, 0.00, 0.00, 40.00, 269.00,
  now() - INTERVAL '5 minutes', now() + INTERVAL '47 hours 55 minutes', NULL, NULL, 'idem-0004', 'vikram.nair@example.com');

INSERT INTO order_items (id, order_id, book_id, title_snapshot, unit_price, quantity, line_total) VALUES
 (1, 1, 1, 'The Joy of Minimalism', 149.00, 1, 149.00),
 (2, 1, 2, 'The Path to Success',   239.00, 1, 239.00),
 (3, 2, 3, 'The Art of Focus',      199.00, 2, 398.00),
 (4, 3, 5, 'The Midnight Hour',     179.00, 1, 179.00),
 (5, 4, 4, 'The Art of Learning',   229.00, 1, 229.00);

INSERT INTO payments (id, order_id, method, amount, status, gateway_txn_id, card_last4, failure_reason, paid_at, refunded_at, created_by) VALUES
 (1, 1, 'CREDIT_CARD', 428.00, 'SUCCESS',  'txn_1001', '4242', NULL,            now() - INTERVAL '10 days', NULL,                                             'asha.rao@example.com'),
 (2, 2, 'UPI',         348.00, 'SUCCESS',  'txn_1002', NULL,   NULL,            now() - INTERVAL '6 hours', NULL,                                             'asha.rao@example.com'),
 (3, 3, 'DEBIT_CARD',  219.00, 'REFUNDED', 'txn_1003', '1111', NULL,            now() - INTERVAL '3 days',  now() - INTERVAL '3 days' + INTERVAL '6 hours',   'vikram.nair@example.com'),
 (4, 4, 'CREDIT_CARD', 269.00, 'FAILED',   'txn_1004', '0005', 'Card declined', NULL,                       NULL,                                             'vikram.nair@example.com');

INSERT INTO carts (id, user_id, session_id, status) VALUES
 (1, 1,    NULL,                  'ACTIVE'),
 (2, 3,    NULL,                  'ACTIVE'),
 (3, NULL, 'guest-sess-8f3a21c4', 'ACTIVE'),
 (4, 1,    NULL,                  'CHECKED_OUT');

INSERT INTO cart_items (id, cart_id, book_id, quantity) VALUES
 (1, 1, 4, 1), (2, 1, 6, 2), (3, 2, 1, 1), (4, 3, 2, 1), (5, 4, 3, 2);

INSERT INTO recommendations (id, type, user_id, source_book_id, book_id, score, reason) VALUES
 (1, 'RELATED',      NULL, 1,    3, 0.8200, 'CO_PURCHASE'),
 (2, 'RELATED',      NULL, 1,    2, 0.7100, 'SAME_CATEGORY'),
 (3, 'RELATED',      NULL, 3,    4, 0.9100, 'SAME_AUTHOR'),
 (4, 'RELATED',      NULL, 3,    2, 0.6500, 'SAME_CATEGORY'),
 (5, 'RELATED',      NULL, 5,    6, 0.8800, 'SAME_AUTHOR'),
 (6, 'PERSONALIZED', 1,    NULL, 4, 0.9300, 'ORDER_HISTORY_CATEGORY'),
 (7, 'PERSONALIZED', 1,    NULL, 6, 0.4500, 'POPULAR'),
 (8, 'PERSONALIZED', 2,    NULL, 6, 0.8000, 'ORDER_HISTORY_AUTHOR'),
 (9, 'PERSONALIZED', 3,    NULL, 3, 0.7700, 'BESTSELLER');

-- Explicit ids were inserted, so move every identity sequence past them
DO $$
DECLARE t text;
BEGIN
    FOREACH t IN ARRAY ARRAY['users', 'addresses', 'categories', 'authors', 'books', 'carts',
                             'cart_items', 'orders', 'order_items', 'payments', 'recommendations']
    LOOP
        EXECUTE format(
            'SELECT setval(pg_get_serial_sequence(%L, ''id''), (SELECT max(id) FROM %I))', t, t);
    END LOOP;
END $$;

SELECT setval('order_number_seq', 4);
