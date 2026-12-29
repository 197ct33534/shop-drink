-- Biến cơ sở dữ liệu vừa nạp seed và migration thành hệ thống trống cho một quán mới.
-- Chỉ chạy MỘT LẦN, trên cơ sở dữ liệu MỚI, trước khi khởi động backend lần đầu.
-- ../script/install/install-new-shop.ps1 chạy tệp này ở bước cuối. Chạy tay: chọn schema rồi SOURCE tệp này bằng MySQL CLI.
--
-- Script dừng và không đổi gì nếu: thiếu migration, đã có đơn khách quét QR, có chi nhánh demo 91001,
-- có chi nhánh hoặc nhân viên ngoài dữ liệu gốc, hoặc script này đã chạy rồi.
-- Khi từ chối, chỉ còn lại hai thủ tục kiểm tra release_01_before và release_01_after, không ảnh hưởng gì.
-- Mọi thay đổi nằm trong một giao dịch: gặp lỗi giữa chừng thì cơ sở dữ liệu giữ nguyên như trước khi chạy.
--
-- Tài khoản admin giữ mật khẩu gốc đã công khai. Backend profile prod không khởi động cho tới khi
-- YSHOP_INITIAL_ADMIN_PASSWORD thay mật khẩu đó.
SET NAMES utf8mb4 COLLATE utf8mb4_unicode_ci;

DROP PROCEDURE IF EXISTS release_01_before;
DROP PROCEDURE IF EXISTS release_01_after;

DELIMITER //
CREATE PROCEDURE release_01_before()
BEGIN
  DECLARE missing VARCHAR(60);
  DECLARE problem VARCHAR(128);

  -- Kiểm tra cấu trúc trước để các câu đọc dữ liệu bên dưới không báo lỗi thiếu bảng bằng tiếng Anh.
  SELECT MIN(needed.migration) INTO missing
  FROM (
    SELECT 'yixiang-drink-open.sql' AS migration, 'yshop_store_shop' AS tbl, 'admin_id' AS col
    UNION ALL SELECT 'qr-01-store-table.sql', 'yshop_store_table', 'token'
    UNION ALL SELECT 'ord-02-guest-order.sql', 'yshop_store_order', 'guest_request_key'
    UNION ALL SELECT 'del-02-delivery-order.sql', 'yshop_store_order', 'guest_delivery_request_key'
    UNION ALL SELECT 'pay-02-guest-vietqr.sql', 'yshop_store_guest_vietqr_intent', 'order_code'
    UNION ALL SELECT 'pay-03-simulated-vietqr-events.sql', 'yshop_store_guest_vietqr_event', 'outcome'
    UNION ALL SELECT 'pay-04-vietqr-review.sql', 'yshop_store_guest_vietqr_review', 'actor_id'
    UNION ALL SELECT 'pos-01-guest-preparation.sql', 'yshop_store_guest_prep_log', 'next_status'
    UNION ALL SELECT 'pos-03-guest-cash.sql', 'yshop_store_guest_cash_ledger', 'event_key'
    UNION ALL SELECT 'pos-04-guest-cancel.sql', 'yshop_store_guest_cancel_log', 'refunded_amount'
    UNION ALL SELECT 'pos-05-guest-bank-transfer.sql', 'yshop_store_guest_cash_ledger', 'method'
    UNION ALL SELECT 'pos-06-counter-order.sql', 'yshop_store_order', 'order_source'
    UNION ALL SELECT 'prn-03-guest-label-queue.sql', 'yshop_store_guest_label_job', 'cup_number'
    UNION ALL SELECT 'prn-04-guest-label-attempt.sql', 'yshop_store_guest_label_job', 'attempt'
    UNION ALL SELECT 'pos-08-settlement.sql', 'yshop_store_guest_cash_ledger', 'tendered'
    UNION ALL SELECT 'pos-10-cash-shift.sql', 'yshop_store_guest_cash_ledger', 'shift_id'
    UNION ALL SELECT 'ban-02-table-service.sql', 'yshop_store_guest_cash_ledger', 'table_payment_id'
    UNION ALL SELECT 'gio-01-shop-hours.sql', 'yshop_store_order_pause', 'active_marker'
    UNION ALL SELECT 'ban-03-split-payment.sql', 'yshop_store_order', 'collected_price'
    UNION ALL SELECT 'pl-01-shop-policy.sql', 'yshop_store_order', 'guest_policy_id'
    UNION ALL SELECT 'pay-05-payos.sql', 'yshop_store_guest_vietqr_event', 'reference_scope'
    UNION ALL SELECT 'pay-06-vietqr-reconcile.sql', 'yshop_store_guest_vietqr_review', 'ledger_id'
    UNION ALL SELECT 'ban-04-partial-refund.sql', 'yshop_store_order_refund_item', 'order_id'
  ) AS needed
  LEFT JOIN information_schema.COLUMNS AS c
    ON c.TABLE_SCHEMA = DATABASE() AND c.TABLE_NAME = needed.tbl AND c.COLUMN_NAME = needed.col
  WHERE c.COLUMN_NAME IS NULL;

  IF missing IS NULL AND (
    SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'yshop_store_order' AND COLUMN_NAME = 'pay_price'
      AND NUMERIC_PRECISION = 18
  ) = 0 THEN
    SET missing = 'vnd-03-widen-money.sql';
  END IF;

  IF missing IS NOT NULL THEN
    SET problem = CONCAT('Chưa chạy ', missing, '. Chạy đủ seed và migration rồi chạy lại. Chưa thay đổi gì.');
  ELSEIF EXISTS (SELECT 1 FROM system_role WHERE code = 'shop_manager') THEN
    SET problem = 'release-01 đã chạy trên cơ sở dữ liệu này. Không chạy lại để tránh mất dữ liệu của quán.';
  ELSEIF EXISTS (SELECT 1 FROM yshop_store_order WHERE uid = 0) THEN
    SET problem = 'Cơ sở dữ liệu đã có đơn khách quét QR. Script này chỉ dùng cho quán mới. Chưa thay đổi gì.';
  ELSEIF EXISTS (SELECT 1 FROM yshop_store_shop WHERE id = 91001) THEN
    SET problem = 'Đây là cơ sở dữ liệu demo (chi nhánh 91001). Script này chỉ dùng cho quán mới. Chưa thay đổi gì.';
  ELSEIF EXISTS (SELECT 1 FROM yshop_store_shop WHERE id NOT IN (2, 3))
      OR EXISTS (SELECT 1 FROM yshop_store_table)
      OR EXISTS (SELECT 1 FROM system_users WHERE id NOT IN (1, 100, 126)) THEN
    SET problem = 'Cơ sở dữ liệu đã có chi nhánh, bàn hoặc nhân viên của quán. Chưa thay đổi gì.';
  ELSEIF NOT EXISTS (SELECT 1 FROM yshop_store_shop WHERE id = 2 AND BINARY name = '意向餐饮店')
      OR NOT EXISTS (SELECT 1 FROM system_users WHERE id = 1 AND username = 'admin' AND deleted = 0)
      OR NOT EXISTS (SELECT 1 FROM system_users WHERE id = 100 AND username = 'yshop')
      OR NOT EXISTS (SELECT 1 FROM system_users WHERE id = 126 AND username = 'yixiang001')
      OR NOT EXISTS (SELECT 1 FROM system_oauth2_client WHERE id = 1 AND client_id = 'default' AND deleted = 0)
      OR NOT EXISTS (SELECT 1 FROM infra_file_config WHERE id = 4 AND storage = 1 AND deleted = 0) THEN
    SET problem = 'Không thấy dữ liệu gốc của yixiang-drink-open.sql. Tạo cơ sở dữ liệu mới rồi cài lại. Chưa thay đổi gì.';
  END IF;

  IF problem IS NOT NULL THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = problem;
  END IF;
