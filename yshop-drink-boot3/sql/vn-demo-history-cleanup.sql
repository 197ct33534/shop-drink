-- Dọn lịch sử mẫu khi thay thực đơn trên schema Laragon đã sao lưu.
-- Chạy từng tệp bằng mysql ở chế độ batch. Không dùng --force.
-- Mỗi tập ID phải còn đúng dấu vân tay bên dưới. Tập đã đổi được giữ lại.
-- Mã đơn và token bàn của fixture chỉ tham gia vào hàm băm.
SET NAMES utf8mb4 COLLATE utf8mb4_unicode_ci;
SET @old_concat_len = @@session.group_concat_max_len;
SET SESSION group_concat_max_len = 1048576;
CREATE TEMPORARY TABLE demo_history_candidates (
  kind VARCHAR(64) CHARACTER SET ascii NOT NULL,
  id BIGINT NOT NULL,
  fingerprint CHAR(64) CHARACTER SET ascii NOT NULL,
  PRIMARY KEY(kind,id)
);
CREATE TEMPORARY TABLE demo_history_expected (
  kind VARCHAR(64) CHARACTER SET ascii PRIMARY KEY,
  fingerprint CHAR(64) CHARACTER SET ascii NOT NULL
);
START TRANSACTION;

INSERT INTO demo_history_candidates
SELECT 'store_order', id, SHA2(JSON_ARRAY(`id`, `order_id`, `shop_id`, `shop_name`, `extend_order_id`, `uid`, `real_name`, `user_phone`, `user_address`, `cart_id`, `freight_price`, `total_num`, `total_price`, `total_postage`, `pay_price`, `pay_postage`, `deduction_price`, `coupon_id`, `coupon_price`, `paid`, `pay_time`, `pay_type`, `status`, `refund_status`, `refund_reason_wap_img`, `refund_reason_wap_explain`, `refund_reason_time`, `refund_reason_wap`, `refund_reason`, `refund_price`, `out_trade_no`, `delivery_sn`, `delivery_name`, `delivery_type`, `delivery_time`, `order_type`, `delivery_id`, `gain_integral`, `use_integral`, `pay_integral`, `back_integral`, `mark`, `unique`, `remark`, `mer_id`, `combination_id`, `pink_id`, `cost`, `seckill_id`, `bargain_id`, `verify_code`, `store_id`, `shipping_type`, `is_channel`, `is_system_del`, `get_time`, `number_id`, HEX(`deleted`), `tenant_id`, `creator`, `create_time`, `update_time`, `updater`),256)
FROM yshop_store_order
WHERE id BETWEEN 55 AND 61 FOR UPDATE;
INSERT INTO demo_history_expected VALUES ('store_order','b2af558410b1790df6c58b1087ab3d0361a85b9c61d29737ea97d2776f2bec4f');

INSERT INTO demo_history_candidates
SELECT 'store_order_cart_info', id, SHA2(JSON_ARRAY(`id`, `oid`, `order_id`, `cart_id`, `product_id`, `cart_info`, `unique`, `is_after_sales`, `title`, REPLACE(`image`, 'https://apidc.yixiang.co/admin-api/', '/admin-api/'), `number`, `price`, `spec`),256)
FROM yshop_store_order_cart_info
WHERE id BETWEEN 1 AND 63 FOR UPDATE;
INSERT INTO demo_history_expected VALUES ('store_order_cart_info','3a727306da3ad998af44360cd66319897b4dacfdd9171bc8f648f63617321bdf');

INSERT INTO demo_history_candidates
SELECT 'store_order_status', id, SHA2(JSON_ARRAY(`id`, `oid`, `change_type`, `change_message`, `change_time`),256)
FROM yshop_store_order_status
WHERE id BETWEEN 1 AND 105 FOR UPDATE;
INSERT INTO demo_history_expected VALUES ('store_order_status','34812b99fe2d94e57d9cbea67e34053d31a7fc572aab207250756ae868afebdc');

INSERT INTO demo_history_candidates
SELECT 'order_number', id, SHA2(JSON_ARRAY(`id`, `order_id`),256)
FROM yshop_order_number
WHERE id BETWEEN 1000 AND 1060 FOR UPDATE;
INSERT INTO demo_history_expected VALUES ('order_number','41bf8fc65b261b201a6123a630a2c5c3cfa5e3b184cea98593839c147faa89b3');

