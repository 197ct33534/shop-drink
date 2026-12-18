# Hệ thống thiết kế Shop Drink

Mục tiêu: chủ quán nhìn một giây đã thấy đây là sản phẩm hoàn chỉnh của một studio tốt, và mọi màn (H5 của khách, quầy pha chế, Admin, tài liệu bán hàng) là **cùng một sản phẩm**.

## Nguyên tắc
1. **Món là nhân vật chính.** Mỗi món luôn đi kèm hình ly (`drink-cup.md`) trên ô nền cùng tông. Không dùng ảnh mẫu, không dùng emoji.
2. **Một màu chủ đạo, một màu nhấn.** Xanh lá trà `--sd-brand` phủ thành mảng lớn (đầu trang H5, panel đăng nhập, mục đang chọn). Cam đào `--sd-accent` chỉ dành cho **một** hành động chốt trên mỗi màn (Gửi đơn, Thu tiền, Bắt đầu pha) và con số quan trọng nhất. Nền trắng, chữ `--sd-ink`.
3. **Trạng thái đơn có màu cố định ở mọi nơi:** Chờ pha `--sd-pending`, Đang pha `--sd-preparing`, Xong/Đã thu `--sd-done`, Hủy/Lỗi/Quá giờ `--sd-danger`. Luôn kèm chữ, không chỉ dùng màu.
4. **Số liệu to, chữ ít.** Tiền luôn `35.000 ₫`, dùng `font-variant-numeric: tabular-nums`. Con số chính 32–40px đậm.
5. **Bấm được bằng ngón cái.** Vùng bấm tối thiểu 44px (H5) và 40px (Admin); khoảng cách bội số 4px; focus luôn nhìn thấy.
6. **Chuyển động có mục đích**, 150–220ms (`--sd-dur`, `--sd-ease`): sheet trượt lên, thêm món vào giỏ thì số ly nảy nhẹ, đơn mới xuất hiện ở quầy thì sáng viền một lần. Tắt hết khi `prefers-reduced-motion`.
7. **Giọng văn**: tiếng Việt có dấu, câu ngắn, thân thiện, viết hoa đầu câu. Ví dụ: "Quán đã nhận đơn của bạn", "Chưa có đơn nào hôm nay", "Thử lại".

Không dùng: gradient tím, chữ viết hoa toàn bộ giãn chữ, viền màu một bên trên thẻ, đánh số 01/02/03, khung xám nhạt chồng khung, bóng đổ nặng, icon emoji.

## Token
Nguồn duy nhất: `demo/design/tokens.css`. Đã chép sẵn vào:
- Admin: `yshop-drink-vue3/src/styles/shop-drink-tokens.css` (đã import trong `src/styles/index.scss`).
- H5: `yshop-drink-uniapp-vue3/static/style/shop-drink-tokens.css` (worker H5 tự import).
Chỉ dùng `var(--sd-...)`; không đặt mã màu rời rạc trong component (trừ màu nước trong `drinkVisual`).

Admin đã có sẵn `src/utils/drinkVisual.ts` và component `src/components/DrinkCup/index.vue` (`<DrinkCup :name="title" :size="48" />`).

## Thành phần
| Thành phần | Quy cách |
| --- | --- |
| Nút chính | nền `--sd-brand`, chữ trắng 16px 600, cao 48px (H5) / 40px (Admin), bo `--sd-r-sm` (H5 có thể pill) |
| Nút chốt | nền `--sd-accent`, chữ trắng; mỗi màn tối đa một |
| Nút phụ | nền trắng, viền `--sd-line`, chữ `--sd-ink` |
| Chip lựa chọn | cao 40px, bo pill, viền `--sd-line`; khi chọn: nền `--sd-brand-soft`, viền và chữ `--sd-brand` 600 |
| Thẻ | nền `--sd-surface`, bo `--sd-r-md`, `--sd-shadow-1`, không viền đậm |
| Huy hiệu trạng thái | pill 13–14px 600, nền `*-soft`, chữ màu trạng thái, chấm tròn 8px phía trước |
| Bottom sheet (H5) | bo trên `--sd-r-lg`, tay kéo 36×4px, tiêu đề món + hình ly lớn |
| Thanh giỏ dính (H5) | nền `--sd-ink`, chữ trắng, số ly trong vòng tròn `--sd-accent`, tổng tiền lớn, nút chốt cam bên phải |
| Ô KPI (Admin) | nhãn 14px `--sd-muted`, số 32px 700, dòng so sánh ▲ xanh `--sd-done` / ▼ `--sd-danger` |
| Trạng thái trống | hình ly mờ 30%, một câu, một nút hành động |

