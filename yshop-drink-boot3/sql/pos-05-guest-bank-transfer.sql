-- Áp dụng sau pos-04-guest-cancel.sql và trước khi chạy backend có nút "Đã nhận chuyển khoản".
-- Chạy lại được. Dòng đã có và bản backend cũ không ghi phương thức đều được tính là tiền mặt.
SET @pos05_ddl = IF(
  (SELECT COUNT(*) FROM information_schema.COLUMNS
   WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='yshop_store_guest_cash_ledger' AND COLUMN_NAME='method')=0,
  'ALTER TABLE yshop_store_guest_cash_ledger
     ADD COLUMN method varchar(16) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT ''cash'' AFTER event_type',
  'DO 0');
PREPARE pos05_stmt FROM @pos05_ddl;
EXECUTE pos05_stmt;
DEALLOCATE PREPARE pos05_stmt;
