-- Apply after ord-02-guest-order.sql and vnd-03-widen-money.sql.
ALTER TABLE yshop_store_order
  ADD COLUMN guest_delivery_request_key CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NULL,
  ADD COLUMN guest_delivery_destination_id VARCHAR(48) CHARACTER SET ascii COLLATE ascii_bin NULL,
  ADD COLUMN guest_delivery_distance_meters BIGINT UNSIGNED NULL,
  ADD UNIQUE KEY uq_guest_delivery_request (shop_id, guest_delivery_request_key);