END//

-- Kiểm tra kết quả trước khi COMMIT. Lỗi ở đây làm mất toàn bộ giao dịch.
CREATE PROCEDURE release_01_after()
BEGIN
  DECLARE han VARCHAR(32) DEFAULT '[\\x{3400}-\\x{9fff}]';
  DECLARE leftover VARCHAR(60);
  DECLARE problem VARCHAR(128);

  SELECT MIN(place) INTO leftover FROM (
    SELECT CONCAT('menu ', id) AS place FROM system_menu WHERE name REGEXP han
    UNION ALL SELECT CONCAT('từ điển ', id) FROM system_dict_type WHERE CONCAT(name, IFNULL(remark, '')) REGEXP han
    UNION ALL SELECT CONCAT('mục từ điển ', id) FROM system_dict_data WHERE CONCAT(label, IFNULL(remark, '')) REGEXP han
    UNION ALL SELECT CONCAT('vai trò ', id) FROM system_role WHERE CONCAT(name, IFNULL(remark, '')) REGEXP han
    UNION ALL SELECT CONCAT('phòng ban ', id) FROM system_dept WHERE name REGEXP han
    UNION ALL SELECT CONCAT('vị trí ', id) FROM system_post WHERE CONCAT(name, IFNULL(remark, '')) REGEXP han
    UNION ALL SELECT CONCAT('cấu hình ', id) FROM infra_config WHERE CONCAT(name, IFNULL(remark, '')) REGEXP han
  ) AS checked;

  IF leftover IS NOT NULL THEN
    SET problem = CONCAT('Còn chữ Trung Quốc ở ', leftover, '. Đã hủy, cơ sở dữ liệu giữ nguyên.');
  ELSEIF EXISTS (SELECT 1 FROM release_role_grant g LEFT JOIN system_menu m
                 ON (m.permission = g.permission OR m.component_name = g.page) AND m.deleted = 0
                 WHERE m.id IS NULL) THEN
    SET problem = 'Thiếu menu hoặc quyền cho vai trò có sẵn. Đã hủy, cơ sở dữ liệu giữ nguyên.';
  ELSEIF (SELECT COUNT(*) FROM infra_file_config WHERE master = 1 AND storage = 1) <> 1
      OR (SELECT COUNT(*) FROM infra_file_config) <> 1 THEN
    SET problem = 'Cấu hình lưu ảnh không đúng một bản. Đã hủy, cơ sở dữ liệu giữ nguyên.';
  ELSEIF (SELECT COUNT(*) FROM system_users) <> 1 OR (SELECT COUNT(*) FROM system_oauth2_client) <> 1 THEN
    SET problem = 'Còn tài khoản hoặc ứng dụng mẫu. Đã hủy, cơ sở dữ liệu giữ nguyên.';
  END IF;

  IF problem IS NOT NULL THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = problem;
  END IF;
END//
DELIMITER ;

CALL release_01_before();

START TRANSACTION;

-- ---------------------------------------------------------------------------------------------------------------------
-- 1. Xóa dữ liệu bán hàng mẫu
-- ---------------------------------------------------------------------------------------------------------------------
DELETE FROM yshop_store_order_status;
DELETE FROM yshop_store_order_cart_info;
DELETE FROM yshop_store_order;
DELETE FROM yshop_order_number;
DELETE FROM yshop_store_product_attr_result;
DELETE FROM yshop_store_product_attr_value;
DELETE FROM yshop_store_product_attr;
DELETE FROM yshop_store_product_relation;
DELETE FROM yshop_store_product_reply;
DELETE FROM yshop_store_product_rule;
DELETE FROM yshop_store_product_brand;
DELETE FROM yshop_store_product;
DELETE FROM yshop_store_product_category;
DELETE FROM yshop_store_shop;
DELETE FROM yshop_coupon_user;
DELETE FROM yshop_coupon;
DELETE FROM yshop_shop_ads;
DELETE FROM yshop_service;
DELETE FROM yshop_score_order;
DELETE FROM yshop_score_product;
DELETE FROM yshop_user_bill;
DELETE FROM yshop_user_address;
DELETE FROM yshop_user;
DELETE FROM yshop_express;
DELETE FROM yshop_shipping_templates_free;
DELETE FROM yshop_shipping_templates_region;
DELETE FROM yshop_shipping_templates;
DELETE FROM yshop_material;
-- Thư viện ảnh cần sẵn một nhóm để tải ảnh món lên.
DELETE FROM yshop_material_group WHERE id <> 1;
UPDATE yshop_material_group SET name = 'Ảnh sản phẩm' WHERE id = 1;

