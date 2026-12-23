-- Chọn schema thử nghiệm trước khi chạy, sau vn-local-fixture.sql.
-- Ẩn món mẫu cũ và xóa mềm khi không còn dòng đơn tham chiếu. Giữ mã sản phẩm và SKU.
-- Chạy bằng mysql chế độ dừng khi gặp lỗi (không dùng --force).
SET NAMES utf8mb4 COLLATE utf8mb4_unicode_ci;

CREATE TEMPORARY TABLE vn_catalog_drinks (
  id BIGINT PRIMARY KEY,
  category_id BIGINT NOT NULL,
  name VARCHAR(100) NOT NULL,
  info VARCHAR(255) NOT NULL,
  price INT NOT NULL,
  cost INT NOT NULL,
  sort INT NOT NULL
) CHARACTER SET utf8mb4;

INSERT INTO vn_catalog_drinks VALUES
  (91101, 91101, 'Trà đào cam sả', 'Trà đen, đào, cam và sả', 39000, 17000, 60),
  (91102, 91101, 'Trà vải', 'Trà nhài và vải', 37000, 16000, 50),
  (91103, 91102, 'Cà phê sữa đá', 'Cà phê phin với sữa đặc', 32000, 14000, 40),
  (91104, 91102, 'Bạc xỉu', 'Sữa tươi, sữa đặc và cà phê phin', 35000, 15000, 30),
  (91105, 91103, 'Matcha latte', 'Matcha với sữa tươi', 45000, 21000, 20),
  (91106, 91103, 'Ca cao sữa', 'Ca cao với sữa tươi', 42000, 19000, 10);

CREATE TEMPORARY TABLE vn_catalog_categories (
  id BIGINT PRIMARY KEY,
  name VARCHAR(100) NOT NULL,
  sort INT NOT NULL
) CHARACTER SET utf8mb4;

INSERT INTO vn_catalog_categories VALUES
  (91101, 'Trà trái cây', 30),
  (91102, 'Cà phê', 20),
  (91103, 'Matcha và ca cao', 10);

CREATE TEMPORARY TABLE vn_catalog_inserted (id BIGINT PRIMARY KEY);
CREATE TEMPORARY TABLE vn_catalog_restock (id BIGINT PRIMARY KEY, per_sku INT NOT NULL);
CREATE TEMPORARY TABLE vn_catalog_sizes (size CHAR(1) PRIMARY KEY, extra INT NOT NULL);
INSERT INTO vn_catalog_sizes VALUES ('M', 0), ('L', 5000);

CREATE TEMPORARY TABLE vn_legacy_catalog (
  id BIGINT PRIMARY KEY,
  name VARCHAR(100) NOT NULL,
  category_id VARCHAR(16) NOT NULL,
  price DECIMAL(10,2) NOT NULL,
  text_digest CHAR(16) NOT NULL
) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

INSERT INTO vn_legacy_catalog VALUES
  (15, '饮料', '1', 0.01, 'c8cd00d8966040dc'),
  (16, '土豆炒肉', '4', 0.01, '8729373f4ff27ec2'),
  (17, '小蛋糕', '11', 0.01, 'beacc29fa30642be'),
  (18, '1', '11', 2, '3359b5968b5f2335'),
  (19, '1111', '11', 2, '3359b5968b5f2335'),
  (20, '2222', '11', 2, '3359b5968b5f2335'),
  (21, '4444', '4', 2, '3359b5968b5f2335'),
  (22, '5555', '1', 2, '3359b5968b5f2335'),
  (23, '6666', '1', 2, '3359b5968b5f2335'),
  (24, '7777', '4', 2, 'cbe5cfdf7c2118a9'),
  (25, '8888', '4', 1, '3359b5968b5f2335');

START TRANSACTION;

-- Mọi thao tác phụ thuộc vào chi nhánh fixture, không suy ra từ tên cửa hàng tùy ý.
SET @vn_catalog_shop = NULL;
SELECT id INTO @vn_catalog_shop
FROM yshop_store_shop
WHERE id = 91001 AND BINARY name IN ('Quán mẫu Sài Gòn', 'Tiệm Trà Nhà Gạo') AND admin_id = '91001,91002' AND deleted = b'0'
FOR UPDATE;

