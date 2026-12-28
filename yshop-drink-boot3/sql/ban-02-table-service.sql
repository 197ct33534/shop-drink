-- Áp dụng sau pos-10-cash-shift.sql và trước khi chạy backend có sơ đồ bàn (BAN-01, BAN-02). Chạy lại được.
-- Bản backend cũ vẫn chạy trên schema này. Khi hạ phiên bản, đơn đã chuyển hiện lại ở bàn gốc, vì vậy đừng xóa cột.
--
-- guest_table_id và guest_table_label là bàn gốc, không bao giờ đổi: khóa gửi lại của đơn QR và biên nhận H5 dựa vào đó.
-- serving_table_*: bàn đang phục vụ, để trống khi đơn vẫn ở bàn gốc. serving_move_id: lượt chuyển gần nhất của đơn.
-- ix_order_shop_updated để sơ đồ bàn, tải lại mỗi 10 giây, không phải đọc toàn bộ lịch sử đơn.
SET @ban02_ddl = IF(
  (SELECT COUNT(*) FROM information_schema.COLUMNS
   WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='yshop_store_order' AND COLUMN_NAME='serving_table_id')=0,
  'ALTER TABLE yshop_store_order
     ADD COLUMN serving_table_id bigint NULL,
     ADD COLUMN serving_table_label varchar(40) CHARACTER SET utf8mb4 NULL,
     ADD COLUMN serving_move_id bigint unsigned NULL,
     ADD KEY ix_serving_table (serving_table_id),
     ADD KEY ix_order_shop_updated (shop_id, update_time)',
  'DO 0');
PREPARE ban02_stmt FROM @ban02_ddl;
EXECUTE ban02_stmt;
DEALLOCATE PREPARE ban02_stmt;

-- Mốc dọn bàn gần nhất. Đơn tới bàn sau mốc này mới giữ bàn: so theo mã đơn, hoặc theo mã lượt chuyển với đơn được chuyển tới.
-- Dùng mã thay cho giờ để không lệch khi khách đặt đúng giây nhân viên bấm dọn.
SET @ban02_ddl = IF(
  (SELECT COUNT(*) FROM information_schema.COLUMNS
   WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='yshop_store_table' AND COLUMN_NAME='cleared_order_id')=0,
  'ALTER TABLE yshop_store_table
     ADD COLUMN cleared_order_id bigint unsigned NULL,
     ADD COLUMN cleared_move_id bigint unsigned NULL,
     ADD COLUMN cleared_by bigint NULL,
     ADD COLUMN cleared_at datetime NULL',
  'DO 0');
PREPARE ban02_stmt FROM @ban02_ddl;
EXECUTE ban02_stmt;
DEALLOCATE PREPARE ban02_stmt;

-- Nhật ký chuyển và gộp bàn, mỗi đơn một dòng. Chỉ ghi thêm. kind: MOVE hoặc MERGE.
CREATE TABLE IF NOT EXISTS yshop_store_table_move_log (
  id bigint unsigned NOT NULL AUTO_INCREMENT,
  shop_id bigint NOT NULL,
  order_id bigint unsigned NOT NULL,
  actor_id bigint NOT NULL,
  kind varchar(8) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  from_table_id bigint NOT NULL,
  from_table_label varchar(40) CHARACTER SET utf8mb4 NOT NULL,
  to_table_id bigint NOT NULL,
  to_table_label varchar(40) CHARACTER SET utf8mb4 NOT NULL,
  request_key char(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  request_hash char(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  moved_at datetime NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uq_table_move_request (shop_id, request_key, order_id),
  KEY ix_table_move_order (order_id)
) ENGINE=InnoDB;

-- Một lần thu chung cho nhiều đơn của bàn. Doanh thu vẫn nằm ở từng bút toán trong sổ, bảng này giữ tổng và tiền khách đưa.
CREATE TABLE IF NOT EXISTS yshop_store_table_payment (
  id bigint unsigned NOT NULL AUTO_INCREMENT,
  shop_id bigint NOT NULL,
  table_id bigint NOT NULL,
  table_label varchar(40) CHARACTER SET utf8mb4 NOT NULL,
  actor_id bigint NOT NULL,
  method varchar(32) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  amount decimal(18,0) unsigned NOT NULL,
  tendered decimal(18,0) unsigned NULL,
  request_key char(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  request_hash char(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  paid_at datetime NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uq_table_payment_request (shop_id, request_key)
) ENGINE=InnoDB;

-- Bút toán thuộc lần thu chung nào. Để trống khi thu lẻ. Bút toán thu chung để trống tendered, vì tiền khách đưa là của cả nhóm.
SET @ban02_ddl = IF(
  (SELECT COUNT(*) FROM information_schema.COLUMNS
   WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='yshop_store_guest_cash_ledger' AND COLUMN_NAME='table_payment_id')=0,
  'ALTER TABLE yshop_store_guest_cash_ledger
     ADD COLUMN table_payment_id bigint unsigned NULL, ADD KEY ix_guest_cash_table_payment (table_payment_id)',
  'DO 0');
PREPARE ban02_stmt FROM @ban02_ddl;
EXECUTE ban02_stmt;
DEALLOCATE PREPARE ban02_stmt;
