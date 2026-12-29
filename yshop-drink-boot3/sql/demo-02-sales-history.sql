-- Nạp lịch sử bán hàng cho Tiệm Trà Nhà Gạo trên MySQL 8.4.
-- Xem demo-02-sales-history.md. Chạy ở chế độ batch và dừng khi gặp lỗi.
SET NAMES utf8mb4 COLLATE utf8mb4_unicode_ci;

CREATE TEMPORARY TABLE demo02_owned_orders (
  id BIGINT UNSIGNED PRIMARY KEY,
  order_code VARCHAR(32) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  number_id INT
) ENGINE=InnoDB;

START TRANSACTION;

-- Khóa cùng một dòng chi nhánh trong cả hai tệp để các lượt nạp và dọn không chạy chồng nhau.
SET @demo02_shop = NULL;
SELECT id INTO @demo02_shop FROM yshop_store_shop WHERE id = 91001 AND admin_id = '91001,91002' FOR UPDATE;

-- Dùng đồng hồ UTC của máy chủ, quy đổi một lần sang giờ Việt Nam.
SET @demo02_now = CONVERT_TZ(UTC_TIMESTAMP(), '+00:00', '+07:00');
SET @demo02_today = DATE(@demo02_now);

CREATE TEMPORARY TABLE demo02_tables ENGINE=InnoDB AS
SELECT id, label, CAST(RIGHT(label, 2) AS UNSIGNED) AS table_no
FROM yshop_store_table
WHERE shop_id = @demo02_shop AND enabled = b'1'
  AND BINARY label IN ('Bàn 01', 'Bàn 02', 'Bàn 03', 'Bàn 04');

CREATE TEMPORARY TABLE demo02_skus ENGINE=InnoDB AS
SELECT p.id AS product_id, p.store_name AS title, a.sku, a.price,
       CASE WHEN p.id IN (91001, 91006)
                 AND (FIND_IN_SET('100%', a.sku) OR FIND_IN_SET('70%', a.sku) OR FIND_IN_SET('50%', a.sku))
                 AND NOT FIND_IN_SET('Không đá', a.sku) THEN 4 ELSE 1 END AS weight,
       a.`unique` = LEFT(SHA2(CONCAT('demo-03:', p.id, ':', a.sku), 256), 32) AS is_extra,
       COUNT(*) OVER (PARTITION BY p.id, a.`unique` = LEFT(SHA2(CONCAT('demo-03:', p.id, ':', a.sku), 256), 32)) AS sku_count
FROM yshop_store_product p
JOIN yshop_store_product_attr_value a ON a.product_id = p.id
WHERE p.shop_id = @demo02_shop AND p.tenant_id = 1 AND p.is_show = 1 AND p.deleted = b'0'
  AND a.price > 0 AND a.price = FLOOR(a.price)
  AND (
    ((p.id IN (91001, 91006) OR (p.id BETWEEN 91107 AND 91116 AND BINARY a.sku IN ('M', 'L')))
      AND a.`unique` = LEFT(SHA2(CONCAT('demo-03:', p.id, ':', a.sku), 256), 32))
    OR (p.id = 91001 AND a.`unique` = LEFT(SHA2(CONCAT('vn-local-fixture:91001:', a.sku), 256), 32))
    OR (p.id = 91006 AND a.`unique` = LEFT(SHA2(CONCAT('vnd-06:91006:', a.sku), 256), 32))
    OR (p.id BETWEEN 91101 AND 91106 AND BINARY a.sku IN ('M', 'L')
        AND a.`unique` = LEFT(SHA2(CONCAT('vn-catalog-refresh:', p.id, ':', a.sku), 256), 32))
  );

-- Kiểm tra fixture trước khi thay dữ liệu cũ. CHECK buộc mysql dừng nếu thiếu dữ liệu.
CREATE TEMPORARY TABLE demo02_fixture_check (
  ready TINYINT NOT NULL,
  CONSTRAINT demo02_requires_demo_shop_four_tables_and_29_skus CHECK (ready = 1)
) ENGINE=InnoDB;

