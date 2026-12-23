-- Dữ liệu tham chiếu của quán mẫu. Chọn schema fixture trước khi chạy.
SET NAMES utf8mb4 COLLATE utf8mb4_unicode_ci;
START TRANSACTION;
SET @demo_shop = (SELECT id FROM yshop_store_shop WHERE id = 91001
  AND BINARY name IN ('Quán mẫu Sài Gòn', 'Tiệm Trà Nhà Gạo') AND admin_id = '91001,91002' AND deleted = 0);

UPDATE yshop_store_shop
SET address = '12 đường Nguyễn Huệ (địa chỉ minh họa)', address_map = 'TP. Hồ Chí Minh',
    notice = 'Mời bạn chọn bàn, quét mã QR và gọi món. Quầy nhận thanh toán khi nhận nước.'
WHERE id = @demo_shop AND BINARY address = 'Địa chỉ thử nghiệm'
  AND BINARY address_map = 'TP. Hồ Chí Minh' AND BINARY notice = 'Chi nhánh dùng để kiểm thử nội bộ';

UPDATE yshop_store_product_rule SET deleted = 1 WHERE @demo_shop IS NOT NULL AND deleted = 0
  AND (id, rule_name, SHA2(CAST(rule_value AS CHAR), 256)) IN (
    (25, '饮料', '3905eb34e6b413d0f3353dd91ac402af11a8c9964ea3a919902eb2ed2b0af651'),
    (26, '主食', '3968dd5f2bb45f75d38072f51c3528e092fa5f08c5c6c3434cd193c12ea833eb'));

INSERT INTO yshop_store_product_rule (id, rule_name, rule_value, tenant_id, create_time)
SELECT 91101, 'Tùy chọn trà sữa', JSON_ARRAY(
  JSON_OBJECT('value', 'Size', 'detail', JSON_ARRAY('M','L')),
  JSON_OBJECT('value', 'Đường', 'detail', JSON_ARRAY('0%','50%')),
  JSON_OBJECT('value', 'Đá', 'detail', JSON_ARRAY('Ít đá','Không đá')),
  JSON_OBJECT('value', 'Topping', 'detail', JSON_ARRAY('Không topping','Trân châu'))), 1, NOW()
WHERE @demo_shop IS NOT NULL AND NOT EXISTS (SELECT 1 FROM yshop_store_product_rule WHERE id = 91101);

UPDATE yshop_store_product_brand SET deleted = 1 WHERE @demo_shop IS NOT NULL AND deleted = 0
  AND id = 2 AND name = '2' AND create_time = '2023-05-29 13:54:40' AND tenant_id = 0;

UPDATE yshop_express SET deleted = 1 WHERE @demo_shop IS NOT NULL AND deleted = 0
  AND (id, code, name) IN ((433,'ZTO','中通快递'),(434,'STO','申通快递'),(435,'HTKY','百世快递'),
    (436,'YTO','圆通速递'),(437,'EMS','EMS'),(438,'SF','顺丰速运'));

UPDATE yshop_shipping_templates SET deleted = 1 WHERE @demo_shop IS NOT NULL AND deleted = 0
  AND (id, name, create_time) IN ((38,'指定区域邮费','2023-06-06 11:04:36'),(39,'指定包邮区域','2023-06-06 14:42:12'));

UPDATE yshop_material_group SET name = 'Ảnh sản phẩm' WHERE @demo_shop IS NOT NULL AND deleted = 0
  AND id = 1 AND name = '商品' AND create_time = '2023-05-16 12:02:13';

-- Ẩn các ảnh minh họa gốc. Giữ nguyên kho tệp để các liên kết nội bộ cũ vẫn tải được.
UPDATE yshop_material SET deleted = 1 WHERE @demo_shop IS NOT NULL AND deleted = 0
  AND group_id IS NULL AND tenant_id = 0
  AND (id, name) IN ((38,'帮助.png'),(39,'客服.png'),(40,'退出登录.png'),(41,'账户.png'),
    (42,'积分商城.png'),(43,'关于我们.png'),(44,'签到.png'),(45,'货币兑换.png'),(46,'导航地址.png'),
    (47,'我的订单 (1).png'),(49,'u=1824446573,3306830779&fm=193&f=GIF.jpg'),(50,'帮助.png'),
    (51,'客服.png'),(52,'1.jpg'),(53,'2.jpg'),(54,'3.jpg'),(55,'4.jpg'),(56,'积分订单.png'),
    (57,'积分订单.png'),(58,'积分订单.png'),(59,'047e948386269bc61a999d28a089809ecf1c2f9ef2e8261936565d98dd689a3b.jpeg'))
  AND (TRIM(url) LIKE 'https://apidc.yixiang.co/admin-api/infra/file/4/get/%'
    OR TRIM(url) LIKE 'http://localhost:48081/admin-api/infra/file/4/get/%');
COMMIT;
