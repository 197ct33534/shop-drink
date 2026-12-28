-- Áp dụng sau pos-08-settlement.sql và trước khi chạy backend POS-10. Chạy lại được.
-- Bản backend cũ vẫn chạy trên schema này. Khoản thu bản cũ ghi sẽ nằm ngoài ca, nên đóng ca trước khi hạ phiên bản.

-- Mỗi chi nhánh một két. open_marker là 1 khi ca đang mở và NULL khi đã đóng, nên khóa duy nhất chỉ cho một ca mở.
CREATE TABLE IF NOT EXISTS yshop_store_cash_shift (
  id bigint unsigned NOT NULL AUTO_INCREMENT,
  shop_id bigint NOT NULL,
  open_marker tinyint unsigned NULL DEFAULT 1,
  opened_by bigint NOT NULL,
  opened_at datetime NOT NULL,
  opening_cash decimal(18,0) unsigned NOT NULL,
  closed_by bigint NULL,
  closed_at datetime NULL,
  expected_cash decimal(18,0) NULL,
  counted_cash decimal(18,0) unsigned NULL,
  note varchar(255) CHARACTER SET utf8mb4 NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uq_open_shift (shop_id, open_marker),
  KEY ix_shift_shop_closed (shop_id, closed_at)
) ENGINE=InnoDB;

-- Thu chi ngoài đơn hàng, ví dụ lấy tiền mua đá. Chỉ ghi thêm.
CREATE TABLE IF NOT EXISTS yshop_store_cash_movement (
  id bigint unsigned NOT NULL AUTO_INCREMENT,
  shift_id bigint unsigned NOT NULL,
  actor_id bigint NOT NULL,
  direction varchar(8) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  amount decimal(18,0) unsigned NOT NULL,
  reason varchar(255) CHARACTER SET utf8mb4 NOT NULL,
  request_key char(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  occurred_at datetime NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uq_movement_request (shift_id, request_key)
) ENGINE=InnoDB;

-- Mỗi lần in phiếu tính tiền, để biết bản nào là bản in lại. Không liên quan tới sổ thu.
CREATE TABLE IF NOT EXISTS yshop_store_receipt_print (
  id bigint unsigned NOT NULL AUTO_INCREMENT,
  order_id bigint unsigned NOT NULL,
  kind varchar(16) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  actor_id bigint NOT NULL,
  printed_at datetime NOT NULL,
  PRIMARY KEY (id),
  KEY ix_receipt_order (order_id, kind)
) ENGINE=InnoDB;

-- Khoản thu, hoàn thuộc ca đang mở lúc ghi. Để trống khi quán không mở ca.
SET @pos10_ddl = IF(
  (SELECT COUNT(*) FROM information_schema.COLUMNS
   WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='yshop_store_guest_cash_ledger' AND COLUMN_NAME='shift_id')=0,
  'ALTER TABLE yshop_store_guest_cash_ledger ADD COLUMN shift_id bigint unsigned NULL, ADD KEY ix_guest_cash_shift (shift_id)',
  'DO 0');
PREPARE pos10_stmt FROM @pos10_ddl;
EXECUTE pos10_stmt;
DEALLOCATE PREPARE pos10_stmt;
