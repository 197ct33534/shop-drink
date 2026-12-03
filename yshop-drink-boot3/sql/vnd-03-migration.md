# VND-03 · Mở rộng cột tiền MySQL

[Migration](./vnd-03-widen-money.sql) đổi 33 cột ở 11 bảng từ `DECIMAL(8,2)` hoặc `DECIMAL(10,2)` sang `DECIMAL(18,2)` trên schema MySQL 8 của dự án. Hai chữ số thập phân, tính có dấu, tính cho phép `NULL`, giá trị mặc định, chú thích cột và dữ liệu đang lưu được giữ nguyên. Migration giữ nguyên đơn vị tiền của dữ liệu. Hợp đồng VND và giới hạn **999.999.999 đồng** của mỗi khoản phải được thực thi ở backend theo [VND-02](./vnd-contract.md).

| Phạm vi | Số cột |
| --- | ---: |
| Giá và chi phí sản phẩm, SKU | 10 |
| Phiếu giảm giá và ngưỡng áp dụng | 4 |
| Ngưỡng và phí giao của cửa hàng, biểu phí | 5 |
| Tổng tiền, phí, giảm, hoàn, chi phí đơn và dòng món | 10 |
| Số dư và hoa hồng đã ghi trên tài khoản | 2 |
| Số tiền hoặc điểm và số dư tương ứng trong sổ chung | 2 |

Sổ chung `yshop_user_bill.number` và `balance` được mở rộng để chứa số dư và bút toán tiền lớn hơn. Các bút toán điểm vẫn dùng đơn vị điểm. Các cột điểm riêng, số lượng, khối lượng, thể tích và cấu hình Quartz giữ kiểu dữ liệu hiện có. Hai cột `brokerage` và `brokerage_two` của SKU vẫn là `DECIMAL(8,2)` do nghiệp vụ hiện tại chưa phân loại rõ hoa hồng là mức tiền hay tỷ lệ. Xem [kiểm kê luồng tiền](./vnd-audit.md) để biết các giới hạn còn lại ở API và cổng thanh toán.

## Áp dụng và kiểm tra

1. Sao lưu schema đích và thử khôi phục vào cơ sở dữ liệu riêng. So `SHOW CREATE TABLE` của các bảng liên quan với [seed gốc](./yixiang-drink-open.sql). Script `MODIFY COLUMN` dùng định nghĩa của seed. Nếu cơ sở dữ liệu đã tùy biến giá trị mặc định, tính có dấu, chỉ mục hoặc thuộc tính cột, rà lại định nghĩa trước khi chạy.
2. Chạy từ thư mục gốc repo với MySQL CLI và tài khoản có quyền `ALTER` tại schema bản sao. Thay tên schema, host và tài khoản cho môi trường của bạn.

   ```text
   mysql --default-character-set=utf8mb4 -h 127.0.0.1 -u root -p --database=yshop-drink-vnd03-check
   ```

   Trong phiên MySQL, kiểm tra schema đang được chọn rồi chạy script.

   ```sql
   SELECT DATABASE();
   SOURCE yshop-drink-boot3/sql/vnd-03-widen-money.sql
   ```

3. Kiểm tra `SHOW CREATE TABLE`, chỉ mục, số bản ghi và giá trị từng cột trước/sau. Trên bản sao, ghi thử tổng đơn `1050000`, số phải trả `999999999` và tiền hoàn `1000000` trong một giao dịch rồi rollback. Kiểm tra đọc lại cả dữ liệu cũ lẫn các số thử.
4. Đo thời gian và dung lượng khi áp dụng trên bản sao. Mỗi `ALTER TABLE` tự commit và MySQL có thể dựng lại bảng hoặc khóa thao tác ghi. Chọn thời gian bảo trì cho schema thật theo kích thước và thời gian thử. Nếu dừng giữa chừng, xử lý lỗi rồi chạy lại trên cùng schema. Script hội tụ về cùng kiểu cột khi chạy lại, nhưng vẫn có thể lấy khóa.

Khi rollback ứng dụng, giữ cột đã mở rộng. Việc giảm precision về kiểu cũ sẽ loại trừ các số đã vượt giới hạn cũ. Nếu cần khôi phục cả schema từ bản sao lưu, đối soát các bản ghi mới phát sinh sau thời điểm sao lưu trước khi đổi kết nối.