INSERT INTO demo_history_candidates
SELECT 'score_order', id, SHA2(JSON_ARRAY(`id`, `uid`, `order_id`, `product_id`, `number`, `score`, `total_score`, `ip`, `express_sn`, `express_number`, `express_company`, `customer_name`, `customer_phone`, `customer_address`, `status`, `have_paid`, `have_delivered`, `have_received`, `create_time`, `update_time`, `creator`, `updater`, HEX(`deleted`), `tenant_id`),256)
FROM yshop_score_order
WHERE id BETWEEN 1 AND 5 FOR UPDATE;
INSERT INTO demo_history_expected VALUES ('score_order','8785f3643dfba38b79f768cdb4cf9a7ed1a1ed473d5ab42f570ce13007a07220');

INSERT INTO demo_history_candidates
SELECT 'coupon_user', id, SHA2(JSON_ARRAY(`id`, `shop_id`, `shop_name`, `title`, `least`, `value`, `start_time`, `end_time`, `type`, `score`, `instructions`, REPLACE(`image`, 'https://apidc.yixiang.co/admin-api/', '/admin-api/'), `user_id`, `status`, `coupon_id`, `exchange_code`, `create_time`, `update_time`, `creator`, `updater`, HEX(`deleted`)),256)
FROM yshop_coupon_user
WHERE id BETWEEN 5 AND 7 FOR UPDATE;
INSERT INTO demo_history_expected VALUES ('coupon_user','4269b449546e6e1e5a2c48aa820b1de7347514d77e9550d8b87d5f47e4225434');

INSERT INTO demo_history_candidates
SELECT 'user_bill', id, SHA2(JSON_ARRAY(`id`, `uid`, `link_id`, `pm`, `title`, `category`, `type`, `number`, `balance`, `mark`, `creator`, `create_time`, `update_time`, `updater`, `status`, HEX(`deleted`), `tenant_id`, `extend_field`),256)
FROM yshop_user_bill
WHERE id BETWEEN 1 AND 64 FOR UPDATE;
INSERT INTO demo_history_expected VALUES ('user_bill','66be2c67428d0e359af4bb07151c0a20eaf875646765acbcd3b4462cd2de145a');

INSERT INTO demo_history_candidates
SELECT 'user_address', id, SHA2(JSON_ARRAY(`id`, `uid`, `real_name`, `address`, `phone`, `province`, `city`, `city_id`, `district`, `detail`, `post_code`, `longitude`, `latitude`, `is_default`, HEX(`deleted`), `creator`, `create_time`, `update_time`, `tenant_id`, `updater`),256)
FROM yshop_user_address
WHERE id BETWEEN 1 AND 3 FOR UPDATE;
INSERT INTO demo_history_expected VALUES ('user_address','1b14a77f5163fde456a2731d8bd3f4bf30f8ac42a6cfb5e66535c1f59cda9321');

INSERT INTO demo_history_candidates
SELECT 'store_product_relation', id, SHA2(JSON_ARRAY(`id`, `uid`, `product_id`, `type`, `category`, `creator`, `create_time`, `update_time`, `updater`, HEX(`deleted`), `tenant_id`),256)
FROM yshop_store_product_relation
WHERE id BETWEEN 2 AND 2 FOR UPDATE;
INSERT INTO demo_history_expected VALUES ('store_product_relation','cfd33960adb65c134b2287167cea7209f9f2b224e91b03b5d991e93f5f5fdb47');

INSERT INTO demo_history_candidates
SELECT 'store_product_reply', id, SHA2(JSON_ARRAY(`id`, `uid`, `oid`, `unique`, `product_id`, `reply_type`, `product_score`, `service_score`, `comment`, `pics`, `creator`, `create_time`, `update_time`, `updater`, `merchant_reply_content`, `merchant_reply_time`, HEX(`deleted`), `is_reply`, `tenant_id`),256)
FROM yshop_store_product_reply
WHERE id BETWEEN 4 AND 4 FOR UPDATE;
INSERT INTO demo_history_expected VALUES ('store_product_reply','c57255744317a3b4cc106e3fff759b0eefcd4c1ed742621b994472e6bdf31615');

INSERT INTO demo_history_candidates
SELECT 'user', id, SHA2(JSON_ARRAY(`id`, `username`, `password`, `real_name`, `birthday`, `card_id`, `mark`, `partner_id`, `group_id`, `nickname`, `avatar`, `mobile`, `login_date`, `login_ip`, `register_ip`, `add_ip`, `creator`, `create_time`, `updater`, `update_time`, `last_ip`, `now_money`, `brokerage_price`, `integral`, `sign_num`, `status`, `level`, `spread_uid`, `spread_time`, `user_type`, `is_promoter`, `pay_count`, `spread_count`, `addres`, `adminid`, `login_type`, `wx_profile`, HEX(`deleted`), `tenant_id`, `openid`, `routine_openid`, `gender`),256)
FROM yshop_user
WHERE id BETWEEN 11 AND 12 FOR UPDATE;
INSERT INTO demo_history_expected VALUES ('user','39ce395ae57f9b913fce76193ae654433dcfe334af4a7d1cd9623e5678cbb8c1');

