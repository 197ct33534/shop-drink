-- Dữ liệu ENV-05 cho môi trường phát triển riêng. Chỉ nhập sau seed gốc trong schema yshop-drink-vn-fixture.
-- Chi nhánh 91001, món 91001. Mỗi SKU có 10 ly, giá từ 35.000 đến 45.000 VND.
-- Tài khoản local vncashier / vnbarista, cùng mật khẩu mẫu YshopVnLocal2026.
-- Để thử H5, chạy qr-01-store-table.sql rồi tạo bàn VN-01 và VN-02 trong Admin.
-- Mở liên kết QR do Admin cấp cho chi nhánh 91001.
-- Topping là một lựa chọn SKU. Quyền thanh toán và giao đồ hiện dùng chung quyền xóa đơn.
-- Hai vai trò mẫu chỉ xem đơn để tránh cấp quyền xóa, sẽ tách thao tác khi làm POS-01.
-- Nhập một lần trên schema thử nghiệm mới, không chạy mysql với --force.

USE `yshop-drink-vn-fixture`;
SET NAMES utf8mb4;

-- Dùng ảnh đại diện mặc định đi kèm Admin thay cho URL của tài khoản mẫu.
UPDATE system_users
SET avatar = NULL
WHERE id = 1 AND tenant_id = 1 AND username = 'admin'
  AND BINARY avatar = 'https://app2.yixiang.co/avatar/20200705181403641316.png';

CREATE TEMPORARY TABLE fixture_variants (
  sku VARCHAR(128) NOT NULL PRIMARY KEY,
  size VARCHAR(32) NOT NULL,
  sugar VARCHAR(32) NOT NULL,
  ice VARCHAR(32) NOT NULL,
  topping VARCHAR(32) NOT NULL,
  price INT NOT NULL,
  stock INT NOT NULL
) CHARACTER SET utf8mb4;

INSERT INTO fixture_variants (sku, size, sugar, ice, topping, price, stock)
SELECT
  -- Khớp thứ tự Collator tiếng Trung mà yshop dùng khi lập khóa SKU.
  CONCAT_WS(',', sugar.option_name,
    IF(ice.option_name = 'Ít đá', ice.option_name, NULL),
    IF(topping.extra_price = 0, topping.option_name, NULL),
    IF(ice.option_name = 'Không đá', ice.option_name, NULL), size.option_name,
    IF(topping.extra_price > 0, topping.option_name, NULL)),
  size.option_name, sugar.option_name, ice.option_name, topping.option_name,
  35000 + size.extra_price + topping.extra_price, 10
FROM (SELECT 'M' AS option_name, 0 AS extra_price UNION ALL SELECT 'L', 5000) AS size
CROSS JOIN (SELECT '0%' AS option_name UNION ALL SELECT '50%') AS sugar
CROSS JOIN (SELECT 'Ít đá' AS option_name UNION ALL SELECT 'Không đá') AS ice
CROSS JOIN (SELECT 'Không topping' AS option_name, 0 AS extra_price UNION ALL SELECT 'Trân châu', 5000) AS topping;

START TRANSACTION;

INSERT INTO system_role (id, name, code, sort, data_scope, status, type, tenant_id)
VALUES
  (91001, 'Thu ngân thử nghiệm', 'vn_fixture_cashier', 91001, 1, 0, 2, 1),
  (91002, 'Pha chế thử nghiệm', 'vn_fixture_barista', 91002, 1, 0, 2, 1);

INSERT INTO system_users (id, username, password, nickname, tenant_id)
VALUES
  (91001, 'vncashier', '$2a$10$BZEoY1bs6O4h053n.vDRbuxro92WtIlsh05NJdVx0k/CUe.5HQG62', 'Thu ngân quán mẫu', 1),
  (91002, 'vnbarista', '$2a$10$BZEoY1bs6O4h053n.vDRbuxro92WtIlsh05NJdVx0k/CUe.5HQG62', 'Pha chế quán mẫu', 1);

INSERT INTO system_user_role (user_id, role_id, tenant_id)
VALUES (91001, 91001, 1), (91002, 91002, 1);

-- 2000: gốc menu cửa hàng; 2175: trung tâm đơn; 2207: quản lý đơn;
-- 2208: quyền truy vấn đơn; 2307: quầy pha chế.
INSERT INTO system_role_menu (role_id, menu_id, tenant_id)
VALUES
  (91001, 2000, 1), (91001, 2175, 1), (91001, 2207, 1), (91001, 2208, 1),
  (91002, 2000, 1), (91002, 2175, 1), (91002, 2307, 1), (91002, 2208, 1);

INSERT INTO yshop_store_shop
  (id, name, mobile, images, address, address_map, start_time, end_time, lng, lat, notice, status, admin_id)
VALUES
  (91001, 'Quán mẫu Sài Gòn', '0000000000', '', 'Địa chỉ thử nghiệm', 'TP. Hồ Chí Minh',
   '2000-01-01 00:00:00', '2000-01-01 23:59:59', '106.700980', '10.776890',
   'Chi nhánh dùng để kiểm thử nội bộ', 1, '91001,91002');

INSERT INTO yshop_store_product_category (id, shop_id, shop_name, name, pic_url, status, tenant_id)
VALUES (91001, 91001, 'Quán mẫu Sài Gòn', 'Trà sữa', '', 0, 1);

INSERT INTO yshop_store_product
  (id, shop_id, shop_name, image, slider_image, store_name, store_info, keyword, cate_id,
   price, ot_price, unit_name, stock, spec_type, tenant_id, create_time, update_time)
SELECT
  91001, 91001, 'Quán mẫu Sài Gòn', '', '', 'Trà sữa Hồng Trà',
  'Chọn size, mức đường, mức đá và topping', 'trà sữa,trân châu', '91001',
  MIN(price), MIN(price), 'ly', SUM(stock), 1, 1, NOW(), NOW()
FROM fixture_variants;

INSERT INTO yshop_store_product_attr (product_id, attr_name, attr_values)
VALUES (91001, 'Size', 'M,L'), (91001, 'Đường', '0%,50%'),
       (91001, 'Đá', 'Ít đá,Không đá'), (91001, 'Topping', 'Không topping,Trân châu');

INSERT INTO yshop_store_product_attr_value (product_id, sku, stock, price, `unique`, cost, ot_price)
SELECT 91001, sku, stock, price, LEFT(SHA2(CONCAT('vn-local-fixture:91001:', sku), 256), 32), 18000, price
FROM fixture_variants;

INSERT INTO yshop_store_product_attr_result (product_id, result, change_time)
SELECT 91001, JSON_OBJECT(
  'attr', JSON_ARRAY(
    JSON_OBJECT('value', 'Size', 'detail', JSON_ARRAY('M', 'L')),
    JSON_OBJECT('value', 'Đường', 'detail', JSON_ARRAY('0%', '50%')),
    JSON_OBJECT('value', 'Đá', 'detail', JSON_ARRAY('Ít đá', 'Không đá')),
    JSON_OBJECT('value', 'Topping', 'detail', JSON_ARRAY('Không topping', 'Trân châu'))),
  'value', JSON_ARRAYAGG(JSON_OBJECT(
    'sku', sku, 'price', price, 'cost', 18000, 'ot_price', price, 'stock', stock,
    'detail', JSON_OBJECT('Size', size, 'Đường', sugar, 'Đá', ice, 'Topping', topping)))), NOW()
FROM fixture_variants;

COMMIT;
DROP TEMPORARY TABLE fixture_variants;
