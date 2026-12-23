-- Nhân viên, phòng ban và khách thành viên hư cấu. Số 095 là đầu số không còn cấp.
SET NAMES utf8mb4 COLLATE utf8mb4_unicode_ci;
START TRANSACTION;

SET @gao_people = EXISTS (
    SELECT 1 FROM yshop_store_shop
    WHERE id = 91001 AND BINARY admin_id = '91001,91002' AND deleted = 0
);

-- Giữ tên đơn vị đăng nhập vì Admin tìm tenant theo tên.
UPDATE system_users SET nickname = 'Nguyễn Minh Anh', remark = 'Chủ quán', email = '', mobile = '0954836201'
WHERE @gao_people AND id = 1 AND username = 'admin' AND BINARY nickname = 'yshop';
UPDATE system_users SET nickname = 'Võ Ngọc Thư', remark = 'Phụ trách khách hàng', email = '', mobile = '0957183642'
WHERE @gao_people AND id = 100 AND username = 'yshop' AND BINARY nickname = 'yixiang';
UPDATE system_users SET nickname = 'Đặng Hoài Nam', remark = 'Quản lý cửa hàng', email = '', mobile = '0952965137'
WHERE @gao_people AND id = 126 AND username = 'yixiang001' AND BINARY nickname = '意向餐饮管理员';
UPDATE system_users SET nickname = 'Trần Thu Hà', remark = 'Thu ngân', email = '', mobile = '0956138247'
WHERE @gao_people AND id = 91001 AND username = 'vncashier' AND BINARY nickname = 'Thu ngân quán mẫu';
UPDATE system_users SET nickname = 'Lê Quốc Bảo', remark = 'Pha chế', email = '', mobile = '0957329518'
WHERE @gao_people AND id = 91002 AND username = 'vnbarista' AND BINARY nickname = 'Pha chế quán mẫu';

UPDATE system_dept SET name = 'Tiệm Trà Nhà Gạo', phone = '', email = ''
WHERE @gao_people AND id = 100 AND BINARY name = 'yshop公司';
UPDATE system_dept SET name = 'Cửa hàng Bình Thạnh', phone = '', email = ''
WHERE @gao_people AND id = 101 AND BINARY name = '深圳总公司';
UPDATE system_dept SET name = 'Văn phòng điều hành', phone = '', email = ''
WHERE @gao_people AND id = 102 AND BINARY name = '长沙分公司';
UPDATE system_dept SET name = 'Quản lý cửa hàng', phone = '', email = ''
WHERE @gao_people AND id = 103 AND BINARY name = '研发部门';
UPDATE system_dept SET name = 'Chăm sóc khách hàng', phone = '', email = ''
WHERE @gao_people AND id = 104 AND BINARY name = '市场部门';
UPDATE system_dept SET name = 'Quầy pha chế', phone = '', email = ''
WHERE @gao_people AND id = 105 AND BINARY name = '测试部门';
UPDATE system_dept SET name = 'Quầy thu ngân', phone = '', email = ''
WHERE @gao_people AND id = 106 AND BINARY name = '财务部门';
UPDATE system_dept SET name = 'Kho nguyên liệu', phone = '', email = ''
WHERE @gao_people AND id = 107 AND BINARY name = '运维部门';
UPDATE system_dept SET name = 'Phát triển cửa hàng', phone = '', email = ''
WHERE @gao_people AND id = 108 AND BINARY name = '市场部门';
UPDATE system_dept SET name = 'Kế toán', phone = '', email = ''
WHERE @gao_people AND id = 109 AND BINARY name = '财务部门';
UPDATE system_dept SET name = 'Điều phối cửa hàng', phone = '', email = ''
WHERE @gao_people AND id = 110 AND BINARY name = '新部门';
UPDATE system_dept SET name = 'Ban điều hành', phone = '', email = ''
WHERE @gao_people AND id = 111 AND BINARY name = '顶级部门';
UPDATE system_post SET name = 'Chủ quán', remark = ''
WHERE @gao_people AND id = 1 AND BINARY name = '董事长';
UPDATE system_post SET name = 'Quản lý cửa hàng', remark = ''
WHERE @gao_people AND id = 2 AND BINARY name = '项目经理';
UPDATE system_post SET name = 'Nhân viên cửa hàng', remark = ''
WHERE @gao_people AND id = 4 AND BINARY name = '普通员工';
UPDATE system_role SET name = 'Quản trị hệ thống', remark = ''
WHERE @gao_people AND id = 1 AND BINARY name = '超级管理员';
UPDATE system_role SET name = 'Nhân viên cửa hàng', remark = ''
WHERE @gao_people AND id = 2 AND BINARY name = '门店角色';
UPDATE system_role SET name = 'Thu ngân', remark = ''
WHERE @gao_people AND id = 91001 AND BINARY name = 'Thu ngân thử nghiệm';
UPDATE system_role SET name = 'Pha chế', remark = ''
WHERE @gao_people AND id = 91002 AND BINARY name = 'Pha chế thử nghiệm';