-- ---------------------------------------------------------------------------------------------------------------------
-- 2. Xóa kết nối, liên hệ, tin nhắn và nhật ký của bên phát triển gốc
-- ---------------------------------------------------------------------------------------------------------------------
DELETE FROM merchant_details;
DELETE FROM yshop_wechat_template;
DELETE FROM mp_account;
DELETE FROM mp_auto_reply;
DELETE FROM mp_material;
DELETE FROM mp_menu;
DELETE FROM mp_message;
DELETE FROM mp_tag;
DELETE FROM mp_user;
DELETE FROM system_notice;
DELETE FROM system_notify_message;
DELETE FROM system_notify_template;
DELETE FROM system_sms_code;
DELETE FROM system_sms_log;
DELETE FROM system_sms_template;
DELETE FROM system_sms_channel;
DELETE FROM system_mail_log;
DELETE FROM system_mail_template;
DELETE FROM system_mail_account;
DELETE FROM system_sensitive_word;
DELETE FROM system_error_code;
DELETE FROM system_login_log;
DELETE FROM system_operate_log;
DELETE FROM system_social_user_bind;
DELETE FROM system_social_user;
DELETE FROM infra_api_access_log;
DELETE FROM infra_api_error_log;
DELETE FROM infra_job_log;
DELETE FROM infra_job;
DELETE FROM infra_codegen_column;
DELETE FROM infra_codegen_table;
DELETE FROM infra_data_source_config;
DELETE FROM infra_test_demo;
DELETE FROM infra_file_content;
DELETE FROM infra_file;

-- Hệ thống chạy cho một chủ quán. Giữ đơn vị số 1 vì dữ liệu gốc gắn mã đơn vị này.
DELETE FROM system_tenant_package;
DELETE FROM system_tenant WHERE id <> 1;
UPDATE system_tenant
SET name = 'Shop Drink', contact_user_id = NULL, contact_name = 'Chủ quán', contact_mobile = NULL, domain = ''
WHERE id = 1;

-- Ảnh lưu trong MySQL, dùng đường dẫn tương đối như loc-03-file-domain.sql.
DELETE FROM infra_file_config WHERE id <> 4;
UPDATE infra_file_config
SET name = 'Cơ sở dữ liệu', remark = 'Ảnh lưu trong MySQL, dùng cùng tên miền với Admin và trang khách',
    master = 1, config = JSON_SET(config, '$.domain', '')
WHERE id = 4;

-- Bỏ dòng mật khẩu khởi tạo 123456: máy chủ không đọc dòng này.
DELETE FROM infra_config WHERE deleted = 1 OR config_key = 'sys.user.init-password';
UPDATE infra_config
SET name = CASE config_key
      WHEN 'url.druid' THEN 'Địa chỉ giám sát MySQL'
      WHEN 'url.skywalking' THEN 'Địa chỉ giám sát SkyWalking'
      WHEN 'url.spring-boot-admin' THEN 'Địa chỉ giám sát Java'
      WHEN 'url.swagger' THEN 'Địa chỉ tài liệu API'
      ELSE name END,
    remark = '';

-- ---------------------------------------------------------------------------------------------------------------------
-- 3. Tài khoản và phiên đăng nhập
-- ---------------------------------------------------------------------------------------------------------------------
DELETE FROM system_oauth2_access_token;
DELETE FROM system_oauth2_refresh_token;
DELETE FROM system_oauth2_code;
DELETE FROM system_oauth2_approve;

DELETE FROM system_users WHERE id <> 1;
DELETE FROM system_user_post WHERE user_id <> 1;
DELETE FROM system_user_role WHERE NOT (user_id = 1 AND role_id = 1 AND deleted = 0);
-- Giữ nguyên mật khẩu gốc của admin: máy chủ chỉ nhận YSHOP_INITIAL_ADMIN_PASSWORD khi gặp đúng mật khẩu này.
UPDATE system_users
SET nickname = 'Chủ quán', remark = '', email = '', mobile = '', avatar = '', dept_id = 100, post_ids = '[1]',
    login_ip = '', login_date = NULL
WHERE id = 1;

-- Đăng nhập Admin và làm mới phiên chỉ cần mã ứng dụng "default". Không cho cấp token bằng mật khẩu qua
-- /system/oauth2/token vì đường đó bỏ qua mã xác minh. Phiên 12 giờ, tự làm mới trong 30 ngày.
DELETE FROM system_oauth2_client WHERE id <> 1;
UPDATE system_oauth2_client
SET secret = LOWER(HEX(RANDOM_BYTES(32))), name = 'Shop Drink', logo = '', description = 'Phiên đăng nhập của Admin',
    authorized_grant_types = '["refresh_token"]', redirect_uris = '[]', scopes = '[]', auto_approve_scopes = '[]',
    authorities = '[]', resource_ids = '[]', additional_information = '{}',
    access_token_validity_seconds = 43200, refresh_token_validity_seconds = 2592000
WHERE id = 1;

