-- Áp dụng sau pos-03-guest-cash.sql. Nhật ký chỉ ghi thêm.
CREATE TABLE IF NOT EXISTS yshop_store_guest_cancel_log (
  order_id bigint unsigned NOT NULL,
  actor_id bigint NOT NULL,
  previous_status tinyint NOT NULL,
  reason varchar(255) CHARACTER SET utf8mb4 NOT NULL,
  restocked bit(1) NOT NULL,
  refunded_amount decimal(18,0) unsigned NOT NULL,
  canceled_at datetime NOT NULL,
  PRIMARY KEY (order_id)
) ENGINE=InnoDB;

INSERT INTO system_menu (name, permission, type, sort, parent_id, visible)
SELECT 'Hủy và hoàn tiền đơn tại bàn', 'order:store-order:guest-cancel', 3, 22, permission_query.parent_id, b'0'
FROM system_menu permission_query
WHERE permission_query.permission='order:store-order:query' AND permission_query.deleted=b'0'
  AND NOT EXISTS (
    SELECT 1 FROM system_menu existing
    WHERE existing.permission='order:store-order:guest-cancel' AND existing.deleted=b'0'
  )
ORDER BY permission_query.id
LIMIT 1;

-- Chỉ cấp quyền tự động cho vai trò thu ngân của fixture.
INSERT INTO system_role_menu (role_id, menu_id, tenant_id)
SELECT r.id, menu.id, r.tenant_id
FROM system_role r JOIN system_menu menu ON menu.permission='order:store-order:guest-cancel'
WHERE DATABASE()='yshop-drink-vn-fixture' AND r.id=91001 AND r.code='vn_fixture_cashier'
  AND r.deleted=b'0' AND menu.deleted=b'0'
  AND NOT EXISTS (
    SELECT 1 FROM system_role_menu assigned
    WHERE assigned.role_id=r.id AND assigned.menu_id=menu.id AND assigned.deleted=b'0'
  );
