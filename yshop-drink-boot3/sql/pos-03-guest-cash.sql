-- Áp dụng sau ord-02-guest-order.sql. Sự kiện thu/hoàn tiền chỉ ghi thêm.
CREATE TABLE IF NOT EXISTS yshop_store_guest_cash_ledger (
  id bigint unsigned NOT NULL AUTO_INCREMENT,
  order_id bigint unsigned NOT NULL,
  shop_id bigint NOT NULL,
  actor_id bigint NOT NULL,
  event_type varchar(16) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  event_key varchar(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  currency char(3) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  amount decimal(18,0) unsigned NOT NULL,
  occurred_at datetime NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uq_guest_cash_event (order_id, event_key),
  KEY ix_guest_cash_shop_time (shop_id, occurred_at, id)
) ENGINE=InnoDB;

INSERT INTO system_menu (name, permission, type, sort, parent_id, visible)
SELECT 'Thu tiền mặt đơn tại bàn', 'order:store-order:guest-cash', 3, 21, permission_query.parent_id, b'0'
FROM system_menu permission_query
WHERE permission_query.permission='order:store-order:query' AND permission_query.deleted=b'0'
  AND NOT EXISTS (
    SELECT 1 FROM system_menu existing
    WHERE existing.permission='order:store-order:guest-cash' AND existing.deleted=b'0'
  )
ORDER BY permission_query.id
LIMIT 1;

-- Chỉ cấp quyền tự động cho vai trò thu ngân của fixture.
INSERT INTO system_role_menu (role_id, menu_id, tenant_id)
SELECT r.id, menu.id, r.tenant_id
FROM system_role r JOIN system_menu menu ON menu.permission='order:store-order:guest-cash'
WHERE DATABASE()='yshop-drink-vn-fixture' AND r.id=91001 AND r.code='vn_fixture_cashier'
  AND r.deleted=b'0' AND menu.deleted=b'0'
  AND NOT EXISTS (
    SELECT 1 FROM system_role_menu assigned
    WHERE assigned.role_id=r.id AND assigned.menu_id=menu.id AND assigned.deleted=b'0'
  );
