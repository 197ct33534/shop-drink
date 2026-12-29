# Cài Shop Drink cho một quán mới

Tài liệu này dành cho người cài đặt. Làm lần lượt từ mục 1 đến mục 7 trên một máy chủ mới. Mục 8 là việc chủ quán làm trong ngày đầu.

Bản cài gồm gọi món bằng QR tại bàn, quầy pha chế, thu tiền mặt, ghi nhận chuyển khoản, đối soát ca và in tem ly. VietQR tự động qua [payOS](payos.md) mặc định tắt. Giao hàng, ví, điểm và đăng nhập của khách thành viên chưa mở, nên các cờ tương ứng để tắt.

## 1. Chuẩn bị

| Thứ cần có | Ghi chú |
| --- | --- |
| MySQL 8 | Đã thử với 8.4.3. Không dùng MariaDB. |
| Redis 5 trở lên | Chỉ cho máy chủ này truy cập. |
| Java 17 | Chạy tệp `yshop-server.jar`. |
| nginx và tên miền có chứng chỉ HTTPS | Điện thoại của khách mở trang gọi món qua tên miền này. |
| Thư mục `sql`, `script/install` và `script/ops` của bản phát hành | Giữ nguyên vị trí của các thư mục so với nhau. |
| Bản build của Admin và H5 | Xem mục 4. |

## 2. Tạo cơ sở dữ liệu

Mở Windows PowerShell trong thư mục `yshop-drink-boot3\script\install`. Đổi tên cơ sở dữ liệu và đường dẫn `mysql.exe` cho đúng máy.

```powershell
$secure = Read-Host 'Mật khẩu MySQL' -AsSecureString
$env:YSHOP_DB_PASSWORD = [Net.NetworkCredential]::new('', $secure).Password

powershell -ExecutionPolicy Bypass -File .\install-new-shop.ps1 `
  -Database shop_drink -User root -HostName 127.0.0.1 -Port 3306 `
  -MySqlPath 'C:\Program Files\MySQL\MySQL Server 8.4\bin\mysql.exe'
```

Script tạo cơ sở dữ liệu, nạp dữ liệu gốc, chạy các migration theo thứ tự, rồi xóa toàn bộ dữ liệu mẫu và chuyển menu sang tiếng Việt. Thời gian chạy dưới một phút.

- Script từ chối chạy nếu cơ sở dữ liệu đã có bảng.
- Khi có lỗi, script dừng và nêu tên tệp. Xóa cơ sở dữ liệu vừa tạo rồi chạy lại từ đầu.
- Chỉ chạy một lần cho mỗi quán. `release-01-new-shop.sql` tự từ chối nếu quán đã có dữ liệu.

Tạo tài khoản MySQL riêng cho máy chủ, chỉ có quyền đọc và ghi dữ liệu:

```sql
CREATE USER 'shop_drink'@'127.0.0.1' IDENTIFIED BY 'đặt-mật-khẩu-riêng';
GRANT SELECT, INSERT, UPDATE, DELETE ON shop_drink.* TO 'shop_drink'@'127.0.0.1';
```

## 3. Chạy máy chủ

Đặt các biến môi trường sau rồi chạy với profile `prod`. Thiếu biến bắt buộc thì máy chủ không khởi động.

