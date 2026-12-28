# Bật VietQR động qua payOS

Khách quét QR bàn, gửi đơn rồi bấm **Xem mã VietQR**. Mã có sẵn đúng số tiền của đơn. Tiền về thì đơn tự thành **Đã thanh toán** và vào phần chuyển khoản của ca, người thu ghi là **payOS tự động**.

Chưa từng thử với tài khoản payOS thật. **Làm hết mục 4 trước khi mở cho khách.**

## 1. Chuẩn bị

- Tài khoản payOS đã xác thực của quán và một **kênh thanh toán** nối với tài khoản ngân hàng của quán. Lấy **Client ID**, **API Key** và **Checksum Key** trong kênh đó.
- Tên miền `https` đã chạy theo [hướng dẫn cài đặt](README.md). payOS phải gọi được vào từ Internet.
- Quán đang chạy cần nạp `pay-05-payos.sql` rồi `pay-06-vietqr-reconcile.sql` trước khi khởi động bản mới.
- Sửa **Chi nhánh → Chính sách**: phần Giá và thanh toán thêm chuyển khoản VietQR qua payOS, phần Dữ liệu cá nhân thêm payOS là bên xử lý giao dịch.

## 2. Cấu hình máy chủ

| Biến | Giá trị |
| --- | --- |
| `YSHOP_GUEST_VIETQR_MODE` | `payos` |
| `YSHOP_PAYOS_CHANNELS` | `mã chi nhánh\|Client ID\|API Key\|Checksum Key`. Nhiều chi nhánh chung một kênh cách nhau bằng dấu phẩy, nhiều kênh cách nhau bằng dấu chấm phẩy |
| `YSHOP_PAYOS_RETURN_URL` | `https://quan.example.vn/h5/static/thanh-toan.html` |
| `YSHOP_GUEST_RATE_RECEIPT_PER_MINUTE` | `600`. Trang khách tự hỏi trạng thái trong lúc mã đang mở, mặc định 120 không đủ cho cả quán dùng chung Wi-Fi |

Ba khóa của payOS là bí mật. Lưu ở nơi chỉ tài khoản dịch vụ đọc được, không gửi qua chat hoặc đưa lên GitHub. Sai cấu hình thì máy chủ không khởi động và không in khóa ra nhật ký. Không cần build lại H5 hoặc Admin.

## 3. Đăng ký địa chỉ nhận thông báo

Trong kênh thanh toán trên trang quản lý payOS, đặt Webhook là:

```text
https://quan.example.vn/app-api/store/payos/webhook
```

payOS gửi một giao dịch mẫu để thử. Lưu được là địa chỉ và Checksum Key đều đúng. Báo lỗi 401 là sai Checksum Key, 404 là chưa bật `payos` hoặc sai đường dẫn.

## 4. Nghiệm thu bằng tiền thật

Dùng một đơn 2.000 ₫ và đối chiếu với ứng dụng ngân hàng của quán.

- [ ] Chuyển đúng bằng một điện thoại khác. Trang khách tự đổi thành đã thanh toán, đơn nằm trong **Đối soát ca → Chuyển khoản**.
- [ ] Chuyển bằng chính điện thoại đang đặt món, qua **Lưu ảnh mã QR** và qua **Mở trang thanh toán payOS**.
- [ ] Tab **Ngoại lệ VietQR** không có dòng nào của các đơn trên. Có dòng **Sai tài khoản nhận** thì tắt payOS và báo đơn vị phần mềm, vì ngân hàng của quán trả số tài khoản khác dạng.
- [ ] Đặt sai địa chỉ Webhook rồi chuyển tiếp một đơn. Khoảng 1 đến 2 phút sau đơn vẫn thành đã thanh toán nhờ máy chủ tự hỏi. Đặt lại địa chỉ đúng, tab **Ngoại lệ VietQR** không được có thêm dòng **Đơn đã thanh toán**.
- [ ] Thu tiền mặt một đơn đang mở mã. Mã đó không chuyển được nữa sau khoảng 15 giây.
- [ ] Chuyển thiếu một đơn 2.000 ₫, chỉ chuyển 1.000 ₫. Khoản đó hiện ở **Ngoại lệ VietQR**. Chọn **Xử lý → Tính vào một đơn còn phải thu**, rồi thu nốt 1.000 ₫ tiền mặt.
- [ ] Cuối buổi thử, so **Đối soát payOS theo ngày** với ứng dụng ngân hàng và trang payOS: tổng tiền vào, số giao dịch, tiền đã trả lại.
- [ ] Hủy một đơn đã trả, chuyển trả khách từ ứng dụng ngân hàng rồi ghi nhận hoàn bằng chuyển khoản. payOS không tự hoàn tiền.

## 5. Dùng hằng ngày

- **Không bấm Đã nhận chuyển khoản cho đơn khách trả bằng mã VietQR.** Chờ đơn tự cập nhật. Bấm trước thì tiền vẫn đúng, nhưng thông báo của payOS sẽ thành một dòng ngoại lệ.
- Xử lý hết tab **Ngoại lệ VietQR** trước khi đóng ca. Số trong ngoặc trên tab là số khoản chưa xử lý, màn đóng ca cũng nhắc.

  | Tình huống | Chọn |
  | --- | --- |
  | Chuyển thiếu | **Tính vào một đơn còn phải thu**. Đơn thành thu một phần, thu nốt như bình thường |
  | Chuyển thừa | **Tính vào một đơn còn phải thu**. Trả lại phần dư cho khách trước, rồi chọn đã trả bằng tiền mặt hay chuyển khoản |
  | Thu ngân đã bấm nhận chuyển khoản trước khi payOS báo | **Là khoản thu ngân đã ghi tay**. Xem ứng dụng ngân hàng để chắc đây là đúng khoản đó. Khách chuyển nhiều lần cho một khoản ghi tay thì nối lần lượt từng khoản |
  | Chuyển hai lần, chuyển sau khi hủy đơn hoặc đã trả tiền mặt | Trả lại khách trước, rồi chọn **Đã trả lại hết cho khách** |
  | Chưa rõ | **Chỉ ghi chú**. Khoản này vẫn được đếm là chưa xử lý |

  Khoản đã xử lý không sửa lại được. Tính nhầm vào đơn thì phải hủy đơn đó. Trả bằng tiền mặt thì trừ vào két của ca đang mở.
- Cuối ngày, so **Đối soát payOS theo ngày** với sao kê. **Chưa có chỗ trong sổ** phải là 0 ₫.
- Tiền payOS báo sau khi đóng ca không đổi ca đã chốt. Tiền đó vào ca đang mở, hoặc nằm ngoài ca nếu chưa mở ca mới, và màn **Ca bán hàng** có báo.
- Tab đó báo **Có mã VietQR chưa hỏi lại được payOS** thì tìm khoản tiền trong ứng dụng ngân hàng.
- Mã dùng được 15 phút. Máy chủ còn theo dõi thêm 1 giờ, và nếu payOS lỗi thì hỏi lại trong 7 ngày.

Hiện chỉ đơn khách tự gọi bằng QR bàn có mã VietQR. Đơn nhân viên nhập, đơn mang đi, đơn đang tách tiền và thu chung cả bàn vẫn ghi nhận chuyển khoản bằng tay.

## 6. Tắt hoặc quay lại bản cũ

Chờ 15 phút sau đơn cuối có mã, xử lý hết ngoại lệ, rồi đặt `YSHOP_GUEST_VIETQR_MODE=off`. Tắt ngay khi còn mã đang mở thì tiền tới sau đó không được ghi. Đơn đã thu qua payOS vẫn hủy và hoàn được như chuyển khoản thường.