INSERT INTO demo_history_candidates
SELECT 'test_order', id, SHA2(JSON_ARRAY(`id`, `order_id`, `shop_id`, `guest_table_id`, `guest_table_label`, `guest_delivery_destination_id`, `create_time`),256)
FROM yshop_store_order
WHERE id BETWEEN 62 AND 128 AND shop_id=91001 AND currency='VND' AND uid=0 AND (guest_table_id IS NOT NULL OR guest_delivery_destination_id='vn-pilot-boundary') FOR UPDATE;
INSERT INTO demo_history_expected VALUES ('test_order','1c9905ebd24ce7e80111b0839dd1bab07986d70c5e347d0f4a5a565b50b43d63');

INSERT INTO demo_history_candidates
SELECT 'test_table', id, SHA2(JSON_ARRAY(`id`, `shop_id`, `label`, `token`),256)
FROM yshop_store_table
WHERE id BETWEEN 1 AND 72 AND shop_id=91001 FOR UPDATE;
INSERT INTO demo_history_expected VALUES ('test_table','67cdb1bffe66aef041a6dab4f6683b71efef6793d7616aaf0f44fb35222a7f63');

INSERT INTO demo_history_candidates
SELECT 'test_order_restored', id, SHA2(JSON_ARRAY(`id`, `order_id`, `shop_id`, `guest_table_id`, `guest_table_label`, `guest_delivery_destination_id`, `create_time`),256)
FROM yshop_store_order
WHERE id BETWEEN 62 AND 143 AND shop_id=91001 AND currency='VND' AND uid=0 AND (guest_table_id IS NOT NULL OR guest_delivery_destination_id='vn-pilot-boundary') FOR UPDATE;
INSERT INTO demo_history_expected VALUES ('test_order_restored','6a2427ae274cb5154d62e99d233e7290e5903b9173d5d09ab1fca07cedcaf482');

INSERT INTO demo_history_candidates
SELECT 'test_table_restored', id, SHA2(JSON_ARRAY(`id`, `shop_id`, `label`, `token`),256)
FROM yshop_store_table
WHERE id BETWEEN 1 AND 66 AND shop_id=91001 FOR UPDATE;
INSERT INTO demo_history_expected VALUES ('test_table_restored','f713b1a8c91ce57341dcf001af9c82940122a41188f63b9f97d67153fe71b5de');

CREATE TEMPORARY TABLE demo_history_verified AS
SELECT c.kind FROM demo_history_candidates c JOIN demo_history_expected e ON e.kind=c.kind
WHERE EXISTS (SELECT 1 FROM yshop_store_shop
              WHERE id=91001 AND BINARY name IN ('Quán mẫu Sài Gòn', 'Tiệm Trà Nhà Gạo')
                AND admin_id='91001,91002' AND deleted=b'0')
GROUP BY c.kind,e.fingerprint
HAVING SHA2(GROUP_CONCAT(c.fingerprint ORDER BY c.id SEPARATOR ''),256)=e.fingerprint;
DELETE c FROM demo_history_candidates c
LEFT JOIN demo_history_verified v ON c.kind=v.kind WHERE v.kind IS NULL;
CREATE TEMPORARY TABLE demo_history_orders AS
SELECT DISTINCT o.id, o.order_id FROM yshop_store_order o
JOIN demo_history_candidates c ON c.id=o.id
WHERE (c.kind='store_order' AND o.guest_request_key IS NULL AND o.guest_delivery_request_key IS NULL)
   OR c.kind IN ('test_order','test_order_restored');

DELETE e FROM yshop_store_guest_label_event e JOIN yshop_store_guest_label_job v ON v.id=e.job_id
JOIN demo_history_orders o ON o.id=v.order_id;

DELETE e FROM yshop_store_guest_vietqr_review e JOIN yshop_store_guest_vietqr_event v ON v.id=e.event_id
JOIN demo_history_orders o ON o.id=v.order_id;

DELETE x FROM yshop_store_guest_label_job x JOIN demo_history_orders o ON o.id=x.order_id;

DELETE x FROM yshop_store_guest_vietqr_event x JOIN demo_history_orders o ON o.id=x.order_id;

