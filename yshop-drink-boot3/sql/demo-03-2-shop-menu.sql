-- Quán, thực đơn, tùy chọn và nội dung hiển thị của Tiệm Trà Nhà Gạo (hư cấu). Chạy sau demo-03-1-images.sql.
SET NAMES utf8mb4 COLLATE utf8mb4_unicode_ci;
START TRANSACTION;

SET @gao = NULL;
SELECT id INTO @gao FROM yshop_store_shop
WHERE id = 91001 AND admin_id = '91001,91002' AND deleted = b'0' FOR UPDATE;
SET @brand = 'Tiệm Trà Nhà Gạo';
SET @base = '/admin-api/infra/file/4/get/';

DROP TEMPORARY TABLE IF EXISTS gao_menu, gao_sku, gao_result;
CREATE TEMPORARY TABLE gao_menu (
  id INT PRIMARY KEY, cat INT, title VARCHAR(100), info VARCHAR(255), price INT,
  sold INT, photo VARCHAR(128), attrs JSON
) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

INSERT INTO gao_menu (id, cat, title, info, price, sold) VALUES
(91001,91001,'Trà sữa Hồng Trà','Hồng trà đậm vị, thêm sữa cho hậu vị béo nhẹ.',35000,864),
(91006,91001,'Trà sữa trân châu thạch cà phê','Hồng trà sữa có sẵn trân châu dẻo và thạch cà phê giòn nhẹ.',55000,563),
(91101,91101,'Trà đào cam sả','Cam tươi và sả thơm dịu, uống cùng vài lát đào giòn.',39000,782),
(91102,91101,'Trà vải','Trà nhài thanh nhẹ, thêm quả vải mọng nước.',37000,346),
(91103,91102,'Cà phê sữa đá','Cà phê phin đậm đà khuấy cùng sữa đặc và đá.',32000,817),
(91104,91102,'Bạc xỉu','Nhiều sữa, thêm chút cà phê phin cho thơm.',35000,489),
(91105,91103,'Matcha latte','Matcha hơi chát, quyện với vị ngọt nhẹ của sữa tươi.',45000,628),
(91106,91103,'Ca cao sữa','Ca cao thơm đắng pha cùng sữa tươi mát lạnh.',42000,231),
(91107,91001,'Trà sữa ô long','Ô long thơm hương rang, pha vừa sữa để còn rõ vị trà.',38000,517),
(91108,91001,'Trà sữa khoai môn','Khoai môn bùi béo hòa trong trà sữa, vị ngọt dịu.',40000,213),
(91109,91001,'Sữa tươi trân châu đường đen','Sữa tươi mát lạnh ăn cùng trân châu rim đường đen.',45000,429),
(91110,91101,'Trà dâu tằm','Dâu tằm ngâm chua ngọt pha cùng trà đen.',42000,284),
(91111,91101,'Trà ổi hồng','Trà nhài thơm mùi ổi chín, vị chua nhẹ.',39000,173),
(91112,91102,'Cà phê đen đá','Cà phê phin rót lên đá, đắng đậm và thơm lâu.',28000,354),
(91113,91102,'Cà phê muối','Lớp kem mằn mặn làm dịu vị đắng của cà phê phin.',38000,396),
(91114,91104,'Matcha đá xay','Matcha xay mịn cùng sữa và đá, thơm rõ vị trà.',52000,186),
(91115,91104,'Bánh quy kem đá xay','Bánh quy kem xay cùng sữa đá, rắc thêm vụn bánh giòn.',55000,132),
(91116,91104,'Sô-cô-la đá xay','Sô-cô-la đậm vị xay cùng đá và sữa đến khi sánh mịn.',52000,97);

UPDATE gao_menu m SET photo = CONCAT(@base,'demo-03-',id,'.jpg')
WHERE EXISTS (SELECT 1 FROM infra_file_content f WHERE f.config_id = 4
              AND f.path = CONCAT('demo-03-',m.id,'.jpg') AND f.deleted = 0);

UPDATE yshop_store_shop
SET name = @brand, mobile = '0951086012', address = '86/12 Nguyễn Văn Đậu, Phường 5, Quận Bình Thạnh',
    address_map = 'TP. Hồ Chí Minh', start_time = '2000-01-01 07:00:00', end_time = '2000-01-01 22:30:00',
    notice = 'Nhà Gạo chào bạn! Chọn món rồi gửi đơn, quầy pha ngay cho bạn.',
    image = IF(EXISTS (SELECT 1 FROM infra_file_content WHERE config_id=4 AND path='demo-03-logo.jpg' AND deleted=0),
               CONCAT(@base,'demo-03-logo.jpg'), image),
    images = IF(EXISTS (SELECT 1 FROM infra_file_content WHERE config_id=4 AND path='demo-03-shop.jpg' AND deleted=0),
                CONCAT(@base,'demo-03-shop.jpg'), images)
