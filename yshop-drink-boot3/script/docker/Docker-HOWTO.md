# Chạy yshop-drink ở máy phát triển

Chạy lệnh dưới đây tại thư mục gốc của repo. Cần Docker Compose v2, JDK 17, Maven, Node.js và pnpm.

## MySQL và Redis

```powershell
docker compose -f yshop-drink-boot3/script/docker/docker-compose.yml up -d --wait mysql redis
```

MySQL nhập `sql/yixiang-drink-open.sql` khi khởi tạo volume mới. Profile `local` kết nối tới cơ sở dữ liệu `yixiang-drink-open` trên cổng 3306 và Redis trên cổng 6379. Compose chỉ công bố cổng trên loopback. MySQL dùng `+07:00`.

### Dùng Laragon thay Docker

Có thể dùng MySQL và Redis đi kèm Laragon. Đã thử MySQL 8.4.3 và Redis 5.0.14.1 cho luồng QR. Tạo schema riêng, sau đó nhập seed, fixture và migration danh mục bàn theo hướng dẫn bên dưới. Chạy Spring Boot trực tiếp bằng JAR. Nếu chạy dịch vụ trên cổng thử riêng, ví dụ MySQL `3307` và Redis `6380`, đổi cổng trong JDBC URL và thêm `--spring.data.redis.port=6380`. Thiết lập tài khoản MySQL bằng `YSHOP_DB_USERNAME` và `YSHOP_DB_PASSWORD` hoặc cấu hình datasource tương ứng.

## Spring Boot

```powershell
Set-Location yshop-drink-boot3
mvn -pl yshop-server -am package "-Dmaven.test.skip=true"
Set-Location ..
docker compose -f yshop-drink-boot3/script/docker/docker-compose.yml up -d --build server
```

API chạy tại `http://localhost:48081`. Có thể thêm `--env-file yshop-drink-boot3/script/docker/docker.env` trước `-f` để truyền cấu hình riêng.

Sau khi build, có thể chạy JAR trực tiếp từ thư mục gốc bằng `java -jar yshop-drink-boot3/yshop-server/target/yshop-server.jar --spring.profiles.active=local`.

### HTTPS

Để thử HTTPS trực tiếp với Laragon, đặt `YSHOP_TLS_KEY_STORE` thành URI của tệp PKCS12 bên ngoài repo, ví dụ `file:///D:/certs/shop-drink.p12`, rồi cấp `YSHOP_TLS_KEY_STORE_PASSWORD` qua cấu hình bí mật của tiến trình. Tệp phải chứa khóa riêng và chuỗi chứng chỉ phù hợp với hostname mà trình duyệt mở. Sau đó chạy JAR với `--spring.profiles.active=local,tls` và các tham số MySQL, Redis của fixture. Profile `tls` mặc định nghe trên `127.0.0.1:48443` và bỏ qua các header chuyển tiếp. Có thể đặt `YSHOP_TLS_PORT` và `YSHOP_TLS_BIND_ADDRESS` khi cần đổi cổng hoặc địa chỉ nghe. Cấu hình `local` vẫn dùng HTTP để phát triển.

Khi phục vụ khách thật, dùng một tên miền có chứng chỉ tin cậy. Có thể kết thúc HTTPS ở reverse proxy và chỉ cho proxy truy cập cổng nội bộ của backend, hoặc dùng profile `tls` nếu proxy kết nối backend qua HTTPS. Trên cùng origin HTTPS, phục vụ Admin tại `/` và H5 tại `/h5/`, chuyển tiếp `/admin-api/` và `/app-api/` nguyên đường dẫn đến backend. Đặt `VITE_BASE_URL=''` và `VITE_UPLOAD_URL='/admin-api/infra/file/upload'` khi build Admin cho cấu hình cùng origin. Dùng URL HTTPS công khai cho mã QR, cấu hình kho tệp và webhook khi tích hợp cổng tiền thật.

## Admin

```powershell
Set-Location yshop-drink-vue3
pnpm install
pnpm dev
```