-- Chỉ gán quầy khi vai trò vẫn có quyền xem toàn bộ dữ liệu.
UPDATE system_users u
JOIN system_user_role ur ON ur.user_id = u.id AND ur.role_id = u.id AND ur.deleted = 0
JOIN system_role r ON r.id = ur.role_id AND r.data_scope = 1 AND r.status = 0 AND r.deleted = 0
JOIN system_dept d ON d.id = IF(u.id = 91001, 106, 105) AND d.deleted = 0
SET u.dept_id = d.id
WHERE @gao_people AND u.dept_id IS NULL AND u.deleted = 0
  AND u.tenant_id = 1 AND ur.tenant_id = 1 AND r.tenant_id = 1 AND d.tenant_id = 1
  AND ((u.id = 91001 AND u.username = 'vncashier' AND r.code = 'vn_fixture_cashier')
    OR (u.id = 91002 AND u.username = 'vnbarista' AND r.code = 'vn_fixture_barista'));

-- Nhãn trên trang nhân viên và phân quyền.
UPDATE system_dict_data SET label = 'Nam'
WHERE @gao_people AND id = 1 AND BINARY label = '男';
UPDATE system_dict_data SET label = 'Nữ'
WHERE @gao_people AND id = 2 AND BINARY label = '女';
UPDATE system_dict_data SET label = 'Đang hoạt động'
WHERE @gao_people AND id = 27 AND BINARY label = '开启';
UPDATE system_dict_data SET label = 'Ngừng hoạt động'
WHERE @gao_people AND id = 28 AND BINARY label = '关闭';
UPDATE system_dict_data SET label = 'Có sẵn'
WHERE @gao_people AND id = 32 AND BINARY label = '内置';
UPDATE system_dict_data SET label = 'Tùy chỉnh'
WHERE @gao_people AND id = 33 AND BINARY label = '自定义';
UPDATE system_dict_data SET label = 'Toàn bộ dữ liệu'
WHERE @gao_people AND id = 34 AND BINARY label = '全部数据权限';
UPDATE system_dict_data SET label = 'Bộ phận được chọn'
WHERE @gao_people AND id = 35 AND BINARY label = '指定部门数据权限';
UPDATE system_dict_data SET label = 'Bộ phận của tôi'
WHERE @gao_people AND id = 36 AND BINARY label = '本部门数据权限';
UPDATE system_dict_data SET label = 'Bộ phận của tôi và các bộ phận trực thuộc'
WHERE @gao_people AND id = 37 AND BINARY label = '本部门及以下数据权限';
UPDATE system_dict_data SET label = 'Chỉ dữ liệu của tôi'
WHERE @gao_people AND id = 38 AND BINARY label = '仅本人数据权限';

