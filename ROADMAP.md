# Shop Drink · Lộ trình phát triển tại Việt Nam

**Mục tiêu bản kế tiếp là bán được tại quầy.** Thu ngân nhập đơn cho cả khách ngồi tại bàn và khách mang đi. Một ca có thể có cả đơn QR lẫn đơn nhân viên nhập. Cuối ca, chủ quán đối chiếu được từng đơn với tiền thực nhận.

Mốc khảo sát là `release/vietnam` tại `23a7b28`. Các mục dưới đây là đề xuất phát triển. Chỉ đánh dấu hoàn tất sau khi có kết quả kiểm thử. Phạm vi đang cung cấp cho khách được ghi riêng trong [gói dịch vụ](demo/sales/goi-dich-vu-de-xuat.md).

| Mốc | Kết quả cần bàn giao | Điều kiện chuyển tiếp |
| --- | --- | --- |
| 1 · Bán tại quầy | Nhập đơn, mang đi, pha chế, thu và hoàn tiền, in phiếu, chốt ca | Qua kịch bản nghiệm thu một ca bên dưới |
| 2 · Vận hành tại quán | Quản lý bàn, giờ bán, tem thật, xử lý sự cố | Chạy thử một chi nhánh, đối chiếu từng ca |
| 3 · Thanh toán và hóa đơn | Xác nhận chuyển khoản tự động, kết nối hóa đơn, xử lý ngoại lệ | Nghiệm thu riêng từng tích hợp bằng tài khoản của quán |
| 4 · Kho và giá vốn | Định lượng, nhập xuất, hao hụt, lãi gộp | Đối chiếu được một kỳ kiểm kê |
| 5 · Khách hàng và mở rộng | Thành viên, giao hàng, nhiều điểm bán, hoạt động khi mất mạng | Mở từng tính năng theo nhu cầu đã ghi nhận |

**Làm lần lượt POS-06 → POS-07 → POS-08 → POS-09 → POS-10.** Sau POS-08 có thể làm phiếu in và tích hợp thanh toán song song với giao diện. Bắt đầu chuẩn bị hóa đơn và điều kiện vận hành ngay từ hôm nay. Nếu quán cần xuất hóa đơn từ Shop Drink ngay khi bán, đưa HĐ-01 và HĐ-02 lên trước ngày chạy thật.

## Mốc 1 · Một ca bán hàng trọn vẹn

### POS-06 · Phân loại đơn và bảo toàn dữ liệu cũ

**PR đầu tiên tập trung vào cách lưu và đọc loại đơn.** Chưa mở nút tạo đơn. Backend hiện nhận diện đơn tại bàn qua `guest_table_id` và đơn giao qua `order_type='takeout'` kèm `guest_delivery_request_key`. Nếu chỉ bỏ điều kiện có bàn, truy vấn có thể lấy nhầm đơn giao hoặc đơn thành viên.

Đề xuất tách người tạo đơn khỏi cách phục vụ. Tên cột và giá trị mới dưới đây là thiết kế dự kiến.

| Tình huống | `order_source` | `service_mode` | Bàn | Khóa gửi lại |
| --- | --- | --- | --- | --- |
| Khách quét QR | `QR` | `DINE_IN` | Bắt buộc | Khóa QR hiện tại |
| Nhân viên nhập cho bàn | `COUNTER` | `DINE_IN` | Bắt buộc | Khóa quầy theo chi nhánh |
| Nhân viên bán mang đi | `COUNTER` | `PICKUP` | Để trống | Khóa quầy theo chi nhánh |
| Khách đặt giao | `WEB` | `DELIVERY` | Để trống | Khóa giao hàng hiện tại |

- [x] Thêm `sql/pos-06-counter-order.sql` dưới `yshop-drink-boot3/`. Cho phép các cột mới để trống với dữ liệu cũ. Lưu người tạo đơn tại quầy, khóa yêu cầu và dấu kiểm tra nội dung. Đặt ràng buộc duy nhất trên cặp chi nhánh và khóa yêu cầu tại quầy.
- [x] Với đơn cũ, chỉ suy ra loại khi đủ dấu hiệu của luồng hiện hành. Giữ nguyên đơn thành viên, đơn thiếu thông tin và dữ liệu tiền tệ lịch sử. Đơn QR và giao hàng mới ghi rõ hai trường phân loại. Giữ nguyên khóa biên nhận H5.
- [x] Dùng chung quy tắc lọc cho danh sách, pha chế, tem, thu, hủy, Excel và tổng quan. Phân biệt báo cáo riêng QR với báo cáo toàn quầy. Kiểm tra cả truy vấn đang suy ra giao hàng từ việc thiếu mã bàn.
- [x] Thêm migration vào [bộ cài quán mới](yshop-drink-boot3/script/install/install-new-shop.ps1) và ghi thứ tự nâng cấp cho quán cũ. Thử cài sạch và nâng cấp bản sao có đơn lịch sử. Khi quay lại phiên bản cũ, giữ các cột mới.

**Kiểm tra trước và sau nâng cấp.** So sánh danh sách mã đơn, tổng thu, hoàn, thực thu và số tem từng chi nhánh. Kết quả dữ liệu cũ phải khớp. Thêm dữ liệu kiểm thử cho bốn dòng trên và một đơn thành viên. Đơn mang đi xuất hiện đúng một lần ở quầy, không xuất hiện ở màn giao hàng hoặc API biên nhận QR.

