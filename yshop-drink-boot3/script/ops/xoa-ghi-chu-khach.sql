-- Xóa ghi chú khách đã nhập trong một đơn, khi khách yêu cầu xóa dữ liệu. Xem du-lieu-khach.md.
-- Giữ nguyên món, số tiền, thời gian và sổ thu. Tem và phiếu đã in, bản sao lưu cũ không thay đổi.
-- Chạy: mysql ... <cơ sở dữ liệu> -e "SET @ma_don='<mã đơn 32 ký tự>'; source xoa-ghi-chu-khach.sql"
-- Mã đơn nằm ở lịch sử đơn trong Admin. Chạy lại được.
SET @xoa_ghi_chu_id = (SELECT id FROM yshop_store_order
  WHERE order_id = CONVERT(@ma_don USING utf8mb4) COLLATE utf8mb4_unicode_ci AND uid = 0);

START TRANSACTION;
UPDATE yshop_store_order_cart_info
SET cart_info = JSON_REMOVE(cart_info, '$.note')
WHERE oid = @xoa_ghi_chu_id AND JSON_VALID(cart_info) AND JSON_CONTAINS_PATH(cart_info, 'one', '$.note');
SET @xoa_ghi_chu_mon = ROW_COUNT();
UPDATE yshop_store_guest_label_job SET note = NULL WHERE order_id = @xoa_ghi_chu_id AND note IS NOT NULL;
SET @xoa_ghi_chu_tem = ROW_COUNT();
COMMIT;

SELECT IF(@xoa_ghi_chu_id IS NULL, 'Không tìm thấy đơn', 'Đã xóa ghi chú') AS ket_qua,
       @xoa_ghi_chu_mon AS so_mon, @xoa_ghi_chu_tem AS so_tem;
