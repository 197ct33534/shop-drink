# Shop Drink · Đặt món và vận hành quán tại Việt Nam

Shop Drink phát triển từ [yshop-drink](https://github.com/guchengwuyue/yshop-drink) cho quán trà sữa, cà phê và đồ uống tại Việt Nam. Luồng chính là khách quét QR trên bàn, chọn món và tùy chọn trên điện thoại, gửi đơn cho quầy, rồi thanh toán tại chỗ.

## Dữ liệu mẫu Việt Nam trên Laragon

**Tiệm Trà Nhà Gạo** (chi nhánh `91001`) có bốn bàn QR và 18 món thuộc năm nhóm gồm Trà sữa, Trà trái cây, Cà phê, Matcha và ca cao, Đá xay. Giá từ 28.000 ₫ cho cà phê đen đá size M. Cả 10 món mới đều có hai size M và L, size L thêm 7.000 ₫.

Trong Admin, mở danh sách bàn của chi nhánh và lấy mã QR của **Bàn 01** đến **Bàn 04** để đặt thử. Phiếu giảm 5.000 ₫ cho đơn từ 50.000 ₫ và phần thưởng trà sữa 100 điểm được tạo ở trạng thái chưa phát hành.

Để tạo lại bộ mẫu, sao lưu schema fixture đang được Spring sử dụng. Sau khi đã nhập [fixture cơ sở](yshop-drink-boot3/sql/vn-local-fixture.sql), [món hai topping](yshop-drink-boot3/sql/vnd-06-multi-topping-fixture.sql) và các migration QR, đơn hàng, POS, VietQR, tem và giao hàng, chọn schema đó trong MySQL và chạy lần lượt các tệp sau. Dừng nếu có lỗi.

1. [Dọn đơn, khách và bàn kiểm thử đã nhận diện](yshop-drink-boot3/sql/vn-demo-history-cleanup.sql).
2. [Thay cửa hàng, phiếu giảm giá, phần thưởng và nội dung dịch vụ mẫu](yshop-drink-boot3/sql/vn-business-refresh-fixture.sql).
3. [Nạp danh mục, món và SKU Việt Nam](yshop-drink-boot3/sql/vn-catalog-refresh-fixture.sql).
4. [Cập nhật mẫu tùy chọn, địa chỉ quán và danh mục tham chiếu Admin](yshop-drink-boot3/sql/vn-demo-admin-data.sql).
5. [Tạo bốn bàn với mã QR riêng](yshop-drink-boot3/sql/vn-demo-tables.sql). Chạy lại sẽ giữ nguyên mã QR từng bàn.

## Đã kiểm tra trên Laragon

Trong các kết quả dưới đây, Quán mẫu Sài Gòn là tên cũ của chi nhánh `91001`, nay là Tiệm Trà Nhà Gạo.

- **Giỏ hàng H5 tại Bàn 02.** Thêm một rồi hai ly cà phê sữa đá M tạo một dòng ba ly dùng ghi chú mới nhất. Một ly L giữ ghi chú riêng. Tổng tiền là 133.000 ₫, còn 96.000 ₫ khi xóa ly L. Xóa dòng cuối đưa khách về thực đơn với giỏ trống.
- **Phân quyền tại quầy.** Pha chế mở được hàng chờ và tem từng ly. Thu ngân mở được lịch sử đơn và đối soát ca. Khi mở trực tiếp đường dẫn của vai trò kia, cả hai phiên Chrome đều chuyển sang trang 404 tiếng Việt và không hiển thị dữ liệu đơn.
- **Tổng quan quán.** Sau đơn #1128, Quán mẫu Sài Gòn hiển thị 1 đơn, 2 ly, doanh thu 76.000 ₫ và hàng chờ pha chế trống. Số liệu khớp với đối soát ca và MySQL.
- **Chế độ chỉ xem thực đơn.** Khi chạy `demo/start-demo.ps1 -MenuOnly`, QR Bàn 02 vẫn mở đủ 8 món. Khách lưu được cà phê sữa đá M, xem giá 32.000 ₫ và thấy hướng dẫn gọi tại quầy. Nút gửi đơn được ẩn. Sau khi khởi động lại ở chế độ nhận đơn, cùng mã QR mở được màn chọn món và nút thêm vào giỏ.

- **QR và thực đơn Quán mẫu Sài Gòn.** Trên Chrome ở kích thước điện thoại, ảnh QR từ Admin của cả bốn bàn đều mở đúng bàn, hiện đủ 4 nhóm và 8 món. Logic chọn món H5 và API báo giá khớp cả 29 SKU. Chọn mỗi SKU một ly cho tổng 1.185.000 ₫. Sau đơn #1128, tồn kho còn 418 ly.
- **Excel và tem đơn #1128.** Lọc theo ngày tạo hoặc thời điểm thanh toán đều xuất đúng một dòng cho đơn này. Giờ tạo, giờ thu và số tiền mặt 76.000 ₫ khớp MySQL. Đã sửa lỗi lặp chữ “Bàn” và kiểm tra lại PDF 50 × 30 mm. Cả hai tem đều ghi “Bàn 01”, ly 1/2 là cà phê sữa đá M và ly 2/2 là trà đào cam sả L.

- **Quán mẫu Sài Gòn · Đơn #1128 trên `master_min`.** Đã giải mã ảnh QR Bàn 01 từ Admin và mở liên kết bằng Chrome ở kích thước điện thoại. Khách đặt một cà phê sữa đá M (32.000 ₫) và một trà đào cam sả L (44.000 ₫). Quầy nhận đơn, bắt đầu pha, báo món sẵn sàng, thu tiền mặt và giao món. H5 cập nhật biên nhận thành **Đã thanh toán**. Mỗi SKU đã chọn giảm một ly và hàng đợi tạo hai tem. Sổ quỹ và màn Đối soát ca cùng ghi nhận đúng một lượt thu 76.000 ₫, hoàn 0 ₫, thực thu **76.000 ₫**.

- **LOC-01 · Tìm kiếm menu tiếng Việt.** Chrome xác nhận tìm được bằng nhãn có dấu hoặc không dấu, tên gốc và đường dẫn. Kết quả hiển thị nhãn tiếng Việt và mở đúng màn. Thu ngân chỉ thấy màn trong phạm vi quyền.
- **Admin production đã kiểm tra tìm menu trên Laragon.** Trên bản build `78d3907`, quản trị viên tìm được Khu vực bằng chữ có dấu, không dấu và chữ hoa. Thu ngân tìm được màn Đơn hàng theo đường dẫn đã cấp quyền và không thấy màn Khu vực.

- **LOC-01 · Chọn từ điển và trình soạn thảo thông báo.** Chrome kiểm tra kéo trường Chọn từ điển vào biểu mẫu, chọn Thành viên trong bản xem trước và xác nhận JSON giữ đúng mã từ điển. Trình soạn thảo hiển thị gợi ý và nhãn công cụ tiếng Việt, nhập được nội dung và hủy mà không lưu.

- **LOC-01 · Thiết kế biểu mẫu, thanh đầu trang, lịch tác vụ và WeChat.** Chrome kiểm tra danh mục thành phần tiếng Việt, bản xem trước và hộp thoại JSON, chuông thông báo, hộp thoại khóa màn hình, mẫu lịch Mỗi giờ và các lựa chọn loại tin nhắn, khớp từ khóa. Chrome với Laragon đã kiểm tra kéo ô văn bản và ô số vào vùng thiết kế, sửa tiêu đề và đổi thứ tự. Bản xem trước và JSON khớp thứ tự và tiêu đề đã chỉnh.

- **LOC-01 · Sinh mã, Trình tạo biểu mẫu, menu và WeChat.** Chrome kiểm tra danh sách, biểu mẫu và bản xem trước của Sinh mã, nút và hộp thoại tạo JSON, sáu nhãn menu quản trị và mười màn WeChat. Dữ liệu Thống kê, Bản nháp và Lịch sử xuất bản dùng phản hồi mô phỏng.

- **LOC-01 · Việt hóa thêm màn Admin.** Chrome đã kiểm tra OAuth2, thông báo nội bộ, vị trí công việc, tác vụ định kỳ, nhật ký API, nguồn dữ liệu, giám sát Redis, SMS, email và mẫu tin WeChat. Các ca mở biểu mẫu không lưu cấu hình hoặc gửi tin. WebSocket đã Việt hóa nhãn và chưa có tuyến bật để kiểm tra.

- **LOC-01 · Khu vực đã Việt hóa.** Chrome tải đủ 31 mục cấp cao và kiểm tra hộp thoại tra cứu IP. Tên địa danh trong dữ liệu gốc được giữ nguyên.

- **LOC-01 · Cấu hình tệp đã Việt hóa.** Chrome đã kiểm tra bộ lọc, mở cấu hình lưu trữ MySQL và hiển thị các trường FTP. Lần kiểm tra không lưu cấu hình hoặc kết nối dịch vụ bên ngoài.

- **TIME-01 hoàn tất.** Theo giờ Việt Nam, khoản thu lúc 23:59:59 và khoản thu lúc 00:00:00 thuộc hai ngày khác nhau trong API đối soát ca và file Excel lọc theo ngày thu. Excel lọc theo ngày tạo vẫn gom hai đơn được tạo cùng ngày.
- **TIME-01/POS-05 đã kiểm tra hoàn tiền khác ngày.** Ca ngày thu ghi 40.000 ₫, ca ngày sau ghi hoàn 40.000 ₫ và thu ròng −40.000 ₫. Excel lọc theo ngày thu vẫn chỉ có đơn ở ngày thu ban đầu.
- **ENV-04 hoàn tất cho trình duyệt hiện đại.** Bản production Admin build thành công. Chrome mở trang đăng nhập tiếng Việt, gọi API Laragon và tải được menu theo quyền cùng trang Đơn hàng.
- H5 tiếng Việt mở từ QR bàn, hỗ trợ khách vãng lai chọn size, đường, đá, topping và số lượng. Đã kiểm tra đủ 16 tổ hợp SKU trên món mẫu.
- Khách xem mã và trạng thái đơn trên thiết bị đã đặt. Yêu cầu gửi lại dùng cùng mã để tránh tạo đơn trùng.
- **Đã kiểm tra chế độ tắt đặt món.** QR vẫn mở thực đơn và báo giá thường. Khách có thông tin tra cứu đúng vẫn xem được biên nhận cũ. Tạo đơn mới, voucher và VietQR mô phỏng bị chặn, tồn kho giữ nguyên.
- **ORD-02/03 đã kiểm tra trên Laragon.** Hai khách cùng đặt SKU chỉ còn một ly thì chỉ một đơn được tạo. Gửi lại yêu cầu đã thành công trả đúng đơn cũ, và hủy đơn chưa thu tiền hoàn lại tồn kho.
- **ORD-03/05 đã kiểm tra ca mất phản hồi.** Khi Laragon đã lưu đơn nhưng Chrome mất phản hồi, tải lại H5 và thử lại mở đúng biên nhận cũ. Hệ thống chỉ tạo một đơn và trừ kho một lần.
- Quầy nhận đơn, cập nhật pha chế, thu tiền mặt, hủy, hoàn đủ và đối soát ca theo giờ Việt Nam.
- **POS-02 đã kiểm tra qua API trên Laragon.** Hai đơn gửi đồng thời tại cùng bàn xuất hiện riêng trong hàng đợi với đúng SKU, tùy chọn, số lượng và đơn giá. Cập nhật trạng thái một đơn không ảnh hưởng đơn kia. Nhân viên ngoài phạm vi chi nhánh bị từ chối.
- **POS-02 đã kiểm tra ghi chú từng dòng món.** H5 và backend chấp nhận 120 ký tự, backend từ chối 121 ký tự hoặc ký tự xuống dòng. Quầy pha chế hiển thị ghi chú đã lưu. Sửa ghi chú yêu cầu báo giá lại. Gửi lại sau khi mất phản hồi giữ đúng ghi chú và mã đơn. Đơn cũ không có ghi chú vẫn hiển thị món và tùy chọn, đồng thời giữ đúng mã đơn khi gửi lại từ bản backend mới.
- **POS-04/PRN-03 đã kiểm tra hủy đơn cùng lúc với bắt đầu pha.** Hủy trước trả tồn kho và không tạo tem. Bắt đầu pha trước tạo đúng một tem mỗi ly và từ chối yêu cầu hủy dựa trên trạng thái cũ.
- H5 hiển thị yêu cầu chuyển khoản mô phỏng theo số tiền đã lưu. Backend kiểm tra chữ ký, chống ghi trùng và đưa giao dịch lệch vào danh sách rà soát. Admin đối soát tiền mặt và VietQR mô phỏng riêng.
- **PRN-04 mô phỏng đã kiểm tra.** Khi mất phản hồi, hàng đợi giữ trạng thái chưa xác nhận kết quả. Hai yêu cầu in lại đồng thời chỉ mở một lượt mới. Khi xác nhận và in lại đến cùng lúc, chỉ một thao tác được chấp nhận. Nếu đã mở lượt in mới, xác nhận lượt cũ bị từ chối.
- **ORD-04/PRN-04 đã kiểm tra tạo lại PDF tem.** Sau khi đổi tên, tăng giá và ẩn món thử, ba tem tạo lại vẫn giữ đúng mã đơn, bàn, tên món và tùy chọn ban đầu.
- **QR-01/ORD-04 đã kiểm tra đổi tên bàn thử trong MySQL.** QR vẫn mở đúng bàn. Biên nhận và POS giữ tên cũ cho đơn đã lưu, còn đơn mới dùng tên mới. Admin hiện chưa có thao tác đổi tên bàn.
- **PRN-05 mô phỏng hoàn tất.** Đơn thử từ hàng đợi Laragon xuất ba tem PDF 50 × 30 mm với hai bộ tùy chọn. Nội dung từng tem khớp dữ liệu đơn đã lưu. Đã kiểm tra luồng in lại bằng Chrome. Chờ Xprinter thật để chốt model, khổ tem, tiếng Việt và canh lề.
- Đơn giao hàng dùng điểm giao mẫu, lưu địa chỉ, quãng đường và phí tại thời điểm đặt. Quầy có thể thu tiền mặt hoặc ghi nhận VietQR mô phỏng. Khi hủy đơn đã thanh toán, tiền mặt được ghi hoàn đủ và VietQR mô phỏng chuyển sang chờ đối soát.
- **Hồi quy giao hàng H5 sau bản sửa ORD-05 đã đạt.** Chrome từ chối điểm ngoài vùng. Biên nhận ở mốc 3.000 m giữ phí 15.000 ₫ và trạng thái sau khi tải lại. VietQR mô phỏng vẫn mở được, còn trình duyệt khác không thấy biên nhận cũ.
- **DEL-03/POS-05 đã kiểm tra đối soát hai chi nhánh.** Với bút toán mẫu, số thu, hoàn và thu ròng của từng chi nhánh khớp MySQL. Thu ngân xem được ca của chi nhánh mình, còn yêu cầu xem ca chi nhánh khác bị từ chối.
- **VND-06 đã kiểm tra khi đổi tỷ lệ voucher.** Khi đổi từ 12,51% xuống 10%, gửi lại nguyên yêu cầu vẫn trả đúng đơn cũ với số phải trả 30.621 ₫. Đơn mới dùng báo giá cũ bị từ chối. Báo giá theo tỷ lệ mới cho số phải trả 31.500 ₫.
- **DEL-03 đã kiểm tra hủy đơn cùng lúc với VietQR mô phỏng.** Trong bốn lượt, VietQR được ghi nhận trước và yêu cầu hủy theo trạng thái chưa thanh toán bị từ chối. Khi hủy lại theo trạng thái đã thanh toán, đơn chuyển sang chờ đối soát hoàn tiền và không phát sinh bút toán tiền mặt.

## Chạy local

| Thành phần | Thư mục | Công nghệ |
| --- | --- | --- |
| Backend | `yshop-drink-boot3` | Java 17, Spring Boot 3, MySQL, Redis |
| Admin và quầy | `yshop-drink-vue3` | Vue 3, Vite, Element Plus |
| Thực đơn và đặt món | `yshop-drink-uniapp-vue3` | UniApp H5 |

Xem [hướng dẫn chạy với Laragon](yshop-drink-boot3/script/docker/Docker-HOWTO.md) để nhập dữ liệu mẫu, chạy migration theo thứ tự và mở môi trường thử nghiệm riêng. Các tính năng gửi đơn từ H5 và hàng đợi tem dùng cờ cấu hình để bật ở môi trường thử nghiệm. Bảng giá mẫu cũ và đơn lịch sử giữ nguyên đơn vị đã biết. Quy ước cho đơn mới xem tại [hợp đồng VND](yshop-drink-boot3/sql/vnd-contract.md).

## Bản chạy thật và bản demo

| | Demo | Quán chạy thật |
| --- | --- | --- |
| Backend | profile `local` | profile `prod`, xem [hướng dẫn cài cho quán mới](yshop-drink-boot3/script/install/README.md) |
| Dữ liệu | Tiệm Trà Nhà Gạo, số liệu hư cấu | Cơ sở dữ liệu trống bằng tiếng Việt, có sẵn ba vai trò Quản lý chi nhánh, Thu ngân, Pha chế |
| VietQR và giao hàng | Mô phỏng | Tắt mặc định. VietQR bật được qua [payOS](yshop-drink-boot3/script/install/payos.md). Máy chủ không khởi động nếu còn bật mô phỏng |
| Mật khẩu | Mật khẩu mẫu trong tài liệu demo | Máy chủ không khởi động nếu còn mật khẩu đã công khai |
| Khách thành viên | Tắt | Tắt |

Luồng khách thành viên (đăng nhập SMS, ví, điểm) chưa mở bán. Để kiểm thử, build H5 với `VITE_MEMBER_APP_ENABLED=true`. Các cờ khác của H5 nằm trong [.env.example](yshop-drink-uniapp-vue3/.env.example).

## Tiếp theo

**[Lộ trình phát triển cho thị trường Việt Nam](ROADMAP.md)** chia công việc thành từng PR, kèm tiêu chí nghiệm thu. Mốc 1 đã xong: bán tại quầy, mang đi, phiếu tính tiền, mở và đóng ca. Mốc 2 đã xong phần mềm: sơ đồ bàn, chuyển, gộp, tách tiền, giờ bán, in cả đơn, [sao lưu và phục hồi](yshop-drink-boot3/script/ops/README.md). Mốc 3 đã xong phần mềm của chính sách quán, VietQR qua payOS, đối soát, hoàn tiền từng món, phiếu theo khách và cả bàn. Còn chờ bên ngoài: thử payOS bằng tiền thật, chọn nhà cung cấp hóa đơn điện tử, thử máy in thật và chạy thử tại quán.

- Nghiệm thu payOS bằng giao dịch thật theo [hướng dẫn](yshop-drink-boot3/script/install/payos.md). Phần mềm đã xong. Cần kênh nhận tiền đã xác thực của quán, webhook HTTPS và kiểm tra một giao dịch thật trước khi mở cho khách. [Môi trường thử payOS](https://payos.vn/docs/moi-truong-test/)
- Sau đợt chạy thử tại quán, đánh giá nhu cầu MoMo và ZaloPay từ các yêu cầu thanh toán của khách. Chỉ mở từng ví sau khi kiểm tra một giao dịch thành công, đối soát và hoàn tiền.
- In thử trên Xprinter thực tế khi có thiết bị.
- Tiếp tục Việt hóa màn hình còn lại, chuyển tài nguyên mẫu và kiểm tra giao hàng theo địa chỉ thật khi có khóa API Goong.

### Thử bản đồ giao hàng

Ưu tiên thử Goong REST API V2 cho gợi ý địa chỉ, xác nhận điểm giao và tính quãng đường. Dùng Google Maps làm phương án đối chiếu nếu khu vực phục vụ có địa chỉ Goong trả về thiếu hoặc sai. [Goong REST API V2](https://help.goong.io/kb/rest-api-v2/) · [Google Geocoding](https://developers.google.com/maps/documentation/geocoding/)

Trước khi chọn nhà cung cấp cho quán, thử địa chỉ đầy đủ, địa chỉ trong hẻm, địa chỉ thiếu số nhà và địa chỉ dùng tên phường cũ hoặc mới. Dùng tọa độ giao đã biết để kiểm tra kết quả. Thử thêm tuyến ngay trong, đúng tại và ngay ngoài giới hạn giao của chi nhánh, cùng trường hợp không tìm được tuyến. Phần giao hàng hiện chưa gọi nhà cung cấp bản đồ mới.

### Tài khoản thành viên (ACC-01)

Giai đoạn chạy thử trên Laragon giữ luồng đặt món và xem biên nhận dành cho khách vãng lai. Lịch sử theo tài khoản và tích điểm chỉ mở khi triển khai xác thực thành viên. Khi triển khai, ưu tiên SMS OTP cho số Việt Nam được chuẩn hóa về `+84`, với bộ gửi mô phỏng trên Laragon. Quyền xem biên nhận hiện dựa vào thông tin bí mật lưu trên thiết bị đã đặt. Nếu bổ sung nhận lại đơn cũ, yêu cầu đồng thời tài khoản đã xác thực và quyền xem biên nhận, chỉ gắn đơn đã giao và đã thanh toán một lần, đồng thời ghi điểm một lần.

### Đánh giá Zalo Mini App

H5 tiếp tục là kênh thử nghiệm. Khi làm Mini App, dùng lại API thực đơn, báo giá, tạo đơn và tra cứu biên nhận, cùng logic SKU và định dạng VND. Phần riêng của Zalo gồm đọc mã bàn từ liên kết mở app, gọi API qua HTTPS và lưu biên nhận trên thiết bị bằng cơ chế lưu trữ của Zalo. Backend vẫn tính tổng tiền và xác nhận trạng thái thanh toán.

Laragon kiểm tra được hợp đồng API qua H5. Để thử trong ứng dụng Zalo cần App ID, thiết bị chạy Zalo và máy chủ HTTPS mà thiết bị truy cập được. Đăng ký phương thức COD hoặc chuyển khoản qua Checkout SDK khi thử thanh toán trong Mini App. [Tài liệu Zalo Mini App](https://docs.zaloplatforms.com/docs/MA/intro/intro/terminology) · [Cấu hình phương thức thanh toán](https://docs.zaloplatforms.com/docs/MA/checkoutSdk/integration-process/overview/setting)

## Giấy phép

Dự án giữ giấy phép [MIT](LICENSE) và ghi nhận tác giả yshop.