-- Thông báo nội bộ.
UPDATE system_notice SET title = 'Báo cáo cuối ca', content = '<p>Đối chiếu tiền mặt và chuyển khoản trước khi bàn giao ca.</p>'
WHERE @gao_people AND id = 1 AND BINARY title IN ('B2C单商户微服务-统计报表功能正式发布！');
UPDATE system_notice SET title = 'Vệ sinh máy xay', content = '<p>Ca tối nhớ tháo cối, rửa sạch và để ráo trước khi đóng quán.</p>'
WHERE @gao_people AND id = 2 AND BINARY title IN ('618最后三天,你还不来', 'Lịch bảo trì thử nghiệm');
UPDATE system_notice SET title = 'Đặt món tại bàn', content = '<p>Khách quét mã QR trên bàn để chọn món. Thu ngân kiểm tra số bàn khi nhận đơn.</p>'
WHERE @gao_people AND id = 4 AND BINARY title IN ('YSHOP-PRO 预售开始啦', 'Hướng dẫn thử đặt món tại bàn');
UPDATE system_notify_message SET template_nickname = 'Nhà Gạo', template_content = 'Ca sáng đã mở quầy.', template_params = '{}'
WHERE @gao_people AND id IN (2, 3) AND BINARY template_content = '我是 1，我开始 2 了';
UPDATE system_notify_message SET template_nickname = 'Nhà Gạo', template_content = 'Chào mừng bạn đến với đội pha chế!', template_params = '{}'
WHERE @gao_people AND id IN (4) AND BINARY template_content = '你好，欢迎 哈哈 加入大家庭！';
UPDATE system_notify_message SET template_nickname = 'Nhà Gạo', template_content = 'Quầy pha chế đã nhận ca.', template_params = '{}'
WHERE @gao_people AND id IN (5, 6) AND BINARY template_content = '我是 芋艿，我开始 写代码 了';
UPDATE system_notify_message SET template_nickname = 'Nhà Gạo', template_content = 'Ca chiều đã mở quầy.', template_params = '{}'
WHERE @gao_people AND id IN (7) AND BINARY template_content = '我是 2，我开始 3 了';
UPDATE system_notify_message SET template_nickname = 'Nhà Gạo', template_content = 'Chào mừng bạn đến với Tiệm Trà Nhà Gạo!', template_params = '{}'
WHERE @gao_people AND id IN (8) AND BINARY template_content = '你好，欢迎 123 加入大家庭！';

