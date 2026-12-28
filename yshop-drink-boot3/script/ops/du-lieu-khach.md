# Dữ liệu của khách và việc cần làm trước khi nhận khách thật

Tài liệu cho chủ quán và người vận hành. Đây là phần chuẩn bị kỹ thuật, **chưa phải xác nhận tuân thủ pháp luật**. Nhờ luật sư hoặc kế toán xem lại trước ngày mở bán.

## Trước ngày nhận khách

| Việc | Ai làm |
| --- | --- |
| Hỏi Sở Công Thương về thủ tục **thông báo** trang đặt món trước khi vận hành (Luật Thương mại điện tử, Điều 14 khoản 1). Hỏi rõ quán hay đơn vị phần mềm đứng tên | Chủ quán, đơn vị phần mềm |
| Mở **Cửa hàng → Chi nhánh → Chính sách**, đọc mẫu, điền các chỗ `[điền ...]`, sửa cho đúng cách quán làm rồi **Công bố** | Chủ quán |
| Quét thử một mã bàn: xem được thông tin quán ở cuối thực đơn, chưa đánh dấu đồng ý thì không gửi được đơn | Thu ngân |
| Ký thỏa thuận xử lý dữ liệu giữa quán và đơn vị phần mềm: việc được làm, ai được xem, thời hạn, báo sự cố, trả và xóa dữ liệu khi ngừng hợp đồng | Chủ quán, đơn vị phần mềm |
| Mỗi nhân viên một tài khoản, chỉ gán vai trò cần dùng, khóa tài khoản khi nghỉ việc | Chủ quán |
| Thống nhất người nhận yêu cầu của khách và người thay khi vắng | Chủ quán |

Bản chính sách đã công bố không sửa được. Công bố bản mới thì khách phải đồng ý lại, còn đơn cũ vẫn mở đúng bản khách đã đồng ý. Chi nhánh chưa công bố vẫn nhận đơn như trước.

## Phần mềm đang giữ gì

| Dữ liệu | Lưu ở đâu | Để làm gì | Bao lâu | Ai xem được |
| --- | --- | --- | --- | --- |
| Bàn, món, thời gian, số tiền, cách thanh toán, bản chính sách đã đồng ý | Cơ sở dữ liệu | Pha chế, thu tiền, khiếu nại, sổ sách | Phần mềm không tự xóa | Nhân viên theo vai trò, người quản trị máy chủ |
| Ghi chú khách tự nhập. Có thể lẫn thông tin riêng, ví dụ dị ứng | Đơn, tem ly | Pha đúng yêu cầu | Như đơn, xóa riêng được | Như trên, và người cầm tem hoặc phiếu đã in |
| Địa chỉ mạng, loại thiết bị | Nhật ký lỗi, chỉ khi máy chủ gặp lỗi | Tìm nguyên nhân | Tự xóa sau 30 ngày trên bản chạy thật | Người quản trị |
| Tệp nhật ký của máy chủ | Ổ đĩa máy chủ | Như trên | 30 ngày | Người quản trị máy chủ |
| Mã giao dịch ngân hàng, số tiền, tài khoản nhận của quán, khi bật payOS | Cơ sở dữ liệu | Ghi nhận thanh toán, đối soát | Như đơn | Thu ngân, quản lý, người quản trị máy chủ |
| Mã các đơn gần đây | Trình duyệt của khách | Xem lại trạng thái đơn | 7 ngày | Người dùng điện thoại đó |
| Bản sao lưu | Thư mục sao lưu | Phục hồi khi hỏng | Theo số bản giữ lại (`-Keep`) | Người quản trị máy chủ |

Bật payOS thì payOS và ngân hàng xử lý giao dịch của khách theo chính sách của họ. payOS gửi kèm tên và số tài khoản người chuyển, phần mềm không lưu hai thông tin này. Ghi payOS vào chính sách của quán trước khi bật.

Đặt món tại bàn không cần tên, số điện thoại hay tài khoản. Nhật ký truy cập của máy chủ và nginx đã tắt trong cấu hình cài đặt. Bật lại thì phải sửa bảng này và chính sách của quán.

Giao hàng thật, thành viên và SMS chưa mở. Mở các phần này sẽ thu thêm địa chỉ, tên, số điện thoại, nên phải rà lại toàn bộ tài liệu này trước.

## Khách yêu cầu xem, sửa hoặc xóa