**Kết quả 28/12/2026.** Đã làm trên nhánh `release/vietnam`. Quy tắc lọc chung nằm ở `GuestOrderScope`. Đơn chưa phân loại vẫn được nhận diện như trước.

- Bản sao có 809 đơn, chia hai chi nhánh và thêm đơn giao hàng, đơn thành viên, đơn thiếu thông tin. Danh sách, hàng chờ, tem, Excel, ca và tổng quan khớp hoàn toàn trước và sau nâng cấp. Bản backend cũ vẫn đọc và ghi đơn được trên schema mới.
- 204 test API và 20 test unit đạt, gồm 7 test mới trong `tests/api/order-classification.test.mjs`. Cài sạch chạy đủ 19 tệp SQL. Admin build được.
- Quy ước cho POS-07: đơn quầy ghi `uid=0`, `currency='VND'`, `pay_type='cash'`. Đơn mang đi dùng `order_type='takein'`, đơn tại bàn dùng `'desk'`. Để trống `guest_request_key` để H5 không mở được biên nhận.
- Nút **Xuất Excel** ở lịch sử quầy chỉ xuất đơn QR. Bản xuất toàn quầy làm ở POS-08.

### POS-07 · API báo giá và tạo đơn của nhân viên

- [x] Đề xuất hai API Admin `POST /order/store-order/counter-quote` và `POST /order/store-order/counter-create`. Thêm quyền `order:store-order:counter-create` cho thu ngân và quản lý được giao chi nhánh. Cập nhật cả bản cài mới và quyền trên bản nâng cấp.
- [x] Báo giá nhận `shopId`, `serviceMode`, `tableId` nếu ngồi tại bàn và `items` theo cấu trúc món hiện có. Tạo đơn nhận thêm `requestId`, `expectedTotal`. Lấy nhân viên từ phiên đăng nhập. Kiểm tra chi nhánh, bàn, trạng thái nhận đơn và tồn kho trên máy chủ.
- [x] Tái sử dụng `StoreTableQuoteService.quoteShop` và tách phần dùng chung của `GuestTableOrderService` cho việc giữ tồn, cấp số và lưu chi tiết món tại thời điểm bán. Ghi đơn trong một giao dịch. Dùng [quy ước VND](yshop-drink-boot3/sql/vnd-contract.md). Bản đầu chưa cho sửa giá hoặc áp voucher tại quầy.
- [x] Cùng mã và nội dung trả lại đơn cũ kể cả khi giá vừa đổi. Cùng mã nhưng đổi món, bàn, cách phục vụ hoặc tổng tiền thì trả lỗi xung đột. Yêu cầu mới có giá cũ phải báo giá lại. Trả mã đơn, số gọi món, tổng tiền và trạng thái cho giao diện.

**Kiểm tra gửi đồng thời và phân quyền.** Gửi đồng thời 10 lần cùng yêu cầu chỉ sinh một đơn và trừ tồn một lần. Hai người mua ly cuối chỉ một người thành công. Pha chế và thu ngân chi nhánh khác bị từ chối, kể cả khi gọi API trực tiếp.

**Kết quả 28/12/2026.** API nằm ở `CounterOrderController` và `CounterOrderService`. Phần giữ tồn, cấp số và lưu món dùng chung với đơn QR ở `GuestOrderWriter`.

- 234 test API đạt, gồm 30 test mới trong `tests/api/counter-order.test.mjs`. Lặp lại năm lượt các test đồng thời của quầy và đơn bàn, không lỗi và không khóa chéo. JUnit của hai module store và product đạt. Cài sạch cấp quyền đúng cho Thu ngân và Quản lý chi nhánh.
- Quán cũ chạy `sql/pos-07-counter-permission.sql`. Vai trò đang được thu tiền nhận quyền ở lần chạy đầu, chạy lại không cấp lại quyền đã bỏ.
- Bật theo chi nhánh bằng `YSHOP_COUNTER_ORDER_SHOP_IDS`, mặc định tắt.
- API quầy nhận nhiều dòng cùng món và tùy chọn nếu ghi chú khác nhau, chuẩn bị cho POS-09.

### POS-08 · Đưa đơn mới qua pha chế, thu và hoàn tiền

- [x] Hiển thị rõ bàn hoặc “Mang đi #số đơn” trên hàng đợi, tem và lịch sử. Giữ quy tắc tạo một tem mỗi ly khi bắt đầu pha.
- [x] Dùng lại sổ thu và hoàn hiện có. Cho thu trước hoặc sau khi pha. Với tiền mặt, tách số khách đưa, tiền thừa và số ghi nhận doanh thu. Với chuyển khoản thủ công, yêu cầu kiểm tra tiền vào trước khi xác nhận.
- [x] Kiểm tra hủy trước và sau khi pha, lý do hủy, hoàn tồn và phương thức hoàn. Chỉ báo đã hoàn khi nhân viên xác nhận đã trả khách hoặc có kết quả hoàn thành công từ nhà cung cấp.
- [x] Đối chiếu hàng chờ, lịch sử, báo cáo ca, tổng quan và Excel theo chi nhánh, nguồn đơn và thời điểm thu hoặc hoàn. Giữ nguyên phạm vi của bản xuất riêng cho QR.

