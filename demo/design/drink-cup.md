# Hình ly đồ uống (drink cup)

Trên thực đơn H5, ưu tiên ảnh thật của món ở thẻ món, phần chọn tùy chọn, giỏ hàng, bước xác nhận và biên nhận. Ảnh phủ kín ô vuông bo góc. Khi thiếu ảnh, gặp ảnh giữ chỗ hoặc tải ảnh lỗi, dùng hình ly SVG theo tên món.

Admin (top món trên Tổng quan, dòng món ở quầy pha chế) và tài liệu bán hàng dùng cùng hình ly SVG. Không dùng emoji.

## Chọn màu theo tên món

Bỏ dấu và đưa tên món về chữ thường, rồi lấy luật khớp **đầu tiên**:

| Từ khóa trong tên | `tint` (nước) | Trân châu |
| --- | --- | --- |
| `matcha` | `#8dbf5a` | khi tên có `tran chau` |
| `bac xiu` | `#c9a27a` | không |
| `ca phe`, `cafe`, `coffee` | `#6f4a2f` | không |
| `ca cao`, `cacao`, `socola`, `chocolate` | `#7b4b36` | không |
| `dao` | `#f4a261` | không |
| `vai` | `#f3b6c4` | không |
| `tra sua`, `milk tea` | `#d2a679` | có |
| (mặc định) | `#e2b07a` | khi tên có `tran chau` |

Nền ô chứa ly (`tile`) = `tint` trộn 16% với trắng, ví dụ CSS `color-mix(in srgb, <tint> 16%, #fff)`; nếu môi trường không hỗ trợ `color-mix`, tính sẵn trong JS.

Viết một hàm dùng chung `drinkVisual(name) -> { tint, tile, pearls }` ở mỗi app (H5: `utils/drinkVisual.js`; Admin: `src/utils/drinkVisual.ts`) và một component `DrinkCup` nhận `name` và `size` (px, mặc định 56).

## SVG chuẩn (viewBox 0 0 64 80)

Thay `{tint}` bằng màu ở trên. Ống hút, nắp, thân ly, nước, dải tay cầm màu thương hiệu, vệt sáng và trân châu (chỉ khi `pearls`).

```svg
<svg viewBox="0 0 64 80" xmlns="http://www.w3.org/2000/svg" aria-hidden="true">
  <rect x="35" y="1" width="5" height="24" rx="2.5" fill="#0f6b4f" transform="rotate(14 37.5 13)"/>
  <path d="M11 22 Q32 9 53 22 Z" fill="#ffffff" stroke="#1d1a17" stroke-opacity=".08"/>
  <rect x="8" y="20" width="48" height="7" rx="3.5" fill="#ffffff" stroke="#1d1a17" stroke-opacity=".1"/>
  <path d="M11 27 L53 27 L48 74 Q47.4 78 43 78 L21 78 Q16.6 78 16 74 Z" fill="#ffffff" fill-opacity=".7" stroke="#1d1a17" stroke-opacity=".1"/>
  <path d="M12 35 L52 35 L48 74 Q47.4 78 43 78 L21 78 Q16.6 78 16 74 Z" fill="{tint}"/>
  <path d="M13 46 L51 46 L49.7 58 L14.3 58 Z" fill="#0f6b4f"/>
  <path d="M27 52 q5 -6 10 0 q-5 6 -10 0 Z" fill="#ffffff" fill-opacity=".9"/>
  <!-- trân châu: chỉ khi pearls -->
  <g fill="#2a1a12"><circle cx="22" cy="72" r="2.6"/><circle cx="28" cy="74" r="2.6"/><circle cx="34" cy="72.5" r="2.6"/><circle cx="40" cy="74" r="2.6"/><circle cx="25" cy="67.5" r="2.6"/><circle cx="37" cy="68" r="2.6"/></g>
  <path d="M17.5 31 L20.5 72" stroke="#ffffff" stroke-opacity=".55" stroke-width="3" stroke-linecap="round"/>
</svg>
```

Khi hiển thị: đặt ly trong ô vuông bo góc `--sd-r-md`, nền `tile`, ly chiếm khoảng 70% chiều cao ô.
