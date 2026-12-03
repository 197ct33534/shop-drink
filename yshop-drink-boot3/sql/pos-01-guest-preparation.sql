-- Áp dụng sau ord-02-guest-order.sql. Phân quyền pha chế riêng với thu tiền.
CREATE TABLE IF NOT EXISTS yshop_store_guest_prep_log (
  id bigint unsigned NOT NULL AUTO_INCREMENT,
  order_id bigint unsigned NOT NULL,
  actor_id bigint NOT NULL,
  previous_status tinyint NOT NULL,
  next_status tinyint NOT NULL,
  changed_at datetime NOT NULL,
  PRIMARY KEY (id),
  KEY ix_guest_prep_order (order_id, id)
) ENGINE=InnoDB;

INSERT INTO system_menu (name, permission, type, sort, parent_id, visible)
SELECT 'Cập nhật pha chế đơn tại bàn', 'order:store-order:guest-prepare', 3, 20, permission_query.parent_id, b'0'
FROM system_menu permission_query
WHERE permission_query.permission='order:store-order:query' AND permission_query.deleted=b'0'
  AND NOT EXISTS (
    SELECT 1 FROM system_menu existing
    WHERE existing.permission='order:store-order:guest-prepare' AND existing.deleted=b'0'
  )
ORDER BY permission_query.id
LIMIT 1;

-- Chỉ cấp quyền tự động cho vai trò pha chế của fixture; môi trường thật cấp qua Quản lý vai trò.
INSERT INTO system_role_menu (role_id, menu_id, tenant_id)
SELECT r.id, menu.id, r.tenant_id
FROM system_role r JOIN system_menu menu ON menu.permission='order:store-order:guest-prepare'
WHERE DATABASE()='yshop-drink-vn-fixture' AND r.id=91002 AND r.code='vn_fixture_barista'
  AND r.deleted=b'0' AND menu.deleted=b'0'
  AND NOT EXISTS (
    SELECT 1 FROM system_role_menu assigned
    WHERE assigned.role_id=r.id AND assigned.menu_id=menu.id AND assigned.deleted=b'0'
  );
