# Shop Drink · Trang quản lý và quầy

Ứng dụng web cho chủ quán, thu ngân và pha chế: tổng quan doanh thu, thực đơn, bàn và mã QR, hàng chờ pha chế, tem từng ly, thu tiền và đối soát ca.

Công nghệ: Vue 3, Vite, Element Plus, TypeScript. Cần Node.js 16 trở lên và pnpm.

## Chạy và build

```powershell
pnpm install
```

```powershell
pnpm dev
```

```powershell
pnpm build:prod
```

Bản production nằm trong `dist-prod`, gọi API cùng tên miền qua `/admin-api`. Máy chủ web cần chuyển tiếp `/admin-api` và `/app-api` tới backend.

## Cờ tính năng khi build

Đặt trong `.env.prod` hoặc biến môi trường trước khi build.

| Biến | Ý nghĩa |
| --- | --- |
| `VITE_GUEST_PRINT_QUEUE_ENABLED` | Hiện tab **Tem từng ly** ở quầy pha chế. |
| `VITE_GUEST_VIETQR_ENABLED` | Hiện các màn VietQR mô phỏng. Chỉ bật khi demo. |
| `VITE_GUEST_DELIVERY_ENABLED` | Hiện đơn giao hàng mô phỏng. Chỉ bật khi demo. |
| `VITE_MALL_H5_DOMAIN` | Địa chỉ thực đơn cho khách, dùng để tạo mã QR bàn. |

Xem [hướng dẫn chạy demo](../demo/README.md) và [hướng dẫn cài đặt](../yshop-drink-boot3/script/docker/Docker-HOWTO.md).