| Biến | Bắt buộc | Giá trị |
| --- | --- | --- |
| `YSHOP_DB_URL` | Có | Xem ví dụ bên dưới. Giữ nguyên phần sau dấu `?` để ngày bán tính theo giờ Việt Nam. |
| `YSHOP_DB_USERNAME`, `YSHOP_DB_PASSWORD` | Có | Tài khoản MySQL vừa tạo ở mục 2. |
| `YSHOP_INITIAL_ADMIN_PASSWORD` | Lần chạy đầu | Mật khẩu của `admin`, từ 12 đến 16 ký tự. Trang đăng nhập không nhận mật khẩu dài hơn 16 ký tự. |
| `YSHOP_GUEST_TABLE_ORDERS_ENABLED` | Có | `true` để khách gửi đơn từ QR bàn. |
| `YSHOP_GUEST_PRINT_QUEUE_ENABLED` | Có | `true` để dùng tem từng ly. |
| `VND_PILOT_SHOP_IDS` | Có | `*` cho mọi chi nhánh. Để trống thì khách không đặt món được. |
| `YSHOP_COUNTER_ORDER_SHOP_IDS` | Không | Chi nhánh cho nhân viên tạo đơn tại quầy, ghi như `VND_PILOT_SHOP_IDS`. Để trống là tắt và tab **Bán tại quầy** không hiện. |
| `YSHOP_SPLIT_PAYMENT_SHOP_IDS` | Không | Chi nhánh được tách tiền theo món, ghi như `VND_PILOT_SHOP_IDS`. Để trống là tắt. Khi tắt, đơn đang thu dở vẫn thu nốt, hủy và hoàn được. |
| `YSHOP_LOG_FILE` | Nên đặt | Nơi ghi nhật ký, ví dụ `D:/shop-drink/logs/may-chu.log`. |
| `YSHOP_PORT`, `YSHOP_BIND_ADDRESS` | Không | Mặc định `48081` và `127.0.0.1`. Giữ `127.0.0.1` để chỉ nginx trên cùng máy gọi vào. |
| `YSHOP_REDIS_HOST`, `YSHOP_REDIS_PORT`, `YSHOP_REDIS_DATABASE` | Không | Mặc định `127.0.0.1`, `6379`, `0`. |
| `SPRING_DATA_REDIS_PASSWORD` | Khi Redis có mật khẩu | Mật khẩu Redis. |
| `YSHOP_GUEST_RATE_QUOTE_PER_MINUTE` và ba biến cùng nhóm | Không | Khách dùng chung Wi-Fi của quán được tính là một địa chỉ. Quán đông nên đặt `RESOLVE`, `QUOTE`, `RECEIPT` là `600` và `CREATE` là `120`. |

Không đặt `YSHOP_DELIVERY_MAP_MODE` và `YSHOP_MOCK_AUTH_ENABLED`, và không đặt `YSHOP_GUEST_VIETQR_MODE=simulated`. Đây là các chế độ mô phỏng, máy chủ thật sẽ từ chối khởi động. Muốn khách trả bằng VietQR tự xác nhận thì làm theo [hướng dẫn payOS](payos.md).

```powershell
$env:YSHOP_DB_URL = 'jdbc:mysql://127.0.0.1:3306/shop_drink?useSSL=false&connectionTimeZone=%2B07:00&forceConnectionTimeZoneToSession=true&allowPublicKeyRetrieval=true&nullCatalogMeansCurrent=true'
$env:YSHOP_DB_USERNAME = 'shop_drink'
$secure = Read-Host 'Mật khẩu MySQL của máy chủ' -AsSecureString
$env:YSHOP_DB_PASSWORD = [Net.NetworkCredential]::new('', $secure).Password
$secure = Read-Host 'Mật khẩu admin (12 đến 16 ký tự)' -AsSecureString
$env:YSHOP_INITIAL_ADMIN_PASSWORD = [Net.NetworkCredential]::new('', $secure).Password
$env:YSHOP_GUEST_TABLE_ORDERS_ENABLED = 'true'
$env:YSHOP_GUEST_PRINT_QUEUE_ENABLED = 'true'
$env:VND_PILOT_SHOP_IDS = '*'
$env:YSHOP_COUNTER_ORDER_SHOP_IDS = '*'
$env:YSHOP_LOG_FILE = 'D:/shop-drink/logs/may-chu.log'

java -Xmx512m -jar yshop-server.jar --spring.profiles.active=prod
```

Sau lần chạy đầu, đăng nhập được bằng `admin` thì xóa `YSHOP_INITIAL_ADMIN_PASSWORD`. Biến này chỉ thay mật khẩu gốc, không ghi đè mật khẩu chủ quán đổi về sau.

