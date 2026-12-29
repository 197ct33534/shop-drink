# Biên bản thử máy in tem và máy in phiếu

**Trạng thái: chưa thử trên máy in thật.** Phần 1 là kết quả kiểm bằng phần mềm. Phần 2 đến phần 4 để trống, điền khi có máy.

## 1. Đã kiểm bằng phần mềm

Kiểm ngày 28/12/2026. Tem dựng từ `cupLabels.ts` của Admin, in ra PDF bằng Microsoft Edge.

| Nội dung | Kết quả |
| --- | --- |
| 20 tem trong một bản in, khổ 50 × 30 mm | 20 trang, mỗi trang một tem, đúng thứ tự ly 1 đến 20 |
| Chữ tiếng Việt có dấu, kể cả chữ hoa hai dấu | Hiện đủ dấu, không bị cắt |
| Tên món 100 ký tự, 8 topping, ghi chú 120 ký tự | Không tràn khổ. Chữ tự nhỏ từ 9 pt xuống 6 pt |
| Tên dài, nhiều topping và ghi chú dài cùng lúc | Ghi chú đổi thành “Có ghi chú, xem trên màn hình” |

PDF không cho biết độ nét của chữ 6 pt trên giấy nhiệt, lề thật, vị trí cắt và cảm biến khoảng hở. Các điểm này phải thử trên máy.

## 2. Thông tin máy

| | Máy in tem | Máy in phiếu |
| --- | --- | --- |
| Hãng và model | | |
| Độ phân giải (203 hoặc 300 dpi) | | |
| Kết nối (USB, LAN, Bluetooth) | | |
| Trình điều khiển và phiên bản | | |
| Khổ giấy đặt trong trình điều khiển | | |
| Khổ giấy đo bằng thước, khoảng hở giữa hai tem | | |
| Hệ điều hành, trình duyệt và phiên bản | | |
| Người thử, ngày thử | | |

Trong hộp thoại in: khổ giấy đúng bằng khổ tem, lề **Không có**, tỷ lệ **100%**, tắt đầu trang và chân trang.

## 3. Tem 50 × 30 mm

Tạo một đơn thử 20 ly gồm món tên dài, nhiều topping và ghi chú dài, rồi chuyển sang đang pha. Mở **Quầy pha chế → Tem từng ly**.

| # | Việc làm | Kết quả cần có | Đạt / Không | Ghi chú |
| --- | --- | --- | --- | --- |
| 1 | In một tem bằng **Mở in** | Đúng một tem, đủ bốn cạnh, không đẩy tem trắng | ☐ | |
| 2 | Đọc tem có chữ nhỏ nhất ở khoảng cách 40 cm | Đọc được tên món, dấu tiếng Việt và ghi chú | ☐ | |
| 3 | Bấm **In cả đơn** với đơn 20 ly | Một hộp thoại in, 20 tem liên tiếp, ly 1 đến 20 | ☐ | |
| 4 | Xem tem thứ 20 so với tem thứ 1 | Không lệch dần theo chiều dọc | ☐ | |
| 5 | Ghi thời gian từ lúc bấm đến khi ra tem cuối | Thời gian: ______ giây | ☐ | |
| 6 | Để cuộn còn khoảng 10 tem rồi in 20 ly | Máy dừng khi hết giấy. Ghi máy có tự in tiếp sau khi thay cuộn không | ☐ | |
| 7 | Sau bước 6, với từng tem thiếu: **Báo lỗi in** rồi **In lại** | Mỗi lần in lại ra đúng một tem, đúng số ly | ☐ | |
| 8 | Bấm **Xác nhận đã in cả đơn** | Các tem đang chờ kết quả chuyển sang **Đã xác nhận in**, tem báo lỗi giữ nguyên | ☐ | |
| 9 | Rút cáp hoặc tắt máy in rồi bấm **In cả đơn** | Tem ở trạng thái **Chưa xác nhận kết quả**, không tự thành đã in | ☐ | |
| 10 | Cắm lại máy in | Ghi lệnh in cũ có tự chạy tiếp không, để không in trùng | ☐ | |
| 11 | In lại đúng ly 7 của đơn 20 ly | Chỉ ra tem ly 7 | ☐ | |
| 12 | Hai máy tính cùng bấm **In cả đơn** cho một đơn | Mỗi ly chỉ ra một tem, máy bấm sau báo các ly không nhận được | ☐ | |
| 13 | Dán tem lên ly lạnh, chờ 15 phút | Tem không bong, chữ không nhòe | ☐ | |

## 4. Phiếu tính tiền 58 mm và 80 mm

Dùng nút **In phiếu** của một đơn có tên món dài, giảm giá và tiền thối.

| # | Việc làm | 58 mm | 80 mm | Ghi chú |
| --- | --- | --- | --- | --- |
| 1 | In phiếu tạm tính | ☐ | ☐ | |
| 2 | In phiếu đã thanh toán, có khách đưa và tiền thối | ☐ | ☐ | |
| 3 | Chữ và số tiền không bị cắt ở mép phải | ☐ | ☐ | |
| 4 | Dấu tiếng Việt và ký hiệu ₫ hiện đúng | ☐ | ☐ | |
| 5 | Phiếu dài 15 món in liền, không bị ngắt trang | ☐ | ☐ | |
| 6 | Máy cắt giấy sau dòng cuối, không cắt vào chữ | ☐ | ☐ | |
| 7 | In lần hai có dòng **BẢN IN LẠI** | ☐ | ☐ | |
| 8 | Hết giấy giữa phiếu rồi in lại | ☐ | ☐ | |
| 9 | Tách tiền một đơn cho hai khách, in phiếu từng khách | ☐ | ☐ | |
| 10 | In phiếu cả bàn của bàn có ba đơn | ☐ | ☐ | |

## 5. Kết luận

- Model, trình điều khiển và khổ giấy đã đạt: ______________________
- Lỗi còn lại: ______________________
- Người ký: ______________________