Mở URL mà Vite in ra. Profile phát triển kết nối tới API nội bộ trên cổng 48081.

### Kiểm tra bản production Admin

Từ `yshop-drink-vue3`, dùng `pnpm build:prod` để build với cấu hình trình duyệt mặc định. Trên máy ít bộ nhớ, có thể chọn bản cho trình duyệt hiện đại bằng biến `VITE_BUILD_MODERN`:

```powershell
$env:VITE_BUILD_MODERN = 'true'
$env:GOMEMLIMIT = '384MiB'
node --max-old-space-size=2150 ./node_modules/vite/bin/vite.js build --mode prod
pnpm serve:prod --host 127.0.0.1 --port 4173 --strictPort
```

Mở `http://127.0.0.1:4173/`. Profile `prod` trong repo dùng backend local trên cổng 48081. Bản hiện đại yêu cầu trình duyệt hỗ trợ top-level `await` trong mô-đun JavaScript. Khi ổ hệ thống thiếu chỗ, có thể đặt `TEMP` và `TMP` tới thư mục tạm trên ổ còn trống trước khi build.

## Menu H5 tại bàn

Sau khi nhập seed, chọn schema đích trong MySQL rồi chạy [migration danh mục bàn](../../sql/qr-01-store-table.sql). Trong Admin, mở **Bàn & QR** tại dòng chi nhánh, thêm bàn và tải ảnh QR. Đổi mã sẽ vô hiệu hóa mã đang dùng. Đặt `VITE_MALL_H5_DOMAIN` trước khi chạy hoặc build Admin nếu H5 phục vụ ở địa chỉ khác. Nếu để trống, Admin tạo đường dẫn `/h5/` trên cùng tên miền.

Bản H5 phát triển lấy thực đơn từ API cổng 48081. Khi triển khai, phục vụ `/h5/` và chuyển tiếp `/app-api/` tới Spring Boot trên cùng tên miền. Khách có thể chọn size, đường, đá, topping và số lượng để ghi lại danh sách món trên trang, sau đó gọi nhân viên để đặt. Tồn kho được kiểm tra khi chọn và sẽ cần xác nhận lại khi gửi đơn.

Chi nhánh đã cấu hình VND có nút **Xem báo giá**. Máy chủ tính lại từ SKU và số lượng. Để thử gửi và tra cứu đơn trên schema riêng, chạy migration QR và mở rộng cột tiền trước [migration đơn tại bàn](../../sql/ord-02-guest-order.sql), bật `YSHOP_GUEST_TABLE_ORDERS_ENABLED=true` cho Spring Boot thử nghiệm và build H5 với `VITE_GUEST_TABLE_ORDERS_ENABLED=true`. Khách có thể mở lại cùng trang QR trên thiết bị đã đặt để xem mã và trạng thái đơn. Luồng thu tiền, hủy và hoàn tiền đơn vãng lai sẽ được thử trong các mục POS.

Trong Admin, tab **Đơn chưa thanh toán** lọc các đơn theo chi nhánh và bàn. Quầy pha chế hiển thị món, số lượng và tùy chọn đã lưu từ lúc đặt. Sau migration đơn tại bàn, chạy lần lượt các migration [pha chế](../../sql/pos-01-guest-preparation.sql), [thu tiền mặt](../../sql/pos-03-guest-cash.sql), [hủy đơn](../../sql/pos-04-guest-cancel.sql), [ghi nhận chuyển khoản](../../sql/pos-05-guest-bank-transfer.sql), [phân loại đơn](../../sql/pos-06-counter-order.sql) và [quyền tạo đơn tại quầy](../../sql/pos-07-counter-permission.sql). Sau hai migration tem, chạy thêm [thu và hoàn tiền](../../sql/pos-08-settlement.sql) rồi [ca bán hàng](../../sql/pos-10-cash-shift.sql), [quản lý bàn](../../sql/ban-02-table-service.sql), [giờ bán](../../sql/gio-01-shop-hours.sql) , [tách tiền](../../sql/ban-03-split-payment.sql), [chính sách của quán](../../sql/pl-01-shop-policy.sql), [payOS](../../sql/pay-05-payos.sql) và [đối soát VietQR](../../sql/pay-06-vietqr-reconcile.sql) và [hoàn tiền từng món](../../sql/ban-04-partial-refund.sql). Migration phân loại đơn cần cả các cột [giao hàng](../../sql/del-02-delivery-order.sql). Fixture cấp quyền pha chế cho nhân viên pha chế và quyền thu, hủy cho thu ngân. Dùng tab **Đối soát ca** để xem tổng thu và hoàn theo giờ Việt Nam, tiền mặt và chuyển khoản tách riêng. Ca tính từ thời điểm bắt đầu đến trước thời điểm kết thúc, tối đa 24 giờ.