WHERE id = @gao;

INSERT INTO yshop_store_product_category (id,shop_id,shop_name,name,pic_url,sort,status,tenant_id)
SELECT 91104,@gao,@brand,'Đá xay','',5,0,1
WHERE @gao IS NOT NULL AND NOT EXISTS (SELECT 1 FROM yshop_store_product_category WHERE id=91104);

-- Nhóm tăng dần, món giảm dần theo sort.
UPDATE yshop_store_product_category
SET shop_name = @brand, sort = CASE id WHEN 91001 THEN 1 WHEN 91101 THEN 2 WHEN 91102 THEN 3
  WHEN 91103 THEN 4 WHEN 91104 THEN 5 ELSE sort END
WHERE shop_id = @gao;

INSERT INTO yshop_store_product
(id,shop_id,shop_name,image,slider_image,store_name,store_info,keyword,cate_id,
 price,ot_price,cost,unit_name,sort,ficti,stock,spec_type,tenant_id,create_time,update_time)
SELECT m.id,@gao,@brand,COALESCE(photo,''),COALESCE(photo,''),title,info,title,cat,
 m.price,m.price,m.price*0.4,'ly',sold,sold,120,1,1,NOW(),NOW()
FROM gao_menu m JOIN yshop_store_product_category c ON c.id=m.cat AND c.shop_id=@gao
WHERE m.id>=91107 AND NOT EXISTS (SELECT 1 FROM yshop_store_product WHERE id=m.id);

UPDATE yshop_store_product SET shop_name=@brand WHERE shop_id=@gao;
UPDATE yshop_store_product p JOIN gao_menu m ON p.id=m.id
SET p.store_name=m.title, p.store_info=m.info, p.keyword=m.title, p.sort=m.sold, p.ficti=m.sold,
    p.image=COALESCE(m.photo,p.image), p.slider_image=COALESCE(m.photo,p.slider_image),
    p.price=IF(p.id=91006,50000,p.price), p.ot_price=IF(p.id=91006,50000,p.ot_price)
WHERE p.shop_id=@gao;

SET @pair='Trân châu + thạch cà phê';
UPDATE gao_menu SET attrs=JSON_ARRAY(JSON_OBJECT('value','Size','detail',JSON_ARRAY('M','L')));
UPDATE gao_menu SET attrs=JSON_ARRAY_APPEND(attrs,
 '$',JSON_OBJECT('value','Đường','detail',JSON_ARRAY('100%','70%','50%','30%','0%')),
 '$',JSON_OBJECT('value','Đá','detail',JSON_ARRAY('Đá bình thường','Ít đá','Không đá')),
 '$',JSON_OBJECT('value','Topping','detail',JSON_EXTRACT(IF(id=91001,
      JSON_ARRAY('Không topping','Trân châu','Thạch cà phê'),JSON_ARRAY(@pair)),'$')))
WHERE id IN (91001,91006);

UPDATE yshop_store_product_rule r JOIN gao_menu m ON m.id=91001
SET r.rule_value=m.attrs WHERE r.id=91101 AND @gao IS NOT NULL;

UPDATE yshop_store_product_attr a JOIN yshop_store_product p ON p.id=a.product_id
SET a.attr_values=CASE a.attr_name WHEN 'Size' THEN 'M,L' WHEN 'Đường' THEN '100%,70%,50%,30%,0%'
 WHEN 'Đá' THEN 'Đá bình thường,Ít đá,Không đá'
 WHEN 'Topping' THEN IF(p.id=91001,'Không topping,Trân châu,Thạch cà phê',@pair)
 ELSE a.attr_values END
WHERE p.shop_id=@gao AND p.id IN (91001,91006);

INSERT INTO yshop_store_product_attr (product_id,attr_name,attr_values)
SELECT m.id,'Size','M,L' FROM gao_menu m JOIN yshop_store_product p ON p.id=m.id AND p.shop_id=@gao
WHERE m.id>=91107 AND NOT EXISTS (SELECT 1 FROM yshop_store_product_attr WHERE product_id=m.id AND attr_name='Size');

CREATE TEMPORARY TABLE gao_sku (
 id INT, sku VARCHAR(128), price INT, detail JSON, PRIMARY KEY(id,sku)
) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