**Kiểm tra sổ giao dịch.** Hai nhân viên cùng thu một đơn bằng hai phương thức chỉ tạo một bút toán. Gửi lại yêu cầu hủy không hoàn tiền hoặc hoàn tồn lần hai. Hoàn sang ngày hôm sau ghi đúng ngày hoàn theo giờ Việt Nam.

**Kết quả 28/12/2026.** Quán cũ chạy thêm `sql/pos-08-settlement.sql`.

- **Thu tiền mặt.** Thu ngân nhập tiền khách đưa, màn hình tính tiền thối. Sổ giữ riêng tiền khách đưa, doanh thu ghi đúng số tiền của đơn.
- **Hủy và hoàn.** Khi hủy đơn đã thu, nhân viên chọn đã trả tiền mặt, đã chuyển khoản hoặc hoàn sau. Chọn hoàn sau thì đơn ở trạng thái **Chờ hoàn tiền** cho tới khi bấm **Đã trả tiền khách**. Khoản hoàn ghi theo cách và thời điểm trả thật. VietQR vẫn đi qua đối soát.
- **Hoàn tồn.** Đơn chưa pha được trả tồn kể cả khi đã thu tiền, áp dụng cho cả đơn QR và giao hàng. Trước đây chỉ trả tồn khi chưa thu. Món đã đổi tùy chọn hoặc bị xóa thì đơn vẫn hủy được và màn hình nhắc kiểm tra tồn.
- **Đối chiếu.** Ca có bảng theo nguồn đơn. Lịch sử lọc được theo nguồn. **Xuất Excel** gồm mọi đơn quầy, **Xuất riêng đơn QR** giữ phạm vi cũ. Đơn chờ hoàn vẫn nằm trong tiền đã thu ở Tổng quan cho tới ngày trả tiền.
- **Tem** in thêm ghi chú của từng ly.
- 250 test API đạt, gồm kịch bản một ca trong `tests/api/settlement.test.mjs`. Đã xem trên trình duyệt hàng chờ, thu tiền mặt, hủy, hoàn sau, đối soát ca và tem 50 × 30 mm. Chưa xem màn giao hàng mô phỏng và chưa in trên máy thật.

### POS-09 · Màn hình bán hàng tại quầy

- [x] Thêm màn “Bán tại quầy” cạnh [danh sách đơn](yshop-drink-vue3/src/views/mall/order/storeOrder/GuestDeskOrders.vue). Bên trái là nhóm món, tìm kiếm không dấu và danh sách món. Bên phải là giỏ, lựa chọn tại bàn hoặc mang đi, tổng tiền và nút gửi pha chế.
- [x] Chọn size, đường, đá, topping, số lượng và ghi chú từng dòng. Hai ly cùng SKU có ghi chú khác nhau phải đến đúng tem. Cho sửa trước khi gửi.
- [x] Khi mạng chập chờn, giữ nguyên giỏ và mã yêu cầu đến khi biết kết quả. Nếu đổi giá, hiển thị tổng cũ và mới để thu ngân xác nhận. Chỉ xóa giỏ sau khi nhận mã đơn.
- [x] Tách thao tác “Gửi pha chế” và “Thu tiền”. Sau khi tạo thành công, cho mở lại đơn, nhận tiền hoặc tạo đơn tiếp theo. Kiểm tra trên máy tính và máy tính bảng.

**Kết quả 28/12/2026.** Màn nằm ở tab **Bán tại quầy** trong **Quản lý đơn**, mã nguồn ở `storeOrder/counter/`. Tab chỉ hiện với nhân viên có quyền và chi nhánh nằm trong `YSHOP_COUNTER_ORDER_SHOP_IDS`. Bản demo đã bật cho chi nhánh mẫu.

- Thực đơn tải một lần qua API mới `counter-menu`, nên chọn món không chờ mạng. Giá và tồn được kiểm tra lại khi gửi.
- Giỏ lưu theo tab trình duyệt, còn nguyên khi tải lại trang. Khi chưa rõ kết quả, giỏ bị khóa và chỉ gửi lại đúng yêu cầu cũ. Đóng hẳn tab thì mất giỏ.
- Đã thử trên trình duyệt với bản sao thực đơn demo: rớt mạng trước và sau khi máy chủ nhận đơn, tải lại trang rồi gửi lại chỉ ra một đơn. Đổi giá, hết hàng, chọn bàn và thu tiền có tiền thối đều đúng.
- Đã xem ở 1366 × 800, 1024 × 768, 768 × 1024 và 390 × 844 bằng giả lập kích thước. Chưa thử trên máy tính bảng thật.
- 252 test API và 27 test unit đạt, gồm 7 test giỏ hàng trong `tests/unit/counter-cart.test.mjs`.
- Đã đổi tên tab thành **Đơn chưa thanh toán**, **Lịch sử đơn** và **Hàng chờ pha chế**, kèm kịch bản demo.

### POS-10 · Phiếu tính tiền và chốt ca

