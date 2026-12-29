-- Áp dụng sau pay-06-vietqr-reconcile.sql và trước khi chạy backend có hoàn từng món (BAN-04). Chạy lại được.
--
-- Đơn vẫn còn hiệu lực sau khi hoàn một phần: status và refund_status giữ nguyên, refund_price là tổng tiền đã trả lại khách.
-- Bút toán trong sổ quầy có event_type 'REFUND' và event_key 'return:<seq>'. Hoàn khi hủy đơn vẫn dùng 'refund' hoặc 'refund:<seq>'.
--
-- Bản backend cũ vẫn chạy trên schema này nhưng không biết phần đã hoàn. Sau khi hạ phiên bản, đừng hủy đơn đã hoàn một phần,
-- vì bản cũ sẽ ghi hoàn lại cả số tiền đã thu. Tìm các đơn đó bằng: status>=0 AND refund_price>0.

-- Một lần hoàn món. Chỉ ghi thêm. amount = items_amount - discount.
-- payment_seq là lần thu được hoàn của đơn tách tiền, để trống khi hoàn theo cả đơn.
CREATE TABLE IF NOT EXISTS yshop_store_order_refund (
  id bigint unsigned NOT NULL AUTO_INCREMENT,
  order_id bigint unsigned NOT NULL,
  seq int unsigned NOT NULL,
  payment_seq int unsigned NULL,
  actor_id bigint NOT NULL,
  method varchar(32) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  items_amount decimal(18,0) unsigned NOT NULL,
  discount decimal(18,0) unsigned NOT NULL,
  amount decimal(18,0) unsigned NOT NULL,
  reason varchar(255) CHARACTER SET utf8mb4 NOT NULL,
  restocked bit(1) NOT NULL,
  request_key char(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  request_hash char(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  refunded_at datetime NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uq_order_refund_seq (order_id, seq),
  UNIQUE KEY uq_order_refund_request (order_id, request_key)
) ENGINE=InnoDB;

-- Số ly của từng dòng món trong một lần hoàn. line_id là mã dòng trong yshop_store_order_cart_info.
CREATE TABLE IF NOT EXISTS yshop_store_order_refund_item (
  refund_id bigint unsigned NOT NULL,
  line_id bigint unsigned NOT NULL,
  order_id bigint unsigned NOT NULL,
  quantity int unsigned NOT NULL,
  PRIMARY KEY (refund_id, line_id),
  KEY ix_order_refund_item_order (order_id, line_id)
) ENGINE=InnoDB;
