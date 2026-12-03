# VND-02 · Quy ước tính tiền cho pilot

Áp dụng cho đơn VND tại quầy và qua QR. Pilot dùng **triển khai và schema riêng cho VND**, với bảng giá nhập riêng và dữ liệu lịch sử giữ ở môi trường gốc. Chế độ nhiều đơn vị tiền chỉ triển khai sau khi mọi bản ghi chốt giá, giao dịch thu/hoàn và báo cáo đều ghi nhận, lọc và tổng hợp theo đơn vị. Đây là hợp đồng cho các bước tiếp theo. Các hạn mức dưới đây là mặc định kỹ thuật cho pilot. Xem [kiểm kê hiện trạng](./vnd-audit.md) để xác định cột và điểm tích hợp cần thay đổi.

## Biểu diễn và giới hạn

- Một đơn vị tiền bằng một đồng. Backend tính bằng `BigDecimal` chính xác với `scale = 0` cho tiền VND. Kiểm tra số nguyên bằng `setScale(0, UNNECESSARY)` hoặc tương đương. Chuẩn hóa số như `35000.00` từ dữ liệu đọc cũ chỉ khi đã xác định là VND và giá trị nguyên. API VND mới nhận và trả chuỗi chữ số thập phân như `"35000"`, kèm `currency: "VND"` tại đối tượng chứa các khoản tiền. Hợp đồng API cũ giữ dạng dữ liệu hiện tại trong giai đoạn tương thích.
- Trường số tiền không âm. Hoàn tiền lưu giá trị dương và áp hướng ghi sổ ở loại giao dịch. Chấp nhận giá trị 0 cho khoản phí, giảm giá, dòng hàng tặng và đơn miễn phí. Yêu cầu triển khai cho đơn 0 đồng là ghi trạng thái miễn thu, tiếp tục chế biến và giữ `capturedAmount = 0`, tránh tạo lệnh thanh toán ngoài. Trạng thái này cần được triển khai và kiểm thử trong luồng đơn.
- Trần mỗi giá đơn vị, dòng hàng, khoản tiền và tổng trước giảm của một đơn là **999.999.999 đồng**. Dữ liệu vượt trần phải trả lỗi kiểm tra trước khi lưu đơn hoặc phát sinh tác vụ. Trần này áp cả cho tổng sau khi cộng phí, kể cả khi giảm giá sẽ đưa tổng về dưới ngưỡng. Thực thi trên backend, áp hạn mức nhỏ hơn nếu kênh hoặc chính sách cửa hàng yêu cầu. Báo cáo tổng hợp nhiều đơn có thể vượt trần, nên tính bằng kiểu thập phân chính xác và truyền chuỗi nếu tổng rời backend.
- DB có thể giữ scale 2 khi mở rộng precision để giữ dữ liệu lịch sử. Lớp ghi VND chịu trách nhiệm kiểm tra tính nguyên của tiền. Điểm, tỷ lệ, khối lượng và thể tích giữ đơn vị riêng. Các adapter nhà cung cấp chỉ đổi đơn vị theo hợp đồng của kênh tương ứng.

## Công thức

1. Tính tiền mỗi dòng theo `số lượng × giá một đơn vị đã gồm tùy chọn`. Giá SKU đã gộp size hoặc topping thì dùng nguyên giá SKU. Phụ phí rời chỉ được cộng khi mô hình giá lưu riêng. Backend xác định giá hiệu lực và chốt vào dữ liệu đơn.
2. Cộng các dòng thành `tổng tiền món`. Kiểm tra điều kiện tối thiểu của phiếu trên tổng tiền món trước giảm. Trong pilot áp một phiếu mỗi đơn. Ưu đãi cố định là số đồng nguyên. Ưu đãi phần trăm lưu theo điểm cơ bản, `10000` tương ứng `100%`, nên cho phép đến hai chữ số thập phân của tỷ lệ phần trăm. Tính `tổng tiền món đủ điều kiện × tỷ lệ / 10000` và làm tròn **một lần** ở cấp phiếu về đồng bằng `HALF_UP`.
3. Tiền giảm là số thấp nhất trong mức giảm đã làm tròn, tổng món đủ điều kiện và hạn mức giảm của phiếu nếu có. Phí giao là khoản riêng và chỉ cộng khi đơn giao hàng. Tổng phải trả bằng `tổng tiền món − tiền giảm + phí giao thực thu`. Điểm thưởng giữ đơn vị điểm. Chức năng quy đổi điểm để thanh toán nằm ngoài pilot.
4. Khi báo giá hoặc gửi đơn, backend trả cùng cấu trúc số tiền. Máy chủ kiểm tra lại giá trước khi tạo đơn, rồi chốt giá từng dòng, giá trị giảm, phí và số phải trả. `payableAmount` là số phải trả được chốt khi tạo đơn. `capturedAmount` là tổng giao dịch thu đã xác nhận và `refundedAmount` là tổng giao dịch hoàn đã xác nhận. Luồng tiền mặt pilot xác nhận thu đủ một lần. Báo cáo tiền thực thu ròng dùng `capturedAmount − refundedAmount`. Thay đổi bảng giá chỉ áp cho báo giá hoặc đơn mới.
5. Tiền hoàn là số đồng nguyên, lớn hơn 0 và tối đa bằng tiền đã thu trừ tổng tiền hoàn đã xác nhận và tiền hoàn đang giữ chỗ. Hai yêu cầu hoàn đồng thời phải kiểm tra dưới cùng khóa hoặc giao dịch. Ghi tham chiếu giao dịch thu và khóa chống ghi trùng để xử lý thử lại. Khoản chưa thu không tạo giao dịch hoàn tiền.