- [x] In qua trình duyệt trên giấy 58 mm và 80 mm. Có tên quán, số đơn, bàn hoặc mang đi, giờ, món, tùy chọn, số lượng, đơn giá, tổng, trạng thái và phương thức thanh toán. Phân biệt phiếu tạm tính, đã thu và bản in lại.
- [x] In từ dữ liệu đã lưu. Đổi giá hoặc đổi tên món rồi in lại vẫn ra đúng đơn cũ. Lỗi máy in không làm mất đơn hoặc tạo lượt thu mới. Phiếu này dùng để tính tiền, hóa đơn điện tử được xử lý riêng ở HĐ-01.
- [x] Mở rộng đối soát hiện có thành mở và đóng ca. Ghi tiền đầu ca, thu chi khác có lý do, tiền kiểm đếm và chênh lệch. Tách chuyển khoản khỏi tiền trong két. Lưu người chốt và thời điểm chốt.

**Kết quả 28/12/2026.** Quán cũ chạy thêm `sql/pos-10-cash-shift.sql`. Ca nằm ở đầu tab **Đối soát ca**, phần xem theo khoảng giờ vẫn giữ bên dưới.

- **Phiếu.** Nút **In phiếu** có ở màn bán tại quầy, hộp thu tiền, đơn chưa thanh toán và lịch sử. Máy chủ quyết định loại phiếu và đếm lượt in, nên bản thứ hai cùng loại luôn ghi **BẢN IN LẠI**. Lượt in được đếm khi mở hộp thoại in, vì trình duyệt không cho biết máy in có ra giấy hay không. In không đụng tới đơn hay sổ thu.
- **Ca.** Mỗi chi nhánh có một ca mở, ứng với một két. Khoản thu gắn với ca đang mở. Quán không mở ca vẫn thu được, màn hình báo riêng số tiền ngoài ca. Lệch tiền phải ghi lý do. Ca đã đóng không sửa được, khoản hoàn sau đó vào ca kế tiếp.
- **Lỗi đã sửa khi thử.** Số chốt từng bỏ sót một khoản thu ghi đúng lúc đóng ca, do hai bên khóa hai chỗ khác nhau. Sau khi sửa, 72 lượt thu và đóng ca đồng thời đều khớp sổ.
- **Nghiệm thu một ca** bên dưới chạy tự động trong `tests/api/cash-shift.test.mjs` và khớp đủ các số, gồm két 608.000 ₫. 264 test API và 30 test unit đạt. Xuất PDF phiếu 58 mm và 80 mm ra một trang đúng khổ. Chưa in trên máy in nhiệt thật.
- Trang giới thiệu đã cập nhật theo phạm vi mới.

### Kịch bản nghiệm thu một ca

Mở ca với **500.000 ₫** trong két. Không có thu chi khác. Dùng giá kiểm thử cố định.

| Bước | Thao tác | Kỳ vọng |
| --- | --- | --- |
| 1 | QR Bàn 01 đặt 2 ly × 32.000 ₫, trả tiền mặt | Thu 64.000 ₫, có 2 tem khi pha |
| 2 | Quầy nhập 1 ly 44.000 ₫ mang đi, khách đưa 100.000 ₫ | Thối 56.000 ₫, ghi thu 44.000 ₫ |
| 3 | Quầy nhập 1 ly 40.000 ₫ tại Bàn 02, nhận chuyển khoản | Ghi chuyển khoản 40.000 ₫ |
| 4 | Hủy đơn bước 3 trước khi pha, trả lại khách qua ngân hàng và xác nhận | Hoàn 40.000 ₫, trả tồn 1 ly, không tạo tem |
| 5 | Bấm lại xác nhận thu bước 2, in lại phiếu rồi đóng ca | Không phát sinh thêm đơn hoặc bút toán |

**Kết ca phải có 3 đơn gồm 1 đơn hủy và 3 tem nếu đã pha hai đơn đầu.** Tổng thu 148.000 ₫, hoàn 40.000 ₫, thực thu 108.000 ₫, chuyển khoản ròng 0 ₫, tiền két dự kiến **608.000 ₫**. So với sổ giao dịch, báo cáo ca và file xuất. Chạy lại với hai chi nhánh để kiểm tra quyền.

## Mốc 2 · Vận hành tại một chi nhánh