-- StrUtils dùng Collator tiếng Trung trên JDK 17: Í trước K, Đ sau T.
-- Giữ thứ tự này để đối chiếu đúng chuỗi khi báo giá tại bàn.
INSERT INTO gao_sku
SELECT m.id, CONCAT_WS(',',sugar,IF(ice='Ít đá',ice,NULL),
 IF(top_name='Không topping',top_name,NULL),IF(ice='Không đá',ice,NULL),sz,
 IF(top_name<>'Không topping',top_name,NULL),IF(ice='Đá bình thường',ice,NULL)),
 IF(m.id=91006,50000,35000)+5000*(sz='L')+5000*(m.id=91001 AND top_name<>'Không topping'),
 JSON_OBJECT('Size',sz,'Đường',sugar,'Đá',ice,'Topping',top_name)
FROM gao_menu m
CROSS JOIN JSON_TABLE(m.attrs,'$[0].detail[*]' COLUMNS(sz CHAR(1) PATH '$')) z
CROSS JOIN JSON_TABLE(m.attrs,'$[1].detail[*]' COLUMNS(sugar VARCHAR(8) PATH '$')) s
CROSS JOIN JSON_TABLE(m.attrs,'$[2].detail[*]' COLUMNS(ice VARCHAR(32) PATH '$')) i
CROSS JOIN JSON_TABLE(m.attrs,'$[3].detail[*]' COLUMNS(top_name VARCHAR(64) PATH '$')) t
WHERE m.id IN (91001,91006);

INSERT INTO gao_sku
SELECT m.id,sz,m.price+IF(sz='M',0,IF(m.id>=91107,7000,5000)),JSON_OBJECT('Size',sz)
FROM gao_menu m CROSS JOIN JSON_TABLE(m.attrs,'$[0].detail[*]' COLUMNS(sz CHAR(1) PATH '$')) z
WHERE m.id>=91101;

INSERT INTO yshop_store_product_attr_value (product_id,sku,stock,price,`unique`,cost,ot_price)
SELECT s.id,s.sku,60,s.price,LEFT(SHA2(CONCAT('demo-03:',s.id,':',s.sku),256),32),s.price*0.4,s.price
FROM gao_sku s JOIN yshop_store_product p ON p.id=s.id AND p.shop_id=@gao
WHERE (s.id<91101 OR s.id>=91107) AND NOT EXISTS
 (SELECT 1 FROM yshop_store_product_attr_value v WHERE v.product_id=s.id AND BINARY v.sku=BINARY s.sku);

UPDATE yshop_store_product_attr_value v JOIN yshop_store_product p ON p.id=v.product_id
JOIN gao_menu m ON m.id=p.id SET v.stock=GREATEST(v.stock,60) WHERE p.shop_id=@gao;

UPDATE yshop_store_product p JOIN gao_menu m ON m.id=p.id
SET p.stock=(SELECT SUM(v.stock) FROM yshop_store_product_attr_value v WHERE v.product_id=p.id)
WHERE p.shop_id=@gao;

-- Đọc lại giá, vốn và tồn thực tế, kể cả các SKU cũ.
CREATE TEMPORARY TABLE gao_result AS
SELECT m.id,JSON_OBJECT('attr',m.attrs,'value',vlist.items) AS payload
FROM gao_menu m JOIN (
SELECT v.product_id,JSON_ARRAYAGG(JSON_OBJECT(
 'sku',v.sku,'price',v.price,'cost',v.cost,'ot_price',v.ot_price,'stock',v.stock,'detail',s.detail)) AS items
FROM yshop_store_product_attr_value v JOIN yshop_store_product p ON p.id=v.product_id AND p.shop_id=@gao
JOIN gao_sku s ON s.id=p.id AND BINARY s.sku=BINARY v.sku GROUP BY v.product_id
) vlist ON vlist.product_id=m.id;

UPDATE yshop_store_product_attr_result r JOIN gao_result g ON g.id=r.product_id
SET r.result=g.payload,r.change_time=NOW() WHERE BINARY r.result<>BINARY g.payload;
INSERT INTO yshop_store_product_attr_result (product_id,result,change_time)
SELECT id,payload,NOW() FROM gao_result g WHERE NOT EXISTS
 (SELECT 1 FROM yshop_store_product_attr_result WHERE product_id=g.id);

-- Đơn đã có hiển thị tên quán mới, các số liệu giữ nguyên.
UPDATE yshop_store_order SET shop_name=@brand,update_time=update_time
WHERE shop_id=@gao AND BINARY shop_name='Quán mẫu Sài Gòn';