Khi chạy như dịch vụ, lưu các biến ở nơi chỉ tài khoản dịch vụ đọc được. Trên Linux dùng `EnvironmentFile=` của systemd với quyền `600`. Trong tệp `.cmd` của Windows, viết `%%2B07:00` thay cho `%2B07:00`.

## 4. Build Admin và H5

Admin đọc cờ từ `yshop-drink-vue3/.env.prod`. Tệp này đã đúng cho bản bán: gọi API cùng tên miền, bật tem từng ly, tắt VietQR và giao hàng mô phỏng.

```powershell
Set-Location yshop-drink-vue3
pnpm install
pnpm build:prod     # kết quả nằm trong dist-prod
```

H5 cần bộ công cụ UniApp đã cài sẵn `@dcloudio/vite-plugin-uni`. Danh sách cờ nằm trong `yshop-drink-uniapp-vue3/.env.example`. Đặt cờ bằng biến môi trường trước khi build, chạy từ thư mục gốc của repo:

```powershell
$env:VITE_GUEST_TABLE_ORDERS_ENABLED = 'true'
$env:VITE_GUEST_TABLE_VOUCHER_ENABLED = 'false'
$env:VITE_GUEST_DELIVERY_ENABLED = 'false'
$env:VITE_GUEST_VIETQR_ENABLED = 'false'
$env:VITE_MEMBER_APP_ENABLED = 'false'
New-Item -ItemType Directory -Force demo\.run | Out-Null
node demo\demo-frontends.mjs build-h5 'D:\duong-dan\bo-cong-cu-uniapp'   # kết quả nằm trong demo\.run\h5-dist
```

Chép `dist-prod` vào `C:/shop-drink/www/admin` và `h5-dist` vào `C:/shop-drink/www/h5`.

## 5. nginx và HTTPS

Đổi `quan.example.vn`, đường dẫn chứng chỉ và thư mục web. Đặt nội dung này trong khối `http { }`.

```nginx
limit_req_zone $binary_remote_addr zone=shopdrink_login:10m rate=10r/m;

server {
    listen 80;
    server_name quan.example.vn;
    return 301 https://$host$request_uri;
}

server {
    listen 443 ssl;
    http2 on;
    server_name quan.example.vn;

    ssl_certificate     C:/shop-drink/certs/fullchain.pem;
    ssl_certificate_key C:/shop-drink/certs/privkey.pem;
    ssl_protocols       TLSv1.2 TLSv1.3;

    client_max_body_size 16m;      # khớp giới hạn tải ảnh của máy chủ
    server_tokens off;

    add_header Strict-Transport-Security "max-age=31536000" always;
    add_header X-Content-Type-Options    "nosniff" always;
    add_header X-Frame-Options           "SAMEORIGIN" always;
    add_header Referrer-Policy           "strict-origin-when-cross-origin" always;

    # Máy chủ dùng địa chỉ này để giới hạn tần suất theo từng khách. Không nhận giá trị do khách tự gửi.
    proxy_http_version 1.1;
    proxy_set_header Host              $host;
    proxy_set_header X-Forwarded-For   $remote_addr;
    proxy_set_header X-Forwarded-Proto $scheme;

    # Mã QR của bàn nằm trong địa chỉ này nên không ghi vào nhật ký.
    location = /app-api/store/table/resolve {
        access_log off;
        proxy_pass http://127.0.0.1:48081;
    }

    # Chặn dò mật khẩu Admin.
    location = /admin-api/system/auth/login {
        limit_req zone=shopdrink_login burst=10 nodelay;
        limit_req_status 429;
        proxy_pass http://127.0.0.1:48081;
    }

    location /admin-api/ {
        proxy_pass http://127.0.0.1:48081;
    }

    location /app-api/ {
        proxy_pass http://127.0.0.1:48081;
    }

    # Trang kỹ thuật của máy chủ không mở ra ngoài.
    location ~* ^/(actuator|druid|swagger-ui|v3/api-docs|swagger-resources|webjars|doc\.html|admin|infra/ws)(/|$) {
        return 404;
    }

    # Trang gọi món của khách.
    location = /h5 { return 301 /h5/; }
    location /h5/ {
        alias C:/shop-drink/www/h5/;
        index index.html;
        try_files $uri $uri/ /h5/index.html;
    }

    # Trang quản trị.
    location / {
        root C:/shop-drink/www/admin;
        index index.html;
        try_files $uri $uri/ /index.html;
    }
}
```