## Giới hạn yêu cầu của khách tại bàn

Backend dùng Redis để giới hạn riêng từng nhóm yêu cầu theo địa chỉ kết nối. Các mặc định mỗi phút là 120 lần tra bàn, 60 lần báo giá, 30 lần tạo đơn và 120 lần tra cứu đơn. Có thể chỉnh bằng `YSHOP_GUEST_RATE_RESOLVE_PER_MINUTE`, `YSHOP_GUEST_RATE_QUOTE_PER_MINUTE`, `YSHOP_GUEST_RATE_CREATE_PER_MINUTE` và `YSHOP_GUEST_RATE_RECEIPT_PER_MINUTE`.

Khi vượt mức, API trả HTTP `429` cùng `Retry-After`. Khi Redis không phục vụ được bộ đếm, API trả `503` để khách thử lại. Backend tính địa chỉ từ kết nối trực tiếp. Nếu dùng reverse proxy, cấu hình giới hạn theo khách ở proxy và tính đến lượng truy cập gộp khi đặt ngưỡng backend. Giữ mã yêu cầu tạo đơn khi thử lại để tránh tạo trùng.

## Sao lưu và thử phục hồi

Trên Laragon, dùng `mysqldump --single-transaction --hex-blob --no-tablespaces --set-gtid-purged=OFF` với đúng tên schema và `--result-file` trỏ đến tệp sao lưu trên ổ dữ liệu. Dùng tài khoản được cấp quyền và nhập mật khẩu qua dấu nhắc của MySQL. Tệp sao lưu có thể chứa dữ liệu cửa hàng nên cần giữ trong nơi chỉ người vận hành có quyền đọc.

Để thử phục hồi, tạo schema kiểm thử trống, chọn schema đó trong MySQL và dùng `SOURCE` để nhập bản sao lưu. Đối chiếu số bảng, số đơn, tổng tiền theo đơn vị và khả năng tải ảnh trước khi chấp nhận bản phục hồi. Với cùng một dữ liệu nguồn, có thể so thêm SHA-256 của các tệp lưu trong MySQL.

## VietQR mô phỏng

Trên schema fixture, chạy lần lượt migration [yêu cầu VietQR](../../sql/pay-02-guest-vietqr.sql), [sự kiện mô phỏng](../../sql/pay-03-simulated-vietqr-events.sql) và [rà soát ngoại lệ](../../sql/pay-04-vietqr-review.sql). Bật `YSHOP_GUEST_VIETQR_MODE=simulated` và đặt `YSHOP_GUEST_VIETQR_SIMULATED_CHECKSUM_KEY` riêng cho fixture với ít nhất 32 byte. Build H5 thử nghiệm với `VITE_GUEST_TABLE_ORDERS_ENABLED=true` và `VITE_GUEST_VIETQR_ENABLED=true`. Bật `VITE_GUEST_VIETQR_ENABLED=true` trong Admin thử nghiệm để mở tab **Ngoại lệ VietQR** cho thu ngân. Giữ backend mô phỏng trên loopback.