INSERT INTO demo02_fixture_check
SELECT EXISTS (
  SELECT 1 FROM yshop_store_shop
  WHERE id = @demo02_shop AND BINARY name IN ('Quán mẫu Sài Gòn', 'Tiệm Trà Nhà Gạo')
    AND admin_id = '91001,91002' AND status = 1 AND deleted = b'0'
)
AND (SELECT COUNT(*) FROM demo02_tables) = 4
AND (SELECT COUNT(*) FROM demo02_skus
     WHERE is_extra = 0 AND ((product_id = 91001 AND sku_count = 16) OR (product_id = 91006 AND sku_count = 1)
        OR (product_id BETWEEN 91101 AND 91106 AND sku_count = 2))) = 29;

SELECT GROUP_CONCAT(DISTINCT product_id) INTO @demo02_menu FROM demo02_skus;
CREATE TEMPORARY TABLE demo02_choices ENGINE=InnoDB AS
WITH weighted AS (
  SELECT product_id, title, sku, price,
         IF(MAX(is_extra) OVER (PARTITION BY product_id), weight, 1) AS weight
  FROM demo02_skus
)
SELECT s.*, SUM(weight) OVER (PARTITION BY product_id ORDER BY BINARY sku) AS sku_no,
       SUM(weight) OVER (PARTITION BY product_id) AS total_weight
FROM weighted s;

-- BẮT ĐẦU KHỐI DỌN DỮ LIỆU CHUNG
-- Dùng hai dấu băm nội bộ của bộ mẫu. Ghi chú hiển thị có thể được sửa trong Admin.
INSERT INTO demo02_owned_orders (id, order_code, number_id)
SELECT id, order_id, number_id
FROM yshop_store_order
WHERE shop_id = @demo02_shop AND uid = 0 AND order_type = 'desk'
  AND guest_request_key = SHA2(CONCAT('demo-02-sales-history:91001:key:', order_id), 256)
  AND guest_request_hash = SHA2(CONCAT('demo-02-sales-history:91001:hash:', order_id), 256)
FOR UPDATE;

DELETE r FROM yshop_store_guest_vietqr_review r
JOIN yshop_store_guest_vietqr_event e ON e.id = r.event_id
JOIN demo02_owned_orders h ON h.id = e.order_id
WHERE e.shop_id = 91001 AND e.reference = CONCAT('DEMO-02-', h.order_code);

DELETE e FROM yshop_store_guest_vietqr_event e
JOIN demo02_owned_orders h ON h.id = e.order_id
WHERE e.shop_id = 91001 AND e.reference = CONCAT('DEMO-02-', h.order_code);

DELETE i FROM yshop_store_guest_vietqr_intent i
JOIN demo02_owned_orders h ON h.id = i.order_id
WHERE i.shop_id = 91001 AND i.provider = 'SIMULATED' AND i.provider_link_id = CONCAT('SIM-', h.id);

DELETE e FROM yshop_store_guest_label_event e
JOIN yshop_store_guest_label_job j ON j.id = e.job_id
JOIN demo02_owned_orders h ON h.id = j.order_id
WHERE j.shop_id = 91001 AND j.order_number = h.number_id;

DELETE j FROM yshop_store_guest_label_job j
JOIN demo02_owned_orders h ON h.id = j.order_id
WHERE j.shop_id = 91001 AND j.order_number = h.number_id;

DELETE l FROM yshop_store_guest_prep_log l JOIN demo02_owned_orders h ON h.id = l.order_id;
DELETE l FROM yshop_store_guest_cancel_log l JOIN demo02_owned_orders h ON h.id = l.order_id;
DELETE l FROM yshop_store_guest_cash_ledger l JOIN demo02_owned_orders h ON h.id = l.order_id
WHERE l.shop_id = 91001;
DELETE i FROM yshop_store_order_refund_item i JOIN demo02_owned_orders h ON h.id = i.order_id;
DELETE r FROM yshop_store_order_refund r JOIN demo02_owned_orders h ON h.id = r.order_id;
DELETE i FROM yshop_store_order_payment_item i JOIN demo02_owned_orders h ON h.id = i.order_id;
DELETE p FROM yshop_store_order_payment p JOIN demo02_owned_orders h ON h.id = p.order_id;

