-- Áp dụng sau pos-07-counter-permission.sql và prn-04-guest-label-attempt.sql, trước khi chạy backend POS-08.
-- Chạy lại được. Bản backend cũ vẫn chạy trên schema này và để trống hai cột mới.
--
-- tendered: tiền khách đưa khi trả tiền mặt. amount vẫn là số ghi nhận doanh thu, tiền thối là phần chênh lệch.
SET @pos08_ddl = IF(
  (SELECT COUNT(*) FROM information_schema.COLUMNS
   WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='yshop_store_guest_cash_ledger' AND COLUMN_NAME='tendered')=0,
  'ALTER TABLE yshop_store_guest_cash_ledger ADD COLUMN tendered decimal(18,0) unsigned NULL AFTER amount',
  'DO 0');
PREPARE pos08_stmt FROM @pos08_ddl;
EXECUTE pos08_stmt;
DEALLOCATE PREPARE pos08_stmt;

-- note: ghi chú của khách cho từng ly, in trên tem.
SET @pos08_ddl = IF(
  (SELECT COUNT(*) FROM information_schema.COLUMNS
   WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='yshop_store_guest_label_job' AND COLUMN_NAME='note')=0,
  'ALTER TABLE yshop_store_guest_label_job ADD COLUMN note varchar(255) CHARACTER SET utf8mb4 NULL AFTER options',
  'DO 0');
PREPARE pos08_stmt FROM @pos08_ddl;
EXECUTE pos08_stmt;
DEALLOCATE PREPARE pos08_stmt;