1. Ghi ngày nhận, kênh liên hệ, mã đơn và nội dung yêu cầu vào sổ của quán. Không xin thêm giấy tờ nếu mã đơn, giờ và món đã đủ để xác định đơn.
2. **Trong 02 ngày làm việc**, báo khách đã nhận và ngày dự kiến xong.
3. Thực hiện:

   | Yêu cầu | Hạn | Cách làm |
   | --- | --- | --- |
   | Xem | 10 ngày | Mở **Lịch sử đơn**, in lại phiếu hoặc chụp chi tiết đơn |
   | Sửa | 10 ngày | Sai món hoặc số tiền thì xử lý như khiếu nại, không sửa đơn đã ghi sổ |
   | Xóa ghi chú | 20 ngày | Chạy lệnh bên dưới |
   | Xóa cả đơn | 20 ngày | Phần thuộc sổ sách và hợp đồng phải giữ. Trả lời khách phần nào được giữ và vì sao |

4. Báo kết quả và ghi ngày xong.

Sao lưu trước, rồi xóa ghi chú của một đơn:

```powershell
& "$bin\mysql.exe" --login-path=saoluu --default-character-set=utf8mb4 shop_drink -e "SET @ma_don='<mã đơn 32 ký tự>'; source xoa-ghi-chu-khach.sql"
```

Món, số tiền, tồn kho và sổ thu giữ nguyên. Tem hoặc phiếu đã in phải hủy bằng tay. Bản sao lưu cũ vẫn còn ghi chú cho tới khi hết lượt giữ, nên nếu phục hồi một bản cũ thì chạy lại các lệnh xóa đã ghi trong sổ.

## Khi nghi lộ dữ liệu

1. Khóa tài khoản liên quan, đổi mật khẩu, giữ nguyên nhật ký và bản sao lưu.
2. Ghi giờ phát hiện, dữ liệu nào, khoảng bao nhiêu đơn, ai đã xem được.
3. Đơn vị phần mềm báo chủ quán ngay. Hai bên hỏi luật sư ngay trong ngày về việc báo cơ quan bảo vệ dữ liệu cá nhân của Bộ Công an. Các nguồn tóm tắt nói hạn là 72 giờ kể từ khi phát hiện.
4. Báo khách bị ảnh hưởng khi xác định được họ.

## Căn cứ đã đọc

Đọc ngày 28/12/2026. Kiểm tra lại khi văn bản thay đổi.

| Nội dung | Nguồn |
| --- | --- |
| Phải công khai thông tin chủ quản, chính sách bảo mật, quyền và nghĩa vụ, cách nhận khiếu nại, giá, thanh toán, hoàn tiền | [Luật Thương mại điện tử](https://datafiles.chinhphu.vn/cpp/files/vbpq/2026/12/187-vbhn-vpqh.signed.pdf), Điều 11 |
| Khách rà soát, sửa đơn và **thể hiện đồng ý** trước khi đặt, xem lại được sau khi đặt | Luật trên, Điều 12 |
| Thông báo với cơ quan nhà nước trước khi vận hành | Luật trên, Điều 14 khoản 1 |
| Truy cập được dữ liệu hợp đồng ít nhất 03 năm. Hộ kinh doanh và doanh nghiệp siêu nhỏ là 01 năm, chỉ trong 05 năm đầu thành lập | Luật trên, Điều 16 khoản 2 |
| Hạn trả lời 02 ngày làm việc, xem và sửa 10 ngày, xóa 20 ngày, được gia hạn một lần | [Nghị định 356/2025/NĐ-CP](https://luatvietnam.vn/dan-su/nghi-dinh-356-2025-nd-cp-quy-dinh-chi-tiet-luat-bao-ve-du-lieu-ca-nhan-422896-d1.html), Điều 5 |
| Không được dùng dấu đồng ý đánh sẵn | Nghị định trên, Điều 6 khoản 3 |

**Chưa xác minh, cần luật sư hoặc cơ quan quản lý trả lời:**

- Hồ sơ, nơi nộp và thời hạn của thủ tục thông báo trong [Nghị định 248/2026/NĐ-CP](https://vanban.chinhphu.vn/?pageid=27160&docid=218747). Văn bản là ảnh quét nên chưa đọc được.
- Quán hay đơn vị phần mềm là chủ quản, và gọi món bằng mã QR ngay tại quán có được miễn thủ tục nào không.
- Hạn báo sự cố và phần miễn cho hộ kinh doanh trong Luật Bảo vệ dữ liệu cá nhân 91/2025/QH15. Chưa đọc được toàn văn từ nguồn chính thức.
- Khách không có tài khoản. Trang chỉ nhớ đơn 7 ngày, sau đó khách phải hỏi quán theo mã đơn. Chưa rõ cách này có đủ cho yêu cầu truy cập sau khi đặt không.