Trên tường lửa, chỉ mở cổng 80 và 443. Không mở cổng của MySQL, Redis và cổng 48081.

## 6. Kiểm tra trước khi giao cho quán

1. `http://127.0.0.1:48081/actuator/health` trên máy chủ trả về `{"status":"UP"}`.
2. `https://quan.example.vn/actuator/health` từ máy khác trả về 404.
3. Mở `https://quan.example.vn/`, đăng nhập `admin`, thấy menu tiếng Việt và chưa có chi nhánh nào.
4. Sau khi làm xong mục 8, quét QR bằng điện thoại dùng 4G, đặt một ly, pha, thu tiền rồi xem **Đối soát ca**. Hủy đơn thử nếu không muốn tính vào doanh thu.

## 7. Sao lưu và khôi phục

Mọi dữ liệu của quán, kể cả ảnh món, nằm trong MySQL. Các script nằm trong `script\ops` của bản phát hành, chi tiết ở [hướng dẫn vận hành](../ops/README.md). Chép cả thư mục này thành `D:\shop-drink\ops`, rồi lưu mật khẩu cho việc sao lưu một lần, bằng đúng tài khoản Windows sẽ chạy lịch:

```powershell
$bin = 'C:\Program Files\MySQL\MySQL Server 8.4\bin'
& "$bin\mysql_config_editor.exe" set --login-path=saoluu --host=127.0.0.1 --user=root --password
```

Sao lưu thử một lần. Script giữ 30 bản gần nhất, mỗi bản kèm mã kiểm và số liệu đối chiếu:

```powershell
powershell -ExecutionPolicy Bypass -File D:\shop-drink\ops\backup-shop.ps1 -Database shop_drink -LoginPath saoluu -Folder D:\shop-drink\sao-luu -Keep 30 -MySqlPath "$bin\mysql.exe"
```

Đặt lịch lúc 3 giờ sáng mỗi ngày. Mở PowerShell bằng quyền quản trị:

```powershell
$run = '-NoProfile -ExecutionPolicy Bypass -File D:\shop-drink\ops\backup-shop.ps1 -Database shop_drink -LoginPath saoluu -Folder D:\shop-drink\sao-luu -Keep 30 -MySqlPath "{0}\mysql.exe"' -f $bin
Register-ScheduledTask -TaskName 'Shop Drink sao luu' `
  -Action (New-ScheduledTaskAction -Execute 'powershell.exe' -Argument $run) `
  -Trigger (New-ScheduledTaskTrigger -Daily -At '03:00') `
  -Settings (New-ScheduledTaskSettingsSet -StartWhenAvailable) `
  -Principal (New-ScheduledTaskPrincipal -UserId "$env:USERDOMAIN\$env:USERNAME" -LogonType S4U)
Start-ScheduledTask -TaskName 'Shop Drink sao luu'
```

Lệnh cuối chạy thử lịch. Xem dòng `XONG` trong `D:\shop-drink\sao-luu\nhat-ky-sao-luu.log`, rồi xem lại tệp này mỗi tuần.

Mỗi tuần chép một bản, đủ ba tệp cùng tên, ra ổ khác hoặc nơi lưu trữ riêng của quán. Tệp sao lưu có dữ liệu bán hàng và mật khẩu đã băm, chỉ người vận hành được đọc.