| Việc | Phạm vi và tiêu chí nghiệm thu |
| --- | --- |
| BAN-01 · Sơ đồ bàn | Hiển thị trống, đang phục vụ, còn tiền chưa thu. Một bàn có nhiều lần gọi món. Không giải phóng bàn chỉ vì khách đã trả trước khi nhận món. |
| BAN-02 · Chuyển và gộp bàn | Tách bàn đang phục vụ khỏi bàn gốc trên biên nhận. Lưu người thao tác, thời điểm, bàn cũ và mới. Gộp để thu chung vẫn truy ra từng đơn gốc. Hai người cùng chuyển bàn chỉ một thao tác được chấp nhận. |
| BAN-03 · Tách tiền | Làm sau BAN-02. Tách theo món hoặc số lượng, phân bổ giảm giá và phần làm tròn. Tổng phần đã thu và còn phải thu bằng tổng ban đầu. Kiểm tra hủy và hoàn từng phần trước khi bật. |
| GIO-01 · Giờ bán | Cho cấu hình lịch theo chi nhánh, ngày nghỉ, ca qua nửa đêm và tạm ngừng nhận đơn. Cả H5 và backend đều kiểm tra giờ Việt Nam. Đơn đã nhận vẫn xử lý được. |
| PRN-06 · Tem thật | Thử Xprinter với tem 50 × 30 mm. In liên tiếp 20 ly có dấu tiếng Việt, ghi chú dài và nhiều topping. Thử hết giấy, mất kết nối, in lại đúng một tem. Ghi rõ model, trình điều khiển và khổ giấy đã đạt. |
| OPS-01 · Khôi phục | Sao lưu và phục hồi vào cơ sở dữ liệu riêng theo [hướng dẫn cài đặt](yshop-drink-boot3/script/install/README.md). So sánh đơn, ảnh, sổ thu và quyền. Ghi thời gian phục hồi. Chuẩn bị phiếu ghi tay khi mất mạng. |

**Kết quả 28/12/2026.** Phần mềm của sáu việc đã làm trên nhánh `release/vietnam`. PRN-06 chưa đạt nghiệm thu vì chưa có máy in thật để thử.

| Việc | Trạng thái | Đã có |
| --- | --- | --- |
| BAN-01 | Xong | Tab **Sơ đồ bàn** trong **Quản lý đơn**. Bàn trả tiền trước vẫn giữ khách tới khi giao hết món và dọn bàn. |
| BAN-02 | Xong | Chuyển, gộp, dọn bàn và thu chung. Mỗi đơn giữ bút toán riêng. Biên nhận của khách vẫn ghi bàn gốc. |
| BAN-03 | Xong, mặc định tắt | Tách theo món và số ly, chia giảm giá, thu nhiều lần, hủy và hoàn toàn bộ phần đã thu. Bật bằng `YSHOP_SPLIT_PAYMENT_SHOP_IDS`. |
| GIO-01 | Xong | Lịch tuần, ngày nghỉ, ca qua nửa đêm ở **Chi nhánh → Giờ bán**. Tạm ngừng nhận đơn QR ngay tại quầy. |
| PRN-06 | Chờ máy in thật | Nút **In cả đơn** và [bản hướng dẫn thử máy in](yshop-drink-boot3/script/ops/thu-may-in-tem.md). Tệp PDF 20 tem 50 × 30 mm không bị tràn chữ. |
| OPS-01 | Xong trên bản thử | [Bộ sao lưu, phục hồi, so sánh](yshop-drink-boot3/script/ops/README.md) và phiếu ghi tay. Bản 809 đơn sao lưu 1,9 giây, nạp lại 3,4 giây, dữ liệu khớp. |

- 348 test API và 53 test unit đạt. Một lượt rà soát độc lập trộn cùng lúc tách tiền, thu chung, hủy, chuyển bàn và đóng ca, sổ thu luôn khớp với đơn và ca.
- Quán cũ chạy `ban-02-table-service.sql`, `gio-01-shop-hours.sql`, `ban-03-split-payment.sql` trước khi thay bản mới. Bản chạy thật từ chối khởi động và nêu tên tệp nếu còn thiếu.
- Đơn chưa thu của ngày trước hiện riêng là **đơn cũ**, không cộng vào tiền cả bàn. Phải thu hoặc hủy mới dọn được bàn.
- Giới hạn hiện tại: thu nhầm một phần thì phải hủy cả đơn; chưa có phiếu riêng cho từng khách hoặc cả bàn; khách quét mã ở bàn cũ sau khi chuyển thì đơn mới vẫn nằm ở bàn cũ. Giờ bán không chặn bán tại quầy.
- Cần thử tại quán: máy in tem, máy tính bảng và điện thoại thật, lịch sao lưu tự động trên máy của quán.

**Đề xuất chạy thử 14 ngày tại một chi nhánh**, bắt đầu với vài bàn và một quầy. Mỗi ngày ghi số đơn theo nguồn, đơn thiếu hoặc trùng, chênh lệch tiền, lỗi in, thời gian chốt ca và thao tác phải nhờ hỗ trợ. Trước khi mở rộng, xử lý hết sai lệch tiền, lỗi mất đơn và lỗi truy cập nhầm chi nhánh. Nếu còn dùng POS cũ, thống nhất hệ thống ghi doanh thu chính để tránh tính hai lần.

## Mốc 3 · Thanh toán, hóa đơn và dữ liệu khách hàng

**Chuẩn bị song song với POS-06.** Xác định chủ thể bán hàng và đơn vị vận hành trang đặt món. Cùng chủ quán và kế toán chốt quy trình xuất hóa đơn, xử lý hủy và hoàn, trách nhiệm thông báo hoặc đăng ký nếu áp dụng. Chuẩn bị tài khoản nhà cung cấp, tên miền HTTPS và môi trường thử riêng. Chưa có tài khoản thật vẫn phát triển được bằng dữ liệu thử.