DELETE l FROM yshop_store_order_status l JOIN demo02_owned_orders h ON h.id = l.oid;
DELETE l FROM yshop_store_order_cart_info l JOIN demo02_owned_orders h ON h.id = l.oid AND h.order_code = l.order_id;

DELETE n FROM yshop_order_number n
JOIN demo02_owned_orders h ON h.number_id = n.id AND h.order_code = n.order_id
LEFT JOIN yshop_store_order other ON other.number_id = n.id AND other.id <> h.id
WHERE other.id IS NULL;

DELETE o FROM yshop_store_order o JOIN demo02_owned_orders h ON h.id = o.id;
-- KẾT THÚC KHỐI DỌN DỮ LIỆU CHUNG

-- CRC32 với các khóa riêng giữ phân bố ổn định mà không phụ thuộc RAND của phiên.
-- Trong 14 ngày liên tiếp, mỗi thứ xuất hiện một lần ở mỗi nhóm tuần chẵn/lẻ.
CREATE TEMPORARY TABLE demo02_orders ENGINE=InnoDB AS
WITH RECURSIVE seq(n) AS (
  SELECT 1 UNION ALL SELECT n + 1 FROM seq WHERE n < 90
),
dates AS (
  SELECT DATE_SUB(CAST(@demo02_today AS DATE), INTERVAL n DAY) AS sale_date FROM seq WHERE n <= 14
  UNION ALL SELECT CAST(@demo02_today AS DATE)
),
patterns AS (
  SELECT sale_date, WEEKDAY(sale_date) AS weekday_no,
         WEEKDAY(sale_date) + 7 * MOD(TO_DAYS(sale_date) DIV 7, 2) AS pattern_no
  FROM dates
),
daily AS (
  SELECT sale_date, pattern_no, n AS order_no,
         MOD(CRC32(CONCAT('khung-gio:', pattern_no, ':', n)), 100) AS peak,
         CRC32(CONCAT('thoi-diem:', pattern_no, ':', n)) AS time_seed
  FROM patterns
  JOIN seq ON n <= IF(weekday_no < 5, 35 + MOD(19 * pattern_no + 13, 26),
                                     60 + MOD(17 * pattern_no + 9, 31))
),
times AS (
  SELECT sale_date, pattern_no, order_no,
         TIMESTAMPADD(SECOND,
           CASE
             WHEN peak < 25 THEN 7 * 3600 + MOD(time_seed, 7200)
             WHEN peak < 47 THEN 11 * 3600 + MOD(time_seed, 7200)
             WHEN peak < 67 THEN 15 * 3600 + MOD(time_seed, 7200)
             WHEN peak < 88 THEN 19 * 3600 + MOD(time_seed, 7200)
             ELSE (9 + 4 * MOD(time_seed, 3)) * 3600 + MOD(time_seed DIV 3, 7200)
           END, TIMESTAMP(sale_date)) AS ordered_at,
         pattern_no IN (1, 6, 10) AND order_no = 1 AS refunded
  FROM daily
),
draws AS (
  SELECT CAST(MD5(CONCAT('demo-02-sales-history:91001:', sale_date, ':', order_no))
              AS CHAR(32) CHARACTER SET ascii) COLLATE ascii_bin AS order_code,
         pattern_no, order_no, ordered_at, refunded,
         1 + MOD(CRC32(CONCAT('ban:', pattern_no, ':', order_no)), 4) AS table_no,
         MOD(CRC32(CONCAT('thanh-toan:', pattern_no, ':', order_no)), 100) AS payment_draw,
         MOD(CRC32(CONCAT('so-ly:', pattern_no, ':', order_no)), 100) AS cup_draw
  FROM times
  WHERE TIMESTAMPADD(MINUTE, 10, ordered_at) < @demo02_now
),
sizes AS (
  SELECT order_code, pattern_no, order_no, ordered_at, refunded, table_no,
         IF(refunded OR payment_draw < 65, 'cash', 'vietqr_simulated') AS pay_type,
         CASE WHEN cup_draw < 43 THEN 1 WHEN cup_draw < 79 THEN 2
              WHEN cup_draw < 94 THEN 3 ELSE 4 END AS cups
  FROM draws
)
SELECT s.*, t.id AS table_id, t.label AS table_label,
       TIMESTAMPADD(SECOND, 90, ordered_at) AS preparing_at,
       TIMESTAMPADD(MINUTE, 4 + cups, ordered_at) AS ready_at,
       CASE WHEN refunded OR pay_type = 'vietqr_simulated' THEN TIMESTAMPADD(SECOND, 60, ordered_at)
            ELSE TIMESTAMPADD(SECOND, (4 + cups) * 60 + 20, ordered_at) END AS paid_at,
       TIMESTAMPADD(SECOND, IF(refunded, 120, (4 + cups) * 60 + 50), ordered_at) AS final_at
