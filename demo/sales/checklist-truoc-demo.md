# Checklist trước demo và nhắn Zalo sau buổi gặp

## Trước khi đến quán

- [ ] Sạc pin laptop và điện thoại. Mang sạc, pin dự phòng và thẻ QR dự phòng.
- [ ] Kiểm tra Wi-Fi và phương án phát 4G. Dùng điện thoại thật quét QR để kiểm tra địa chỉ H5 và kết nối API. Khi đổi mạng, thử lại địa chỉ trên QR trước khi gặp khách.
- [ ] Từ thư mục gốc, chạy các lệnh dưới đây theo hướng dẫn của bộ script trên **schema mẫu**. Xem trước danh sách tệp SQL và kiểm tra tên schema từ lệnh `-DryRun` rồi mới đặt lại. Nếu lỗi, dừng và đọc thông báo.
  
  ```powershell
  .\demo\reset-demo-data.ps1 -DryRun
  .\demo\reset-demo-data.ps1
  .\demo\start-demo.ps1
  ```

- [ ] Nếu schema mẫu có từ trước bản có nút **Đã nhận chuyển khoản**, sao lưu rồi chạy `yshop-drink-boot3/sql/pos-05-guest-bank-transfer.sql` một lần trước khi chạy `start-demo.ps1` (xem [hướng dẫn demo](../README.md)). Thiếu bước này, thu tiền mặt, đối soát ca và Tổng quan quán báo lỗi.
- [ ] Nếu `start-demo.ps1` báo schema thiếu cột, sao lưu rồi chạy các tệp được nêu tên trong `yshop-drink-boot3/sql` theo thứ tự, mỗi tệp một lần (xem [hướng dẫn demo](../README.md)).
- [ ] Điền tên và số Zalo vào `one-pager.html`, mở bằng trình duyệt rồi **In** → **Lưu dưới dạng PDF**. Gửi khách tệp PDF, vì tệp HTML gửi riêng sẽ mất định dạng.
- [ ] Trong Admin, mở **Chi nhánh** → **Tiệm Trà Nhà Gạo** → **Bàn & QR**. Với **Bàn 01** đến **Bàn 04**, chọn **Xem QR** → **Tải ảnh PNG** và lưu theo [hướng dẫn đặt ảnh](qr/README.md). Mở [mẫu thẻ QR dựng bàn](the-qr-ban.html), in một mặt A4 dọc ở tỷ lệ 100%, cắt theo viền liền rồi gấp theo nét đứt. Quét từng thẻ và đối chiếu tên bàn trên điện thoại.
- [ ] Đăng nhập trước. Kiểm tra tài khoản quầy thấy **Hàng chờ tại bàn** và **Tem từng ly**, tài khoản thu ngân có **Thu tiền mặt**, tài khoản chủ quán mở được **Đối soát ca** cho chi nhánh mẫu. Nếu bản đang chạy có **Tổng quan quán**, kiểm tra quyền xem và bộ lọc chi nhánh trước khi đưa vào demo.
- [ ] Chạy một đơn thử từ QR đến quầy. So tùy chọn và ghi chú, bắt đầu pha, lưu tem PDF, ghi nhận thu tiền mặt mẫu, xác nhận số tiền vào ca. Ghi số đối soát trước lượt demo hoặc chuẩn bị khoảng giờ chỉ chứa lần thu của lượt demo.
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
