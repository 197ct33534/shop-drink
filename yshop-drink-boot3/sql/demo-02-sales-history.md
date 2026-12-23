# Lịch sử bán hàng cho Tiệm Trà Nhà Gạo

Bộ dữ liệu dành cho chi nhánh `91001`, dùng để trình diễn bảng theo dõi doanh thu, danh sách đơn, đối soát ca và xuất Excel trên MySQL 8.4.

## Nạp dữ liệu

1. Chọn schema thử nghiệm đã nạp seed, các migration và fixture Việt Nam theo [hướng dẫn Docker](../script/docker/Docker-HOWTO.md) và [README](../../README.md). Lịch sử cần bộ SKU từ `vn-local-fixture.sql`, `vnd-06-multi-topping-fixture.sql` và `vn-catalog-refresh-fixture.sql`, cùng bốn bàn đang bật từ `vn-demo-tables.sql`. Áp dụng xong các migration QR, ORD, VND, POS, PAY, PRN và DEL trước khi mở Admin.
2. Trong thư mục `yshop-drink-boot3/sql`, chạy lệnh sau để nạp lịch sử. Thay tên tài khoản và schema nếu cấu hình của bạn khác. MySQL sẽ hỏi mật khẩu.

   ```powershell
   mysql --batch --default-character-set=utf8mb4 -u demo_user -p yshop-drink-vn-fixture -e "source demo-02-sales-history.sql"
   ```

3. Trong Admin, chọn **Tiệm Trà Nhà Gạo**. Lọc danh sách đơn hoặc Excel theo ngày tạo hoặc ngày thu. Trong **Đối soát ca**, chọn một khoảng tối đa 24 giờ theo giờ Việt Nam. Bật `YSHOP_GUEST_VIETQR_MODE=simulated` để báo cáo hiển thị phần VietQR mô phỏng.

Chạy ở chế độ batch và tránh tùy chọn `--force` để MySQL dừng ở lỗi đầu tiên. Nếu lỗi báo thiếu chi nhánh, bàn hoặc SKU, kiểm tra thứ tự nạp fixture ở bước 1. Script kiểm tra điều kiện này trước khi dọn lịch sử của lần trước.

## Số liệu dự kiến

Trong 14 ngày trọn vẹn đến hết hôm qua, quán có **784 đơn**, tổng thu **61.636.000 ₫**, hoàn **193.000 ₫** và thu ròng **61.443.000 ₫**.

- Hôm nay dùng cùng lịch bán theo thứ trong tuần. Chỉ lấy đơn đã qua hơn 10 phút kể từ lúc đặt, kể cả đơn hoàn tiền theo lịch.
- Mỗi đơn có 1–4 ly. Trà sữa Hồng Trà và cà phê sữa đá bán chạy nhất. Nếu đã nạp `demo-03-2-shop-menu.sql`, lịch sử dùng thêm món và lựa chọn đường, đá mới.
- Đơn tiền mặt bị hủy trước khi pha có cả bút toán thu và hoàn đủ. Khi đối chiếu Excel với sổ ca, trừ tiền đã hoàn khỏi tổng thu.
- Đơn hoàn thành có nhật ký pha chế và một tem đã xác nhận in cho mỗi ly. Dữ liệu tem mô phỏng hai bước nhận lượt in và xác nhận in. Số lượng tồn kho và bộ đếm bán hàng của danh mục giữ theo fixture để vẫn có thể đặt món trực tiếp trong buổi demo.

Mốc giờ được tính từ đồng hồ máy chủ quy đổi sang UTC+07:00. Mỗi lần nạp thay bộ lịch sử trong một giao dịch. Với cùng ngày, cùng các mốc đã qua và cùng danh sách SKU và giá, số đơn và số tiền sẽ giống nhau. ID nội bộ và số nhận món do MySQL cấp lại.

Từ thư mục gốc, chạy `.\demo\reset-demo-data.ps1 -SalesOnly` để chỉ làm mới lịch sử bán hàng.

## Dọn lịch sử

Chạy lệnh sau trong cùng schema và thư mục.

```powershell
mysql --batch --default-character-set=utf8mb4 -u demo_user -p yshop-drink-vn-fixture -e "source demo-02-sales-history-cleanup.sql"
```

Script nhận diện đơn mẫu bằng hai dấu băm trên mã đơn trong chi nhánh `91001`, rồi dọn các dòng con theo ID đơn. Có thể chạy lệnh dọn nhiều lần hoặc nạp lại bất cứ lúc nào bằng lệnh ở trên.
