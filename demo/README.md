# Chạy demo Tiệm Trà Nhà Gạo trên Windows

## Chuẩn bị một lần

1. Nhờ người cài đặt bật MySQL trong Laragon và chuẩn bị **schema riêng cho demo** theo [hướng dẫn Laragon](../yshop-drink-boot3/script/docker/Docker-HOWTO.md). Cần seed, fixture Việt Nam, món Trà sữa trân châu thạch cà phê, các migration QR, đơn hàng, POS, VietQR, tem, giao hàng, và cấu hình giao hàng mẫu. Chuẩn bị sẵn tài khoản Admin có quyền mở danh sách chi nhánh.
2. Sao chép `demo.local.env.example` thành `demo.local.env` trong thư mục này. Điền `DB_USER`, `DB_PASSWORD`, `DB_SCHEMA` và cổng MySQL. Nếu máy có nhiều card mạng, điền IPv4 của Wi-Fi vào `DEMO_LAN_IP`. Giữ tệp này trên máy demo.
3. Máy cần Java 17, Node.js và Admin đã có `node_modules`. Cần Maven khi launcher phải build backend. H5 repo dùng cấu trúc UniApp HBuilderX và không có lệnh npm để chạy H5. Launcher dùng bộ CLI UniApp Vue 3 đã cài, có `@dcloudio/vite-plugin-uni`, `@dcloudio/uni-app`, `@dcloudio/uni-h5`, Vue, Sass, Less và phụ thuộc trong [package.json H5](../yshop-drink-uniapp-vue3/package.json). Nếu máy chưa có bộ công cụ kiểm thử cạnh repo trong `.yshop-h5-verification`, nhờ người cài chỉ `H5_TOOLCHAIN` tới thư mục dự án CLI đã chuẩn bị. Launcher không cài thêm gói.

## Cập nhật schema demo đã có

Bản có nút **Đã nhận chuyển khoản** cần thêm một cột trong sổ thu tiền. Thiếu cột này, thu tiền mặt, hủy đơn đã thu, đối soát ca và Tổng quan quán đều báo lỗi. Sao lưu schema rồi chạy [migration chuyển khoản](../yshop-drink-boot3/sql/pos-05-guest-bank-transfer.sql) **trước** khi khởi động lại demo. Thay cổng, tài khoản và tên schema theo `demo.local.env`.

```powershell
mysql --default-character-set=utf8mb4 -h 127.0.0.1 -P 3306 -u demo_user -p yshop-drink-vn-fixture -e "source yshop-drink-boot3/sql/pos-05-guest-bank-transfer.sql"
```

Bản có phân loại đơn (POS-06) bản thu, hoàn tiền mới (POS-08) và bản có ca bán hàng (POS-10), cùng bản quản lý bàn, giờ bán và tách tiền (Mốc 2) cần thêm cột và bảng. Thiếu các cột này, khách không gửi được đơn, quầy không thu được tiền và không tạo được tem, nên `start-demo.ps1` sẽ dừng và nhắc. Sau migration chuyển khoản, chạy lần lượt [phân loại đơn](../yshop-drink-boot3/sql/pos-06-counter-order.sql), [quyền tạo đơn tại quầy](../yshop-drink-boot3/sql/pos-07-counter-permission.sql), [thu, hoàn tiền](../yshop-drink-boot3/sql/pos-08-settlement.sql), [ca bán hàng](../yshop-drink-boot3/sql/pos-10-cash-shift.sql), [quản lý bàn](../yshop-drink-boot3/sql/ban-02-table-service.sql), [giờ bán](../yshop-drink-boot3/sql/gio-01-shop-hours.sql) , [tách tiền](../yshop-drink-boot3/sql/ban-03-split-payment.sql), [chính sách của quán](../yshop-drink-boot3/sql/pl-01-shop-policy.sql), [payOS](../yshop-drink-boot3/sql/pay-05-payos.sql), [đối soát VietQR](../yshop-drink-boot3/sql/pay-06-vietqr-reconcile.sql) và [hoàn tiền từng món](../yshop-drink-boot3/sql/ban-04-partial-refund.sql):

```powershell
mysql --default-character-set=utf8mb4 -h 127.0.0.1 -P 3306 -u demo_user -p yshop-drink-vn-fixture -e "source yshop-drink-boot3/sql/pos-06-counter-order.sql"
```

```powershell
mysql --default-character-set=utf8mb4 -h 127.0.0.1 -P 3306 -u demo_user -p yshop-drink-vn-fixture -e "source yshop-drink-boot3/sql/pos-07-counter-permission.sql"
```

```powershell
mysql --default-character-set=utf8mb4 -h 127.0.0.1 -P 3306 -u demo_user -p yshop-drink-vn-fixture -e "source yshop-drink-boot3/sql/pos-08-settlement.sql"
```