FROM sizes s JOIN demo02_tables t ON t.table_no = s.table_no;

CREATE TEMPORARY TABLE demo02_cups ENGINE=InnoDB AS
WITH cup_slots AS (
  SELECT 1 AS slot UNION ALL SELECT 2 UNION ALL SELECT 3 UNION ALL SELECT 4
),
draws AS (
  SELECT o.order_code, slot,
         MOD(CRC32(CONCAT('mon:', o.pattern_no, ':', o.order_no, ':', slot)), 100) AS product_draw,
         MOD(CRC32(CONCAT('mo-rong:', o.pattern_no, ':', o.order_no, ':', slot)), 100) AS extra_draw,
         CRC32(CONCAT('sku:', o.pattern_no, ':', o.order_no, ':', slot)) AS sku_draw
  FROM demo02_orders o JOIN cup_slots ON slot <= o.cups
),
candidates AS (
  SELECT draws.*,
         CASE WHEN extra_draw < 7 THEN 91107 WHEN extra_draw < 11 THEN 91108
              WHEN extra_draw < 16 THEN 91109 WHEN extra_draw < 20 THEN 91110
              WHEN extra_draw < 23 THEN 91111 WHEN extra_draw < 28 THEN 91112
              WHEN extra_draw < 33 THEN 91113 WHEN extra_draw < 35 THEN 91114
              WHEN extra_draw < 37 THEN 91115 WHEN extra_draw < 39 THEN 91116 END AS extra_id
  FROM draws
),
products AS (
  SELECT order_code, slot, sku_draw,
         CASE WHEN FIND_IN_SET(extra_id, @demo02_menu) THEN extra_id
              WHEN product_draw < 32 THEN 91001 WHEN product_draw < 57 THEN 91103
              WHEN product_draw < 68 THEN 91101 WHEN product_draw < 76 THEN 91104
              WHEN product_draw < 84 THEN 91102 WHEN product_draw < 91 THEN 91105
              WHEN product_draw < 96 THEN 91106 ELSE 91006 END AS product_id
  FROM candidates
)
SELECT d.order_code, d.slot, s.product_id, s.sku_no, s.title, s.sku, s.price
FROM products d JOIN demo02_choices s ON s.product_id = d.product_id
  AND MOD(d.sku_draw, s.total_weight) BETWEEN s.sku_no - s.weight AND s.sku_no - 1;

-- Gộp các ly trùng món và SKU thành một dòng như hợp đồng báo giá.
CREATE TEMPORARY TABLE demo02_lines ENGINE=InnoDB AS
SELECT order_code, product_id, sku_no, title, sku, price, COUNT(*) AS quantity
FROM demo02_cups
GROUP BY order_code, product_id, sku_no, title, sku, price;

CREATE TEMPORARY TABLE demo02_totals ENGINE=InnoDB AS
SELECT order_code, SUM(price * quantity) AS amount FROM demo02_lines GROUP BY order_code;

