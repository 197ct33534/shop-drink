意向订餐系统，类似肯德基点餐小程序模式，支持多门店模式，基础技术Java，uniapp（支持H5、微信小程序）
采用当前流行技术组合的前后端分离点餐系统： SpringBoot3+jdk17、Spring Security OAuth2、MybatisPlus、SpringSecurity、jwt、redis、Vue3的前后端分离的系统，
包含店铺管理、积分兑换、云小票打印、图片素材库、订单管理、多规格sku、积分、优惠券、充值、多门店、微信公众号等功能，更适合企业或个人二次开发.

## Cấu hình tích hợp

Khi chạy Spring Boot trực tiếp, có thể đặt `YSHOP_DB_USERNAME` và `YSHOP_DB_PASSWORD` để kết nối MySQL. Mặc định của profile `local` khớp với MySQL trong cấu hình Docker Compose.

Nếu dùng tích hợp WeChat, cấp thông tin của ứng dụng qua các biến môi trường:

- Official Account dùng `YSHOP_WECHAT_MP_APP_ID` và `YSHOP_WECHAT_MP_SECRET`.
- Mini Program dùng `YSHOP_WECHAT_MINIAPP_APP_ID` và `YSHOP_WECHAT_MINIAPP_SECRET`.

Profile `local` mặc định tắt xác thực giả lập. Chỉ đặt `YSHOP_MOCK_AUTH_ENABLED=true` khi kiểm thử trong môi trường riêng.