Khôi phục luôn vào một cơ sở dữ liệu mới. Script từ chối nếu đích đã có bảng, tự đối chiếu với số liệu lúc sao lưu và báo chỗ lệch:

```powershell
powershell -ExecutionPolicy Bypass -File D:\shop-drink\ops\restore-shop.ps1 -File D:\shop-drink\sao-luu\shop_drink-20260101-030000.sql -Database shop_drink_phuc_hoi -LoginPath saoluu -MySqlPath "$bin\mysql.exe"
```

Khi kết quả là khớp, làm theo mục **Chuyển quán sang bản phục hồi** trong hướng dẫn vận hành. Thử khôi phục ít nhất một lần trước ngày khai trương. In sẵn `phieu-ghi-tay.html` để ghi đơn khi mất mạng.

### Nâng cấp quán đang chạy

Bộ cài ở mục 2 chỉ dành cho quán mới. Với quán đã có dữ liệu:

1. Chọn lúc quán đóng cửa. Dừng máy chủ rồi chạy `backup-shop.ps1`.
2. Chạy các tệp chưa áp dụng trong thư mục `sql` theo đúng thứ tự. Bản có phân loại đơn cần `pos-05-guest-bank-transfer.sql` rồi `pos-06-counter-order.sql`. Bản có màn **Bán tại quầy** cần thêm `pos-07-counter-permission.sql`, tệp này cấp quyền **Tạo đơn tại quầy** cho các vai trò đang được thu tiền. Bản thu và hoàn tiền mới cần `pos-08-settlement.sql`. Bản có ca bán hàng và phiếu tính tiền cần `pos-10-cash-shift.sql`. Bản quản lý bàn, giờ bán và tách tiền cần lần lượt `ban-02-table-service.sql`, `gio-01-shop-hours.sql` và `ban-03-split-payment.sql`. Bản có chính sách của quán cần `pl-01-shop-policy.sql`. Bản có payOS cần `pay-05-payos.sql` rồi `pay-06-vietqr-reconcile.sql`, kể cả khi chưa bật payOS. Bản hoàn tiền từng món cần `ban-04-partial-refund.sql`. **Chạy trước khi khởi động bản mới.** Thiếu tệp nào thì máy chủ không khởi động và ghi tên tệp đó trong nhật ký. Các tệp này chạy lại được nhiều lần. Nhân viên đăng nhập lại để nhận quyền mới.

   ```powershell
   & "$bin\mysql.exe" --login-path=saoluu --default-character-set=utf8mb4 --execute="SOURCE D:/shop-drink/sql/pos-06-counter-order.sql" shop_drink
   ```

3. Thay `yshop-server.jar`, khởi động lại rồi so số đơn và tiền ca gần nhất với trước khi nâng cấp.

Muốn dừng nhận đơn tại quầy ở một chi nhánh, bỏ mã chi nhánh khỏi `YSHOP_COUNTER_ORDER_SHOP_IDS` rồi khởi động lại. Các đơn đã nhận vẫn pha, thu và hủy được.

Khi phải quay lại bản cũ, thay tệp jar và giữ nguyên các cột mới. Trước đó, ghi nhận hết các đơn **Chờ hoàn tiền** vì bản cũ không có nút này, và đóng ca đang mở vì khoản thu bản cũ ghi sẽ nằm ngoài ca. Thu nốt hoặc hủy các đơn **Đã thu một phần**. Đừng dùng bản cũ để hủy đơn **Đã hoàn một phần**, vì bản cũ sẽ ghi hoàn lại cả số tiền đã thu. Đơn đã chuyển bàn sẽ hiện lại ở bàn gốc. Bản cũ không đọc được đơn mang đi. Lúc nâng cấp lại, chạy `pos-06-counter-order.sql` thêm một lần để phân loại các đơn bản cũ đã ghi.

## 8. Ngày đầu của chủ quán

