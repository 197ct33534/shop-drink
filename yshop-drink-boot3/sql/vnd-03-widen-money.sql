-- VND-03. Mở rộng cột lưu tiền của schema yixiang-drink-open trên MySQL 8.
-- Chọn schema đích khi chạy mysql, ví dụ bản sao đã nạp seed Việt Nam.
-- Xem vnd-03-migration.md trước khi áp dụng, bao gồm cách đối chiếu schema.
-- Giữ nguyên scale, thuộc tính cột và giá trị hiện có. Không quy đổi đơn vị.

ALTER TABLE `yshop_coupon`
  MODIFY COLUMN `least` DECIMAL(18,2) NOT NULL COMMENT '消费多少可用',
  MODIFY COLUMN `value` DECIMAL(18,2) NOT NULL COMMENT '优惠券金额';

ALTER TABLE `yshop_coupon_user`
  MODIFY COLUMN `least` DECIMAL(18,2) NOT NULL COMMENT '消费多少可用',
  MODIFY COLUMN `value` DECIMAL(18,2) NOT NULL COMMENT '优惠券金额';

ALTER TABLE `yshop_shipping_templates_free`
  MODIFY COLUMN `price` DECIMAL(18,2) NOT NULL DEFAULT '0.00' COMMENT '包邮金额';

ALTER TABLE `yshop_shipping_templates_region`
  MODIFY COLUMN `first_price` DECIMAL(18,2) NOT NULL DEFAULT '0.00' COMMENT '首件运费',
  MODIFY COLUMN `continue_price` DECIMAL(18,2) NOT NULL DEFAULT '0.00' COMMENT '续件运费';

ALTER TABLE `yshop_store_order`
  MODIFY COLUMN `freight_price` DECIMAL(18,2) NOT NULL DEFAULT '0.00' COMMENT '运费金额',
  MODIFY COLUMN `total_price` DECIMAL(18,2) UNSIGNED NOT NULL DEFAULT '0.00' COMMENT '订单总价',
  MODIFY COLUMN `total_postage` DECIMAL(18,2) UNSIGNED NOT NULL DEFAULT '0.00' COMMENT '邮费',
  MODIFY COLUMN `pay_price` DECIMAL(18,2) UNSIGNED NOT NULL DEFAULT '0.00' COMMENT '实际支付金额',
  MODIFY COLUMN `pay_postage` DECIMAL(18,2) UNSIGNED NOT NULL DEFAULT '0.00' COMMENT '支付邮费',
  MODIFY COLUMN `deduction_price` DECIMAL(18,2) UNSIGNED NOT NULL DEFAULT '0.00' COMMENT '抵扣金额',
  MODIFY COLUMN `coupon_price` DECIMAL(18,2) UNSIGNED NOT NULL DEFAULT '0.00' COMMENT '优惠券金额',
  MODIFY COLUMN `refund_price` DECIMAL(18,2) UNSIGNED NOT NULL DEFAULT '0.00' COMMENT '退款金额',
  MODIFY COLUMN `cost` DECIMAL(18,2) UNSIGNED NOT NULL COMMENT '成本价';

ALTER TABLE `yshop_store_order_cart_info`
  MODIFY COLUMN `price` DECIMAL(18,2) DEFAULT NULL COMMENT '价格';

ALTER TABLE `yshop_store_product`
  MODIFY COLUMN `price` DECIMAL(18,2) UNSIGNED NOT NULL DEFAULT '0.00' COMMENT '商品价格',
  MODIFY COLUMN `vip_price` DECIMAL(18,2) UNSIGNED DEFAULT '0.00' COMMENT '会员价格',
  MODIFY COLUMN `ot_price` DECIMAL(18,2) UNSIGNED DEFAULT '0.00' COMMENT '市场价',
  MODIFY COLUMN `postage` DECIMAL(18,2) UNSIGNED DEFAULT '0.00' COMMENT '邮费',
  MODIFY COLUMN `cost` DECIMAL(18,2) UNSIGNED DEFAULT NULL COMMENT '成本价';

ALTER TABLE `yshop_store_product_attr_value`
  MODIFY COLUMN `price` DECIMAL(18,2) UNSIGNED NOT NULL COMMENT '属性金额',
  MODIFY COLUMN `cost` DECIMAL(18,2) UNSIGNED NOT NULL COMMENT '成本价',
  MODIFY COLUMN `ot_price` DECIMAL(18,2) DEFAULT '0.00' COMMENT '原价',
  MODIFY COLUMN `pink_price` DECIMAL(18,2) NOT NULL DEFAULT '0.00' COMMENT '拼团价',
  MODIFY COLUMN `seckill_price` DECIMAL(18,2) NOT NULL DEFAULT '0.00' COMMENT '秒杀价';

ALTER TABLE `yshop_store_shop`
  MODIFY COLUMN `min_price` DECIMAL(18,2) NOT NULL DEFAULT '0.00' COMMENT '起送价钱',
  MODIFY COLUMN `delivery_price` DECIMAL(18,2) NOT NULL DEFAULT '0.00' COMMENT '配送价格';

ALTER TABLE `yshop_user`
  MODIFY COLUMN `now_money` DECIMAL(18,2) UNSIGNED NOT NULL DEFAULT '0.00' COMMENT '用户余额',
  MODIFY COLUMN `brokerage_price` DECIMAL(18,2) NOT NULL DEFAULT '0.00' COMMENT '佣金金额';

-- Sổ chung cho tiền và điểm: mở rộng lưu trữ, giữ nguyên đơn vị từng bút toán.
ALTER TABLE `yshop_user_bill`
  MODIFY COLUMN `number` DECIMAL(18,2) UNSIGNED NOT NULL DEFAULT '0.00' COMMENT '明细数字',
  MODIFY COLUMN `balance` DECIMAL(18,2) UNSIGNED NOT NULL DEFAULT '0.00' COMMENT '剩余';