-- ---------------------------------------------------------------------------------------------------------------------
-- 4. Phòng ban và vị trí công việc cho một quán
-- ---------------------------------------------------------------------------------------------------------------------
DELETE FROM system_dept WHERE id NOT IN (100, 103, 105, 106);
UPDATE system_dept
SET name = CASE id WHEN 100 THEN 'Cửa hàng' WHEN 103 THEN 'Quản lý cửa hàng'
                   WHEN 105 THEN 'Quầy pha chế' WHEN 106 THEN 'Quầy thu ngân' END,
    sort = CASE id WHEN 106 THEN 2 WHEN 105 THEN 3 WHEN 103 THEN 1 ELSE 0 END,
    parent_id = IF(id = 100, 0, 100), leader_user_id = IF(id = 100, 1, NULL), phone = '', email = '';

DELETE FROM system_post WHERE id NOT IN (1, 2, 4);
UPDATE system_post
SET name = CASE id WHEN 1 THEN 'Chủ quán' WHEN 2 THEN 'Quản lý cửa hàng' WHEN 4 THEN 'Nhân viên cửa hàng' END,
    remark = '';

-- ---------------------------------------------------------------------------------------------------------------------
-- 5. Tên menu và nút. Tên trang dùng đúng nhãn trong yshop-drink-vue3/src/locales/vi.ts.
-- ---------------------------------------------------------------------------------------------------------------------
DELETE FROM system_menu WHERE deleted = 1;

DROP TEMPORARY TABLE IF EXISTS release_menu_name;
CREATE TEMPORARY TABLE release_menu_name (id BIGINT PRIMARY KEY, name VARCHAR(50) NOT NULL)
  DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