Làm theo đúng thứ tự vì biểu mẫu chi nhánh cần có sẵn tài khoản nhân viên.

1. **Quản trị hệ thống → Người dùng → Thêm.** Tạo tài khoản cho quản lý, thu ngân và pha chế.
   - Tên đăng nhập từ 4 đến 30 ký tự, chỉ gồm chữ không dấu và số. Mật khẩu từ 4 đến 16 ký tự, nên dùng từ 10 ký tự.
   - Mỗi người một tài khoản để đối soát ca biết ai đã thu tiền.
2. Tại dòng của từng người, chọn **Thêm thao tác → Gán vai trò**:

   | Vai trò | Làm được | Không làm được |
   | --- | --- | --- |
   | Quản lý chi nhánh | Tổng quan, đơn, pha chế, thu tiền, hủy đơn, đối soát ca, xuất Excel, thực đơn, bàn và QR | Thêm nhân viên, đổi vai trò, tạo chi nhánh |
   | Thu ngân | Bán tại quầy, xem đơn, thu tiền mặt, ghi nhận chuyển khoản, hủy đơn, ghi nhận đã trả tiền khách, in phiếu, mở và đóng ca | Pha chế, sửa món, nhân viên |
   | Pha chế | Hàng đợi pha chế, in tem ly | Mọi việc về tiền, sửa món, nhân viên |

3. **Cửa hàng → Chi nhánh → Thêm.** Nhập tên, địa chỉ, giờ mở cửa và ảnh.
   - Ô **Nhân viên của chi nhánh**: chọn **tất cả** nhân viên của chi nhánh, kể cả thu ngân và pha chế. Người không có trong ô này không mở được quầy.
   - Kinh độ và vĩ độ: bấm giữ vị trí quán trên Google Maps rồi chép hai số (vĩ độ đứng trước, kinh độ đứng sau).
   - Bán kính giao hàng, đơn tối thiểu và phí giao hàng nhập `0`.
4. Tại dòng chi nhánh, mở **Bàn & QR**. Thêm từng bàn, tải ảnh QR và in ra dán. Đổi mã QR làm mã đã dán hết dùng được.
5. **Cửa hàng → Thực đơn → Nhóm món.** Tạo các nhóm như Trà sữa, Cà phê.
6. **Quản lý món → Thêm.** Nhập giá theo đồng, ví dụ `35000`.
   - Tab **Tùy chọn món**: chọn **Một mức giá**, hoặc **Nhiều lựa chọn (size, topping)** rồi tạo từng nhóm và nhập giá, tồn kho cho mỗi dòng.
   - Tab **Chi tiết món**: nhập một câu mô tả.
   - Khách không đặt được món hết tồn kho. Nhập số tồn đủ cho nhiều ngày nếu quán không đếm kho.
7. Tại dòng chi nhánh, mở **Chính sách**, đọc mẫu, điền thông tin người bán rồi **Công bố**. Làm trước khi nhận khách thật, cùng các việc trong [danh sách chuẩn bị](../ops/du-lieu-khach.md).
8. Đăng nhập thử bằng tài khoản thu ngân và pha chế trên máy ở quầy, rồi đặt một đơn thử từ điện thoại.

Cuối ngày, thu ngân mở **Quản lý đơn → Đối soát ca**, chọn giờ bắt đầu và kết thúc ca. Tiền mặt và chuyển khoản hiện riêng.

Đặt lịch nhận đơn QR ở **Cửa hàng → Chi nhánh → Giờ bán**, gồm giờ từng ngày trong tuần, ngày nghỉ và ngày có giờ riêng. Khi quán quá đông hoặc hết nguyên liệu, thu ngân bật **Tạm ngừng nhận đơn QR** ở quầy. Cả hai không chặn bán tại quầy. Chưa bật lịch tuần thì khách đặt được mọi lúc chi nhánh còn **Hoạt động**. Ô giờ mở cửa trong thông tin chi nhánh chỉ để hiển thị.
