-- Áp dụng sau pos-10-cash-shift.sql và trước khi chạy backend GIO-01. Chạy lại được.
-- Bản backend cũ vẫn chạy trên schema này và nhận đơn suốt ngày như trước.
-- Chi nhánh không có dòng nào ở đây thì nhận đơn bất cứ lúc nào khi còn hoạt động (yshop_store_shop.status=1).
-- start_time, end_time của yshop_store_shop thuộc luồng thành viên, không liên quan tới các bảng này.

-- weekly_enabled=0: không giới hạn theo giờ trong tuần. Dòng này cũng là chỗ khóa khi sửa lịch và tạm ngừng.
CREATE TABLE IF NOT EXISTS yshop_store_hours (
  shop_id bigint NOT NULL,
  weekly_enabled tinyint unsigned NOT NULL DEFAULT 0,
  version int unsigned NOT NULL DEFAULT 0,
  updated_by bigint NULL,
  updated_at datetime NULL,
  PRIMARY KEY (shop_id)
) ENGINE=InnoDB;

-- Ngày có lịch riêng, thay cho lịch tuần của ngày đó. Không có khung giờ nào nghĩa là nghỉ cả ngày.
CREATE TABLE IF NOT EXISTS yshop_store_hours_special (
  shop_id bigint NOT NULL,
  day date NOT NULL,
  note varchar(120) CHARACTER SET utf8mb4 NULL,
  PRIMARY KEY (shop_id, day)
) ENGINE=InnoDB;

-- Khung giờ của một thứ (weekday, 1 là thứ Hai, 7 là Chủ nhật) hoặc của một ngày riêng (day).
-- closes_at nhỏ hơn hoặc bằng opens_at nghĩa là đóng vào hôm sau. Khung đó vẫn thuộc về ngày mở.
CREATE TABLE IF NOT EXISTS yshop_store_hours_window (
  id bigint unsigned NOT NULL AUTO_INCREMENT,
  shop_id bigint NOT NULL,
  weekday tinyint unsigned NULL,
  day date NULL,
  opens_at time NOT NULL,
  closes_at time NOT NULL,
  PRIMARY KEY (id),
  KEY ix_hours_window (shop_id, day)
) ENGINE=InnoDB;

-- Mỗi lần tạm ngừng nhận đơn của khách. active_marker là 1 khi chưa có ai kết thúc và NULL khi đã kết thúc,
-- nên khóa duy nhất chỉ cho một lần đang hiệu lực. resume_at trống nghĩa là chờ nhân viên mở lại.
-- resumed_by trống nghĩa là tự mở lại khi hết giờ.
CREATE TABLE IF NOT EXISTS yshop_store_order_pause (
  id bigint unsigned NOT NULL AUTO_INCREMENT,
  shop_id bigint NOT NULL,
  active_marker tinyint unsigned NULL DEFAULT 1,
  reason varchar(120) CHARACTER SET utf8mb4 NOT NULL,
  resume_at datetime NULL,
  paused_by bigint NOT NULL,
  paused_at datetime NOT NULL,
  resumed_by bigint NULL,
  resumed_at datetime NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uq_active_pause (shop_id, active_marker)
) ENGINE=InnoDB;