## Ca kiểm thử nghiệp vụ

| Ca | Đầu vào | Kết quả cần đối chiếu |
| --- | --- | --- |
| Nhiều tùy chọn và phí | Hai ly, mỗi ly 35.000 + 5.000 + 7.000. Phiếu cố định 10.000, phí giao 15.000 | Tổng món 94.000, phải trả **99.000**. Đơn tại bàn có cùng món và phiếu phải trả **84.000**, phí thực thu 0. |
| Làm tròn nửa đồng | Tổng đủ điều kiện 35.005, phiếu 10%, phí 0 | Mức tính 3.500,5, giảm **3.501**, phải trả **31.504**. |
| Làm tròn cấp phiếu | Hai dòng 1.005, phiếu 10% | Làm tròn một lần trên 2.010, giảm **201**, phải trả **1.809**. |
| Hạn mức của phiếu | Tổng món 100.000, phiếu 30%, trần 20.000, phí 15.000 | Giảm **20.000**, phải trả **95.000**. |
| Giảm tối đa bằng tiền món | Tổng món 20.000, phiếu cố định 50.000, phí giao 15.000 | Giảm **20.000**, phải trả **15.000**. Bỏ phí giao cho đơn tại bàn thì phải trả **0**. |
| Dung lượng mới | 30 ly giá 35.000, phí và giảm bằng 0 | Phải lưu, đọc và xuất được **1.050.000**. Tổng trước giảm **1.000.000.000** phải trả lỗi ngay cả khi có phiếu kéo tổng phải trả xuống dưới trần. |
| Hoàn nhiều lần | Đã thu 99.000, đã hoàn 20.000, đang giữ chỗ hoàn 10.000 | Cho phép yêu cầu hoàn mới tối đa **69.000**, từ chối **69.001**. |
| Dữ liệu cũ | Đơn cũ ghi 15,50 với đơn vị CNY đã xác minh | Vẫn hiển thị và xuất **15,50 CNY**. Đơn cũ chưa xác định được đơn vị cần hiển thị trạng thái đơn vị chưa xác định. |

## Thứ tự chuyển đổi tương thích

1. Mở rộng cột tiền giữ precision/scale tương thích dữ liệu cũ, thử trên bản sao. Đo số bản ghi và đối chiếu các giá trị gốc trước/sau. Dựng pilot trên schema riêng với bảng giá VND đã duyệt. Fixture thu ngân và món thử dùng để xác minh luồng nghiệp vụ. Dữ liệu triển khai thật cần tài khoản, bảng giá và chi nhánh thực tế do cửa hàng xác nhận.
2. Thêm quy tắc ghi VND và thông tin đơn vị được chốt theo đơn mới. Giữ API hiện có trong giai đoạn chuyển tiếp. Thử báo giá, tạo đơn, thu và hoàn bằng cùng bộ ca. Tách kết quả báo cáo theo đơn vị hoặc loại khỏi tổng VND khi đơn vị chưa xác định.
3. Bật formatter VND cho dữ liệu đã xác định là VND, ưu tiên đọc `currency` của bản ghi. Biến toàn cục `VITE_ORDER_CURRENCY` chỉ phù hợp với môi trường dữ liệu đồng nhất. Giữ kênh thanh toán CNY ngoài luồng VND và kiểm tra adapter VND riêng bằng payload số tiền nguyên.
4. Khi rollback, tắt tạo đơn VND mới theo chi nhánh. Giữ cột đã mở rộng và dữ liệu VND đã ghi. Chỉ khôi phục bản ứng dụng cũ có thể đọc các giá trị lớn và nhận biết đơn vị, hoặc giữ các đơn VND trong hệ thống mới cho tới khi đã xử lý xong.
