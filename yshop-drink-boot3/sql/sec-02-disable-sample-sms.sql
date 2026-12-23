-- Kênh SMS mẫu DEBUG_DING_TALK gửi số điện thoại và mã OTP của khách tới robot DingTalk của bên khác.
-- Tắt kênh mẫu và xóa khóa đi kèm. Mã OTP vẫn được tạo và lưu trong system_sms_code, chỉ không gửi ra ngoài.
-- Chạy lại nhiều lần vẫn an toàn. Khởi động lại backend sau khi chạy.
-- Trước khi mở đăng nhập thành viên, thêm kênh SMS thật tại Quản lý SMS > Kênh SMS.
SET NAMES utf8mb4;

UPDATE system_sms_channel
SET status = 1, api_key = '', api_secret = NULL
WHERE code = 'DEBUG_DING_TALK';