INSERT INTO release_menu_name VALUES
  (1, 'Quản trị hệ thống'), (2, 'Hạ tầng'), (100, 'Người dùng'), (101, 'Vai trò'), (102, 'Menu hệ thống'),
  (103, 'Phòng ban'), (104, 'Vị trí công việc'), (105, 'Từ điển'), (106, 'Cấu hình hệ thống'),
  (107, 'Thông báo hệ thống'), (108, 'Nhật ký kiểm toán'), (109, 'Quản lý token'), (110, 'Tác vụ định kỳ'),
  (111, 'Giám sát MySQL'), (112, 'Giám sát Java'), (113, 'Giám sát Redis'), (114, 'Thiết kế biểu mẫu'),
  (115, 'Sinh mã'), (116, 'Tài liệu API'), (500, 'Nhật ký thao tác'), (501, 'Nhật ký đăng nhập'),
  (1001, 'Xem nhân viên'), (1002, 'Thêm nhân viên'), (1003, 'Sửa nhân viên'), (1004, 'Xóa nhân viên'),
  (1005, 'Xuất dữ liệu nhân viên'), (1006, 'Nhập dữ liệu nhân viên'), (1007, 'Đặt lại mật khẩu'),
  (1008, 'Xem vai trò'), (1009, 'Thêm vai trò'), (1010, 'Sửa vai trò'), (1011, 'Xóa vai trò'),
  (1012, 'Xuất dữ liệu vai trò'), (1013, 'Xem menu'), (1014, 'Thêm menu'), (1015, 'Sửa menu'), (1016, 'Xóa menu'),
  (1017, 'Xem phòng ban'), (1018, 'Thêm phòng ban'), (1019, 'Sửa phòng ban'), (1020, 'Xóa phòng ban'),
  (1021, 'Xem vị trí công việc'), (1022, 'Thêm vị trí công việc'), (1023, 'Sửa vị trí công việc'),
  (1024, 'Xóa vị trí công việc'), (1025, 'Xuất dữ liệu vị trí công việc'), (1026, 'Xem từ điển'),
  (1027, 'Thêm từ điển'), (1028, 'Sửa từ điển'), (1029, 'Xóa từ điển'), (1030, 'Xuất dữ liệu từ điển'),
  (1031, 'Xem cấu hình'), (1032, 'Thêm cấu hình'), (1033, 'Sửa cấu hình'), (1034, 'Xóa cấu hình'),
  (1035, 'Xuất dữ liệu cấu hình'), (1036, 'Xem thông báo hệ thống'), (1037, 'Thêm thông báo hệ thống'),
  (1038, 'Sửa thông báo hệ thống'), (1039, 'Xóa thông báo hệ thống'), (1040, 'Xem nhật ký thao tác'),
  (1042, 'Xuất dữ liệu nhật ký thao tác'), (1043, 'Xem nhật ký đăng nhập'), (1045, 'Xuất dữ liệu nhật ký đăng nhập'),
  (1046, 'Xem token'), (1048, 'Xóa token'), (1050, 'Thêm tác vụ'), (1051, 'Sửa tác vụ'), (1052, 'Xóa tác vụ'),
  (1053, 'Đổi trạng thái tác vụ'), (1054, 'Xuất dữ liệu tác vụ'), (1056, 'Sửa cấu hình sinh mã'),
  (1057, 'Xóa cấu hình sinh mã'), (1058, 'Nhập bảng để sinh mã'), (1059, 'Xem trước mã'), (1060, 'Tải mã đã sinh'),
  (1063, 'Gán quyền cho vai trò'), (1064, 'Gán phạm vi dữ liệu cho vai trò'), (1065, 'Gán vai trò cho nhân viên'),
  (1066, 'Xem thông tin giám sát Redis'), (1067, 'Xem danh sách khóa Redis'), (1075, 'Chạy tác vụ ngay'),
  (1078, 'Nhật ký truy cập API'), (1082, 'Xuất dữ liệu nhật ký truy cập API'), (1083, 'Nhật ký API'),
  (1084, 'Nhật ký lỗi API'), (1085, 'Xử lý nhật ký lỗi API'), (1086, 'Xuất dữ liệu nhật ký lỗi API'),
  (1087, 'Xem tác vụ'), (1088, 'Xem nhật ký truy cập API'), (1089, 'Xem nhật ký lỗi API'), (1090, 'Danh sách tệp'),
  (1091, 'Xem tệp'), (1092, 'Xóa tệp'), (1093, 'Quản lý SMS'), (1094, 'Kênh SMS'), (1095, 'Xem kênh SMS'),
  (1096, 'Thêm kênh SMS'), (1097, 'Sửa kênh SMS'), (1098, 'Xóa kênh SMS'), (1100, 'Mẫu SMS'), (1101, 'Xem mẫu SMS'),
  (1102, 'Thêm mẫu SMS'), (1103, 'Sửa mẫu SMS'), (1104, 'Xóa mẫu SMS'), (1105, 'Xuất dữ liệu mẫu SMS'),
  (1106, 'Gửi SMS thử'), (1107, 'Nhật ký SMS'), (1108, 'Xem nhật ký SMS'), (1109, 'Xuất dữ liệu nhật ký SMS'),
  (1117, 'Thanh toán'), (1237, 'Cấu hình tệp'), (1238, 'Xem cấu hình tệp'), (1239, 'Thêm cấu hình tệp'),
  (1240, 'Sửa cấu hình tệp'), (1241, 'Xóa cấu hình tệp'), (1242, 'Xuất dữ liệu cấu hình tệp'), (1243, 'Quản lý tệp'),
  (1255, 'Cấu hình nguồn dữ liệu'), (1256, 'Xem nguồn dữ liệu'), (1257, 'Thêm nguồn dữ liệu'),
  (1258, 'Sửa nguồn dữ liệu'), (1259, 'Xóa nguồn dữ liệu'), (1260, 'Xuất dữ liệu nguồn dữ liệu'), (1261, 'OAuth2'),
  (1263, 'Quản lý ứng dụng'), (1264, 'Xem ứng dụng'), (1265, 'Thêm ứng dụng'), (1266, 'Sửa ứng dụng'),
  (1267, 'Xóa ứng dụng'), (2000, 'Cửa hàng'), (2002, 'Nhóm món'), (2003, 'Xem nhóm món'), (2004, 'Thêm nhóm món'),
  (2005, 'Sửa nhóm món'), (2006, 'Xóa nhóm món'), (2083, 'Khu vực'), (2084, 'Tài khoản WeChat'),
  (2085, 'Quản lý tài khoản'), (2086, 'Thêm tài khoản WeChat'), (2087, 'Sửa tài khoản WeChat'),
  (2088, 'Xem tài khoản WeChat'), (2089, 'Xóa tài khoản WeChat'), (2090, 'Tạo mã QR'), (2091, 'Xóa hạn mức API'),
  (2092, 'Thống kê'), (2093, 'Quản lý nhãn'), (2094, 'Xem nhãn'), (2095, 'Thêm nhãn'), (2096, 'Sửa nhãn'),
  (2097, 'Xóa nhãn'), (2098, 'Đồng bộ nhãn'), (2099, 'Người theo dõi'), (2100, 'Xem người theo dõi'),
  (2101, 'Sửa người theo dõi'), (2102, 'Đồng bộ người theo dõi'), (2103, 'Thông báo'), (2104, 'Lịch sử xuất bản'),
  (2105, 'Xem bài đã xuất bản'), (2106, 'Xuất bản bài nháp'), (2107, 'Xóa bài đã xuất bản'), (2108, 'Bài viết nháp'),
  (2109, 'Thêm bài nháp'), (2110, 'Sửa bài nháp'), (2111, 'Xem bài nháp'), (2112, 'Xóa bài nháp'),
  (2113, 'Thư viện tài nguyên'), (2114, 'Tải lên tài nguyên tạm'), (2115, 'Tải lên tài nguyên lưu trữ'),
  (2116, 'Xóa tài nguyên'), (2117, 'Tải lên ảnh bài viết'), (2118, 'Xem tài nguyên'), (2119, 'Menu hệ thống'),
  (2120, 'Phản hồi tự động'), (2121, 'Xem phản hồi tự động'), (2122, 'Thêm phản hồi tự động'),
  (2123, 'Sửa phản hồi tự động'), (2124, 'Xóa phản hồi tự động'), (2125, 'Xem menu WeChat'),
  (2126, 'Lưu menu WeChat'), (2127, 'Xóa menu WeChat'), (2128, 'Xem tin nhắn WeChat'), (2129, 'Gửi tin nhắn WeChat'),
  (2130, 'Quản lý email'), (2131, 'Tài khoản email'), (2132, 'Xem tài khoản email'), (2133, 'Thêm tài khoản email'),
  (2134, 'Sửa tài khoản email'), (2135, 'Xóa tài khoản email'), (2136, 'Mẫu email'), (2137, 'Xem mẫu email'),
  (2138, 'Thêm mẫu email'), (2139, 'Sửa mẫu email'), (2140, 'Xóa mẫu email'), (2141, 'Nhật ký email'),
  (2142, 'Xem nhật ký email'), (2143, 'Gửi email thử'), (2144, 'Thông báo nội bộ'), (2145, 'Quản lý mẫu'),
  (2146, 'Xem mẫu thông báo nội bộ'), (2147, 'Thêm mẫu thông báo nội bộ'), (2148, 'Sửa mẫu thông báo nội bộ'),
  (2149, 'Xóa mẫu thông báo nội bộ'), (2150, 'Gửi thông báo thử'), (2151, 'Lịch sử thông báo'),
  (2152, 'Xem thông báo nội bộ'), (2162, 'Tùy chọn món'), (2163, 'Xem tùy chọn món'), (2164, 'Thêm tùy chọn món'),
  (2165, 'Sửa tùy chọn món'), (2166, 'Xóa tùy chọn món'), (2167, 'Xuất dữ liệu tùy chọn món'), (2168, 'Quản lý món'),
  (2169, 'Xem món'), (2170, 'Thêm món'), (2171, 'Sửa món'), (2172, 'Xóa món'), (2173, 'Xuất dữ liệu món'),
  (2174, 'Thực đơn'), (2175, 'Đơn hàng'), (2176, 'Khách hàng'), (2183, 'Người dùng'), (2184, 'Xem khách hàng'),
  (2185, 'Thêm khách hàng'), (2186, 'Sửa khách hàng'), (2187, 'Xóa khách hàng'), (2188, 'Xuất dữ liệu khách hàng'),
  (2207, 'Quản lý đơn'), (2208, 'Xem đơn hàng'), (2209, 'Thêm đơn hàng'), (2210, 'Sửa đơn hàng'),
  (2211, 'Xóa đơn hàng'), (2212, 'Xuất dữ liệu đơn hàng'), (2213, 'Địa chỉ thành viên'),
  (2214, 'Xem địa chỉ khách hàng'), (2215, 'Thêm địa chỉ khách hàng'), (2216, 'Sửa địa chỉ khách hàng'),
  (2217, 'Xóa địa chỉ khách hàng'), (2218, 'Xuất dữ liệu địa chỉ khách hàng'), (2231, 'Đơn vị vận chuyển'),
  (2232, 'Xem đơn vị vận chuyển'), (2233, 'Thêm đơn vị vận chuyển'), (2234, 'Sửa đơn vị vận chuyển'),
  (2235, 'Xóa đơn vị vận chuyển'), (2236, 'Xuất dữ liệu đơn vị vận chuyển'), (2237, 'Cấu hình kênh thanh toán'),
  (2238, 'Xem cấu hình kênh thanh toán'), (2239, 'Thêm cấu hình kênh thanh toán'),
  (2240, 'Sửa cấu hình kênh thanh toán'), (2241, 'Xóa cấu hình kênh thanh toán'),
  (2242, 'Xuất dữ liệu cấu hình kênh thanh toán'), (2243, 'Giao hàng'), (2244, 'Cấu hình Kdniao'),
  (2257, 'Thông báo'), (2258, 'Mẫu tin WeChat'), (2259, 'Xem mẫu tin WeChat'), (2260, 'Thêm mẫu tin WeChat'),
  (2261, 'Sửa mẫu tin WeChat'), (2262, 'Xóa mẫu tin WeChat'), (2263, 'Xuất dữ liệu mẫu tin WeChat'),
  (2264, 'Chi nhánh'), (2265, 'Xem chi nhánh'), (2266, 'Thêm chi nhánh'), (2267, 'Sửa chi nhánh'),
  (2268, 'Xóa chi nhánh'), (2269, 'Xuất dữ liệu chi nhánh'), (2270, 'Ảnh quảng cáo'), (2271, 'Xem ảnh quảng cáo'),
  (2272, 'Thêm ảnh quảng cáo'), (2273, 'Sửa ảnh quảng cáo'), (2274, 'Xóa ảnh quảng cáo'),
  (2275, 'Xuất dữ liệu ảnh quảng cáo'), (2276, 'Dịch vụ'), (2277, 'Xem dịch vụ'), (2278, 'Thêm dịch vụ'),
  (2279, 'Sửa dịch vụ'), (2280, 'Xóa dịch vụ'), (2281, 'Xuất dữ liệu dịch vụ'), (2288, 'Mã ưu đãi'),
  (2289, 'Xem mã ưu đãi'), (2290, 'Thêm mã ưu đãi'), (2291, 'Sửa mã ưu đãi'), (2292, 'Xóa mã ưu đãi'),
  (2293, 'Xuất dữ liệu mã ưu đãi'), (2294, 'Quản lý đơn'), (2295, 'Xem đơn đổi điểm'), (2296, 'Thêm đơn đổi điểm'),
  (2297, 'Sửa đơn đổi điểm'), (2298, 'Xóa đơn đổi điểm'), (2299, 'Xuất dữ liệu đơn đổi điểm'), (2300, 'Quà đổi điểm'),
  (2301, 'Xem quà đổi điểm'), (2302, 'Thêm quà đổi điểm'), (2303, 'Sửa quà đổi điểm'), (2304, 'Xóa quà đổi điểm'),
  (2305, 'Xuất dữ liệu quà đổi điểm'), (2306, 'Đổi điểm'), (2307, 'Quầy pha chế');
