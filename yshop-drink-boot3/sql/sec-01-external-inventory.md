# SEC-01 · Kết nối bên thứ ba

Phạm vi thử là Admin tổng quan, quầy pha chế và H5 bàn trên fixture Laragon. Khi kiểm kê bằng Chromium, yêu cầu ngoài địa chỉ local được ghi nhận rồi chặn. Phép lấy mẫu socket backend chỉ mô tả kết nối đang mở tại thời điểm kiểm tra.

| Luồng | Kết quả | Vị trí rà soát |
| --- | --- | --- |
| Admin tổng quan | Thử tải ảnh từ app2.yixiang.co và icon từ api.iconify.design, api.simplesvg.com, api.unisvg.com. | URL ảnh từ dữ liệu mẫu. Icon qua `src/components/Icon/src/Icon.vue` và PurgeIcons. |
| Admin quầy | Iconify và hai tên miền dự phòng xuất hiện khi mở quầy. Quầy vẫn tải được dữ liệu thử khi chặn các yêu cầu ngoài. | Cùng component Icon. |
| H5 production | API dùng cùng nguồn `/app-api`. Menu ở chi nhánh Việt Nam dùng fixture nội bộ. | `yshop-drink-uniapp-vue3/config/index.js` và `pages/table-menu`. |
| Spring Boot | Mẫu socket đang mở chỉ thấy MySQL và Redis local. | Laragon cổng 3307 và 6380. |
| SQL mẫu | Có URL tài nguyên ảnh của hệ gốc trong file, sản phẩm, danh mục, chi nhánh và đơn cũ. Có log, phiên đăng nhập và cấu hình nhà cung cấp được mang theo từ bản mẫu. | `yixiang-drink-open.sql`. |

Các tích hợp theo tính năng cần rà riêng trước khi bật. Admin còn cấu hình thống kê Baidu, Tencent Map trong phần WeChat, icon workflow qua Alibaba CDN và iframe SkyWalking. H5 còn WeChat OAuth ở luồng cũ và có đường dẫn checkout payOS theo điều kiện. Backend còn adapter WeChat, Kuaidiniao, DingTalk, SMS, SMTP và lưu trữ S3. VietQR mô phỏng chạy nội bộ. Phép kiểm kê này chưa bao phủ các luồng legacy cần tài khoản nhà cung cấp.

SEC-02 xử lý dữ liệu vận hành và cấu hình nhạy cảm đã nằm trong SQL mẫu. SEC-03 xử lý các URL tài nguyên phát sinh khi hiển thị, dữ liệu cũ và đường tải ảnh mới.
