-- Áp dụng sau ord-02-guest-order.sql.
CREATE TABLE IF NOT EXISTS yshop_store_guest_vietqr_intent (
  order_id bigint unsigned NOT NULL,
  shop_id bigint NOT NULL,
  order_code bigint unsigned NOT NULL,
  amount decimal(18,0) unsigned NOT NULL,
  provider varchar(16) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  provider_link_id varchar(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  status varchar(16) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT 'PENDING',
  created_at datetime NOT NULL,
  PRIMARY KEY (order_id),
  UNIQUE KEY uq_guest_vietqr_code (order_code),
  UNIQUE KEY uq_guest_vietqr_link (provider, provider_link_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