-- Biểu tượng ly trung tính thu nhỏ từ static/images/tabBar/drink.png, dùng chung khi chưa có ảnh món.
SET @vn_catalog_photo_path = 'fixture-vn-catalog-placeholder.png';
SET @vn_catalog_photo = UNHEX('89504e470d0a1a0a0000000d49484452000000380000003804030000005aa8262d00000018504c5445dee5e7000000e0e3ebdce4e6dce4e6bfbfbfaaffffffff0095136b6c0000000874524e53fb00166ba10803018965b1ea0000011c4944415478dacdd4b14ec3301006e0ffce59906875f6c016114b5d8157403c018fdc810d09912c4ca8d007287980546570a3388ecf12b0e0c549bef81cdf9d4216d370f5d3ed2ebaa708e900c0f7d3038e5e5c03c01e59a40f00384a16cf1b5c65f1264ccf597c453a223c6f463f4794c296d06dc33cf825baf7f1aaf3294e86e1c5cf91ea78af4e6655b99e67c0aca3959c64e7d84c58d5e921ba4700301700e42dc513f7e3cad5f2fced189696f50835e7b13dd2f119909a6c5e25e0368743c055be242dc04a54807ac03aad9adeb25e6e01e352c3160cd190c0a4a3c0e9fde5997414b63a5a3485b62d37b5e84665c47f1bf73a55067d210946b73bb24e4bc36947f6ef7f93dce7428ffb858dbef0a19484dfa70fa63ae827f906a7ea28574b2ae1360000000049454e44ae426082');
SET @vn_catalog_file_url = CONCAT('/admin-api/infra/file/4/get/', @vn_catalog_photo_path);
INSERT INTO infra_file_content (config_id, path, content)
SELECT 4, @vn_catalog_photo_path, @vn_catalog_photo
WHERE @vn_catalog_shop IS NOT NULL
  AND EXISTS (SELECT 1 FROM infra_file_config WHERE id = 4 AND storage = 1 AND deleted = b'0')
  AND NOT EXISTS (SELECT 1 FROM infra_file_content WHERE config_id = 4 AND path = @vn_catalog_photo_path);

INSERT INTO infra_file (config_id, name, path, url, type, size)
SELECT 4, @vn_catalog_photo_path, @vn_catalog_photo_path, @vn_catalog_file_url,
       'image/png', OCTET_LENGTH(@vn_catalog_photo)
WHERE @vn_catalog_shop IS NOT NULL
  AND EXISTS (SELECT 1 FROM infra_file_content
              WHERE config_id = 4 AND path = @vn_catalog_photo_path AND deleted = b'0'
                AND content = @vn_catalog_photo)
  AND NOT EXISTS (SELECT 1 FROM infra_file WHERE config_id = 4 AND path = @vn_catalog_photo_path);

SET @vn_catalog_image = IF(
  EXISTS (SELECT 1 FROM infra_file f JOIN infra_file_content c ON c.config_id = f.config_id AND c.path = f.path
          WHERE f.config_id = 4 AND f.path = @vn_catalog_photo_path AND f.deleted = b'0' AND c.deleted = b'0'
            AND c.content = @vn_catalog_photo), @vn_catalog_file_url, '');

INSERT INTO yshop_store_product_category (id, shop_id, shop_name, name, pic_url, sort, status, tenant_id)
SELECT c.id, @vn_catalog_shop, s.name, c.name, '', c.sort, 0, 1
FROM vn_catalog_categories c
JOIN yshop_store_shop s ON s.id = @vn_catalog_shop
LEFT JOIN yshop_store_product_category current_cat ON current_cat.id = c.id
WHERE current_cat.id IS NULL;