UPDATE system_menu m JOIN release_menu_name n ON n.id = m.id SET m.name = n.name;

-- Chỉ hiện các mục quán dùng. Mã ưu đãi, Khách hàng và Đổi điểm ẩn vì luồng khách thành viên chưa mở bán.
-- Mục ẩn vẫn còn quyền và đường dẫn.
DROP TEMPORARY TABLE IF EXISTS release_menu_visible;
CREATE TEMPORARY TABLE release_menu_visible (id BIGINT PRIMARY KEY, sort INT NULL, icon VARCHAR(100) NOT NULL)
  DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
INSERT INTO release_menu_visible
WITH RECURSIVE wanted AS (
    SELECT '/mall' AS route_path, 10 AS sort, 'ep:shopping-bag' AS icon
    UNION ALL SELECT '/mall/order', 10, 'ep:tickets'
    UNION ALL SELECT '/mall/order/store-order', NULL, 'ep:document'
    UNION ALL SELECT '/mall/order/store-order-work', NULL, 'ep:coffee-cup'
    UNION ALL SELECT '/mall/product', 20, 'ep:memo'
    UNION ALL SELECT '/mall/product/category', NULL, 'ep:folder'
    UNION ALL SELECT '/mall/product/store-product-rule', NULL, 'ep:operation'
    UNION ALL SELECT '/mall/product/store-product', NULL, 'ep:milk-tea'
    UNION ALL SELECT '/mall/shop', 30, 'ep:shop'
    UNION ALL SELECT '/system', 30, 'ep:setting'
    UNION ALL SELECT '/system/user', NULL, 'ep:user'
    UNION ALL SELECT '/system/role', NULL, 'ep:key'
), kept AS (
    SELECT m.id, w.route_path, w.sort, w.icon
    FROM system_menu m JOIN wanted w ON w.route_path = m.path
    WHERE m.parent_id = 0 AND m.type = 1
    UNION ALL
    SELECT m.id, w.route_path, w.sort, w.icon
    FROM kept parent JOIN system_menu m ON m.parent_id = parent.id AND m.type IN (1, 2)
    JOIN wanted w ON w.route_path = CONCAT(parent.route_path, '/', m.path)
)
SELECT id, sort, icon FROM kept;
UPDATE system_menu m LEFT JOIN release_menu_visible v ON v.id = m.id
SET m.visible = IF(v.id IS NULL, 0, 1), m.sort = COALESCE(v.sort, m.sort), m.icon = COALESCE(v.icon, m.icon)
WHERE m.type IN (1, 2);

