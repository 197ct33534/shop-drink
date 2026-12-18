-- Chạy trong cùng schema demo đã áp dụng demo-01-simplify-menu.sql.
START TRANSACTION;

UPDATE system_menu AS m
JOIN demo_menu_visibility_backup AS b ON b.menu_id = m.id
SET m.visible = b.original_visible, m.sort = b.original_sort, m.update_time = m.update_time
WHERE m.visible <> b.original_visible OR m.sort <> b.original_sort;

-- Bản sao lưu từ demo-01 cũ chưa lưu icon.
SET @demo_menu_restore_icons = IF(
    EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'demo_menu_visibility_backup' AND COLUMN_NAME = 'original_icon'
    ),
    'UPDATE system_menu AS m
     JOIN demo_menu_visibility_backup AS b ON b.menu_id = m.id
     SET m.icon = b.original_icon, m.update_time = m.update_time
     WHERE b.original_icon_saved = 1
       AND NOT (CAST(m.icon AS BINARY) <=> CAST(b.original_icon AS BINARY))',
    'DO 0'
);
PREPARE demo_menu_restore_icons FROM @demo_menu_restore_icons;
EXECUTE demo_menu_restore_icons;
DEALLOCATE PREPARE demo_menu_restore_icons;

COMMIT;
