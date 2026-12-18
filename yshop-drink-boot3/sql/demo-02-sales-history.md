# Lịch sử bán hàng cho Quán mẫu Sài Gòn

Bộ dữ liệu dành cho chi nhánh `91001`, dùng để trình diễn bảng theo dõi doanh thu, danh sách đơn, đối soát ca và xuất Excel trên MySQL 8.4.

## Nạp dữ liệu

1. Chọn schema thử nghiệm đã nạp seed, các migration và fixture Việt Nam theo [hướng dẫn Docker](../script/docker/Docker-HOWTO.md) và [README](../../README.md). Lịch sử cần bộ SKU từ `vn-local-fixture.sql`, `vnd-06-multi-topping-fixture.sql` và `vn-catalog-refresh-fixture.sql`, cùng bốn bàn đang bật từ `vn-demo-tables.sql`. Áp dụng xong các migration QR, ORD, VND, POS, PAY, PRN và DEL trước khi mở Admin.
2. Trong thư mục `yshop-drink-boot3/sql`, chạy lệnh sau để nạp lịch sử. Thay tên tài khoản và schema nếu cấu hình của bạn khác. MySQL sẽ hỏi mật khẩu.

   ```powershell
   mysql --batch --default-character-set=utf8mb4 -u demo_user -p yshop-drink-vn-fixture -e "source demo-02-sales-history.sql"
   ```

3. Trong Admin, chọn **Quán mẫu Sài Gòn**. Lọc danh sách đơn hoặc Excel theo ngày tạo hoặc ngày thu. Trong **Đối soát ca**, chọn một khoảng tối đa 24 giờ theo giờ Việt Nam. Bật `YSHOP_GUEST_VIETQR_MODE=simulated` để báo cáo hiển thị phần VietQR mô phỏng.

Chạy ở chế độ batch và tránh tùy chọn `--force` để MySQL dừng ở lỗi đầu tiên. Nếu lỗi báo thiếu chi nhánh, bàn hoặc SKU, kiểm tra thứ tự nạp fixture ở bước 1. Script kiểm tra điều kiện này trước khi dọn lịch sử của lần trước.

## Số liệu dự kiến

- 784 đơn trong 14 ngày trọn vẹn tính đến hết hôm qua. Mỗi ngày thường có 35–60 đơn, cuối tuần có 60–90 đơn. Hôm nay có tối đa 6 đơn, xuất hiện dần sau 07:12, 07:33, 07:55, 08:23, 08:50 và 11:25 theo giờ Việt Nam. Các mốc này chừa đủ thời gian cho cả pha chế và thanh toán.
- Khoảng 1.500 ly, mỗi đơn 1–4 ly. Trà sữa Hồng Trà và cà phê sữa đá bán nhiều nhất. Khách rải đều ở Bàn 01 đến Bàn 04, đông vào 07:00–09:00, 11:00–13:00, 15:00–17:00 và 19:00–21:00.
- Với giá fixture, 14 ngày trọn vẹn có tổng thu **59.486.000 ₫** và thu ròng **59.296.000 ₫** sau **190.000 ₫** hoàn tiền. Khoảng 2/3 số đơn trả tiền mặt và 1/3 trả VietQR mô phỏng. Khi đủ sáu đơn hôm nay, tổng thu cả bộ là **59.820.000 ₫**.
- Ba đơn được thu tiền mặt rồi hủy trước khi pha, mỗi đơn có một bút toán thu và một bút toán hoàn đủ. Đơn VietQR có một yêu cầu và một sự kiện tất toán mô phỏng. Khi đối chiếu Excel với sổ ca, lấy tổng thực thu trừ tổng đã hoàn để tính thu ròng. Ba đơn đã hoàn vẫn giữ số tiền thu ban đầu và ngày thu trong dữ liệu xuất.
- Đơn hoàn thành có nhật ký pha chế và một tem đã xác nhận in cho mỗi ly. Dữ liệu tem mô phỏng hai bước nhận lượt in và xác nhận in. Số lượng tồn kho và bộ đếm bán hàng của danh mục giữ theo fixture để vẫn có thể đặt món trực tiếp trong buổi demo.

Mốc giờ được tính từ đồng hồ máy chủ quy đổi sang UTC+07:00. Mỗi lần nạp thay bộ lịch sử trong một giao dịch. Với cùng ngày, cùng các mốc đã qua và cùng giá SKU, số đơn và số tiền sẽ giống nhau. ID nội bộ và số nhận món do MySQL cấp lại.

## Dọn lịch sử

Chạy lệnh sau trong cùng schema và thư mục.

```powershell
mysql --batch --default-character-set=utf8mb4 -u demo_user -p yshop-drink-vn-fixture -e "source demo-02-sales-history-cleanup.sql"
```

Script nhận diện đơn mẫu bằng hai dấu băm trên mã đơn trong chi nhánh `91001`, rồi dọn các dòng con theo ID đơn. Ghi chú **Lịch sử bán hàng mẫu** giúp nhận ra dữ liệu khi xem đơn. Có thể chạy lệnh dọn nhiều lần hoặc nạp lại bất cứ lúc nào bằng lệnh ở trên.
