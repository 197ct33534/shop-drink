-- Apply after qr-01-store-table.sql and vnd-03-widen-money.sql.
ALTER TABLE yshop_store_order
  ADD COLUMN guest_table_id bigint NULL,
  ADD COLUMN guest_table_label varchar(40) CHARACTER SET utf8mb4 NULL,
  ADD COLUMN currency char(3) CHARACTER SET ascii NULL,
  ADD COLUMN guest_request_key char(64) CHARACTER SET ascii COLLATE ascii_bin NULL,
  ADD COLUMN guest_request_hash char(64) CHARACTER SET ascii COLLATE ascii_bin NULL,
  ADD UNIQUE KEY uq_guest_table_request (guest_table_id, guest_request_key);