INSERT INTO yshop_order_number (order_id)
SELECT order_code FROM demo02_orders ORDER BY ordered_at, order_code;

INSERT INTO yshop_store_order (
  order_id, shop_id, shop_name, uid, total_num, total_price, pay_price, paid, pay_time, pay_type,
  status, refund_status, refund_price, order_type, mark, remark, cost, number_id, create_time, update_time,
  guest_table_id, guest_table_label, currency, guest_request_key, guest_request_hash
)
SELECT d.order_code, s.id, s.name, 0, d.cups, t.amount, t.amount, 1, d.paid_at, d.pay_type,
       IF(d.refunded, -2, 3), IF(d.refunded, 2, 0), IF(d.refunded, t.amount, 0),
       'desk', '', NULL, 0, n.id, d.ordered_at, d.final_at,
       d.table_id, d.table_label, 'VND',
       SHA2(CONCAT('demo-02-sales-history:91001:key:', d.order_code), 256),
       SHA2(CONCAT('demo-02-sales-history:91001:hash:', d.order_code), 256)
FROM demo02_orders d
JOIN demo02_totals t ON t.order_code = d.order_code
JOIN yshop_order_number n ON n.order_id = d.order_code
JOIN yshop_store_shop s ON s.id = @demo02_shop
ORDER BY d.ordered_at, d.order_code;

CREATE TEMPORARY TABLE demo02_written ENGINE=InnoDB AS
SELECT o.id, o.shop_id, o.number_id, o.pay_price, d.*
FROM demo02_orders d JOIN yshop_store_order o ON o.order_id = d.order_code AND o.uid = 0;

INSERT INTO yshop_store_order_cart_info
  (oid, order_id, product_id, cart_info, title, number, price, spec)
SELECT o.id, o.order_code, l.product_id,
       JSON_OBJECT('productId', l.product_id, 'sku', l.sku, 'quantity', l.quantity,
                   'name', l.title, 'unitPrice', CAST(CAST(l.price AS UNSIGNED) AS CHAR),
                   'lineTotal', CAST(CAST(l.price * l.quantity AS UNSIGNED) AS CHAR), 'note',
                   CASE MOD(CRC32(CONCAT(o.order_code, ':', l.product_id, ':', l.sku)), 50)
                     WHEN 0 THEN 'Cho mình xin thêm ống hút'
                     WHEN 1 THEN 'Cho mình ly mang đi nhé'
                     WHEN 2 THEN IF(l.product_id IN (91001, 91006, 91112, 91114, 91115, 91116),
                                    NULL, 'Ít ngọt giúp mình')
                   END),
       l.title, l.quantity, l.price, REPLACE(l.sku, ',', '|')
FROM demo02_written o JOIN demo02_lines l ON l.order_code = o.order_code
ORDER BY o.id, l.product_id, l.sku_no;

INSERT INTO yshop_store_order_status (oid, change_type, change_message, change_time)
SELECT id, 'create_order', 'Đã nhận đơn tại bàn', ordered_at FROM demo02_written;

INSERT INTO yshop_store_guest_cash_ledger (order_id, shop_id, actor_id, event_type, event_key, currency, amount, occurred_at)
SELECT id, shop_id, 91001, 'CAPTURE', 'capture', 'VND', pay_price, paid_at
FROM demo02_written WHERE pay_type = 'cash';

INSERT INTO yshop_store_guest_cash_ledger (order_id, shop_id, actor_id, event_type, event_key, currency, amount, occurred_at)
SELECT id, shop_id, 91001, 'REFUND', 'refund', 'VND', pay_price, final_at
FROM demo02_written WHERE refunded;

INSERT INTO yshop_store_guest_cancel_log
  (order_id, actor_id, previous_status, reason, restocked, refunded_amount, canceled_at)
SELECT id, 91001, 0, CASE pattern_no WHEN 1 THEN 'Khách đặt trùng đơn'
       WHEN 6 THEN 'Khách đổi món' ELSE 'Khách đổi ý, xin hủy đơn' END, b'0', pay_price, final_at
FROM demo02_written WHERE refunded;