- [ ] **PL-01 · Trước khi nhận khách thật.** Rà soát thông tin người bán, phương thức thanh toán, điều kiện hủy và hoàn, kênh khiếu nại trên [màn kiểm tra đơn H5](yshop-drink-uniapp-vue3/pages/table-menu/table-menu.vue). Lập danh mục dữ liệu thu thập, mục đích, thời hạn lưu, quyền truy cập và quy trình tiếp nhận yêu cầu của khách. Kiểm tra theo mô hình của từng quán.
  **Kết quả 28/12/2026: phần mềm và tài liệu đã xong, còn việc của chủ quán.**
  - Quản lý công bố thông tin người bán, giá và thanh toán, hủy và hoàn tiền, khiếu nại, dữ liệu cá nhân ở **Chi nhánh → Chính sách**. Có mẫu soạn sẵn, còn chỗ chưa điền thì không công bố được.
  - Khách tự đánh dấu đồng ý trước khi gửi đơn. Đơn lưu đúng bản đã đồng ý và mở lại được từ biên nhận. Chi nhánh chưa công bố vẫn nhận đơn như trước.
  - [Danh mục dữ liệu, quy trình yêu cầu của khách và việc cần làm trước khi mở bán](yshop-drink-boot3/script/ops/du-lieu-khach.md). Bản chạy thật tự xóa nhật ký lỗi có địa chỉ mạng sau 30 ngày.
  - Quán cũ chạy `pl-01-shop-policy.sql` trước khi thay bản mới.
  - **Còn chờ:** thủ tục thông báo với cơ quan nhà nước trước khi vận hành (Luật Thương mại điện tử, Điều 14), luật sư xem mẫu, thỏa thuận xử lý dữ liệu giữa quán và đơn vị phần mềm. Phân loại chủ quản và phần miễn cho hộ kinh doanh chưa xác minh được.
- [ ] **HĐ-01 · Chọn một nhà cung cấp hóa đơn.** Thử với đơn tại bàn, mang đi, giảm giá và đơn cần thông tin người mua. Lưu mã tham chiếu, trạng thái phát hành và đường dẫn tra cứu theo đơn. Kế toán xác nhận thời điểm lập, thuế, tổng tiền và cách xử lý sai sót. Nếu quán tiếp tục dùng hệ thống riêng, ghi rõ ai lập hóa đơn và đối chiếu bằng mã nào.
- [ ] **HĐ-02 · Xử lý sự cố phát hành.** Lưu yêu cầu chờ xử lý, tra cứu trước khi gửi lại nếu mất phản hồi. Có màn hình theo dõi lỗi và thao tác điều chỉnh theo quy trình đã chốt. Thử gửi lặp, mất kết nối sau khi phát hành và hủy đơn đã có hóa đơn. Mỗi lần phát hành truy được về đơn gốc.
- [ ] **PAY-05 · VietQR động qua payOS.** Tạo yêu cầu từ số tiền đã chốt. Xác thực thông báo từ nhà cung cấp, đối chiếu mã đơn, tài khoản nhận và số tiền. Ghi nhận đúng một lần. Không đánh dấu đã thu chỉ vì trình duyệt chuyển về trang thành công. Giữ chế độ mô phỏng tách khỏi bản chạy thật.
  **Kết quả 28/12/2026: phần mềm đã xong, chưa thử với tài khoản payOS thật.**
  - Khách gọi món bằng QR bàn lấy mã VietQR đúng số tiền của đơn, dùng trong 15 phút. Tiền về thì đơn tự thành đã thanh toán và vào phần chuyển khoản của ca, một lần duy nhất.
  - Máy chủ kiểm chữ ký, mã đơn, tài khoản nhận và số tiền. Khoản không khớp không đổi đơn mà vào tab **Ngoại lệ VietQR**. Thông báo bị lạc thì máy chủ tự hỏi lại payOS. Thu tiền mặt hoặc hủy đơn thì mã bị hủy.
  - 27 test với máy chủ payOS giả và chữ ký mẫu trong tài liệu payOS. Rà soát độc lập tìm ra bốn đường có thể làm mất dấu tiền thật, đã sửa và có test.
  - Bật theo chi nhánh trong [hướng dẫn payOS](yshop-drink-boot3/script/install/payos.md), mặc định tắt. Quán cũ chạy `pay-05-payos.sql` trước khi thay bản mới.
  - **Còn chờ:** tài khoản payOS của quán và nghiệm thu bằng tiền thật. Đơn nhân viên nhập, mang đi, tách tiền và thu cả bàn chưa có mã VietQR.