## Định hướng từng màn

**H5 khách (điện thoại 390×844)**
- Đầu trang là mảng xanh `--sd-brand` tràn viền: tên quán to, dòng phụ "Bàn 01 · Gọi món tại bàn", góc phải chip trắng "Bàn 01". Phía dưới bo cong vào nền trang.
- Thanh danh mục dạng chip cuộn ngang, dính khi cuộn.
- Món: lưới 2 cột; thẻ có ô hình ly (tỉ lệ 1:1, nền `tile`), tên món 16px 600, "từ 35.000 ₫", nút tròn "+" xanh 36px ở góc.
- Chọn tùy chọn: bottom sheet; size/đường/đá dạng chip, topping dạng hàng có giá cộng thêm, ghi chú, bộ tăng giảm số lượng, nút chốt cam "Thêm vào giỏ · 40.000 ₫".
- Thanh giỏ dính đáy theo quy cách trên.
- Sau khi gửi: màn thành công: vòng tròn xanh có dấu ✓ (SVG, vẽ nét một lần), "Quán đã nhận đơn của bạn", **mã đơn** to, thanh tiến trình 3 bước Đã nhận → Đang pha → Hoàn tất theo màu trạng thái, danh sách món có hình ly, tổng tiền, khối thanh toán (tiền mặt tại quầy / VietQR mô phỏng).

**Quầy pha chế (máy tính bảng 1024×768 và PC)** — kiểu màn hình bếp
- Bảng cột theo trạng thái (Chờ pha, Đang pha, và cột Hoàn tất/Chờ thu tiền nếu luồng hiện có trạng thái đó) với số đếm trên đầu cột.
- Thẻ đơn: góc trái huy hiệu bàn lớn ("Bàn 02", 20px đậm trên nền `--sd-brand-soft`), mã đơn ngắn, đồng hồ "3 phút" chuyển `--sd-pending` sau 5 phút và `--sd-danger` sau 10 phút; từng dòng món có hình ly 40px, "2 × Trà sữa", tùy chọn dạng chip nhỏ, ghi chú nổi bật nền `--sd-accent-soft`; một nút hành động lớn rộng hết thẻ theo bước tiếp theo.

**Admin**
- Đăng nhập: chia đôi; trái là mảng xanh `--sd-brand` với minh họa lớn (3 ly + điện thoại hiển thị QR, vẽ SVG) và tiêu đề "Quán đông vẫn không sót ly nào"; phải là form trắng gọn, logo Shop Drink.
- Khung: menu bên trái nền trắng, mục đang chọn là pill `--sd-brand-soft` chữ `--sd-brand`; đầu trang trắng; nền nội dung `--sd-bg`; màu chính Element Plus = `--sd-brand`.
- Tổng quan quán: tiêu đề là kết luận ("Hôm nay quán thu 4.250.000 ₫, tăng 12% so với hôm qua"); hàng KPI; biểu đồ cột 7 ngày màu `--sd-brand`, cột hôm nay `--sd-accent`; top món dạng thanh ngang có hình ly; ô hàng chờ pha có nút mở quầy.

**Tài liệu bán hàng**: cùng màu, cùng hình ly, cùng giọng văn.