-- Chỉ thêm sản phẩm mới. Chạy lại không khôi phục giá, nội dung hoặc tồn kho đã sửa.
INSERT INTO vn_catalog_inserted (id)
SELECT d.id
FROM vn_catalog_drinks d
JOIN vn_catalog_categories c ON c.id = d.category_id
JOIN yshop_store_product_category actual_cat ON actual_cat.id = c.id AND actual_cat.shop_id = @vn_catalog_shop
  AND actual_cat.tenant_id = 1 AND actual_cat.deleted = b'0' AND BINARY actual_cat.name = c.name
LEFT JOIN yshop_store_product current_product ON current_product.id = d.id
WHERE current_product.id IS NULL;

INSERT INTO yshop_store_product
  (id, shop_id, shop_name, image, slider_image, store_name, store_info, keyword, cate_id,
   price, ot_price, cost, unit_name, sort, stock, spec_type, tenant_id, create_time, update_time)
SELECT d.id, @vn_catalog_shop, s.name, @vn_catalog_image, @vn_catalog_image, d.name, d.info, d.name, d.category_id,
       d.price, d.price, d.cost, 'ly', d.sort, 40, 1, 1, NOW(), NOW()
FROM vn_catalog_drinks d
JOIN vn_catalog_inserted added ON added.id = d.id
JOIN yshop_store_shop s ON s.id = @vn_catalog_shop;

INSERT INTO yshop_store_product_attr (product_id, attr_name, attr_values)
SELECT id, 'Size', 'M,L' FROM vn_catalog_inserted;

INSERT INTO yshop_store_product_attr_value (product_id, sku, stock, price, `unique`, cost, ot_price)
SELECT added.id, sz.size, 20, d.price + sz.extra,
       LEFT(SHA2(CONCAT('vn-catalog-refresh:', added.id, ':', sz.size), 256), 32),
       d.cost, d.price + sz.extra
FROM vn_catalog_inserted added
JOIN vn_catalog_drinks d ON d.id = added.id
CROSS JOIN vn_catalog_sizes sz;

INSERT INTO yshop_store_product_attr_result (product_id, result, change_time)
SELECT added.id, JSON_OBJECT(
  'attr', JSON_ARRAY(JSON_OBJECT('value', 'Size', 'detail', JSON_ARRAY('M', 'L'))),
  'value', JSON_ARRAYAGG(JSON_OBJECT(
    'sku', sz.size, 'price', d.price + sz.extra, 'cost', d.cost, 'ot_price', d.price + sz.extra,
    'stock', 20, 'detail', JSON_OBJECT('Size', sz.size)))), NOW()
FROM vn_catalog_inserted added
JOIN vn_catalog_drinks d ON d.id = added.id
CROSS JOIN vn_catalog_sizes sz
GROUP BY added.id;

-- Chỉ khôi phục tồn hai món fixture ở lần thêm đủ sáu món mới, sau khi ca thử đã dọn lịch sử.
INSERT INTO vn_catalog_restock (id, per_sku)
SELECT p.id, IF(p.id = 91001, 10, 20)
FROM yshop_store_product p
WHERE p.shop_id = @vn_catalog_shop AND p.tenant_id = 1 AND p.spec_type = 1 AND p.deleted = b'0'
  AND (SELECT COUNT(*) FROM vn_catalog_inserted) = 6
  AND NOT EXISTS (SELECT 1 FROM yshop_store_order_cart_info h WHERE h.product_id = p.id)
  AND (
    (p.id = 91001 AND BINARY p.store_name = 'Trà sữa Hồng Trà' AND p.price = 35000
      AND (SELECT COUNT(*) FROM yshop_store_product_attr_value sku WHERE sku.product_id = p.id) = 16
      AND (SELECT COUNT(*) FROM yshop_store_product_attr_value sku WHERE sku.product_id = p.id
        AND sku.`unique` = LEFT(SHA2(CONCAT('vn-local-fixture:91001:', sku.sku), 256), 32)
        AND sku.price = 35000 + 5000 * (FIND_IN_SET('L', sku.sku) > 0)
                              + 5000 * (FIND_IN_SET('Trân châu', sku.sku) > 0)) = 16)
    OR (p.id = 91006 AND BINARY p.store_name = 'Trà sữa hai topping' AND p.price = 55000
      AND (SELECT COUNT(*) FROM yshop_store_product_attr_value sku WHERE sku.product_id = p.id) = 1
      AND EXISTS (SELECT 1 FROM yshop_store_product_attr_value sku WHERE sku.product_id = p.id
        AND BINARY sku.sku = '0%,Ít đá,L,Trân châu + thạch cà phê' AND sku.price = 55000
        AND sku.`unique` = LEFT(SHA2(CONCAT('vnd-06:91006:', sku.sku), 256), 32)))
  );