```powershell
mysql --default-character-set=utf8mb4 -h 127.0.0.1 -P 3306 -u demo_user -p yshop-drink-vn-fixture -e "source yshop-drink-boot3/sql/pos-10-cash-shift.sql"
```

```powershell
mysql --default-character-set=utf8mb4 -h 127.0.0.1 -P 3306 -u demo_user -p yshop-drink-vn-fixture -e "source yshop-drink-boot3/sql/ban-02-table-service.sql"
```

```powershell
mysql --default-character-set=utf8mb4 -h 127.0.0.1 -P 3306 -u demo_user -p yshop-drink-vn-fixture -e "source yshop-drink-boot3/sql/gio-01-shop-hours.sql"
```

```powershell
mysql --default-character-set=utf8mb4 -h 127.0.0.1 -P 3306 -u demo_user -p yshop-drink-vn-fixture -e "source yshop-drink-boot3/sql/ban-03-split-payment.sql"
```

```powershell
mysql --default-character-set=utf8mb4 -h 127.0.0.1 -P 3306 -u demo_user -p yshop-drink-vn-fixture -e "source yshop-drink-boot3/sql/pl-01-shop-policy.sql"
```

```powershell
mysql --default-character-set=utf8mb4 -h 127.0.0.1 -P 3306 -u demo_user -p yshop-drink-vn-fixture -e "source yshop-drink-boot3/sql/pay-05-payos.sql"
```

```powershell
mysql --default-character-set=utf8mb4 -h 127.0.0.1 -P 3306 -u demo_user -p yshop-drink-vn-fixture -e "source yshop-drink-boot3/sql/pay-06-vietqr-reconcile.sql"
```

```powershell
mysql --default-character-set=utf8mb4 -h 127.0.0.1 -P 3306 -u demo_user -p yshop-drink-vn-fixture -e "source yshop-drink-boot3/sql/ban-04-partial-refund.sql"
```

Migration quyền tạo đơn mở tab **Bán tại quầy** trong **Quản lý đơn** cho thu ngân. Thiếu tệp này thì tab không hiện, các màn khác vẫn chạy. Nhân viên đăng nhập lại sau khi chạy.

Ngay sau khi nâng cấp, tab **Sơ đồ bàn** có thể hiện khách ở các bàn còn đơn cũ chưa thu. Thu hoặc hủy các đơn đó trước buổi demo.

Các tệp này chạy lại được nhiều lần. Các khoản đã ghi trước đó được giữ nguyên và tính là tiền mặt. Bản backend cũ vẫn chạy được trên schema đã cập nhật.

## Cập nhật doanh số trước buổi demo

Dữ liệu của Tiệm Trà Nhà Gạo là hư cấu. Quán có 18 món thuộc 5 nhóm, trong đó có ba món đá xay mới gồm Matcha đá xay, Bánh quy kem đá xay và Sô-cô-la đá xay.

Bật MySQL rồi chạy lệnh sau từ thư mục gốc để cập nhật doanh số 14 ngày tính đến hôm nay. Tùy chọn `-SalesOnly` giữ nguyên các dữ liệu khác và đưa các bàn đã phục vụ xong về trạng thái trống.

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\demo\reset-demo-data.ps1 -SalesOnly
```

## Trước buổi demo 15 phút

1. Mở Laragon và bật **MySQL**. Đảm bảo máy và điện thoại cùng Wi-Fi. Mở Windows PowerShell trong thư mục gốc của dự án.
2. Nếu cần làm mới dữ liệu, dừng bản demo đang chạy và sao lưu schema trước. Chạy lệnh sau rồi **gõ đúng tên schema** khi được hỏi. Bước này dọn lịch sử kiểm thử và nạp lại dữ liệu mẫu. Chỉ cần thực hiện khi muốn làm mới.

   ```powershell
   powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\demo\reset-demo-data.ps1
   ```

3. Chạy lệnh dưới đây và chờ thông báo Admin đã sẵn sàng. Redis đang chạy sẽ được dùng lại. Lần đầu có thể mất vài phút để build. Nếu lỗi, xem nhật ký trong `demo\.run`.

   ```powershell
   powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\demo\start-demo.ps1 -OpenBrowser
   ```

4. Dùng tài khoản quản trị đã chuẩn bị, mở danh sách chi nhánh, chọn **Tiệm Trà Nhà Gạo → Bàn & QR**, rồi chọn **Bàn 01** đến **Bàn 04** để mở liên kết hoặc tải mã. Kiểm tra mã bằng điện thoại trước buổi demo. Liên kết phải bắt đầu bằng địa chỉ H5 trên mạng nội bộ mà launcher in ra. Nếu không mở được, kiểm tra `DEMO_LAN_IP`, cổng Admin trong tường lửa Windows và khả năng các thiết bị cùng Wi-Fi kết nối với nhau.
5. Thử gửi một ly từ điện thoại. Dùng `vnbarista` để mở quầy pha chế và tem từng ly, dùng `vncashier` để ghi nhận tiền mặt hoặc chuyển khoản và xem đối soát ca. Nút **Đã nhận chuyển khoản** chỉ ghi lại việc thu ngân đã thấy tiền vào tài khoản của quán, hệ thống không kiểm tra với ngân hàng. Trong ca, chuyển khoản có dòng thu và hoàn riêng, còn **Tiền mặt thực thu** chỉ tính tiền trong két. Hai tài khoản dùng mật khẩu mẫu `YshopVnLocal2026`. Có thể lưu tem PDF qua hộp thoại in của trình duyệt. Với VietQR mô phỏng, khách mở yêu cầu thanh toán từ biên nhận. Để ghi nhận chuyển khoản thử, người cài đặt cần đặt khóa riêng `VIETQR_CHECKSUM_KEY` và gửi webhook đã ký như trong [hướng dẫn VietQR](../yshop-drink-boot3/script/docker/Docker-HOWTO.md#vietqr-mô-phỏng).

## Trang giới thiệu cho chủ quán

Khi demo đang chạy, mở `http://127.0.0.1:5173/gioi-thieu.html`, hoặc địa chỉ Wi-Fi mà launcher in ra để xem trên điện thoại. Trang có cách vận hành, giá, câu hỏi thường gặp và nút mở thực đơn Bàn 01. Trên laptop, chủ quán quét mã ngay trên trang.

