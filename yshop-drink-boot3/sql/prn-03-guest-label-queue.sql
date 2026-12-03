-- Áp dụng sau migration đơn tại bàn. Bật YSHOP_GUEST_PRINT_QUEUE_ENABLED sau khi tạo bảng.
CREATE TABLE IF NOT EXISTS yshop_store_guest_label_job (
  id bigint unsigned NOT NULL AUTO_INCREMENT,
  order_id bigint unsigned NOT NULL,
  shop_id bigint NOT NULL,
  order_number bigint unsigned NOT NULL,
  table_label varchar(40) NOT NULL,
  title varchar(100) NOT NULL,
  options json NOT NULL,
  cup_number int unsigned NOT NULL,
  total_cups int unsigned NOT NULL,
  status varchar(16) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT 'PENDING',
  created_at datetime NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uq_guest_label_cup (order_id, cup_number),
  KEY ix_guest_label_shop_status (shop_id, status, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
