# Vận hành Shop Drink: sao lưu, phục hồi, mất mạng, in tem, dữ liệu khách

| Tệp | Dùng để |
| --- | --- |
| `backup-shop.ps1` | Sao lưu, giữ N bản gần nhất |
| `restore-shop.ps1` | Phục hồi một bản sao lưu vào cơ sở dữ liệu mới rồi tự đối chiếu |
| `compare-shop.ps1` | Đối chiếu một cơ sở dữ liệu với bản sao lưu hoặc với cơ sở dữ liệu khác, chỉ đọc |
| `shop-mysql.ps1` | Hàm dùng chung, không chạy trực tiếp |
| `phieu-ghi-tay.html` | Phiếu A4 ghi đơn khi mất mạng và các bước nhập lại |
| `thu-may-in-tem.md` | Biên bản thử máy in tem và máy in phiếu thật |
| `du-lieu-khach.md` | Việc cần làm trước khi nhận khách, dữ liệu đang giữ, xử lý yêu cầu của khách |
| `xoa-ghi-chu-khach.sql` | Xóa ghi chú khách đã nhập trong một đơn |

Các script chạy bằng Windows PowerShell 5.1 với MySQL 8. Giữ bốn tệp `.ps1` trong cùng một thư mục. `mysqldump.exe` phải nằm cạnh `mysql.exe`.

## Mật khẩu

Script không nhận mật khẩu qua tham số và không in ra. Chọn một trong hai cách:

- **Login-path**, dùng cho lịch tự chạy. Lưu một lần bằng đúng tài khoản Windows sẽ chạy lịch, rồi thêm `-LoginPath saoluu` vào lệnh:

  ```powershell
  $bin = 'C:\Program Files\MySQL\MySQL Server 8.4\bin'
  & "$bin\mysql_config_editor.exe" set --login-path=saoluu --host=127.0.0.1 --user=root --password
  ```

- **Biến môi trường** `YSHOP_DB_PASSWORD`, dùng khi chạy tay. Kèm `-HostName`, `-Port`, `-User` nếu khác `127.0.0.1`, `3306`, `root`.

## Sao lưu

```powershell
.\backup-shop.ps1 -Database shop_drink -LoginPath saoluu -Folder D:\shop-drink\sao-luu -Keep 30 -MySqlPath "$bin\mysql.exe"
```

Quán vẫn bán được trong lúc sao lưu. Mỗi lần chạy tạo ba tệp, luôn chép đi cùng nhau:

- `shop_drink-<ngày>-<giờ>.sql`: dữ liệu, gồm cả ảnh món.
- `….sql.doi-chieu.tsv`: số liệu của đơn, tiền, ca, ảnh, người dùng, quyền, bàn và từng bảng tại lúc sao lưu.
- `….sql.sha256`: mã kiểm của hai tệp trên. Trên Linux kiểm bằng `sha256sum -c`.

Tệp đang ghi có đuôi `.dang-ghi` và tự xóa khi lỗi. Bản cũ chỉ bị xóa sau khi bản mới đã xong. Mỗi lần chạy thêm một dòng `XONG` hoặc `LỖI` vào `nhat-ky-sao-luu.log`, xem tệp này mỗi tuần. Mã thoát là 0 khi xong, 1 khi lỗi.

Tệp sao lưu có dữ liệu bán hàng và mật khẩu đã băm, chỉ người vận hành được đọc. Mỗi tuần chép một bản ra ổ khác. Sao lưu mỗi ngày một lần thì khi hỏng ổ đĩa có thể mất đơn của tối đa một ngày. Quán đông nên đặt thêm một lần giữa ngày.

## Phục hồi

```powershell
.\restore-shop.ps1 -File D:\shop-drink\sao-luu\shop_drink-20260101-030000.sql -Database shop_drink_phuc_hoi -LoginPath saoluu -MySqlPath "$bin\mysql.exe"
```

Script lần lượt kiểm mã SHA-256, tạo cơ sở dữ liệu mới, nạp dữ liệu, đối chiếu rồi in thời gian từng bước. Script từ chối khi:

- cơ sở dữ liệu đích đã có bảng, nên không ghi đè được bản đang chạy;
- tệp bị sửa, bị cắt, hoặc thiếu tệp đi kèm;
- tệp có lệnh `USE`, `CREATE DATABASE` hoặc `DROP DATABASE`.

