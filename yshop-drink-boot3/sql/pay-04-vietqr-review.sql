-- Áp dụng sau pay-03-simulated-vietqr-events.sql.
CREATE TABLE IF NOT EXISTS yshop_store_guest_vietqr_review (
  event_id bigint unsigned NOT NULL,
  actor_id bigint NOT NULL,
  reason varchar(200) NOT NULL,
  reviewed_at datetime NOT NULL,
  PRIMARY KEY (event_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
