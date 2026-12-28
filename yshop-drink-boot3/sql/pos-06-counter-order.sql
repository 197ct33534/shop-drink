-- Áp dụng sau pos-05-guest-bank-transfer.sql và trước khi chạy backend có phân loại đơn (POS-06).
-- Chạy lại được. Bản backend cũ vẫn chạy trên schema này và để trống các cột mới, vì vậy đừng xóa cột khi hạ phiên bản.
-- Sau khi nâng cấp trở lại, chạy lại tệp này để phân loại các đơn bản cũ đã ghi.
--
-- order_source: QR, COUNTER, WEB. service_mode: DINE_IN, PICKUP, DELIVERY. Để trống nghĩa là chưa phân loại.
SET @pos06_ddl = IF(
  (SELECT COUNT(*) FROM information_schema.COLUMNS
   WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='yshop_store_order' AND COLUMN_NAME='order_source')=0,
  'ALTER TABLE yshop_store_order
     ADD COLUMN order_source varchar(16) CHARACTER SET ascii COLLATE ascii_bin NULL,
     ADD COLUMN service_mode varchar(16) CHARACTER SET ascii COLLATE ascii_bin NULL,
     ADD COLUMN counter_actor_id bigint NULL,
     ADD COLUMN counter_request_key char(64) CHARACTER SET ascii COLLATE ascii_bin NULL,
     ADD COLUMN counter_request_hash char(64) CHARACTER SET ascii COLLATE ascii_bin NULL,
     ADD UNIQUE KEY uq_counter_request (shop_id, counter_request_key)',
  'DO 0');
PREPARE pos06_stmt FROM @pos06_ddl;
EXECUTE pos06_stmt;
DEALLOCATE PREPARE pos06_stmt;

-- Chỉ phân loại đơn có đủ dấu hiệu của luồng hiện hành. Đơn thành viên và đơn thiếu thông tin giữ nguyên.
UPDATE yshop_store_order
SET order_source='QR', service_mode='DINE_IN'
WHERE order_source IS NULL AND service_mode IS NULL
  AND uid=0 AND currency='VND' AND order_type='desk' AND guest_table_id IS NOT NULL
  AND guest_request_key IS NOT NULL AND guest_request_hash IS NOT NULL
  AND guest_delivery_request_key IS NULL;

UPDATE yshop_store_order
SET order_source='WEB', service_mode='DELIVERY'
WHERE order_source IS NULL AND service_mode IS NULL
  AND uid=0 AND currency='VND' AND order_type='takeout' AND guest_table_id IS NULL
  AND guest_delivery_request_key IS NOT NULL AND guest_delivery_destination_id IS NOT NULL;
