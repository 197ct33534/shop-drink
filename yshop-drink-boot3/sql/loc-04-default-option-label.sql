-- Món lưu với "Tùy chọn món: không" có một nhóm giữ chỗ và một dòng giá giữ chỗ, trước đây mang tên tiếng Trung.
-- Bản backend mới đã ẩn cả hai tên cũ lẫn tên mới khỏi thực đơn, biên nhận, hàng chờ pha chế, tem và tệp Excel,
-- nên script này không bắt buộc. Chạy để dữ liệu trong kho và các đơn thành viên cũ không còn chữ Hán.
-- Phần cuối đổi nhãn "mọi chi nhánh" của quảng cáo đã lưu. Chạy lại nhiều lần vẫn an toàn.
SET NAMES utf8mb4;

START TRANSACTION;

-- Chỉ đổi dòng giá của món không có tùy chọn: một món, một dòng giá mang tên giữ chỗ.
UPDATE yshop_store_product_attr_value v
JOIN yshop_store_product p ON p.id = v.product_id AND p.spec_type = 0
SET v.sku = 'Mặc định'
WHERE v.sku = '默认';

UPDATE yshop_store_product_attr a
JOIN yshop_store_product p ON p.id = a.product_id AND p.spec_type = 0
SET a.attr_name = 'Quy cách', a.attr_values = 'Mặc định'
WHERE a.attr_name = '规格' AND a.attr_values = '默认';

-- Đơn thành viên cũ in thẳng cột này ra màn hình. Đơn gọi tại bàn đọc tùy chọn từ cart_info và đã được backend ẩn.
UPDATE yshop_store_order_cart_info
SET spec = ''
WHERE spec = '默认';

UPDATE yshop_shop_ads
SET shop_name = 'Tất cả'
WHERE shop_name = '全部';

COMMIT;
