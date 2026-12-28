-- Áp dụng sau ban-02-table-service.sql và trước khi chạy backend có tách tiền (BAN-03). Chạy lại được.
-- Tính năng chỉ bật cho chi nhánh có trong YSHOP_SPLIT_PAYMENT_SHOP_IDS.
--
-- Bản backend cũ vẫn chạy trên schema này. Trước khi hạ phiên bản, thu nốt hoặc hủy các đơn đang thu dở và ghi xong các khoản
-- chờ hoàn. Nếu còn sót, bản cũ không tìm thấy đơn thu dở (pay_type='mixed') nên không thu lại cả đơn, và từ chối hủy đơn đã
-- thu nhiều lần thay vì hoàn thiếu tiền.

-- collected_price: tổng đã thu của đơn được tách tiền. Để trống với đơn thu một lần như trước.
SET @ban03_ddl = IF(
  (SELECT COUNT(*) FROM information_schema.COLUMNS
   WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='yshop_store_order' AND COLUMN_NAME='collected_price')=0,
  'ALTER TABLE yshop_store_order ADD COLUMN collected_price decimal(18,0) unsigned NULL',
  'DO 0');
PREPARE ban03_stmt FROM @ban03_ddl;
EXECUTE ban03_stmt;
DEALLOCATE PREPARE ban03_stmt;

-- Một lần thu của đơn được tách tiền. Chỉ ghi thêm. Bút toán tương ứng trong sổ quầy có event_key 'capture:<seq>'.
-- amount = items_amount - discount. request_key để trống khi thu phần còn lại bằng nút thu tiền thông thường hoặc thu chung.
CREATE TABLE IF NOT EXISTS yshop_store_order_payment (
  id bigint unsigned NOT NULL AUTO_INCREMENT,
  order_id bigint unsigned NOT NULL,
  seq int unsigned NOT NULL,
  actor_id bigint NOT NULL,
  method varchar(32) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  items_amount decimal(18,0) unsigned NOT NULL,
  discount decimal(18,0) unsigned NOT NULL,
  amount decimal(18,0) unsigned NOT NULL,
  tendered decimal(18,0) unsigned NULL,
  request_key char(64) CHARACTER SET ascii COLLATE ascii_bin NULL,
  request_hash char(64) CHARACTER SET ascii COLLATE ascii_bin NULL,
  paid_at datetime NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uq_order_payment_seq (order_id, seq),
  UNIQUE KEY uq_order_payment_request (order_id, request_key)
) ENGINE=InnoDB;

-- Số ly của từng dòng món trong một lần thu. line_id là mã dòng trong yshop_store_order_cart_info.
CREATE TABLE IF NOT EXISTS yshop_store_order_payment_item (
  payment_id bigint unsigned NOT NULL,
  line_id bigint unsigned NOT NULL,
  order_id bigint unsigned NOT NULL,
  quantity int unsigned NOT NULL,
  PRIMARY KEY (payment_id, line_id),
  KEY ix_order_payment_item_order (order_id, line_id)
) ENGINE=InnoDB;
