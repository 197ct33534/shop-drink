-- Áp dụng sau ban-03-split-payment.sql và trước khi chạy backend PL-01. Chạy lại được.
-- Bản backend cũ vẫn chạy trên schema này.
-- Mỗi dòng là một bản đã công bố và không bao giờ sửa, để biết khách đã đồng ý với nội dung nào.
-- Chi nhánh chưa có dòng nào thì khách đặt món như trước, không có ô đồng ý.
CREATE TABLE IF NOT EXISTS yshop_store_policy (
  id bigint unsigned NOT NULL AUTO_INCREMENT,
  shop_id bigint NOT NULL,
  revision int unsigned NOT NULL,
  seller_name varchar(150) CHARACTER SET utf8mb4 NOT NULL,
  seller_address varchar(255) CHARACTER SET utf8mb4 NOT NULL,
  registration_no varchar(60) CHARACTER SET utf8mb4 NULL,
  phone varchar(20) CHARACTER SET utf8mb4 NOT NULL,
  email varchar(120) CHARACTER SET utf8mb4 NULL,
  platform_notice varchar(120) CHARACTER SET utf8mb4 NULL,
  payment_terms text CHARACTER SET utf8mb4 NOT NULL,
  refund_terms text CHARACTER SET utf8mb4 NOT NULL,
  mutual_terms text CHARACTER SET utf8mb4 NOT NULL,
  complaint_terms text CHARACTER SET utf8mb4 NOT NULL,
  privacy_terms text CHARACTER SET utf8mb4 NOT NULL,
  published_by bigint NOT NULL,
  published_at datetime NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uq_policy_revision (shop_id, revision)
) ENGINE=InnoDB;

-- Bản khách đã đồng ý khi gửi đơn. Trống với đơn quầy, đơn cũ và đơn của chi nhánh chưa công bố.
SET @pl_01 = IF(
  (SELECT COUNT(*) FROM information_schema.COLUMNS
   WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='yshop_store_order' AND COLUMN_NAME='guest_policy_id')=0,
  'ALTER TABLE yshop_store_order ADD COLUMN guest_policy_id bigint unsigned NULL',
  'DO 0'
);
PREPARE pl_01_statement FROM @pl_01;
EXECUTE pl_01_statement;
DEALLOCATE PREPARE pl_01_statement;
