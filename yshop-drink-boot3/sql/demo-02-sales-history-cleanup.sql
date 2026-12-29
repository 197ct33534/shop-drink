-- Chỉ dọn lịch sử do demo-02-sales-history.sql tạo. Chọn đúng schema fixture.
-- Chạy ở chế độ batch và dừng khi gặp lỗi.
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

COMMIT;
DROP TEMPORARY TABLE demo02_owned_orders;
