-- DEL-02: cấu hình tuyến giao giả lập cho fixture Việt Nam đã nhập.
-- Phạm vi là chi nhánh mẫu tại tọa độ gốc; API báo giá lưu cờ chế độ riêng.
UPDATE yshop_store_shop
SET distance = 3, delivery_price = 15000, min_price = 35000
WHERE DATABASE() = 'yshop-drink-vn-fixture'
  AND id = 91001 AND lat = '10.776890' AND lng = '106.700980'
  AND distance = 0 AND delivery_price = 0 AND min_price = 0;