Webhook mô phỏng nhận chữ ký `X-Shop-Drink-Signature` là HMAC-SHA256 dạng hex trên nguyên văn body UTF-8. Đây là hợp đồng kiểm thử nội bộ. Mã mô phỏng không chuyển được tiền qua ngân hàng. Tài liệu [webhook payOS](https://payos.vn/docs/du-lieu-tra-ve/webhook/) mô tả hợp đồng cần tích hợp trước khi nhận tiền thật.

Thu ngân ghi chú xử lý trong tab **Ngoại lệ VietQR**. Khoản chuyển cần kiểm tra được tổng hợp riêng trong **Đối soát ca**, cùng khoảng giờ với tiền mặt. Chỉ sự kiện chuyển khoản mô phỏng khớp đơn mới được tính là đã ghi nhận. Ghi chú rà soát không làm thay đổi trạng thái đơn hoặc số tiền đã thu.

## Báo giá giao hàng mô phỏng

Nhập [cấu hình giao hàng của fixture](../../sql/del-02-vn-delivery-fixture.sql) rồi chạy backend với `YSHOP_DELIVERY_MAP_MODE=simulated` và `VND_PILOT_SHOP_IDS=91001`. Gọi `POST /app-api/store/delivery/quote` với `shopId=91001` và `destinationId` là `vn-pilot-in-range` (1.500 m), `vn-pilot-boundary` (3.000 m), `vn-pilot-outside` (3.001 m) hoặc `vn-pilot-unavailable` (không có tuyến). Hạn mức tính theo quãng đường mô phỏng và bao gồm điểm đúng 3.000 m. Phí giao cố định là 15.000 ₫, giá trị đơn tối thiểu là 35.000 ₫.

Để thử tạo đơn, chạy thêm [migration lưu điểm giao](../../sql/del-02-delivery-order.sql) sau migration đơn tại bàn và mở rộng cột tiền. `POST /app-api/store/delivery/orders` nhận `shopId`, `destinationId`, `requestId`, `expectedTotal` và `items`. Backend tính lại giá và lưu địa chỉ mẫu, quãng đường và phí giao cùng các dòng món. Gửi lại cùng `requestId` và nội dung sẽ trả về đơn cũ. Tra cứu qua `POST /app-api/store/delivery/orders/receipt` bằng `orderId` và `requestId`. Điểm giao do fixture xác định; API đặt tại bàn vẫn dùng mã QR của bàn.

### Đặt đơn giao hàng trên H5

Build H5 với `VITE_GUEST_DELIVERY_ENABLED=true` và `VITE_GUEST_TABLE_ORDERS_ENABLED=true`. Mở `/h5/#/pages/table-menu/table-menu?deliveryShopId=91001` trên máy chủ H5 đã cấu hình chuyển tiếp `/app-api/` tới backend thử nghiệm. Chọn món và một điểm giao mẫu, xem phí rồi gửi đơn. Khách có thể mở lại mã và trạng thái đơn trên thiết bị đã đặt.

Với VietQR mô phỏng, áp dụng các migration và cấu hình VietQR ở trên rồi build H5 thêm `VITE_GUEST_VIETQR_ENABLED=true`. Sau khi gửi đơn, khách mở yêu cầu VietQR từ biên nhận. Dùng webhook mô phỏng đã ký để xác nhận chuyển khoản thử.

### Xử lý đơn giao hàng ở quầy

Khởi động Admin với `VITE_GUEST_DELIVERY_ENABLED=true`. Thu ngân mở tab **Đơn giao hàng mô phỏng** trong **Quản lý đơn hàng**. Nhân viên pha chế mở tab cùng tên ở **Quầy pha chế**. Sau khi chọn chi nhánh, quầy xem địa chỉ mẫu, quãng đường, phí giao và tùy chọn từng món. Nhân viên có quyền pha chế cập nhật lần lượt các mốc **Chờ pha chế**, **Đang pha chế**, **Sẵn sàng giao** và **Đã giao**.

Với đơn trả tiền mặt, thu ngân bấm **Ghi nhận thu tiền mặt** sau khi đã nhận đủ tổng tiền gồm phí giao. Khi hủy đơn đã thu tiền mặt, thu ngân hoàn đủ tổng tiền cho khách và nhập lý do hủy. Đơn VietQR mô phỏng đã thanh toán chuyển sang **Chờ đối soát hoàn tiền** khi bị hủy. Báo cáo **Đối soát ca** tổng hợp tiền mặt tại bàn và tiền mặt đơn giao hàng theo cùng chi nhánh và khoảng giờ.

### Món thử hai loại topping

Nhập [fixture VND-06](../../sql/vnd-06-multi-topping-fixture.sql) vào schema thử nghiệm để thêm món có tổ hợp **Trân châu + thạch cà phê**. Tổ hợp dùng một SKU với giá và tồn kho riêng. Món mẫu 16 SKU vẫn dùng cho các ca hồi quy chọn size, đường, đá và topping.

### Thử voucher phần trăm cho đơn tại bàn

Bật gửi đơn tại bàn như trên. Đặt `YSHOP_GUEST_TABLE_VOUCHER_CODE=VND06TEST`, `YSHOP_GUEST_TABLE_VOUCHER_SHOP_ID=91001` và `YSHOP_GUEST_TABLE_VOUCHER_BASIS_POINTS=1251` trên backend thử nghiệm. Tỷ lệ này tương ứng 12,51%. `YSHOP_GUEST_TABLE_VOUCHER_MINIMUM` là tổng tiền món tối thiểu trước giảm, mặc định 0 đồng. `YSHOP_GUEST_TABLE_VOUCHER_CAP` là mức giảm tối đa tính theo đồng, mặc định `-1` để bỏ giới hạn. Để trống mã trên backend sẽ tắt voucher.

Build H5 với `VITE_GUEST_TABLE_VOUCHER_ENABLED=true`. Nhập mã tại thực đơn QR bàn, xem báo giá rồi gửi đơn. Hệ thống làm tròn tiền giảm một lần theo HALF_UP trên tổng tiền món, lưu tổng trước giảm, tiền giảm và số phải trả. Tiền mặt, VietQR mô phỏng và hoàn tiền dùng số phải trả đã lưu. Pilot cấu hình một mã dùng chung cho một chi nhánh và yêu cầu số phải trả lớn hơn 0 đồng.

## Tem từng ly

Chạy [migration hàng đợi tem](../../sql/prn-03-guest-label-queue.sql) và [migration lần in](../../sql/prn-04-guest-label-attempt.sql) theo thứ tự. Bật `YSHOP_GUEST_PRINT_QUEUE_ENABLED=true` trên backend và `VITE_GUEST_PRINT_QUEUE_ENABLED=true` cho Admin. Khi nhân viên bắt đầu pha một đơn mới, hệ thống tạo một tem cho mỗi ly. Mở tab **Tem từng ly** ở quầy pha chế để in từng tem qua hộp thoại của trình duyệt.

Mẫu thử dùng khổ 50 × 30 mm. Khi có Xprinter, chọn đúng máy và khổ giấy trong driver Windows, tắt đầu trang và chân trang, rồi in thử trước khi dùng tại quầy. Sau khi kiểm tra tem, nhân viên xác nhận đã in hoặc ghi lỗi. Nếu chưa rõ máy đã ra tem hay chưa, kiểm tra tem thực tế trước khi bấm in lại.

## Dữ liệu thử nghiệm cho quán Việt Nam

1. Tạo schema mới `yshop-drink-vn-fixture` với bộ ký tự `utf8mb4`. Nhập [seed gốc](../../sql/yixiang-drink-open.sql) vào schema mới, sau đó nhập [fixture Việt Nam](../../sql/vn-local-fixture.sql). Seed gốc tái tạo bảng, vì vậy hãy dùng schema vừa tạo cho lần nhập này.

   Seed đã bỏ log, phiên đăng nhập và dữ liệu gửi tin từ hệ cũ. SMTP mẫu được vô hiệu hóa, cấu hình S3 phụ cần thông tin riêng nếu dùng. Xem [kiểm kê kết nối bên thứ ba](../../sql/sec-01-external-inventory.md).

   Những ảnh mẫu có nội dung sẵn trong MySQL dùng đường dẫn tương đối `/admin-api/infra/file/4/get/...`. Admin chạy qua Vite chuyển tiếp đường dẫn này tới `VITE_BASE_URL`. Khi triển khai bản tĩnh, chuyển tiếp cùng đường dẫn tới backend trên tên miền của Admin và H5. Đặt URL công khai trong cấu hình kho tệp MySQL chính để các lần tải ảnh mới trả về địa chỉ đúng. Giữ đường dẫn công khai này dành cho tài nguyên như ảnh món và ảnh chi nhánh.

   Có thể nhập thêm [thông báo mẫu tiếng Việt](../../sql/loc-02-vn-demo-notices.sql). Script chỉ cập nhật ba thông báo gốc trong schema fixture nếu tiêu đề và nội dung vẫn khớp dữ liệu mẫu.

   Với schema đã cài từ trước, chạy [địa chỉ ảnh tải lên](../../sql/loc-03-file-domain.sql) rồi khởi động lại backend. Nếu thiếu bước này, ảnh tải lên từ Admin vẫn trỏ về `http://localhost:48081` và khách không xem được.

   Với schema đã cài từ trước, chạy tiếp [nhãn mặc định tiếng Việt](../../sql/loc-04-default-option-label.sql) sau `loc-03`. Món lưu với "Tùy chọn món: không" có một nhóm và một dòng giá giữ chỗ trong kho dữ liệu; script đổi tên cũ `规格`/`默认` thành `Quy cách`/`Mặc định`, xóa chữ `默认` khỏi các dòng món của đơn cũ và đổi nhãn `全部` của quảng cáo thành `Tất cả`. Backend ẩn nhóm giữ chỗ này khỏi thực đơn, biên nhận, hàng chờ pha chế, tem và tệp Excel dù tên cũ hay mới, nên có thể chạy script trước hoặc sau khi cập nhật backend, và chạy lại nhiều lần vẫn an toàn.
2. Để giữ môi trường mặc định, chạy thêm JAR ở cổng `48082` và Redis database `13`. Đặt thông tin đăng nhập MySQL theo môi trường local của bạn.

   ```powershell
   java -jar yshop-drink-boot3/yshop-server/target/yshop-server.jar --spring.profiles.active=local --server.address=127.0.0.1 --server.port=48082 --spring.data.redis.database=13 '--spring.datasource.dynamic.datasource.master.url=jdbc:mysql://127.0.0.1:3306/yshop-drink-vn-fixture?useSSL=false&connectionTimeZone=%2B07:00&forceConnectionTimeZoneToSession=true&allowPublicKeyRetrieval=true&nullCatalogMeansCurrent=true'
   ```

3. Kiểm tra `GET /app-api/product/products?shopId=91001` qua cổng `48082`. Chi nhánh mẫu có một món với 16 tổ hợp size, đường, đá và topping. Hai tài khoản local trong fixture chỉ có quyền đọc đơn. Dùng tài khoản quản trị để tạo hai bàn `VN-01` và `VN-02` cho chi nhánh `91001` sau khi chạy migration danh mục bàn.
4. Khi thử giao diện với fixture, đặt `VITE_BASE_URL=http://localhost:48082` và `VITE_UPLOAD_URL=http://localhost:48082/admin-api/infra/file/upload` trước khi chạy hoặc build Admin. Với bản H5 đã build, chuyển tiếp `/app-api/` tới cổng `48082` và mở liên kết QR do Admin cấp.
5. Để thử hiển thị giá VND của danh mục, đặt `VND_PILOT_SHOP_IDS=91001` cho tiến trình Spring Boot fixture. Chỉ thêm mã chi nhánh có bảng giá đã nhập theo đồng. Fixture còn dữ liệu mẫu của các chi nhánh cũ, vì vậy cấu hình định dạng tiền toàn cục của Admin phải để trống khi thử dữ liệu hỗn hợp.

   `VND_PILOT_SHOP_IDS` nhận một trong ba dạng:

   | Giá trị | Chi nhánh bán theo đồng |
   | --- | --- |
   | để trống (mặc định) | Chưa chi nhánh nào. Báo giá, đơn tại bàn và đơn giao hàng VND đều bị từ chối. |
   | `91001` hoặc `91001,91002` | Chỉ các chi nhánh có mã trong danh sách. Mã là số nguyên dương, cách nhau bằng dấu phẩy. |
   | `*` hoặc `all` (không phân biệt hoa thường) | Mọi chi nhánh, kể cả chi nhánh tạo sau này. |

   Chỉ dùng `*` cho bản triển khai mà toàn bộ bảng giá trong schema đã nhập theo đồng, đúng như [quy ước tính tiền VND](../../sql/vnd-contract.md) yêu cầu triển khai và schema riêng cho VND. Schema còn chi nhánh dùng bảng giá cũ thì liệt kê từng mã. Giá trị sai dạng, ví dụ `91001;91002`, `abc`, `0` hoặc thừa dấu phẩy, làm backend dừng ngay lúc khởi động với thông báo `VND_PILOT_SHOP_IDS không hợp lệ` kèm giá trị đã đặt, thay vì chạy mà không chi nhánh nào bán được.

6. Tài khoản nhân viên phải thuộc một chi nhánh. Trong Admin, mở chi nhánh và chọn nhân viên ở ô **Nhân viên** trước khi giao tài khoản. Nhân viên có vai trò nhưng chưa thuộc chi nhánh nào sẽ thấy thông báo "Tài khoản chưa được gắn với chi nhánh nào. Vui lòng báo quản lý." khi đăng nhập, và phiên đang mở của họ ngừng hoạt động. Chỉ tài khoản có vai trò `super_admin` xem được mọi chi nhánh mà không cần gắn.

7. Nhân viên nhập từ tệp Excel không có mật khẩu mặc định. Mỗi tài khoản nhận một mật khẩu ngẫu nhiên không ai biết, nên quản lý bấm **Đặt lại mật khẩu** cho từng người rồi mới giao tài khoản. Khóa tài khoản, xóa tài khoản hoặc đặt lại mật khẩu sẽ đăng xuất nhân viên đó khỏi mọi thiết bị.

### Bảng giá VND mẫu

Chi nhánh `91001` có món Trà sữa Hồng Trà (`91001`). Giá gốc size M là 35.000 ₫, size L thêm 5.000 ₫ và trân châu thêm 5.000 ₫.

| Size | Không topping | Trân châu |
| --- | ---: | ---: |
| M | 35.000 ₫ | 40.000 ₫ |
| L | 40.000 ₫ | 45.000 ₫ |

Mỗi ô gồm bốn biến thể với đường `0%` hoặc `50%` và `Ít đá` hoặc `Không đá`. Hai tùy chọn này giữ nguyên giá, tổng cộng có 16 SKU. Kiểm tra `GET /app-api/product/detail/91001` trên cổng `48082`. Danh sách `productValue` phải đủ 16 SKU và khớp bảng trên. Luồng QR H5 đã kiểm tra đủ 16 SKU ở **ORD-01**. Bật cả cấu hình backend và H5 ở phần đặt món tại bàn để thử gửi đơn.

Khi nhập bảng giá cho pilot, dùng schema riêng và chỉ dùng giá VND đã được cửa hàng duyệt. Đối chiếu mỗi tổ hợp cùng giá nguyên theo đồng, tình trạng bán và tồn kho. So số SKU và giá giữa cơ sở dữ liệu và API trước khi thử đặt món. Fixture này vẫn chứa bản sao dữ liệu cũ từ seed, vì vậy giới hạn việc kiểm thử VND ở chi nhánh `91001`. Chỉ bật format VND toàn cục cho môi trường đã phân loại xong dữ liệu tiền.
