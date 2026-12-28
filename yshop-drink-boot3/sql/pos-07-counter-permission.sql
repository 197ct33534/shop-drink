-- Áp dụng sau pos-06-counter-order.sql. Thêm quyền tạo đơn tại quầy (POS-07).
-- Lần chạy đầu cấp quyền cho mọi vai trò đang được thu tiền (thu ngân và quản lý chi nhánh).
-- Chạy lại không cấp thêm, nên vai trò đã bị chủ quán bỏ quyền vẫn giữ nguyên. Nhân viên cần đăng nhập lại để thấy quyền mới.
SET NAMES utf8mb4;
START TRANSACTION;
SET @pos07_first_run = (
  SELECT COUNT(*)=0 FROM system_menu WHERE permission='order:store-order:counter-create' AND deleted=b'0');

INSERT INTO system_menu (name, permission, type, sort, parent_id, visible)
SELECT 'Tạo đơn tại quầy', 'order:store-order:counter-create', 3, 23, permission_query.parent_id, b'0'
FROM system_menu permission_query
WHERE @pos07_first_run AND permission_query.permission='order:store-order:query' AND permission_query.deleted=b'0'
ORDER BY permission_query.id
LIMIT 1;

INSERT INTO system_role_menu (role_id, menu_id, tenant_id)
SELECT DISTINCT cashier.role_id, created.id, cashier.tenant_id
FROM system_menu created
JOIN system_menu cash ON cash.permission='order:store-order:guest-cash' AND cash.deleted=b'0'
JOIN system_role_menu cashier ON cashier.menu_id=cash.id AND cashier.deleted=b'0'
WHERE @pos07_first_run AND created.permission='order:store-order:counter-create' AND created.deleted=b'0';
COMMIT;