-- Chỉ lập sổ và địa chỉ cho khách mới trong lần nạp này.
DROP TEMPORARY TABLE IF EXISTS gao_members;
CREATE TEMPORARY TABLE gao_members (
    id BIGINT PRIMARY KEY, full_name VARCHAR(32), phone CHAR(10) UNIQUE,
    days_ago INT, points INT, money_vnd INT, street VARCHAR(100), area VARCHAR(64)
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

INSERT INTO gao_members VALUES
    (91001, 'Trương Ngọc Hân', '0954812701', 89, 315, 200000, '42/17 Nguyễn Văn Đậu', 'Quận Bình Thạnh'),
    (91002, 'Phạm Đình Khải', '0955436015', 85, 85, 0, '183/6 Lê Quang Định', 'Quận Bình Thạnh'),
    (91003, 'Nguyễn Thảo Vy', '0956122303', 82, 420, 500000, '76/9 Phan Đăng Lưu', 'Quận Bình Thạnh'),
    (91004, 'Lâm Gia Hưng', '0956871565', 80, 120, 0, '12/31 Hoa Lan', 'Quận Phú Nhuận'),
    (91005, 'Võ Thị Cẩm Tú', '0957683801', 76, 0, 0, '208/5 Bạch Đằng', 'Quận Bình Thạnh'),
    (91006, 'Bùi Nhật Trường', '0958559011', 71, 230, 0, '51/18 Vạn Kiếp', 'Quận Bình Thạnh'),
    (91007, 'Hồ Như Quỳnh', '0959497195', 70, 75, 0, '92/7 Nguyễn Xí', 'Quận Bình Thạnh'),
    (91008, 'Trần Tấn Phúc', '0951498354', 67, 165, 100000, '125/14 Nơ Trang Long', 'Quận Bình Thạnh'),
    (91009, 'Đặng Phương Chi', '0952562486', 61, 250, 0, '38/22 Phan Xích Long', 'Quận Phú Nhuận'),
    (91010, 'Lê Đức Toàn', '0953689592', 60, 40, 0, '64/3 Hoàng Hoa Thám', 'Quận Bình Thạnh'),
    (91011, 'Huỳnh Bảo Trân', '0954879672', 58, 110, 0, '215/19 Điện Biên Phủ', 'Quận Bình Thạnh'),
    (91012, 'Đỗ Hải Đăng', '0956132726', 54, 65, 200000, '19/8 Đặng Văn Ngữ', 'Quận Phú Nhuận'),
    (91013, 'Hoàng Thu Giang', '0957448754', 51, 0, 0, '161/25 Xô Viết Nghệ Tĩnh', 'Quận Bình Thạnh'),
    (91014, 'Mai Anh Khoa', '0958827756', 49, 190, 0, '34/11 Trần Kế Xương', 'Quận Bình Thạnh'),
    (91015, 'Nguyễn Lệ Quyên', '0951269733', 43, 80, 0, NULL, NULL),
    (91016, 'Phan Thanh Tùng', '0952774683', 41, 125, 0, NULL, NULL),
    (91017, 'Tạ Minh Khuê', '0954342607', 39, 50, 0, NULL, NULL),
    (91018, 'Dương Công Vinh', '0955973505', 36, 0, 0, NULL, NULL),
    (91019, 'Đinh Thùy Dung', '0957667377', 31, 105, 0, NULL, NULL),
    (91020, 'Lý Quốc Thịnh', '0959424223', 30, 35, 0, NULL, NULL),
    (91021, 'Cao Mỹ Duyên', '0952244044', 27, 75, 100000, NULL, NULL),
    (91022, 'Vũ Hữu Nam', '0954126838', 22, 20, 0, NULL, NULL),
    (91023, 'Trịnh Ngân Hà', '0956072606', 21, 60, 0, NULL, NULL),
    (91024, 'Châu Minh Triết', '0958081348', 17, 0, 0, NULL, NULL),
    (91025, 'Lê Thị Kim Oanh', '0951153065', 15, 45, 0, NULL, NULL),
    (91026, 'Ngô Văn Thành', '0953287755', 12, 25, 0, NULL, NULL),
    (91027, 'Hà Khánh Linh', '0955485419', 9, 50, 0, NULL, NULL),
    (91028, 'Trần Đình Duy', '0957746057', 8, 0, 0, NULL, NULL),
    (91029, 'Nguyễn Thanh Lam', '0951069670', 6, 15, 0, NULL, NULL),
    (91030, 'Quách Tuấn Kiệt', '0953456256', 4, 10, 0, NULL, NULL),
    (91031, 'Phùng Mai Phương', '0955905816', 2, 0, 0, NULL, NULL),
    (91032, 'Đoàn Xuân Hải', '0958418350', 1, 0, 0, NULL, NULL);

DELETE g FROM gao_members g
WHERE NOT @gao_people OR EXISTS (
    SELECT 1 FROM yshop_user u
    WHERE u.id = g.id OR u.username = g.phone OR u.mobile = g.phone
);

-- Dấu ! không phải chuỗi băm BCrypt nên không thể xác thực bằng mật khẩu.
INSERT INTO yshop_user
    (id, username, password, real_name, nickname, avatar, mobile, create_time, update_time,
     now_money, integral, login_type, tenant_id)
SELECT id, phone, '!', full_name, full_name, '', phone, registered, registered,
       money_vnd, points, 'h5', 1
FROM (
    SELECT g.*, TIMESTAMP(DATE_SUB(CURDATE(), INTERVAL days_ago DAY),
        SEC_TO_TIME(28800 + MOD(id * 17389, 48600))) AS registered
    FROM gao_members g
) AS registrations
WHERE @gao_people;

INSERT INTO yshop_user_address
    (uid, real_name, phone, address, province, city, district, detail, is_default,
     create_time, update_time, tenant_id)
SELECT g.id, g.full_name, g.phone, CONCAT(g.street, ', ', g.area, ', TP. Hồ Chí Minh'),
       'TP. Hồ Chí Minh', 'TP. Hồ Chí Minh', g.area, g.street, 1,
       u.create_time, u.create_time, 1
FROM gao_members g JOIN yshop_user u ON u.id = g.id
WHERE @gao_people AND g.street IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM yshop_user_address a WHERE a.uid = g.id);

-- Số dư đầu kỳ, không gắn với đơn hàng.
INSERT INTO yshop_user_bill
    (uid, pm, title, category, type, number, balance, mark, create_time, update_time, tenant_id)
SELECT g.id, 1, 'Điểm thành viên', 'integral', 'system_add', g.points, g.points,
       'Ghi nhận điểm tích lũy tại quầy', u.create_time, u.create_time, 1
FROM gao_members g JOIN yshop_user u ON u.id = g.id
WHERE @gao_people AND g.points > 0;

INSERT INTO yshop_user_bill
    (uid, pm, title, category, type, number, balance, mark, create_time, update_time, tenant_id)
SELECT g.id, 1, 'Nạp tiền tại quầy', 'now_money', 'system_add', g.money_vnd, g.money_vnd,
       'Nạp vào tài khoản thành viên', u.create_time, u.create_time, 1
FROM gao_members g JOIN yshop_user u ON u.id = g.id
WHERE @gao_people AND g.money_vnd > 0;

DROP TEMPORARY TABLE gao_members;
COMMIT;
