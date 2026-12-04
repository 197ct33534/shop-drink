-- Chỉ dùng trên fixture Việt Nam đã nhập seed gốc.
-- So cả tiêu đề lẫn nội dung để giữ lại các thông báo đã được sửa.
SET NAMES utf8mb4;

START TRANSACTION;

UPDATE system_notice
SET title = 'Báo cáo bán hàng',
    content = '<p>Xem tổng quan đơn hàng và đối soát thu ngân theo ca.</p>',
    update_time = update_time
WHERE DATABASE() = 'yshop-drink-vn-fixture'
  AND id = 1 AND tenant_id = 1 AND deleted = b'0'
  AND BINARY title = 'B2C单商户微服务-统计报表功能正式发布！'
  AND BINARY content = '<p>新版本内容133</p>';

UPDATE system_notice
SET title = 'Lịch bảo trì thử nghiệm',
    content = '<p>Thông báo mẫu dùng để thử hiển thị tại trang tổng quan.</p>',
    update_time = update_time
WHERE DATABASE() = 'yshop-drink-vn-fixture'
  AND id = 2 AND tenant_id = 1 AND deleted = b'0'
  AND BINARY title = '618最后三天,你还不来'
  AND BINARY content = '<p><img src=\"http://test.yshop.iocoder.cn/b7cb3cf49b4b3258bf7309a09dd2f4e5.jpg\">维护内容</p>';

UPDATE system_notice
SET title = 'Hướng dẫn thử đặt món tại bàn',
    content = '<p>Quét QR trên bàn, chọn món và kiểm tra đơn ở quầy.</p>',
    update_time = update_time
WHERE DATABASE() = 'yshop-drink-vn-fixture'
  AND id = 4 AND tenant_id = 121 AND deleted = b'0'
  AND BINARY title = 'YSHOP-PRO 预售开始啦'
  AND BINARY content = '<p>哈哈哈哈123</p>';

COMMIT;
