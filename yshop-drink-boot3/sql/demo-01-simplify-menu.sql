-- Chạy trong schema demo sau khi đã nạp migration và dữ liệu mẫu.
CREATE TABLE IF NOT EXISTS demo_menu_visibility_backup (
    menu_id BIGINT NOT NULL PRIMARY KEY,
    original_visible BIT(1) NOT NULL,
    original_sort INT NOT NULL,
    original_icon VARCHAR(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL,
    original_icon_saved BIT(1) NOT NULL DEFAULT b'0'
) ENGINE=InnoDB;

-- Bảng từ bản demo-01 cũ chỉ có visible và sort. DDL chạy trước giao dịch.
SET @demo_menu_upgrade = IF(
    EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'demo_menu_visibility_backup' AND COLUMN_NAME = 'original_icon'
    ),
    'DO 0',
    'ALTER TABLE demo_menu_visibility_backup
        ADD original_icon VARCHAR(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL,
        ADD original_icon_saved BIT(1) NOT NULL DEFAULT 0'
);
PREPARE demo_menu_upgrade FROM @demo_menu_upgrade;
EXECUTE demo_menu_upgrade;
DEALLOCATE PREPARE demo_menu_upgrade;

DROP TEMPORARY TABLE IF EXISTS demo_menu_visibility_target;
CREATE TEMPORARY TABLE demo_menu_visibility_target (
    menu_id BIGINT NOT NULL PRIMARY KEY,
    target_visible BIT(1) NOT NULL,
    target_sort INT NOT NULL,
    target_icon VARCHAR(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL
) ENGINE=InnoDB;

START TRANSACTION;

INSERT INTO demo_menu_visibility_target (menu_id, target_visible, target_sort, target_icon)
WITH RECURSIVE demo_routes AS (
    SELECT '/mall' AS route_path, 10 AS demo_sort, 'ep:shopping-bag' AS demo_icon
    UNION ALL SELECT '/mall/order', 10, 'ep:tickets'
    UNION ALL SELECT '/mall/order/store-order', NULL, 'ep:document'
    UNION ALL SELECT '/mall/order/store-order-work', NULL, 'ep:coffee-cup'
    UNION ALL SELECT '/mall/product', 20, 'ep:memo'
    UNION ALL SELECT '/mall/product/category', NULL, 'ep:folder'
    UNION ALL SELECT '/mall/product/store-product-rule', NULL, 'ep:operation'
    UNION ALL SELECT '/mall/product/store-product', NULL, 'ep:milk-tea'
    UNION ALL SELECT '/mall/shop', 30, 'ep:shop'
    UNION ALL SELECT '/mall/coupons', 40, 'ep:ticket'
    UNION ALL SELECT '/mall/member', 50, 'ep:connection'
    UNION ALL SELECT '/mall/member/user', NULL, 'ep:user-filled'
    UNION ALL SELECT '/score', 20, 'ep:present'
    UNION ALL SELECT '/score/product', NULL, 'ep:goods'
    UNION ALL SELECT '/score/order', NULL, 'ep:list'
    UNION ALL SELECT '/system', 30, 'ep:setting'
    UNION ALL SELECT '/system/user', NULL, 'ep:user'
    UNION ALL SELECT '/system/role', NULL, 'ep:key'
), kept AS (
    -- Duyệt từ gốc để chỉ giữ mục có đủ chuỗi thư mục cha đang hoạt động.
    SELECT m.id, m.type, r.route_path, r.demo_sort, r.demo_icon
    FROM system_menu AS m
    JOIN demo_routes AS r ON r.route_path = m.path
    WHERE m.parent_id = 0 AND m.type = 1 AND m.status = 0 AND m.deleted = b'0'

    UNION ALL

    SELECT m.id, m.type, r.route_path, r.demo_sort, r.demo_icon
    FROM kept AS parent
    JOIN system_menu AS m ON m.parent_id = parent.id
    JOIN demo_routes AS r ON r.route_path = CONCAT(parent.route_path, '/', m.path)
    WHERE parent.type = 1 AND m.type IN (1, 2) AND m.status = 0 AND m.deleted = b'0'
)
SELECT m.id, IF(k.id IS NULL, b'0', b'1'), COALESCE(k.demo_sort, m.sort), COALESCE(k.demo_icon, m.icon)
FROM system_menu AS m
LEFT JOIN kept AS k ON k.id = m.id
WHERE m.type IN (1, 2) AND m.deleted = b'0'
  AND (m.visible <> IF(k.id IS NULL, b'0', b'1')
       OR m.sort <> COALESCE(k.demo_sort, m.sort)
       OR NOT (CAST(m.icon AS BINARY) <=> CAST(COALESCE(k.demo_icon, m.icon) AS BINARY)));

-- Bổ sung icon cho bản sao cũ trước khi đổi menu. Cờ lưu phân biệt icon NULL với dòng chưa lưu.
UPDATE demo_menu_visibility_backup AS b
JOIN system_menu AS m ON m.id = b.menu_id
SET b.original_icon = m.icon, b.original_icon_saved = b'1'
WHERE b.original_icon_saved = b'0';

-- Mỗi ID chỉ ghi một lần, kể cả khi chạy lại sau khi thêm menu mới.
INSERT INTO demo_menu_visibility_backup (menu_id, original_visible, original_sort, original_icon, original_icon_saved)
SELECT m.id, m.visible, m.sort, m.icon, b'1'
FROM demo_menu_visibility_target AS t
JOIN system_menu AS m ON m.id = t.menu_id
LEFT JOIN demo_menu_visibility_backup AS b ON b.menu_id = m.id
WHERE b.menu_id IS NULL;

UPDATE system_menu AS m
JOIN demo_menu_visibility_target AS t ON t.menu_id = m.id
JOIN demo_menu_visibility_backup AS b ON b.menu_id = m.id
SET m.visible = t.target_visible, m.sort = t.target_sort, m.icon = t.target_icon, m.update_time = m.update_time;

COMMIT;
DROP TEMPORARY TABLE demo_menu_visibility_target;
