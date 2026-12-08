-- Chỉ dùng cho fixture Laragon Việt Nam sau khi đã nhập dữ liệu gốc.
-- Dấu vân tay bao gồm toàn bộ cột gốc. Tiền tố ảnh gốc được chuẩn hóa
-- vì một số bản fixture đã bổ sung hostname cho chính các tệp này.
-- Giữ các bản ghi gốc để bảo toàn tham chiếu từ dữ liệu lịch sử.
SET NAMES utf8mb4;

START TRANSACTION;

-- Đối chiếu chi nhánh từ vn-local-fixture.sql trên schema đã chọn.
SET @vn_business_fixture = EXISTS (
    SELECT 1 FROM yshop_store_shop
    WHERE id = 91001 AND BINARY name = 'Quán mẫu Sài Gòn'
      AND mobile = '0000000000' AND admin_id = '91001,91002' AND deleted = b'0'
);

UPDATE yshop_store_shop
SET status = 0, deleted = b'1', update_time = update_time
WHERE @vn_business_fixture
  AND id IN (2, 3)
  AND SHA2(JSON_ARRAY(
      `id`, `name`, `mobile`,
      REPLACE(`image`, 'https://apidc.yixiang.co/admin-api/infra/file/', '/admin-api/infra/file/'), REPLACE(`images`, 'https://apidc.yixiang.co/admin-api/infra/file/', '/admin-api/infra/file/'), `address`,
      `address_map`, `start_time`, `end_time`,
      `lng`, `lat`, `distance`,
      `min_price`, `delivery_price`, `notice`,
      `status`, `admin_id`, `uniprint_id`,
      `create_time`, `update_time`, `creator`,
      `updater`, `deleted` + 0
  ), 256) = CASE id
      WHEN 2 THEN 'ea6cbfa70365fde5cad65761f1e52d109d420e83cd486c5fbe086efe13ba747f'
      WHEN 3 THEN '7d1b5f05fe23ca8af871fe270e60bcc76289c4bdf7d33942260bb90233e0fec7'
  END;

UPDATE yshop_coupon
SET is_switch = 0, deleted = b'1', update_time = update_time
WHERE @vn_business_fixture
  AND id IN (2, 3)
  AND SHA2(JSON_ARRAY(
      `id`, `shop_id`, `shop_name`,
      `title`, `is_switch`, `least`,
      `value`, `start_time`, `end_time`,
      `create_time`, `update_time`, `deleted` + 0,
      `weigh`, `type`, `exchange_code`,
      `receive`, `distribute`, `score`,
      `instructions`, REPLACE(`image`, 'https://apidc.yixiang.co/admin-api/infra/file/', '/admin-api/infra/file/'), `limit`,
      `creator`, `updater`
  ), 256) = CASE id
      WHEN 2 THEN '89ec4099103b7bd3bd5731729959494f722f5f9c6fcbd02db1aee7468dc62acd'
      WHEN 3 THEN 'bb814f15de23a9ce94e16e041da586ef94ff705ab861a45639967a72e4265192'
  END;

UPDATE yshop_score_product
SET is_switch = 0, deleted = b'1', update_time = update_time
WHERE @vn_business_fixture
  AND id IN (1, 2)
  AND SHA2(JSON_ARRAY(
      `id`, `title`, REPLACE(`image`, 'https://apidc.yixiang.co/admin-api/infra/file/', '/admin-api/infra/file/'),
      REPLACE(`images`, 'https://apidc.yixiang.co/admin-api/infra/file/', '/admin-api/infra/file/'), `desc`, `score`,
      `weigh`, `stock`, `sales`,
      `is_switch`, `create_time`, `update_time`,
      `creator`, `updater`, `deleted` + 0,
      `tenant_id`
  ), 256) = CASE id
      WHEN 1 THEN '7c61c9e417878b1586c7862ad8589811ed2b8d146c891a84ad2be6bd7b50e423'
      WHEN 2 THEN '17ba70015284192927d84e5950f9af63600d72ea24a901aacbc3d817420e88f4'
  END;

UPDATE yshop_shop_ads
SET is_switch = 0, deleted = b'1', update_time = update_time
WHERE @vn_business_fixture
  AND id IN (1, 2)
  AND SHA2(JSON_ARRAY(
      `id`, REPLACE(`image`, 'https://apidc.yixiang.co/admin-api/infra/file/', '/admin-api/infra/file/'), `is_switch`,
      `weigh`, `shop_id`, `shop_name`,
      `create_time`, `update_time`, `creator`,
      `updater`, `deleted` + 0
  ), 256) = CASE id
      WHEN 1 THEN '960f715a474d4495d2f9635ce45f01bb3eb42b087a7e69e41efcf048e14b8c5d'
      WHEN 2 THEN '818c39c46f4508885901ea7d687f2a80ffd3840cd22cb3bb9a149df917792e62'
  END;

