-- Chạy sau qr-01-store-table.sql trong schema mẫu đã chọn.
-- Mỗi bàn mới có token riêng. Khi chạy lại, giữ mã QR và trạng thái hiện có.
SET NAMES utf8mb4 COLLATE utf8mb4_unicode_ci;

START TRANSACTION;
INSERT INTO yshop_store_table (shop_id, label, token)
SELECT s.id, names.label,
       REPLACE(REPLACE(TRIM(TRAILING '=' FROM TO_BASE64(RANDOM_BYTES(32))), '+', '-'), '/', '_')
FROM yshop_store_shop s
CROSS JOIN (
  SELECT 'Bàn 01' AS label UNION ALL SELECT 'Bàn 02'
  UNION ALL SELECT 'Bàn 03' UNION ALL SELECT 'Bàn 04'
) names
WHERE s.id = 91001 AND s.deleted = 0 AND BINARY s.name IN ('Quán mẫu Sài Gòn', 'Tiệm Trà Nhà Gạo') AND s.admin_id = '91001,91002'
  AND NOT EXISTS (
    SELECT 1 FROM yshop_store_table t WHERE t.shop_id = s.id AND t.label = names.label
  );
COMMIT;