DELETE x FROM yshop_store_guest_vietqr_intent x JOIN demo_history_orders o ON o.id=x.order_id;

DELETE x FROM yshop_store_guest_prep_log x JOIN demo_history_orders o ON o.id=x.order_id;

DELETE x FROM yshop_store_guest_cancel_log x JOIN demo_history_orders o ON o.id=x.order_id;

DELETE x FROM yshop_store_guest_cash_ledger x JOIN demo_history_orders o ON o.id=x.order_id;

DELETE x FROM yshop_store_order_refund_item x JOIN demo_history_orders o ON o.id=x.order_id;

DELETE x FROM yshop_store_order_refund x JOIN demo_history_orders o ON o.id=x.order_id;

DELETE x FROM yshop_store_order_payment_item x JOIN demo_history_orders o ON o.id=x.order_id;

DELETE x FROM yshop_store_order_payment x JOIN demo_history_orders o ON o.id=x.order_id;

DELETE x FROM yshop_store_order_cart_info x JOIN demo_history_orders o ON o.id=x.oid;

DELETE x FROM yshop_store_order_status x JOIN demo_history_orders o ON o.id=x.oid;

DELETE x FROM yshop_order_number x JOIN demo_history_orders o ON o.order_id=x.order_id;

DELETE x FROM yshop_store_order x JOIN demo_history_orders o ON o.id=x.id;

DELETE x FROM yshop_store_order_cart_info x JOIN demo_history_candidates c ON c.kind='store_order_cart_info' AND c.id=x.id
WHERE NOT EXISTS (SELECT 1 FROM yshop_store_order o WHERE o.id=x.oid OR o.order_id=x.order_id);

DELETE x FROM yshop_store_order_status x JOIN demo_history_candidates c ON c.kind='store_order_status' AND c.id=x.id
WHERE NOT EXISTS (SELECT 1 FROM yshop_store_order o WHERE o.id=x.oid);

DELETE x FROM yshop_order_number x JOIN demo_history_candidates c ON c.kind='order_number' AND c.id=x.id
WHERE NOT EXISTS (SELECT 1 FROM yshop_store_order o WHERE o.order_id=x.order_id OR o.number_id=x.id);

DELETE x FROM yshop_score_order x JOIN demo_history_candidates c ON c.kind='score_order' AND c.id=x.id;

DELETE x FROM yshop_coupon_user x JOIN demo_history_candidates c ON c.kind='coupon_user' AND c.id=x.id;

DELETE x FROM yshop_user_bill x JOIN demo_history_candidates c ON c.kind='user_bill' AND c.id=x.id;

DELETE x FROM yshop_user_address x JOIN demo_history_candidates c ON c.kind='user_address' AND c.id=x.id;

DELETE x FROM yshop_store_product_relation x JOIN demo_history_candidates c ON c.kind='store_product_relation' AND c.id=x.id;

DELETE x FROM yshop_store_product_reply x JOIN demo_history_candidates c ON c.kind='store_product_reply' AND c.id=x.id
WHERE NOT EXISTS (SELECT 1 FROM yshop_store_order o WHERE o.id=x.oid);

UPDATE yshop_user x JOIN demo_history_candidates c ON c.kind='user' AND c.id=x.id SET x.deleted=b'1'
WHERE NOT EXISTS (SELECT 1 FROM yshop_store_order v WHERE v.uid=x.id) AND
NOT EXISTS (SELECT 1 FROM yshop_score_order v WHERE v.uid=x.id) AND
NOT EXISTS (SELECT 1 FROM yshop_coupon_user v WHERE v.user_id=x.id) AND
NOT EXISTS (SELECT 1 FROM yshop_user_address v WHERE v.uid=x.id) AND
NOT EXISTS (SELECT 1 FROM yshop_store_product_relation v WHERE v.uid=x.id) AND
NOT EXISTS (SELECT 1 FROM yshop_store_product_reply v WHERE v.uid=x.id) AND
NOT EXISTS (SELECT 1 FROM yshop_user_bill v WHERE v.uid=x.id);

DELETE t FROM yshop_store_table t JOIN demo_history_candidates c ON c.kind IN ('test_table','test_table_restored') AND c.id=t.id
WHERE NOT EXISTS (SELECT 1 FROM yshop_store_order o WHERE o.guest_table_id=t.id);
COMMIT;
DROP TEMPORARY TABLE demo_history_orders, demo_history_verified, demo_history_expected, demo_history_candidates;
SET SESSION group_concat_max_len = @old_concat_len;