UPDATE yshop_service
SET status = 0, deleted = b'1', update_time = update_time
WHERE @vn_business_fixture
  AND id IN (20, 21, 22, 23, 24, 25, 26, 27, 28, 29, 30, 31)
  AND SHA2(JSON_ARRAY(
      `id`, `name`, REPLACE(`image`, 'https://apidc.yixiang.co/admin-api/infra/file/', '/admin-api/infra/file/'),
      `type`, `content`, `pid`,
      `app_id`, `pages`, `phone`,
      `weigh`, `status`, `create_time`,
      `update_time`, `creator`, `updater`,
      `deleted` + 0
  ), 256) = CASE id
      WHEN 20 THEN '9879798b62d05bb7d558a132f6a1de0c67338bb9773f5f334e80caf5ad65b416'
      WHEN 21 THEN '889b8b071a44884dfa01fa99e06e8f83e9bd5f97af4a3d511c443f420615dd66'
      WHEN 22 THEN '19d3fc796f49de08efa39649fb913722836de3cb74c7c8f2576ce3ada86d268c'
      WHEN 23 THEN 'c0036aaf7c80eec30d97fec6954f6b3d882d3fabc648e243b8e71eb097ad42d0'
      WHEN 24 THEN '1a87f5da4e2456aadceb28b8b7997be85c92da56ced3d7c3eadedc0d0c14acd1'
      WHEN 25 THEN '8296d734a5e2ee6f6ddf344f92cffd7d7635e7284ce519e5628d42ab986dcfba'
      WHEN 26 THEN '319db283a3982eeaa33a6134bb8405ba968355f5fd30136a63d7b0d7292e62eb'
      WHEN 27 THEN '94127e718247e75f29b4125a7df7ee81f1ecc099b2c3d630b29576fac67791f7'
      WHEN 28 THEN '7de83068f197b5a6888151239d3793d7aeeb01de9f3b976ddbb982a50b33ef06'
      WHEN 29 THEN 'fa57f5b570c126f986e951ce32abf2d021478223d3a47f1e3bf0238db930f000'
      WHEN 30 THEN '0d0662d71b8093118c9149245ca760b93e81ae805ea347810ca2d16ffb8d482c'
      WHEN 31 THEN 'f1726c53f11bdc57af33bc86b27c146ecf836a86e5ea4fac49d2b1a16dbf7137'
  END;

-- Mẫu cho quản trị viên thử cấu hình, mặc định chưa phát hành.
INSERT INTO yshop_coupon (
    id, shop_id, shop_name, title, is_switch, least, value, start_time, end_time,
    create_time, update_time, instructions, image
)
SELECT 91001, CAST(s.id AS CHAR), s.name, 'Mẫu giảm 5.000 ₫', 0, 50000, 5000,
       CURRENT_DATE, DATE_ADD(CURRENT_DATE, INTERVAL 30 DAY),
       CURRENT_TIMESTAMP, CURRENT_TIMESTAMP,
       'Phiếu mẫu chưa phát hành. Áp dụng thử cho đơn từ 50.000 ₫.', ''
FROM yshop_store_shop s
WHERE @vn_business_fixture
  AND s.id = 91001 AND s.deleted = b'0'
  AND NOT EXISTS (SELECT 1 FROM yshop_coupon WHERE id = 91001);

INSERT INTO yshop_score_product (
    id, title, image, images, `desc`, score, stock, is_switch, tenant_id, create_time, update_time
)
SELECT 91001, 'Trà sữa đổi điểm mẫu', '', '', 'Phần thưởng mẫu chưa mở đổi điểm.',
       100, 0, 0, 1, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
FROM yshop_store_shop s
WHERE @vn_business_fixture
  AND s.id = 91001 AND s.deleted = b'0'
  AND NOT EXISTS (SELECT 1 FROM yshop_score_product WHERE id = 91001);

INSERT INTO yshop_service (id, name, image, type, content, weigh, status, create_time, update_time)
SELECT v.id, v.name, '', 'content', v.content, v.weigh, 1, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
FROM (
    SELECT 91001 AS id, 'Hướng dẫn đặt món' AS name, 10 AS weigh,
           '<p>Quét mã QR tại bàn, chọn món và gửi đơn. Giữ mã đơn để xem trạng thái hoặc thanh toán tại quầy.</p>' AS content
    UNION ALL
    SELECT 91002, 'Về quán mẫu', 20,
           '<p>Quán mẫu Sài Gòn dùng để thử đặt món, thanh toán và vận hành tại quầy.</p>'
) v
WHERE @vn_business_fixture
  AND NOT EXISTS (SELECT 1 FROM yshop_service s WHERE s.id = v.id);

COMMIT;