-- ---------------------------------------------------------------------------------------------------------------------
-- 6. Từ điển. Xóa các nhóm không còn màn hình nào dùng, đặt nhãn tiếng Việt cho phần còn lại.
-- ---------------------------------------------------------------------------------------------------------------------
DROP TEMPORARY TABLE IF EXISTS release_dict_type;
CREATE TEMPORARY TABLE release_dict_type (id BIGINT PRIMARY KEY, name VARCHAR(100) NOT NULL)
  DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
INSERT INTO release_dict_type VALUES
  (1, 'Giới tính'), (6, 'Loại cấu hình'), (7, 'Loại thông báo hệ thống'), (10, 'Trạng thái hoạt động'),
  (11, 'Có hoặc không'), (104, 'Kết quả đăng nhập'), (106, 'Mẫu sinh mã'), (107, 'Trạng thái tác vụ định kỳ'),
  (108, 'Trạng thái nhật ký tác vụ'), (109, 'Loại người dùng'), (110, 'Trạng thái xử lý lỗi API'), (111, 'Kênh SMS'),
  (112, 'Loại mẫu SMS'), (113, 'Trạng thái gửi SMS'), (114, 'Trạng thái nhận SMS'), (116, 'Loại nhật ký đăng nhập'),
  (144, 'Nơi dùng mã đã sinh'), (145, 'Loại vai trò'), (146, 'Nơi lưu tệp'), (147, 'Cách cấp quyền OAuth2'),
  (164, 'Cách khớp từ khóa WeChat'), (165, 'Loại tin nhắn WeChat'), (166, 'Trạng thái gửi email'),
  (167, 'Loại mẫu thông báo nội bộ'), (168, 'Giao diện của mã đã sinh');

DROP TEMPORARY TABLE IF EXISTS release_dict_label;
CREATE TEMPORARY TABLE release_dict_label (id BIGINT PRIMARY KEY, label VARCHAR(100) NOT NULL)
  DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
INSERT INTO release_dict_label VALUES
  (1, 'Nam'), (2, 'Nữ'), (8, 'Đang hoạt động'), (9, 'Tạm dừng'), (12, 'Có sẵn'), (13, 'Tùy chỉnh'), (14, 'Thông báo'),
  (15, 'Thông báo chung'), (27, 'Đang hoạt động'), (28, 'Ngừng hoạt động'), (29, 'Thư mục'), (30, 'Menu'),
  (31, 'Nút'), (32, 'Có sẵn'), (33, 'Tùy chỉnh'), (34, 'Toàn bộ dữ liệu'), (35, 'Bộ phận được chọn'),
  (36, 'Bộ phận của tôi'), (37, 'Bộ phận của tôi và các bộ phận trực thuộc'), (38, 'Chỉ dữ liệu của tôi'),
  (39, 'Thành công'), (40, 'Sai tên đăng nhập hoặc mật khẩu'), (41, 'Tài khoản đã bị khóa'),
  (42, 'Mã xác minh không tồn tại'), (43, 'Mã xác minh không đúng'), (44, 'Lỗi không xác định'), (45, 'Có'),
  (46, 'Không'), (50, 'Bảng đơn (CRUD)'), (51, 'Bảng cây (CRUD)'), (53, 'Đang khởi tạo'), (57, 'Đang chạy'),
  (58, 'Thành công'), (59, 'Thất bại'), (60, 'Thành viên'), (61, 'Quản trị viên'), (62, 'Chưa xử lý'),
  (63, 'Đã xử lý'), (64, 'Đã bỏ qua'), (66, 'Alibaba Cloud'), (67, 'Mã xác minh'), (68, 'Thông báo'),
  (69, 'Tiếp thị'), (70, 'Đang khởi tạo'), (71, 'Gửi thành công'), (72, 'Gửi thất bại'), (73, 'Không gửi'),
  (74, 'Đang chờ kết quả'), (75, 'Nhận thành công'), (76, 'Nhận thất bại'), (77, 'Chạy thử (DingTalk)'),
  (80, 'Đăng nhập bằng tài khoản'), (81, 'Đăng nhập qua mạng xã hội'), (83, 'Tự đăng xuất'),
  (85, 'Bị buộc đăng xuất'), (1145, 'Trang quản trị'), (1146, 'Ứng dụng người dùng'), (1150, 'Cơ sở dữ liệu'),
  (1151, 'Ổ đĩa cục bộ'), (1152, 'Máy chủ FTP'), (1153, 'Máy chủ SFTP'), (1154, 'Lưu trữ đối tượng S3'),
  (1155, 'Đăng nhập bằng SMS'), (1156, 'password'), (1157, 'authorization_code'), (1158, 'implicit'),
  (1159, 'client_credentials'), (1160, 'refresh_token'), (1211, 'Khớp chính xác'), (1212, 'Khớp một phần'),
  (1213, 'Văn bản'), (1214, 'Ảnh'), (1215, 'Âm thanh'), (1216, 'Video'), (1217, 'Video ngắn'), (1218, 'Bài viết'),
  (1219, 'Nhạc'), (1220, 'Vị trí'), (1221, 'Liên kết'), (1222, 'Sự kiện'), (1223, 'Đang khởi tạo'),
  (1224, 'Gửi thành công'), (1225, 'Gửi thất bại'), (1226, 'Không gửi'), (1227, 'Thông báo chung'),
  (1228, 'Tin hệ thống'), (1232, 'Mẫu chuẩn Vue 3 Element Plus');

