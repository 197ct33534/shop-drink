# Checklist trước demo và nhắn Zalo sau buổi gặp

## Trước khi đến quán

- [ ] Sạc pin laptop và điện thoại. Mang sạc, pin dự phòng và thẻ QR dự phòng.
- [ ] Kiểm tra Wi-Fi và phương án phát 4G. Dùng điện thoại thật quét QR để kiểm tra địa chỉ H5 và kết nối API. Khi đổi mạng, thử lại địa chỉ trên QR trước khi gặp khách.
- [ ] Từ thư mục gốc, làm mới doanh số tới hôm nay rồi mở demo. Lệnh đầu chỉ thay lịch sử bán hàng mẫu và đưa các bàn đã phục vụ xong về trống. Nếu lỗi, dừng và đọc thông báo.
  
  ```powershell
  .\demo\reset-demo-data.ps1 -SalesOnly
  .\demo\start-demo.ps1
  ```

  Chỉ đặt lại toàn bộ dữ liệu mẫu khi thực đơn hoặc bàn đã bị sửa: chạy `.\demo\reset-demo-data.ps1 -DryRun` để xem danh sách tệp SQL và tên schema, rồi chạy lại không có `-DryRun`.

- [ ] Nếu `start-demo.ps1` báo schema thiếu cột, sao lưu rồi chạy các tệp được nêu tên trong `yshop-drink-boot3/sql` theo thứ tự, mỗi tệp một lần (xem [hướng dẫn demo](../README.md)).
- [ ] Điền tên và số Zalo vào `one-pager.html`, mở bằng trình duyệt rồi **In** → **Lưu dưới dạng PDF**. Gửi khách tệp PDF, vì tệp HTML gửi riêng sẽ mất định dạng.
- [ ] Trong Admin, mở **Chi nhánh** → **Tiệm Trà Nhà Gạo** → **Bàn & QR**. Với **Bàn 01** đến **Bàn 04**, chọn **Xem QR** → **Tải ảnh PNG** và lưu theo [hướng dẫn đặt ảnh](qr/README.md). Mở [mẫu thẻ QR dựng bàn](the-qr-ban.html), in một mặt A4 dọc ở tỷ lệ 100%, cắt theo viền liền rồi gấp theo nét đứt. Quét từng thẻ và đối chiếu tên bàn trên điện thoại.
- [ ] Đăng nhập trước. Kiểm tra tài khoản quầy thấy **Hàng chờ pha chế** và **Tem từng ly**, tài khoản thu ngân có **Bán tại quầy**, **Sơ đồ bàn** và **Đối soát ca**, tài khoản chủ quán xem được **Trang chủ** của chi nhánh mẫu.
- [ ] Bằng tài khoản thu ngân, vào **Quản lý đơn → Đối soát ca**, nhập tiền đầu ca (ví dụ 500.000 ₫) rồi bấm **Mở ca**. Khoản thu trong buổi demo sẽ nằm trong ca này.
- [ ] Để sẵn một đơn **Bàn 02** có ba ly, chưa thu, cho cảnh tách tiền và hoàn món. Đơn một ly hoặc trả bằng VietQR mô phỏng không có nút **Hoàn món**.
- [ ] Chạy một đơn thử từ QR đến quầy. So tùy chọn và ghi chú, bắt đầu pha, lưu tem PDF, ghi nhận thu tiền mặt mẫu, xem **Tiền phải có trong két** tăng đúng số vừa thu. Ghi lại con số này trước lượt demo.
- [ ] Diễn tập cảnh chỉ xem thực đơn. Chạy `.\demo\stop-demo.ps1`, rồi `.\demo\start-demo.ps1 -MenuOnly`. Chờ Admin sẵn sàng, quét lại cùng thẻ QR và tải lại trang. Kiểm tra khách xem được tổng tiền và thấy dòng **Bạn có thể gọi món tại quầy.**. Dừng rồi chạy `.\demo\start-demo.ps1` để mở lại nhận đơn. Bấm giờ mỗi lượt chuyển và dự trù vài phút. Lưu sẵn video cảnh này, video toàn luồng và PDF tem trên máy. Chuẩn bị QR dự phòng cho điểm phát 4G nếu địa chỉ mạng của laptop thay đổi.
- [ ] Mở sẵn tab H5, quầy, thu ngân và đối soát. Đóng tab không liên quan và tắt thông báo. Để một bản giới thiệu A4 cạnh thẻ QR.

## Sau buổi gặp

- [ ] Ghi lại vấn đề chính, số ly/ngày ước tính, người duyệt, ca có thể thử và điều kiện thiết bị. Gửi tin nhắn theo mốc phù hợp, dừng chuỗi nếu khách đã trả lời hoặc đã hẹn bước tiếp theo.
- [ ] Dừng các tiến trình demo đã mở sau khi xong và giữ lại video, PDF, ghi chú hẹn.

### Sau 1 ngày

> Chào anh/chị [Tên], em là [Tên bạn], hôm qua em demo gọi món QR ở quán mình. Anh/chị có nhắc [vấn đề cụ thể], nên em đề xuất thử ở [chi nhánh] trong ca [khung giờ] và ghi lại [chỉ số]. Em gửi bản giới thiệu một trang. Anh/chị có tiện cho em trao đổi 15 phút với người phụ trách ca vào [giờ 1] hoặc [giờ 2] không ạ?

### Sau 3 ngày

> Chào anh/chị [Tên], em gửi lại đề xuất chạy thử 14 ngày ở [chi nhánh], phí 600.000 ₫. Mình chọn vài bàn, hướng dẫn một ca rồi cùng xem [chỉ số] sau đợt thử. Nếu ký năm đầu, em trừ khoản phí thử vào thuê bao năm. Nếu không dùng tiếp, phí thử không hoàn lại và quán không phải trả thêm. Anh/chị thấy [ngày] có phù hợp để thử cùng quản lý ca không ạ?

### Sau 7 ngày

> Chào anh/chị [Tên], em xin chốt lại lịch thử ở [chi nhánh]. Nếu quán đang bận, em sẽ dừng nhắn để anh/chị tiện sắp xếp. Khi muốn thử lại luồng [vấn đề cụ thể], anh/chị nhắn em qua Zalo này là được ạ.
