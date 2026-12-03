-- QR-01: bảng bàn theo chi nhánh. Chọn schema đích trước khi chạy.
CREATE TABLE IF NOT EXISTS `yshop_store_table` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `shop_id` bigint NOT NULL,
  `label` varchar(40) NOT NULL,
  `enabled` bit(1) NOT NULL DEFAULT b'1',
  `token` char(43) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_store_table_shop_label` (`shop_id`, `label`),
  UNIQUE KEY `uq_store_table_token` (`token`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