DELETE t FROM system_dict_type t LEFT JOIN release_dict_type n ON n.id = t.id WHERE n.id IS NULL;
DELETE d FROM system_dict_data d LEFT JOIN release_dict_label n ON n.id = d.id WHERE n.id IS NULL;
UPDATE system_dict_type t JOIN release_dict_type n ON n.id = t.id SET t.name = n.name, t.remark = '';
UPDATE system_dict_data d JOIN release_dict_label n ON n.id = d.id SET d.label = n.label, d.remark = '';
-- Dữ liệu gốc tắt lựa chọn "Nữ" trong biểu mẫu nhân viên.
UPDATE system_dict_data SET status = 0 WHERE dict_type = 'system_user_sex';

-- ---------------------------------------------------------------------------------------------------------------------
-- 7. Vai trò có sẵn. Chi nhánh mà nhân viên thấy do ô "Nhân viên của chi nhánh" quyết định.
--    Phạm vi dữ liệu 5 (chỉ dữ liệu của tôi) chỉ áp dụng cho danh sách nhân viên và phòng ban.
-- ---------------------------------------------------------------------------------------------------------------------
DELETE FROM system_role_menu;
DELETE FROM system_role WHERE id <> 1;
UPDATE system_role SET name = 'Quản trị hệ thống', remark = 'Chủ quán, toàn quyền ở mọi chi nhánh' WHERE id = 1;
INSERT INTO system_role (id, name, code, sort, data_scope, status, type, remark, creator, updater, tenant_id)
VALUES
  (2, 'Quản lý chi nhánh', 'shop_manager', 2, 5, 0, 2, 'Đơn, thu tiền, pha chế, thực đơn, bàn và QR của một chi nhánh', '1', '1', 1),
  (3, 'Thu ngân', 'shop_cashier', 3, 5, 0, 2, 'Tạo đơn tại quầy, thu tiền, hủy đơn và đối soát ca', '1', '1', 1),
  (4, 'Pha chế', 'shop_barista', 4, 5, 0, 2, 'Hàng đợi pha chế và tem từng ly', '1', '1', 1);

DROP TEMPORARY TABLE IF EXISTS release_role_grant;
CREATE TEMPORARY TABLE release_role_grant (
  role_id BIGINT NOT NULL,
  page VARCHAR(100) NULL,       -- system_menu.component_name
  permission VARCHAR(100) NULL  -- system_menu.permission
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
INSERT INTO release_role_grant (role_id, page) VALUES
  (2, 'StoreOrder'), (2, 'StoreOrderWork'), (2, 'ProductCategory'), (2, 'StoreProductRule'), (2, 'StoreProduct'), (2, 'StoreShop'),
  (3, 'StoreOrder'),
  (4, 'StoreOrderWork');
INSERT INTO release_role_grant (role_id, permission) VALUES
  (2, 'order:store-order:query'), (2, 'order:store-order:export'), (2, 'order:store-order:guest-prepare'),
  (2, 'order:store-order:guest-cash'), (2, 'order:store-order:guest-cancel'), (2, 'order:store-order:counter-create'),
  (2, 'product:category:query'), (2, 'product:category:create'), (2, 'product:category:update'), (2, 'product:category:delete'),
  (2, 'shop:store-product:query'), (2, 'shop:store-product:create'), (2, 'shop:store-product:update'),
  (2, 'shop:store-product:delete'), (2, 'shop:store-product:export'),
  (2, 'shop:store-product-rule:query'), (2, 'shop:store-product-rule:create'), (2, 'shop:store-product-rule:update'),
  (2, 'store:shop:query'), (2, 'store:shop:update'),
  (3, 'order:store-order:query'), (3, 'order:store-order:guest-cash'), (3, 'order:store-order:guest-cancel'),
  (3, 'order:store-order:counter-create'),
  (4, 'order:store-order:query'), (4, 'order:store-order:guest-prepare');

-- Trang cần đủ thư mục cha để hiện trên thanh bên. Nút không kéo theo trang chứa nó.
INSERT INTO system_role_menu (role_id, menu_id, creator, updater, tenant_id)
WITH RECURSIVE pages AS (
    SELECT g.role_id, m.id, m.parent_id
    FROM release_role_grant g JOIN system_menu m ON m.component_name = g.page AND m.type = 2 AND m.deleted = 0
    UNION
    SELECT p.role_id, m.id, m.parent_id FROM pages p JOIN system_menu m ON m.id = p.parent_id AND m.deleted = 0
)
SELECT role_id, id, '1', '1', 1 FROM pages ORDER BY role_id, id;
INSERT INTO system_role_menu (role_id, menu_id, creator, updater, tenant_id)
SELECT g.role_id, m.id, '1', '1', 1
FROM release_role_grant g JOIN system_menu m ON m.permission = g.permission AND m.deleted = 0
ORDER BY g.role_id, m.id;

CALL release_01_after();
COMMIT;

-- Số gọi món của đơn đầu tiên là 1. ALTER TABLE tự COMMIT nên đặt sau giao dịch.
ALTER TABLE yshop_order_number AUTO_INCREMENT = 1;

DROP TEMPORARY TABLE release_menu_name, release_menu_visible, release_dict_type, release_dict_label, release_role_grant;
DROP PROCEDURE release_01_before;
DROP PROCEDURE release_01_after;

SELECT 'Đã chuẩn bị xong cơ sở dữ liệu cho quán mới.' AS ket_qua;
