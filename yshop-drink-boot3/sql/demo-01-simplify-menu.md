# Menu quản trị cho buổi demo

Áp dụng cho schema demo của **Quán mẫu Sài Gòn** (`91001`). Cấu hình menu dùng chung cho toàn schema. Mỗi tài khoản vẫn thấy các mục theo vai trò được cấp.

## Menu hiển thị

| Nhóm | Màn hình và thao tác dùng trong demo |
| --- | --- |
| Trang chủ | Tổng quan số đơn, thành viên và tổng tiền. Đây là tuyến `/index` có sẵn của Admin. |
| Cửa hàng → Đơn hàng | Quầy pha chế (`/mall/order/store-order-work`) có hàng đợi và tab **Tem từng ly** để in qua trình duyệt. Quản lý đơn hàng (`/mall/order/store-order`) có ghi nhận tiền mặt, tab **Đối soát ca** theo chi nhánh và tab **Ngoại lệ VietQR** khi bật VietQR mô phỏng. |
| Cửa hàng → Thực đơn | Danh mục, bộ tùy chọn món và danh sách món. Chỉnh SKU, size, đường, đá và topping trong biểu mẫu món. |
| Cửa hàng → Chi nhánh | Mở **Bàn & QR** tại dòng **Quán mẫu Sài Gòn** để lấy QR của **Bàn 01** đến **Bàn 04**. |
| Cửa hàng → Mã ưu đãi | Quản lý phiếu giảm giá. |
| Cửa hàng → Khách hàng | Danh sách thành viên. |
| Đổi điểm | Quản lý phần thưởng và đơn đổi điểm. |
| Hệ thống | Người dùng (nhân viên) và Vai trò. |

Admin nạp sẵn bộ icon Element Plus cho thanh bên. Trang chủ dùng hình ngôi nhà, Quầy pha chế dùng tách cà phê, Đơn hàng dùng hóa đơn, Thực đơn dùng sổ món, Chi nhánh dùng mặt tiền cửa hàng, Mã ưu đãi dùng vé, Khách hàng dùng biểu tượng kết nối, Đổi điểm dùng hộp quà và Vai trò dùng chìa khóa. Mục **Bàn & QR** nằm trong màn hình **Chi nhánh**.

Seed có các tên icon cũ như `merchant` và `peoples`. Tên icon do API trả về chỉ hiển thị đúng khi Admin đã đăng ký dữ liệu SVG tương ứng. Nếu tên có giá trị nhưng chưa đăng ký, thanh bên dùng icon lưới mặc định. Script đặt tên `ep:…` trùng với bộ icon nạp sẵn trong Admin để dùng được khi ngoại tuyến.

## Menu ẩn

Ẩn các mục ngoài danh sách trên, gồm hạ tầng, sinh mã, thiết kế biểu mẫu, Swagger, nhật ký API và nhật ký quản trị, giám sát Redis/MySQL, nguồn dữ liệu, tệp và cấu hình lưu trữ, tác vụ định kỳ, WebSocket, OAuth2, SMS, email, tin nội bộ, WeChat, tenant, từ điển, khu vực, thông báo quản trị, cấu hình thanh toán, vận chuyển, quảng cáo và địa chỉ khách hàng.

Script chọn theo đường dẫn đầy đủ ghép từ cột `path` của menu và các thư mục cha. `visible = 0` ẩn mục khỏi thanh bên. Các thư mục cha của mục cần hiển thị được giữ trong cây. Quyền thao tác, liên kết vai trò, trạng thái bật/tắt và các dòng đã xóa mềm được giữ nguyên. Tài khoản có quyền vẫn có thể mở tuyến đã ẩn bằng đường dẫn trực tiếp.

## Cách áp dụng

1. Nạp seed, migration và toàn bộ fixture theo [README](../../README.md) và [hướng dẫn Docker/Laragon](../script/docker/Docker-HOWTO.md), bao gồm `vn-demo-tables.sql`.
2. Từ thư mục gốc repo, mở MySQL CLI bằng tài khoản được cấp quyền trên schema demo. Trong phiên riêng, chọn schema rồi chạy hai lệnh dưới đây. Dừng khi có lỗi và chạy `ROLLBACK;` nếu giao dịch còn mở.

   ```sql
   USE `yshop-drink-vn-fixture`;
   SOURCE yshop-drink-boot3/sql/demo-01-simplify-menu.sql
   ```

3. Đăng xuất rồi đăng nhập lại Admin. Kiểm tra bằng tài khoản quản trị, thu ngân và nhân viên pha chế. Quyền của tài khoản và cấu hình VietQR, tem vẫn quyết định các tab nào xuất hiện. Dùng **Đối soát ca** để xem số thu và hoàn của chi nhánh `91001` trong ca demo.

Bảng `demo_menu_visibility_backup` giữ `visible`, `sort` và `icon` ngay trước lần đầu script thay đổi từng dòng trong schema. Chạy lại giữ nguyên bản sao đã có và bổ sung bản sao cho các dòng mới cần đổi. Nếu bảng sao lưu đến từ bản demo-01 cũ, script giữ bản sao `visible` và `sort` từ lần chạy cũ, đồng thời lưu giá trị `icon` hiện có trước khi gán icon demo. Các nhóm hiện có được sắp xếp để **Đơn hàng** đứng đầu **Cửa hàng**, tiếp theo là **Thực đơn**, **Chi nhánh**, **Mã ưu đãi** và **Khách hàng**.

## Cách khôi phục

Chạy trong cùng schema đã áp dụng menu demo, rồi đăng xuất và đăng nhập lại Admin.

```sql
USE `yshop-drink-vn-fixture`;
SOURCE yshop-drink-boot3/sql/demo-01-simplify-menu-rollback.sql
```

Rollback khôi phục các giá trị đã sao lưu của `visible`, `sort` và `icon`, kể cả icon rỗng hoặc `NULL`. Với bản sao lưu từ bản demo-01 cũ chưa được nâng cấp, rollback khôi phục hai giá trị đã lưu là `visible` và `sort`. Bảng sao lưu được giữ để có thể chạy rollback lại. Nếu cần nạp lại seed từ đầu, hãy dùng schema demo mới để các ID menu trong bản sao cũ không ảnh hưởng đến lần khôi phục sau.