INSERT INTO yshop_store_guest_vietqr_intent
  (order_id, shop_id, order_code, amount, provider, provider_link_id, status, created_at)
SELECT id, shop_id, id, pay_price, 'SIMULATED', CONCAT('SIM-', id), 'SETTLED', TIMESTAMPADD(SECOND, 15, ordered_at)
FROM demo02_written WHERE pay_type = 'vietqr_simulated';

INSERT INTO yshop_store_guest_vietqr_event
  (reference, order_id, shop_id, order_code, provider_link_id, receiver,
   amount, currency, event_hash, outcome, reason, received_at)
SELECT CONCAT('DEMO-02-', order_code), id, shop_id, id, CONCAT('SIM-', id), 'SIM-SHOP-91001',
       pay_price, 'VND',
       SHA2(CONCAT_WS(CHAR(10), id, CONCAT('SIM-', id), CONCAT('DEMO-02-', order_code), 'SIM-SHOP-91001',
                      CAST(pay_price AS UNSIGNED), 'VND'), 256),
       'SETTLED', 'MATCHED', paid_at
FROM demo02_written WHERE pay_type = 'vietqr_simulated';

INSERT INTO yshop_store_guest_prep_log (order_id, actor_id, previous_status, next_status, changed_at)
SELECT o.id, 91002, transitions.previous_status, transitions.previous_status + 1,
       CASE transitions.previous_status
         WHEN 0 THEN o.preparing_at WHEN 1 THEN o.ready_at ELSE o.final_at END
FROM demo02_written o
CROSS JOIN (SELECT 0 AS previous_status UNION ALL SELECT 1 UNION ALL SELECT 2) transitions
WHERE NOT o.refunded
ORDER BY o.id, transitions.previous_status;

-- Mỗi ly đã pha có một tem và đủ hai sự kiện mô phỏng của lần in đầu.
INSERT INTO yshop_store_guest_label_job
  (order_id, shop_id, order_number, table_label, title, options, cup_number, total_cups, status, attempt, created_at)
SELECT o.id, o.shop_id, o.number_id, o.table_label, c.title,
       CAST(CONCAT('[', REPLACE(JSON_QUOTE(c.sku), ',', '","'), ']') AS JSON),
       ROW_NUMBER() OVER (PARTITION BY o.id ORDER BY c.product_id, c.sku_no, c.slot),
       o.cups, 'PRINTED', 1, o.preparing_at
FROM demo02_written o JOIN demo02_cups c ON c.order_code = o.order_code
WHERE NOT o.refunded
ORDER BY o.id, c.product_id, c.sku_no, c.slot;

INSERT INTO yshop_store_guest_label_event
  (job_id, actor_id, attempt, action, previous_status, next_status, changed_at)
SELECT j.id, 91002, 1, steps.action, steps.previous_status, steps.next_status,
       TIMESTAMPADD(SECOND, steps.lag_seconds, j.created_at)
FROM demo02_written o JOIN yshop_store_guest_label_job j ON j.order_id = o.id
CROSS JOIN (
  SELECT 'CLAIM' AS action, 'PENDING' AS previous_status, 'UNKNOWN' AS next_status, 10 AS lag_seconds
  UNION ALL SELECT 'CONFIRM', 'UNKNOWN', 'PRINTED', 25
) steps
ORDER BY j.id, steps.lag_seconds;

-- Khách của các đơn mẫu đã về, nên bàn trống khi bắt đầu trình diễn. Đơn chưa giao hoặc chưa thu vẫn giữ bàn.
UPDATE yshop_store_table
SET cleared_order_id = (SELECT MAX(id) FROM yshop_store_order WHERE shop_id = 91001),
    cleared_move_id = (SELECT MAX(id) FROM yshop_store_table_move_log)
WHERE shop_id = 91001;

COMMIT;
DROP TEMPORARY TABLE demo02_owned_orders, demo02_tables, demo02_skus, demo02_choices, demo02_fixture_check,
  demo02_orders, demo02_cups, demo02_lines, demo02_totals, demo02_written;
