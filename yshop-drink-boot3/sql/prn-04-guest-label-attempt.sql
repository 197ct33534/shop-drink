-- Áp dụng một lần sau prn-03-guest-label-queue.sql.
ALTER TABLE yshop_store_guest_label_job
  ADD COLUMN attempt int unsigned NOT NULL DEFAULT 0 AFTER status;

CREATE TABLE IF NOT EXISTS yshop_store_guest_label_event (
  id bigint unsigned NOT NULL AUTO_INCREMENT,
  job_id bigint unsigned NOT NULL,
  actor_id bigint NOT NULL,
  attempt int unsigned NOT NULL,
  action varchar(16) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  previous_status varchar(16) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  next_status varchar(16) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  reason varchar(200) DEFAULT NULL,
  changed_at datetime NOT NULL,
  PRIMARY KEY (id),
  KEY ix_guest_label_event_job (job_id, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