- [ ] **PAY-06 · Đối soát.** Thử thông báo lặp, sai tiền, chuyển sau khi hủy, thu ngân đã thu tiền mặt và thông báo đến muộn sau chốt ca. Đưa khoản chưa khớp vào danh sách kiểm tra. Thử một giao dịch thật và đối chiếu tiền vào, hoàn tiền, sổ ca với quán trước khi bật tự động.
  **Kết quả 28/12/2026: phần mềm đã xong, chưa đối chiếu với sao kê thật.**
  - Quầy xử lý từng khoản không khớp ở tab **Ngoại lệ VietQR**: tính vào đơn (chuyển thiếu thì thu nốt, chuyển thừa thì trả phần dư), nối với khoản thu ngân đã ghi tay, đã trả lại khách, hoặc chỉ ghi chú. Trả bằng tiền mặt thì trừ két của ca.
  - **Đối soát payOS theo ngày** cho thấy tiền nhận được đã đi đâu, để so với sao kê. Màn đóng ca nhắc khoản chưa xử lý và mã khách đang mở. Tiền báo muộn không đổi ca đã chốt.
  - 39 test payOS, gồm báo lặp, sai tiền, chuyển sau khi hủy, đã thu tiền mặt, báo sau khi chốt ca và xử lý cùng lúc. Rà soát độc lập tìm ra 9 điểm, đã sửa hết.
  - Quán cũ chạy `pay-06-vietqr-reconcile.sql` sau `pay-05-payos.sql`.
  - Sửa ngày 29/12/2026: lượt dọn mã chạy nền có thể khóa chéo với khách đang lấy mã, làm khách thấy lỗi hệ thống.
  - **Còn chờ:** một buổi thử bằng tiền thật theo mục 4 của [hướng dẫn payOS](yshop-drink-boot3/script/install/payos.md), so tiền vào, tiền hoàn và sổ ca với quán.
- [x] **BAN-04 · Hoàn một phần.** Hoàn theo món hoặc theo lần thu, không phải hủy cả đơn. Tổng hoàn không vượt số đã thu, ca đã đóng không đổi số. Làm trước hoặc cùng HĐ-02 vì hoàn một phần kéo theo điều chỉnh hóa đơn.
  **Kết quả 29/12/2026: xong.**
  - Nút **Hoàn món** trong **Lịch sử đơn** và **Sơ đồ bàn**: chọn số ly, cách đã trả tiền và lý do. Đơn vẫn còn hiệu lực với các ly còn lại. Đơn tách tiền thì chọn lần thu của khách đó, nên khách nhận lại đúng số mình đã trả.
  - Tổng hoàn không vượt số đã thu. Hủy đơn sau đó chỉ trả phần chưa hoàn. Khoản hoàn tính vào ca đang mở, ca đã đóng không đổi số.
  - Ly hoàn trước khi pha được trả tồn và không còn trong số phải pha. Tem chưa in của ly đó bị bỏ. Phiếu, biên nhận của khách, Excel và tổng quan đều ghi phần đã hoàn.
  - Áp dụng cho đơn đã thu đủ tại quầy. Đơn thu dở, đơn VietQR mô phỏng và đơn giao hàng mô phỏng chưa hoàn từng món được. Hệ thống chỉ ghi sổ, không tự chuyển tiền.
  - 16 test hoàn món, gồm gửi lặp, hai người cùng hoàn, hoàn đúng lúc hủy đơn hoặc đóng ca, giảm giá lẻ đồng. Rà soát độc lập tìm ra 5 điểm, đã sửa hết.
  - Quán cũ chạy `ban-04-partial-refund.sql` sau `pay-06-vietqr-reconcile.sql`.
- [x] **PRN-07 · Phiếu theo khách và cả bàn.** In phiếu cho một lần thu khi tách tiền, và một phiếu gộp cho cả bàn, vẫn ghi mã từng đơn gốc.
  **Kết quả 29/12/2026: phần mềm đã xong, chưa thử trên máy in thật.**
  - **Phiếu theo khách:** nút **In phiếu** ở từng lần thu trong hộp **Tách tiền**, và ngay sau khi thu tiền mặt. Chỉ ghi món, giảm giá, tiền đưa và phần đã hoàn của khách đó.
  - **Phiếu cả bàn:** nút **In phiếu cả bàn** trong **Sơ đồ bàn**, hoặc chọn vài đơn rồi in. Mỗi đơn giữ số nhận món, giờ đặt và mã gốc, sau đó là tổng, từng lần thu, số còn phải trả. Đơn chưa thu tồn từ ngày trước không lên phiếu cả bàn.
  - In lại đúng nội dung cũ thì có dòng **BẢN IN LẠI**. In phiếu không đổi đơn, sổ thu hay ca. Quán đang chạy không cần nạp thêm tệp dữ liệu.

