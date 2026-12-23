-- Ảnh tải lên từ Admin đang mang địa chỉ http://localhost:48081 của dữ liệu gốc nên chỉ mở được trên máy lập trình.
-- Để trống tên miền: ảnh dùng đường dẫn tương đối, cùng tên miền với Admin và trang khách.
-- Chạy lại nhiều lần vẫn an toàn. Khởi động lại backend sau khi chạy.
-- Nếu app khách nằm ở tên miền khác, đặt tên miền thật tại Hạ tầng > Quản lý tệp > Cấu hình tệp.
SET NAMES utf8mb4;

START TRANSACTION;

UPDATE infra_file_config
SET config = JSON_SET(config, '$.domain', '')
WHERE storage = 1
  AND TRIM(JSON_UNQUOTE(JSON_EXTRACT(config, '$.domain'))) = 'http://localhost:48081';

UPDATE infra_file
SET url = SUBSTRING(TRIM(url), CHAR_LENGTH('http://localhost:48081') + 1)
WHERE TRIM(url) LIKE 'http://localhost:48081/admin-api/infra/file/%';

UPDATE yshop_material
SET url = SUBSTRING(TRIM(url), CHAR_LENGTH('http://localhost:48081') + 1)
WHERE TRIM(url) LIKE 'http://localhost:48081/admin-api/infra/file/%';

COMMIT;