Điền `SALES_NAME` và `SALES_PHONE` (số Zalo) trong `demo.local.env` rồi khởi động lại demo để hiện nút **Nhắn Zalo** và **Gọi điện**. Chân trang hiện thêm `SALES_BUSINESS` (tên công ty hoặc hộ kinh doanh, mã số thuế), `SALES_ADDRESS`, `SALES_AREA`, `SALES_EMAIL` và `SALES_HOURS` nếu có điền. `SALES_DATA_POLICY` là cam kết về sao lưu, thời gian lưu và trả dữ liệu, hiện trong mục hỏi đáp. Chỉ ghi điều đã làm được. Dòng nào để trống thì trang không hiện. Launcher ghi cấu hình vào `yshop-drink-vue3/public/gioi-thieu/config.js`, tệp này không đưa vào git. Giá trên trang phải khớp [gói dịch vụ](sales/goi-dich-vu-de-xuat.md).

## Chuyển sang chỉ xem thực đơn

Từ thư mục gốc, dừng demo rồi khởi động với `-MenuOnly` để tắt gửi đơn từ H5.

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\demo\stop-demo.ps1
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\demo\start-demo.ps1 -MenuOnly
```

Chờ Admin sẵn sàng rồi quét lại cùng thẻ QR và tải lại trang trên điện thoại. Khách vẫn xem thực đơn, chọn món và xem báo giá. Hai chế độ dùng cùng địa chỉ H5 và cổng khi cấu hình mạng giữ nguyên. Để mở lại nhận đơn, chạy lệnh dừng rồi chạy lại `start-demo.ps1` bỏ `-MenuOnly`.

Mỗi lần chuyển đều build lại H5 và khởi động lại dịch vụ demo. Dự trù vài phút cho mỗi lượt chuyển, lâu hơn nếu Maven phải build backend. Bấm giờ khi diễn tập trên máy mang đi demo. Nếu vượt thời lượng của cảnh, dùng đoạn quay sẵn và nói rõ đó là bản ghi.

## Tùy chọn build backend

Launcher tự chạy `mvn -pl yshop-server -am package -Dmaven.test.skip=true` khi thiếu JAR hoặc khi có tệp `.java`, `.xml` (kể cả `pom.xml`) hoặc `.yaml` trong backend mới hơn JAR. Các thư mục `target` được bỏ qua khi dò tệp nguồn. Dùng `-Rebuild` để buộc build backend hoặc `-NoBuild` để dùng JAR đang có. `-NoBuild` cần có sẵn JAR và vẫn build H5.

## Sau buổi demo

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\demo\stop-demo.ps1
```

Cả ba lệnh nhận `-DryRun` hoặc `-WhatIf` để xem trước.

Mặc định Admin dùng cổng `5173`, chuyển tiếp `/h5/` tới bản H5 production tại `127.0.0.1:5198`, và chuyển tiếp API cùng địa chỉ tới Spring tại `127.0.0.1:48144`. Launcher đặt `VITE_MALL_H5_DOMAIN` theo địa chỉ Wi-Fi của máy để QR mở được trên điện thoại. Chạy lại launcher sau khi đổi Wi-Fi hoặc đổi cổng.
