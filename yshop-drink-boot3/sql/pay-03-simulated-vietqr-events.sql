-- Áp dụng sau pay-02-guest-vietqr.sql. Chỉ dùng cho webhook mô phỏng.
CREATE TABLE IF NOT EXISTS yshop_store_guest_vietqr_event (
  id bigint unsigned NOT NULL AUTO_INCREMENT,
  reference varchar(96) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  order_id bigint unsigned NULL,
  shop_id bigint NULL,
  order_code bigint unsigned NOT NULL,
  provider_link_id varchar(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  receiver varchar(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  amount decimal(18,0) unsigned NOT NULL,
  currency char(3) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  event_hash char(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  outcome varchar(16) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  reason varchar(32) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  received_at datetime NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uq_guest_vietqr_event_reference (reference),
  KEY ix_guest_vietqr_event_shop_time (shop_id, received_at, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
