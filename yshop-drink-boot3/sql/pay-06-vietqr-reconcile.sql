-- Áp dụng sau pay-05-payos.sql và trước khi chạy backend PAY-06. Chạy lại được.
-- Bản backend cũ vẫn chạy trên schema này và chỉ ghi được ghi chú.

-- Cách đã xử lý một khoản VietQR không khớp. Mỗi khoản xử lý một lần, không sửa lại. NOTE thì vẫn xử lý tiếp được.
-- NOTE: chỉ ghi chú, tiền vẫn chưa có chỗ trong sổ. APPLY: tính vào đơn order_id, phần dư đã trả khách.
-- RECORDED: chính là khoản chuyển khoản thu ngân đã ghi tay, phần dư đã trả khách. RETURNED: đã trả lại hết cho khách.
-- applied_amount + returned_amount bằng đúng số tiền của giao dịch, trừ NOTE thì cả hai là 0.
-- ledger_id là bút toán trong sổ quầy nhận khoản này. Một bút toán nhận được nhiều giao dịch khi khách chuyển nhiều lần, nhưng
-- tổng applied_amount không vượt số tiền của bút toán. Khóa của đơn giữ điều này.
-- outside_shift: đã trả khách bằng tiền mặt khi chưa mở ca, nên không có dòng nào trong két của ca.
SET @pay_06 = IF(
  (SELECT COUNT(*) FROM information_schema.COLUMNS
   WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='yshop_store_guest_vietqr_review' AND COLUMN_NAME='ledger_id')=0,
  'ALTER TABLE yshop_store_guest_vietqr_review
     ADD COLUMN action varchar(16) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT ''NOTE'',
     ADD COLUMN order_id bigint unsigned NULL,
     ADD COLUMN applied_amount decimal(18,0) unsigned NOT NULL DEFAULT 0,
     ADD COLUMN returned_amount decimal(18,0) unsigned NOT NULL DEFAULT 0,
     ADD COLUMN return_method varchar(32) CHARACTER SET ascii COLLATE ascii_bin NULL,
     ADD COLUMN outside_shift tinyint unsigned NOT NULL DEFAULT 0,
     ADD COLUMN ledger_id bigint unsigned NULL,
     ADD KEY ix_vietqr_review_ledger (ledger_id)',
  'DO 0'
);
PREPARE pay_06_statement FROM @pay_06;
EXECUTE pay_06_statement;
DEALLOCATE PREPARE pay_06_statement;