UPDATE yshop_store_product_attr_value sku JOIN vn_catalog_restock restock ON restock.id = sku.product_id
SET sku.stock = restock.per_sku, sku.sales = 0;
UPDATE yshop_store_product p JOIN vn_catalog_restock restock ON restock.id = p.id
SET p.stock = IF(p.id = 91001, 16, 1) * restock.per_sku, p.sales = 0;

UPDATE yshop_store_product p
SET p.image = @vn_catalog_image, p.slider_image = @vn_catalog_image
WHERE p.shop_id = @vn_catalog_shop AND p.tenant_id = 1 AND p.deleted = b'0'
  AND p.image = '' AND p.slider_image = '' AND @vn_catalog_image <> ''
  AND ((p.id = 91001 AND BINARY p.store_name = 'Trà sữa Hồng Trà')
    OR (p.id = 91006 AND BINARY p.store_name = 'Trà sữa hai topping'));

-- Chỉ ẩn những sản phẩm khớp mã, danh mục, tên, giá, ảnh và nội dung của seed gốc.
UPDATE yshop_store_product p JOIN vn_legacy_catalog legacy ON legacy.id = p.id
SET p.is_show = 0, p.deleted = NOT EXISTS (SELECT 1 FROM yshop_store_order_cart_info h WHERE h.product_id = p.id)
WHERE @vn_catalog_shop IS NOT NULL AND p.shop_id = 2 AND p.tenant_id = 0
  AND p.deleted = b'0' AND BINARY p.store_name = legacy.name
  AND BINARY p.cate_id = legacy.category_id AND p.price = legacy.price
  AND BINARY SUBSTRING_INDEX(p.image, '/admin-api/infra/file/4/get/', -1) = CASE p.id
    WHEN 15 THEN 'ad0cc3947ff9a41caceab6207e13982beed27559b9bfc311128e5992cc702056.jpg'
    WHEN 17 THEN '576916bb4464e69d58c7b13745d84492c051c98c301ceff6f80ffbf11f73d65e.jpg'
    ELSE '00b7dec2e349fcfe5a83c5dbba74a52217e5ba669049ca46f716f044c40a6939.jpg'
  END
  AND LEFT(SHA2(CONCAT_WS('|', p.store_info, p.keyword), 256), 16) = legacy.text_digest;

-- Giữ nhóm còn món đang bán, kể cả món được bổ sung sau lần nhập seed.
UPDATE yshop_store_product_category c
SET c.status = 1, c.deleted = NOT EXISTS (
  SELECT 1 FROM yshop_store_product p
  WHERE p.shop_id = c.shop_id AND p.deleted = b'0' AND FIND_IN_SET(c.id, p.cate_id)
)
WHERE @vn_catalog_shop IS NOT NULL AND c.shop_id = 2
  AND c.deleted = b'0'
  AND ((c.id = 1 AND c.tenant_id = 1 AND BINARY c.name = '饮料')
    OR (c.id = 4 AND c.tenant_id = 1 AND BINARY c.name = '主食')
    OR (c.id = 11 AND c.tenant_id = 0 AND BINARY c.name = '甜点'))
  AND NOT EXISTS (
    SELECT 1 FROM yshop_store_product p
    WHERE p.shop_id = c.shop_id
      AND p.deleted = b'0' AND p.is_show = 1 AND FIND_IN_SET(c.id, p.cate_id)
  );

COMMIT;
DROP TEMPORARY TABLE vn_legacy_catalog, vn_catalog_sizes, vn_catalog_restock, vn_catalog_inserted,
  vn_catalog_categories, vn_catalog_drinks;