UPDATE yshop_coupon SET shop_name=@brand WHERE shop_id=CAST(@gao AS CHAR);
UPDATE yshop_coupon c JOIN gao_menu m ON m.id=91001
SET c.title='Giảm 5.000 ₫ cho đơn từ 50.000 ₫',
 c.instructions='Dùng một phiếu cho mỗi đơn từ 50.000 ₫ tại Tiệm Trà Nhà Gạo.',
 c.image=COALESCE(m.photo,c.image)
WHERE c.id=91001 AND c.shop_id=CAST(@gao AS CHAR);

-- Chưa mở đổi điểm.
INSERT INTO yshop_score_product
(id,title,image,images,`desc`,score,stock,is_switch,tenant_id,create_time,update_time)
SELECT g.id,m.title,COALESCE(m.photo,''),COALESCE(m.photo,''),g.note,g.points,0,0,1,NOW(),NOW()
FROM (SELECT 91002 AS id,91103 AS drink,90 AS points,'Một ly cà phê sữa đá cỡ M.' AS note
      UNION ALL SELECT 91003,91101,110,'Một ly trà đào cam sả cỡ M.') g
JOIN gao_menu m ON m.id=g.drink
WHERE @gao IS NOT NULL AND NOT EXISTS (SELECT 1 FROM yshop_score_product WHERE id=g.id);

UPDATE yshop_score_product g JOIN gao_menu m ON m.id=CASE g.id
 WHEN 91001 THEN 91001 WHEN 91002 THEN 91103 WHEN 91003 THEN 91101 END
SET g.title=m.title, g.image=COALESCE(m.photo,g.image), g.images=COALESCE(m.photo,g.images),
 g.`desc`=IF(g.id=91001,'Một ly trà sữa hồng trà cỡ M, chưa gồm topping.',g.`desc`)
WHERE @gao IS NOT NULL;

UPDATE yshop_service
SET name='Đặt món tại bàn',
 content='<p>Quét mã QR trên bàn, chọn món rồi gửi đơn. Bạn nhớ giữ mã đơn để xem món đã làm xong chưa nhé.</p>'
WHERE id=91001 AND @gao IS NOT NULL;
UPDATE yshop_service
SET name='Ghé Nhà Gạo',
 content='<p>Tiệm mở từ 7 giờ sáng đến 10 giờ rưỡi tối mỗi ngày. Bạn ghé 86/12 Nguyễn Văn Đậu, Phường 5, Quận Bình Thạnh nhé.</p>'
WHERE id=91002 AND @gao IS NOT NULL;

UPDATE system_notice SET title='Chuẩn bị đầu ca',
 content='<p>Kiểm tra trà, sữa và topping trước giờ mở cửa. Ghi giờ nấu lên từng hộp trân châu.</p>'
WHERE id=1 AND tenant_id=1 AND @gao IS NOT NULL;
UPDATE system_notice SET title='Khi hết món',
 content='<p>Báo thu ngân ngay khi hết nguyên liệu để tạm ngưng nhận món. Nhớ báo lại khi bếp đã chuẩn bị xong.</p>'
WHERE id=2 AND tenant_id=1 AND @gao IS NOT NULL;
UPDATE system_notice SET title='Bàn giao ca tối',
 content='<p>Đối chiếu tiền mặt và chuyển khoản với từng đơn. Ghi lại nguyên liệu cần nhập cho sáng mai.</p>'
WHERE id=4 AND tenant_id=121 AND @gao IS NOT NULL;

SET @banner=(SELECT CONCAT(@base,path) FROM infra_file_content
 WHERE config_id=4 AND path='demo-03-banner.jpg' AND deleted=0 LIMIT 1);
INSERT INTO yshop_shop_ads (id,image,is_switch,weigh,shop_id,shop_name,create_time,update_time)
SELECT 91001,@banner,1,100,@gao,@brand,NOW(),NOW()
WHERE @gao IS NOT NULL AND @banner IS NOT NULL AND NOT EXISTS (SELECT 1 FROM yshop_shop_ads WHERE id=91001);
UPDATE yshop_shop_ads SET image=COALESCE(@banner,image),shop_name=@brand,weigh=100,is_switch=1
WHERE id=91001 AND shop_id=CAST(@gao AS CHAR);

INSERT INTO yshop_material (type,group_id,name,url,tenant_id)
SELECT '1','1',m.title,m.photo,1 FROM gao_menu m
WHERE @gao IS NOT NULL AND m.photo IS NOT NULL AND NOT EXISTS
 (SELECT 1 FROM yshop_material a WHERE a.group_id='1' AND BINARY a.url=BINARY m.photo AND a.deleted=0);

DROP TEMPORARY TABLE gao_result, gao_sku, gao_menu;
COMMIT;
