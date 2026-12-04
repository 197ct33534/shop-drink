-- Dữ liệu VND-06 cho schema thử nghiệm riêng. Nhập sau vn-local-fixture.sql.
-- Món 91006 dùng một giá trị SKU đại diện cho tổ hợp hai topping, độc lập với 16 SKU của món 91001.
USE `yshop-drink-vn-fixture`;
SET NAMES utf8mb4;

SET @topping = 'Trân châu + thạch cà phê';
SET @sku = CONCAT('0%,Ít đá,L,', @topping);

START TRANSACTION;

INSERT INTO yshop_store_product
  (id, shop_id, shop_name, image, slider_image, store_name, store_info, keyword, cate_id,
   price, ot_price, unit_name, stock, spec_type, tenant_id, create_time, update_time)
VALUES
  (91006, 91001, 'Quán mẫu Sài Gòn', '', '', 'Trà sữa hai topping',
   'Tổ hợp trân châu và thạch cà phê', 'trà sữa,trân châu,thạch cà phê', '91001',
   55000, 55000, 'ly', 20, 1, 1, NOW(), NOW());

INSERT INTO yshop_store_product_attr (product_id, attr_name, attr_values)
VALUES (91006, 'Size', 'L'), (91006, 'Đường', '0%'),
       (91006, 'Đá', 'Ít đá'), (91006, 'Topping', @topping);

INSERT INTO yshop_store_product_attr_value (product_id, sku, stock, price, `unique`, cost, ot_price)
VALUES (91006, @sku, 20, 55000, LEFT(SHA2(CONCAT('vnd-06:91006:', @sku), 256), 32), 18000, 55000);

INSERT INTO yshop_store_product_attr_result (product_id, result, change_time)
VALUES (91006, JSON_OBJECT(
  'attr', JSON_ARRAY(
    JSON_OBJECT('value', 'Size', 'detail', JSON_ARRAY('L')),
    JSON_OBJECT('value', 'Đường', 'detail', JSON_ARRAY('0%')),
    JSON_OBJECT('value', 'Đá', 'detail', JSON_ARRAY('Ít đá')),
    JSON_OBJECT('value', 'Topping', 'detail', JSON_ARRAY(@topping))),
  'value', JSON_ARRAY(JSON_OBJECT(
    'sku', @sku, 'price', 55000, 'cost', 18000, 'ot_price', 55000, 'stock', 20,
    'detail', JSON_OBJECT('Size', 'L', 'Đường', '0%', 'Đá', 'Ít đá', 'Topping', @topping)))), NOW());

COMMIT;