Bản sao lưu tạo bằng cách cũ không có mã kiểm. Thêm `-AllowUnverified` để dùng và tự kiểm tra số đơn, tiền, ảnh.

| Mã thoát | Ý nghĩa |
| --- | --- |
| 0 | Phục hồi xong, khớp số liệu |
| 1 | Lỗi. Nếu script báo cơ sở dữ liệu chưa đầy đủ thì xóa nó trước khi chạy lại |
| 2 | Nạp xong nhưng có chỗ lệch, chưa được dùng để bán |

### Chuyển quán sang bản phục hồi

1. Dừng máy chủ Shop Drink.
2. Cấp quyền cho tài khoản của máy chủ: `GRANT SELECT, INSERT, UPDATE, DELETE ON shop_drink_phuc_hoi.* TO 'shop_drink'@'127.0.0.1';`
3. Đổi tên cơ sở dữ liệu trong `YSHOP_DB_URL`.
4. Xóa bộ nhớ đệm bằng `redis-cli -n 0 FLUSHDB`. Thay `0` bằng `YSHOP_REDIS_DATABASE` nếu có đặt.
5. Khởi động lại. Đăng nhập, xem số đơn gần nhất, ảnh món và ca đang mở rồi mới bán tiếp.
6. Đổi `-Database` trong lịch sao lưu sang tên mới. Giữ cơ sở dữ liệu cũ đến khi chắc chắn không cần.

Các đơn sau lần sao lưu cuối không có trong bản phục hồi. Nhập lại từ phiếu in và sao kê theo cách của phiếu ghi tay.

## Đối chiếu

```powershell
# Với số liệu lúc sao lưu
.\compare-shop.ps1 -Database shop_drink_phuc_hoi -BackupFile D:\shop-drink\sao-luu\shop_drink-20260101-030000.sql -LoginPath saoluu -MySqlPath "$bin\mysql.exe"
# Với cơ sở dữ liệu khác, dừng máy chủ trước
.\compare-shop.ps1 -Database shop_drink_phuc_hoi -Reference shop_drink -LoginPath saoluu -MySqlPath "$bin\mysql.exe"
```

Mỗi mục in `[khớp]` hoặc `[LỆCH]` kèm tối đa 10 chỗ lệch, thêm `-MaxLines 1000` để xem nhiều hơn. Mã thoát là 0 khi khớp, 2 khi lệch, 1 khi không đối chiếu được.

Mục cuối, **Từng bảng**, so số dòng và mã băm của mọi bảng, kể cả bảng thêm sau này. Nhật ký truy cập, phiên đăng nhập, mã SMS và bảng lịch chạy của máy chủ không được so vì đổi liên tục. Bản phục hồi đã chạy với máy chủ thì có thể lệch so với lúc sao lưu.

## Diễn tập

Diễn tập trước khai trương và mỗi quý một lần: phục hồi bản mới nhất vào `shop_drink_dien_tap`, xem kết quả đối chiếu, ghi thời gian, rồi xóa cơ sở dữ liệu đó.

Lần diễn tập ngày 28/12/2026 trên máy phát triển với MySQL 8.4.3, dữ liệu 809 đơn, 539 khoản thu và hoàn, 90 tệp ảnh:

| Bước | Thời gian |
| --- | --- |
| Sao lưu, tệp 18,6 MB | 1,9 giây, trong đó ghi tệp 0,9 giây |
| Kiểm mã và nội dung tệp | 0,3 giây |
| Nạp vào cơ sở dữ liệu mới | 3,4 giây |
| Đối chiếu | 0,5 giây, khớp hoàn toàn |

Đối chiếu đã phát hiện đúng khi cố ý xóa một đơn, đổi số tiền một khoản thu, xóa một ảnh, sửa một byte của ảnh khác, bỏ một quyền, thêm vai trò cho một người và đổi mã QR của một bàn. Tệp bị sửa một byte và tệp bị cắt đều bị từ chối. Thời gian ở quán tùy máy và lượng dữ liệu, ghi lại khi diễn tập tại chỗ.

## Mất mạng

In sẵn `phieu-ghi-tay.html` và để ở quầy: trang 1 là các bước và bảng theo dõi, trang 2 là phiếu ghi đơn. Tệp mở được khi không có mạng.
