-- Áp dụng sau pl-01-shop-policy.sql và trước khi chạy backend PAY-05. Chạy lại được.
-- Bản backend cũ vẫn chạy trên schema này, nhưng không ghi nhận tiền payOS. Tắt payOS và chờ hết mã đang mở trước khi quay lại.

-- Mỗi dòng là một mã VietQR đã xin payOS. Một đơn có thể có nhiều mã vì mã hết hạn sau 15 phút.
-- order_code là số ngẫu nhiên gửi cho payOS, không phải số gọi món. CREATING: đang gọi payOS. PENDING: khách trả được.
-- PAID: đã ghi vào sổ. CLOSED: hết hạn, đã hủy hoặc không tạo được. Tiền tới muộn vẫn tra ra đơn từ mọi trạng thái.
-- next_check_at là lúc máy chủ hỏi lại payOS, kể cả với mã đã PAID hoặc CLOSED, vì khách có thể chuyển hai lần hoặc chuyển
-- muộn. Trống nghĩa là đã hỏi xong. failed_checks đếm số lần hỏi lỗi liên tiếp, để báo quán khi mãi không hỏi được.
CREATE TABLE IF NOT EXISTS yshop_store_payos_link (
  order_code bigint unsigned NOT NULL,
  order_id bigint unsigned NOT NULL,
  shop_id bigint NOT NULL,
  amount decimal(18,0) unsigned NOT NULL,
  status varchar(16) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT 'CREATING',
  link_id varchar(64) CHARACTER SET ascii COLLATE ascii_bin NULL,
  account_number varchar(64) CHARACTER SET ascii COLLATE ascii_bin NULL,
  qr_code varchar(1024) CHARACTER SET utf8mb4 NULL,
  checkout_url varchar(255) CHARACTER SET ascii COLLATE ascii_bin NULL,
  created_at datetime NOT NULL,
  expires_at datetime NOT NULL,
  next_check_at datetime NULL,
  failed_checks int unsigned NOT NULL DEFAULT 0,
  cancel_tried tinyint unsigned NOT NULL DEFAULT 0,
  PRIMARY KEY (order_code),
  UNIQUE KEY uq_payos_link (link_id),
  KEY ix_payos_link_order (order_id, order_code),
  KEY ix_payos_link_check (next_check_at),
  KEY ix_payos_link_status (status, cancel_tried)
) ENGINE=InnoDB;

-- Giao dịch payOS dùng chung bảng và màn kiểm tra với bản mô phỏng. Mã giao dịch chỉ duy nhất trong một mã VietQR,
-- nên với payOS reference_scope là mã yêu cầu thanh toán của họ. Bản mô phỏng để trống như trước.
SET @pay_05 = IF(
  (SELECT COUNT(*) FROM information_schema.COLUMNS
   WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='yshop_store_guest_vietqr_event' AND COLUMN_NAME='reference_scope')=0,
  'ALTER TABLE yshop_store_guest_vietqr_event
     ADD COLUMN provider varchar(16) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT ''SIMULATED'' AFTER id,
     ADD COLUMN reference_scope varchar(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT '''' AFTER provider,
     DROP KEY uq_guest_vietqr_event_reference,
     ADD UNIQUE KEY uq_guest_vietqr_event_reference (provider, reference_scope, reference)',
  'DO 0'
);
PREPARE pay_05_statement FROM @pay_05;
EXECUTE pay_05_statement;
DEALLOCATE PREPARE pay_05_statement;
