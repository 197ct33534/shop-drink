# Test tự động

| Thư mục | Kiểm tra gì | Cần gì |
| --- | --- | --- |
| `unit/` | Giỏ hàng H5, cấu hình bản phát hành | Node.js 21 trở lên |
| `api/` | Phân loại đơn, đơn nhân viên nhập tại quầy, thu và hoàn tiền, ca và phiếu tính tiền, bàn, tách tiền, hoàn từng món, phiếu theo khách và cả bàn, giờ bán, tem theo đơn, chính sách và dấu đồng ý, đơn tại bàn, VietQR, giao hàng, tem, đơn thành viên, phân quyền, báo cáo, xuất Excel đơn QR | Backend, MySQL và Redis dành riêng cho test |

> Test API tạo và sửa dữ liệu trực tiếp trong schema. Chỉ chạy trên bản sao của fixture Việt Nam. Không trỏ vào schema demo hoặc của quán.

## Chuẩn bị schema riêng

1. Sao chép schema fixture sang schema mới, ví dụ `yshop_claude_test`.
2. Chạy `yshop-drink-boot3/sql/loc-03-file-domain.sql` và `sec-02-disable-sample-sms.sql`. Nếu kênh SMS mẫu còn bật, test OTP tự bỏ qua để không gửi số điện thoại ra ngoài.
3. Chạy backend ở cổng riêng với Redis riêng, profile `local`, `VND_PILOT_SHOP_IDS=91001,99000071,99000072` (hai chi nhánh sau là của test giờ bán và test chính sách), `YSHOP_COUNTER_ORDER_SHOP_IDS=91001,99000001,99000071` (mã thứ hai là chi nhánh đóng cửa do bộ test tạo), `YSHOP_SPLIT_PAYMENT_SHOP_IDS=91001,99000081,99000082,99000083,99000084,99000085,99000086,99000087,99000088`, bật đơn tại bàn, hàng đợi tem, `YSHOP_GUEST_VIETQR_MODE=simulated` và `YSHOP_DELIVERY_MAP_MODE=simulated`.

4. Schema sao chép từ bản cũ cần chạy thêm `yshop-drink-boot3/sql/pos-05-guest-bank-transfer.sql` rồi `pos-06-counter-order.sql` , `pos-07-counter-permission.sql`, `pos-08-settlement.sql`, `pos-10-cash-shift.sql`, `ban-02-table-service.sql`, `gio-01-shop-hours.sql`, `ban-03-split-payment.sql`, `pl-01-shop-policy.sql`, `pay-05-payos.sql` và `pay-06-vietqr-reconcile.sql`, `ban-04-partial-refund.sql` trước khi bật backend. Dựng lại schema thì xóa luôn cơ sở dữ liệu Redis của test (`redis-cli -n <số> FLUSHDB`), vì vai trò nhân viên được lưu đệm theo mã người dùng.

## Biến môi trường

| Biến | Ý nghĩa | Mặc định |
| --- | --- | --- |
| `YSHOP_TEST_BASE` | Địa chỉ backend test | `http://127.0.0.1:48150` |
| `YSHOP_TEST_SCHEMA` | Schema test, tên phải có chữ `test` | bắt buộc |
| `YSHOP_TEST_DB_HOST`, `_PORT`, `_USER`, `_PASSWORD` | Kết nối MySQL | `127.0.0.1`, `3306`, `root`, trống |
| `YSHOP_TEST_MYSQL` | Đường dẫn chương trình `mysql` | `mysql` |
| `YSHOP_TEST_VIETQR_KEY` | Khóa ký webhook VietQR mô phỏng, trùng với backend test | bắt buộc cho test VietQR |
| `YSHOP_TEST_STAFF_PASSWORD` | Mật khẩu chung của tài khoản nhân viên mẫu | xem `api/lib.mjs` |

## Chạy

```powershell
node --test "tests/unit/*.test.mjs"
```

```powershell
node --test "tests/api/*.test.mjs"
```

Test cho tester chạy tay nằm ở `designs/testcase/`, bắt đầu từ tệp `00_TongQuan`.

Bộ `04_KhachThanhVien` cần bản H5 build với `VITE_MEMBER_APP_ENABLED=true`. Mặc định luồng này tắt.

## Test payOS

`payos.test.mjs` cần backend ở chế độ `payos` nên chạy riêng, các bộ khác chạy với `simulated`. Bộ này tự dựng máy chủ payOS giả ở `127.0.0.1:48199`, không gọi ra Internet. Không đặt `YSHOP_TEST_PAYOS_PORT` thì bộ này tự bỏ qua.

Backend dùng các biến test như trên, đổi và thêm:

```text
YSHOP_GUEST_VIETQR_MODE=payos
YSHOP_PAYOS_API_URL=http://127.0.0.1:48199
YSHOP_PAYOS_RETURN_URL=https://quan.example.test/h5/static/thanh-toan.html
YSHOP_PAYOS_CHECK_MS=400
YSHOP_PAYOS_CHANNELS=91001|test-client-id-91001|test-api-key-of-91001|test-checksum-key-of-shop-91001;99000091|test-client-id-99000091|test-api-key-of-99000091|1a54716c8f0efb2744fb28b6e38b25da7f67a925d98bc1c18bd8faaecadd7675
```

```powershell
$env:YSHOP_TEST_PAYOS_PORT = '48199'; node --test payos.test.mjs
```

Khóa cuối cùng là khóa mẫu công khai trong tài liệu payOS, dùng để kiểm chữ ký với đúng giao dịch mẫu của họ. Các khóa còn lại chỉ là chữ đặt cho test.