Nguồn để rà soát lại khi triển khai gồm [Nghị định 254/2026/NĐ-CP về hóa đơn điện tử](https://vanban.chinhphu.vn/?classid=0&docid=218689&pageid=27160), [Luật Thương mại điện tử, Điều 11–16](https://datafiles.chinhphu.vn/cpp/files/vbpq/2026/12/187-vbhn-vpqh.signed.pdf#page=7) và [Luật Bảo vệ dữ liệu cá nhân](https://datafiles.chinhphu.vn/cpp/files/vbpq/2025/7/91qh.signed.pdf). Danh sách công việc này chưa xác nhận tuân thủ pháp luật cho một quán cụ thể.

## Mốc 4 · Kho nguyên liệu và giá vốn

1. **KHO-01** — Khai báo nguyên liệu, đơn vị g/ml/cái, quy đổi khi nhập, nhà cung cấp, phiếu nhập và kiểm kê theo chi nhánh. Kiểm tra nhập 2 kg trà tương đương 2.000 g trong kho.
2. **KHO-02** — Tạo công thức theo size và topping, lưu phiên bản theo thời điểm bán. Thử hai món dùng chung một nguyên liệu. Xác định rõ món nào dùng tồn SKU và món nào tính khả năng bán từ nguyên liệu để tránh trừ hai lần.
3. **KHO-03** — Đề xuất giữ nguyên liệu khi nhận đơn, xuất khi bắt đầu pha, giải phóng khi hủy trước pha. Hủy sau pha ghi hao hụt theo thực tế. Gửi lại một thao tác không làm biến động kho lần hai.
4. **KHO-04** — Chốt phương pháp giá vốn với chủ quán. Đối chiếu tồn đầu + nhập − xuất − hao hụt ± điều chỉnh với tồn cuối. Mỗi khoản tiêu hao chỉ tính một lần. So lãi gộp của ba món bán chạy với bảng tính độc lập trước khi mở báo cáo.

## Mốc 5 · Phát triển theo kết quả chạy thử

| Khi quán gặp vấn đề | Việc tiếp theo | Cách kiểm tra |
| --- | --- | --- |
| Cần giữ khách quay lại | ACC-01 · OTP số Việt Nam, thành viên, điểm và voucher | Gắn đúng đơn đã xác minh, cộng điểm một lần, đảo điểm khi hoàn. Vẫn đặt QR được khi không đăng nhập. |
| Có nhiều yêu cầu giao tận nơi | DEL-04 · Goong, phí và bán kính giao | Thử địa chỉ hẻm, phường cũ và mới, trong và ngoài ranh giới. Không tự chốt phí khi chưa tìm được tuyến. |
| Chủ quán quản lý nhiều điểm bán | CN-01 · Menu chung, giá riêng, báo cáo hợp nhất | Tổng chuỗi khớp từng quán, nhân viên chỉ xem chi nhánh được giao. |
| Mạng yếu gây mất đơn | NET-01 · Lưu đơn nháp và đồng bộ lại | Mô phỏng mất mạng trước và sau khi máy chủ nhận đơn. Hiển thị rõ đơn đang chờ, xử lý xung đột giá và tồn. |
| Khách thường yêu cầu kênh khác | KENH-01 · Đánh giá MoMo, ZaloPay, Zalo Mini App hoặc nền tảng giao món | Chọn từng kênh theo số yêu cầu thực tế, chi phí và khả năng đối soát. |

## Bản đồ mã nguồn cho PR đầu

| Cần xem | Điểm bắt đầu |
| --- | --- |
| Báo giá và lưu đơn | [StoreTableQuoteService](yshop-drink-boot3/yshop-module-mall/yshop-module-product-biz/src/main/java/co/yixiang/yshop/module/product/controller/app/tablequote/StoreTableQuoteService.java) và [GuestTableOrderService](yshop-drink-boot3/yshop-module-mall/yshop-module-order-biz/src/main/java/co/yixiang/yshop/module/order/controller/app/tableorder/GuestTableOrderService.java) |
| Quyền và phạm vi chi nhánh | [GuestDeskOrderController](yshop-drink-boot3/yshop-module-mall/yshop-module-order-biz/src/main/java/co/yixiang/yshop/module/order/controller/admin/storeorder/GuestDeskOrderController.java) và `GuestDeskOrderQuery` |
| Truy vấn và nghiệp vụ | [Thư mục service/storeorder](yshop-drink-boot3/yshop-module-mall/yshop-module-order-biz/src/main/java/co/yixiang/yshop/module/order/service/storeorder) gồm `GuestDeskPreparation`, `GuestDeskCash`, `GuestDeskCancellation`, `GuestDeskLabelQueue`, `OwnerDashboardService` |
| Admin | [API quầy](yshop-drink-vue3/src/api/mall/order/storeOrder/guest.ts) và [các màn quầy](yshop-drink-vue3/src/views/mall/order/storeOrder) |
| Kiểm thử | [Đơn và thu tiền](tests/api/guest-desk.test.mjs), [phân quyền](tests/api/authorization.test.mjs), [báo cáo](tests/api/admin-report.test.mjs), [Excel](tests/api/guest-export.test.mjs), [giao hàng và tem](tests/api/vietqr-delivery-label.test.mjs) |

## Kiểm tra trước khi phát hành

- [ ] Mỗi PR thêm kiểm thử cho thay đổi của mình. Chạy `node --test "tests/unit/*.test.mjs"` từ thư mục gốc. Với thay đổi API, chuẩn bị MySQL và Redis riêng theo [hướng dẫn test](tests/README.md) rồi chạy `node --test "tests/api/*.test.mjs"`. Bộ API ghi dữ liệu, chỉ chạy trên bản sao dành cho test.
- [ ] Build các thành phần đã sửa. Kiểm tra QR cũ, nhân viên khác chi nhánh, tem, thu và hoàn, dashboard và Excel. Ghi lại kết quả cùng phiên bản đã thử.
- [ ] Bật tạo đơn mới theo từng chi nhánh. Nếu có lỗi, dừng nhận đơn mới từ quầy, giữ đường xử lý các đơn đã nhận và đối chiếu tiền trước khi hạ phiên bản. Bản cũ có thể không đọc được đơn mang đi.
- [ ] Cập nhật hướng dẫn cài, tài liệu bán hàng và trang giới thiệu theo tính năng đã nghiệm thu. Ghi rõ các thiết bị và tích hợp còn chờ thử.
