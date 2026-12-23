package co.yixiang.yshop.module.order.service.storeorder;

import co.yixiang.yshop.framework.common.util.yshop.LocationUtils;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.NumberUtil;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.core.util.StrUtil;
import co.yixiang.yshop.framework.common.constant.ShopConstants;
import co.yixiang.yshop.framework.common.enums.OrderInfoEnum;
import co.yixiang.yshop.framework.common.enums.PayIdEnum;
import co.yixiang.yshop.framework.common.enums.ShopCommonEnum;
import co.yixiang.yshop.framework.common.exception.ErrorCode;
import co.yixiang.yshop.framework.tenant.core.aop.TenantIgnore;
import co.yixiang.yshop.framework.tenant.core.context.TenantContextHolder;
import co.yixiang.yshop.module.coupon.dal.dataobject.couponuser.CouponUserDO;
import co.yixiang.yshop.module.coupon.service.couponuser.AppCouponUserService;
import co.yixiang.yshop.module.member.dal.dataobject.user.MemberUserDO;
import co.yixiang.yshop.module.member.dal.dataobject.useraddress.UserAddressDO;
import co.yixiang.yshop.module.member.dal.dataobject.userbill.UserBillDO;
import co.yixiang.yshop.module.member.enums.BillDetailEnum;
import co.yixiang.yshop.module.member.service.user.MemberUserService;
import co.yixiang.yshop.module.member.service.useraddress.AppUserAddressService;
import co.yixiang.yshop.module.member.service.userbill.UserBillService;
import co.yixiang.yshop.module.message.enums.WechatTempateEnum;
import co.yixiang.yshop.module.message.mq.producer.WeixinNoticeProducer;
import co.yixiang.yshop.module.message.redismq.msg.OrderMsg;
import co.yixiang.yshop.module.order.controller.app.order.param.AppOrderParam;
import co.yixiang.yshop.module.order.controller.app.order.param.AppPayParam;
import co.yixiang.yshop.module.order.controller.app.order.vo.AppStoreOrderQueryVo;
import co.yixiang.yshop.module.order.convert.storeorder.StoreOrderConvert;
import co.yixiang.yshop.module.order.dal.dataobject.ordernumber.OrderNumberDO;
import co.yixiang.yshop.module.order.dal.dataobject.storeorder.StoreOrderDO;
import co.yixiang.yshop.module.order.dal.dataobject.storeordercartinfo.StoreOrderCartInfoDO;
import co.yixiang.yshop.module.order.dal.mysql.ordernumber.OrderNumberMapper;
import co.yixiang.yshop.module.order.dal.mysql.storeorder.StoreOrderMapper;
import co.yixiang.yshop.module.order.enums.AppFromEnum;
import co.yixiang.yshop.module.order.enums.OrderLogEnum;
import co.yixiang.yshop.module.order.enums.OrderStatusEnum;
import co.yixiang.yshop.module.order.enums.PayTypeEnum;
import co.yixiang.yshop.module.order.service.storeorder.dto.StatusDto;
import co.yixiang.yshop.module.order.service.storeordercartinfo.StoreOrderCartInfoService;
import co.yixiang.yshop.module.order.service.storeorderstatus.StoreOrderStatusService;
import co.yixiang.yshop.module.pay.dal.dataobject.merchantdetails.MerchantDetailsDO;
import co.yixiang.yshop.module.pay.service.merchantdetails.MerchantDetailsService;
import co.yixiang.yshop.module.product.dal.dataobject.storeproduct.StoreProductDO;
import co.yixiang.yshop.module.product.dal.dataobject.storeproductattrvalue.StoreProductAttrValueDO;
import co.yixiang.yshop.module.product.service.storeproduct.AppStoreProductService;
import co.yixiang.yshop.module.product.service.storeproductattrvalue.StoreProductAttrValueService;
import co.yixiang.yshop.module.store.convert.storeshop.StoreShopConvert;
import co.yixiang.yshop.module.store.dal.dataobject.storeshop.StoreShopDO;
import co.yixiang.yshop.module.store.service.storeshop.AppStoreShopService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.egzosn.pay.spring.boot.core.PayServiceManager;
import com.egzosn.pay.spring.boot.core.bean.MerchantPayOrder;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RBlockingDeque;
import org.redisson.api.RDelayedQueue;
import org.redisson.api.RedissonClient;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import java.io.UnsupportedEncodingException;
import java.math.BigDecimal;
import java.net.URLEncoder;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import static co.yixiang.yshop.framework.common.exception.util.ServiceExceptionUtil.exception;
import static co.yixiang.yshop.module.member.enums.ErrorCodeConstants.COUPON_NOT_CONDITION;
import static co.yixiang.yshop.module.order.enums.ErrorCodeConstants.*;

/**
 * 订单 Service 实现类
 *
 * @author yshop
 */
@Slf4j
@Service
@Validated
public class AppStoreOrderServiceImpl extends ServiceImpl<StoreOrderMapper,StoreOrderDO> implements AppStoreOrderService {

    @Resource
    private StoreOrderMapper storeOrderMapper;

    @Resource
    private AppUserAddressService appUserAddressService;
    @Resource
    private MemberUserService userService;
    @Resource
    private AppStoreProductService appStoreProductService;
    @Resource
    private StoreOrderCartInfoService storeOrderCartInfoService;
    @Resource
    private StoreOrderStatusService storeOrderStatusService;
    @Resource
    private UserBillService billService;
    @Resource
    private PayServiceManager manager;
    @Resource
    private WeixinNoticeProducer weixinNoticeProducer;
    @Resource
    private RedissonClient redissonClient;
    @Resource
    private StoreProductAttrValueService storeProductAttrValueService;
    @Resource
    private AppStoreShopService appStoreShopService;
    @Resource
    private OrderNumberMapper orderNumberMapper;
    @Resource
    private AppCouponUserService appCouponUserService;
    @Resource
    private AsyncStoreOrderService asyncStoreOrderService;
    @Resource
    private MerchantDetailsService merchantDetailsService;

    /** 通过代理调用，保证余额支付在事务中执行 */
    @Resource
    @Lazy
    private AppStoreOrderService self;

    private static final int MAX_ORDER_LINES = 50;
    private static final Set<String> ORDER_TYPES = Set.of(OrderLogEnum.ORDER_TAKE_IN.getValue(),
            OrderLogEnum.ORDER_TAKE_OUT.getValue(), OrderLogEnum.ORDER_TAKE_DESK.getValue());
    private static final int MAX_PICKUP_MINUTES = 24 * 60;
    private static final BigDecimal MAX_ORDER_PRICE = new BigDecimal("999999999");




    /**
     * 订单信息
     *
     * @param unique 唯一值或者单号
     * @param uid    用户id
     * @return YxStoreOrderQueryVo
     */
    @Override
    public AppStoreOrderQueryVo getOrderInfo(String unique, Long uid) {
        LambdaQueryWrapper<StoreOrderDO> wrapper = new LambdaQueryWrapper<>();
        wrapper.and(
                i -> i.eq(StoreOrderDO::getOrderId, unique).or().eq(StoreOrderDO::getUnique, unique).or()
                        .eq(StoreOrderDO::getExtendOrderId, unique));
        if (uid != null) {
            wrapper.eq(StoreOrderDO::getUid, uid);
        }

        AppStoreOrderQueryVo appStoreOrderQueryVo = StoreOrderConvert.INSTANCE.convert1(storeOrderMapper.selectOne(wrapper));
        return appStoreOrderQueryVo;
    }


    /**
     * 创建订单
     *
     * @param uid 用户uid
     * @param param    param
     * @return YxStoreOrder
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, rollbackFor = Exception.class)
    public Map<String, Object> createOrder(Long uid,  AppOrderParam param) {
        if(OrderLogEnum.ORDER_TAKE_DESK.getValue().equals(param.getOrderType())
                && StrUtil.isBlank(param.getDeskNumber())){
            throw exception(STORE_ORDER_DESK_NOT);
        }
        List<OrderLine> lines = orderLines(param);
        List<String> productIds = lines.stream().map(line -> line.productId().toString()).toList();
        List<String> numbers = lines.stream().map(line -> String.valueOf(line.quantity())).toList();
        List<String> specs = param.getSpec();
        boolean takeout = OrderLogEnum.ORDER_TAKE_OUT.getValue().equals(param.getOrderType());
        int pickupMinutes = param.getGettime() == null ? 0 : param.getGettime();
        if (param.getOrderType() == null || !ORDER_TYPES.contains(param.getOrderType()) || pickupMinutes < 0 || pickupMinutes > MAX_PICKUP_MINUTES) {
            throw exception(PARAM_ERROR);
        }

        StoreShopDO storeShopDO = StrUtil.isBlank(param.getShopId()) ? null
                : appStoreShopService.getById(param.getShopId());
        if (storeShopDO == null || !ShopCommonEnum.IS_STATUS_1.getValue().equals(storeShopDO.getStatus())) {
            throw exception(SHOP_CLOSED);
        }

        int totalNum = lines.stream().mapToInt(OrderLine::quantity).sum();
        BigDecimal sumPrice = lines.stream()
                .map(line -> priceOf(line, storeShopDO.getId()).multiply(BigDecimal.valueOf(line.quantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (sumPrice.compareTo(MAX_ORDER_PRICE) > 0) {
            throw exception(PARAM_ERROR);
        }
        BigDecimal postagePrice = BigDecimal.ZERO;
        if (takeout) {
            if (storeShopDO.getDistance() == null || storeShopDO.getDistance() <= 0) {
                throw exception(DELIVERY_UNAVAILABLE);
            }
            if (storeShopDO.getMinPrice() != null && sumPrice.compareTo(storeShopDO.getMinPrice()) < 0) {
                throw exception(DELIVERY_MINIMUM);
            }
            postagePrice = ObjectUtil.defaultIfNull(storeShopDO.getDeliveryPrice(), BigDecimal.ZERO);
        }
        List<String> cartIds = new ArrayList<>();
        BigDecimal deductionPrice = BigDecimal.ZERO;
        // 优惠金额不能超过商品金额
        // 前端未选择优惠券时传 0
        boolean withoutCoupon = StrUtil.isBlank(param.getCouponId()) || "0".equals(param.getCouponId());
        BigDecimal couponPrice = withoutCoupon ? BigDecimal.ZERO
                : useCoupon(param.getCouponId(), uid, storeShopDO.getId(), takeout, sumPrice).min(sumPrice);
        BigDecimal payPrice = sumPrice.add(postagePrice).subtract(couponPrice);

        //计算奖励积分
        BigDecimal gainIntegral = this.getGainIntegral(productIds);

        StoreOrderDO storeOrder = new StoreOrderDO();
        String orderSn = "";
        //todo 桌面点餐功能 商业版本才有 官网地址：https://www.yixiang.co
        if(OrderLogEnum.ORDER_TAKE_DESK.getValue().equals(param.getOrderType())
                && StrUtil.isNotBlank(param.getOrderId())){

        }else{
            //生成分布式唯一值
            orderSn = IdUtil.getSnowflake(0, 0).nextIdStr();

            //添加取餐表
            OrderNumberDO orderNumberDO = OrderNumberDO.builder().orderId(orderSn).build();
            orderNumberMapper.insert(orderNumberDO);

            //组合数据
            LocalDateTime localDateTime = LocalDateTime.now();
            storeOrder.setGetTime(localDateTime.plusMinutes(pickupMinutes));
            storeOrder.setNumberId(orderNumberDO.getId());
            storeOrder.setShopId(storeShopDO.getId());
            storeOrder.setShopName(storeShopDO.getName());
            storeOrder.setUid(uid);
            storeOrder.setOrderId(orderSn);
            //处理如果是外卖 地址
            if(OrderLogEnum.ORDER_TAKE_OUT.getValue().equals(param.getOrderType())){
                if (StrUtil.isEmpty(param.getAddressId())) {
                    throw exception(SELECT_ADDRESS);
                }
                UserAddressDO userAddress = appUserAddressService.requireOwned(uid, param.getAddressId());
                requireInDeliveryRange(storeShopDO, userAddress);
                storeOrder.setRealName(userAddress.getRealName());
                storeOrder.setUserPhone(userAddress.getPhone());
                storeOrder.setUserAddress(userAddress.getAddress() + " " + userAddress.getDetail());
            }
            storeOrder.setCartId(StrUtil.join(",", cartIds));
            storeOrder.setTotalNum(totalNum);
            storeOrder.setTotalPrice(sumPrice);
            storeOrder.setTotalPostage(postagePrice);

            storeOrder.setCouponId(withoutCoupon ? 0 : Integer.valueOf(param.getCouponId()));
            storeOrder.setCouponPrice(couponPrice);
            storeOrder.setPayPrice(payPrice);
            storeOrder.setPayPostage(postagePrice);
            storeOrder.setDeductionPrice(deductionPrice);
            storeOrder.setPaid(OrderInfoEnum.PAY_STATUS_0.getValue());
            storeOrder.setPayType(param.getPayType());
            storeOrder.setUseIntegral(BigDecimal.ZERO);
            storeOrder.setBackIntegral(BigDecimal.ZERO);
            storeOrder.setGainIntegral(gainIntegral);
            storeOrder.setMark(param.getRemark());
            storeOrder.setCost(BigDecimal.ZERO);
            //storeOrder.setUnique(key);
            storeOrder.setShippingType(OrderInfoEnum.SHIPPIING_TYPE_1.getValue());
            storeOrder.setOrderType(param.getOrderType());


            boolean res = this.save(storeOrder);
            if (!res) {
                throw exception(ORDER_GEN_FAIL);
            }
        }


        // 减库存加销量
        this.deStockIncSale(lines);


        //保存购物车商品信息，与订单同一事务
        storeOrderCartInfoService.saveCartInfo(storeOrder.getId(), storeOrder.getOrderId(),productIds,numbers,specs);

        //todo 桌面点餐功能 商业版本才有 官网地址：https://www.yixiang.co异步更新桌面信息



        //增加状态
        storeOrderStatusService.create(uid,storeOrder.getId(), OrderLogEnum.CREATE_ORDER.getValue(),
                OrderLogEnum.CREATE_ORDER.getDesc());

        //堂食点餐不需要
        if(!OrderLogEnum.ORDER_TAKE_DESK.getValue().equals(param.getOrderType())) {
            //加入延时队列，30分钟自动取消
            try {
                RBlockingDeque<Object> blockingDeque = redissonClient.getBlockingDeque(ShopConstants.REDIS_ORDER_OUTTIME_UNPAY_QUEUE );
                RDelayedQueue<Object> delayedQueue = redissonClient.getDelayedQueue(blockingDeque);
                delayedQueue.offer(OrderMsg.builder().orderId(orderSn).build(), ShopConstants.ORDER_OUTTIME_UNPAY, TimeUnit.MINUTES);
                String s = TimeUnit.SECONDS.toSeconds(ShopConstants.ORDER_OUTTIME_UNPAY) + "分钟";
                log.info("添加延时队列成功 ，延迟时间：" + s + "订单编号：" + orderSn);
            } catch (Exception e) {
                log.error("添加延时队列失败：{}",e.getMessage());
            }
        }

        Map<String,Object> map = new HashMap<>();
        map.put("orderId",orderSn);
        return map;
    }

    /** 校验下单商品、数量与规格，三个列表必须一一对应 */
    private static List<OrderLine> orderLines(AppOrderParam param) {
        List<String> productIds = param.getProductId();
        List<String> numbers = param.getNumber();
        List<String> specs = param.getSpec();
        if (productIds == null || productIds.isEmpty() || numbers == null || specs == null) {
            throw exception(VALID_PRODUCT_EMPTY);
        }
        if (productIds.size() > MAX_ORDER_LINES || productIds.size() != numbers.size() || productIds.size() != specs.size()) {
            throw exception(PARAM_ERROR);
        }
        List<OrderLine> lines = new ArrayList<>(productIds.size());
        for (int i = 0; i < productIds.size(); i++) {
            String productId = productIds.get(i);
            String number = numbers.get(i);
            if (productId == null || !productId.matches("[1-9]\\d{0,17}") || number == null
                    || !number.matches("[1-9]\\d{0,2}") || specs.get(i) == null) {
                throw exception(PARAM_ERROR);
            }
            lines.add(new OrderLine(Long.valueOf(productId), StrUtil.replace(specs.get(i), "|", ","), Integer.parseInt(number)));
        }
        return lines;
    }

    /** 以数据库中本门店上架商品的规格价格为准 */
    private BigDecimal priceOf(OrderLine line, Long shopId) {
        StoreProductDO product = appStoreProductService.getById(line.productId());
        if (product == null || !ShopCommonEnum.SHOW_1.getValue().equals(product.getIsShow())
                || product.getShopId() == null || product.getShopId().longValue() != shopId) {
            throw exception(INVALID_PRODUCT);
        }
        StoreProductAttrValueDO sku = storeProductAttrValueService.getOne(Wrappers.<StoreProductAttrValueDO>lambdaQuery()
                .eq(StoreProductAttrValueDO::getSku, line.sku())
                .eq(StoreProductAttrValueDO::getProductId, line.productId()), false);
        if (sku == null || sku.getPrice() == null || sku.getPrice().signum() < 0) {
            throw exception(INVALID_PRODUCT);
        }
        return sku.getPrice();
    }

    /** 校验并核销优惠券。核销条件写在更新语句里，同一张券并发下单只有一单成功 */
    /**
     * 配送半径按直线距离（公里）校验。旧地址可能没有坐标，此时无法判断，由门店人工确认。
     */
    private static void requireInDeliveryRange(StoreShopDO shop, UserAddressDO address) {
        // 数据库默认值为 0，等同于没有坐标
        double latitude = NumberUtil.parseDouble(address.getLatitude(), 0D);
        double longitude = NumberUtil.parseDouble(address.getLongitude(), 0D);
        double shopLatitude = NumberUtil.parseDouble(shop.getLat(), 0D);
        double shopLongitude = NumberUtil.parseDouble(shop.getLng(), 0D);
        if (latitude == 0 || longitude == 0 || shopLatitude == 0 || shopLongitude == 0) {
            return;
        }
        double kilometers = LocationUtils.getDistance(latitude, longitude, shopLatitude, shopLongitude);
        if (kilometers > shop.getDistance()) {
            throw exception(DELIVERY_OUT_OF_RANGE);
        }
    }

    private BigDecimal useCoupon(String couponId, Long uid, Long shopId, boolean takeout, BigDecimal sumPrice) {
        CouponUserDO coupon = NumberUtil.isLong(couponId) ? appCouponUserService.getById(couponId) : null;
        LocalDateTime now = LocalDateTime.now();
        List<String> shops = coupon == null || coupon.getShopId() == null ? List.of()
                : StrUtil.splitTrim(coupon.getShopId(), ',');
        boolean usable = coupon != null && coupon.getUserId() != null && coupon.getUserId().longValue() == uid
                && ShopCommonEnum.IS_STATUS_0.getValue().equals(coupon.getStatus())
                && !coupon.getStartTime().isAfter(now) && coupon.getEndTime().isAfter(now)
                && (shops.contains("0") || shops.contains(shopId.toString()))
                && (coupon.getType() == null || coupon.getType() == 0 || coupon.getType() == (takeout ? 2 : 1))
                && coupon.getValue().signum() >= 0;
        if (!usable || coupon.getLeast().compareTo(sumPrice) > 0) {
            throw exception(COUPON_NOT_CONDITION);
        }
        boolean used = appCouponUserService.update(Wrappers.<CouponUserDO>lambdaUpdate()
                .set(CouponUserDO::getStatus, ShopCommonEnum.IS_STATUS_1.getValue())
                .eq(CouponUserDO::getId, coupon.getId())
                .eq(CouponUserDO::getStatus, ShopCommonEnum.IS_STATUS_0.getValue()));
        if (!used) {
            throw exception(COUPON_NOT_CONDITION);
        }
        return coupon.getValue();
    }

    private record OrderLine(Long productId, String sku, int quantity) {}

    /** 锁定订单行，支付、取消、退款、收货串行执行 */
    private StoreOrderDO lockOrder(String orderId, Long uid) {
        StoreOrderDO order = StrUtil.isBlank(orderId) ? null : storeOrderMapper.selectOne(new LambdaQueryWrapper<StoreOrderDO>()
                .eq(StoreOrderDO::getOrderId, orderId)
                .eq(uid != null, StoreOrderDO::getUid, uid)
                .last("FOR UPDATE"));
        if (order == null) {
            throw exception(STORE_ORDER_NOT_EXISTS);
        }
        return order;
    }

    /**
     * 第三方支付
     * @param uid  用户id
     * @param param 订单参数
     * @return
     */
    @Override
    public Map<String, Object> pay(Long uid, AppPayParam param) {
        AppStoreOrderQueryVo orderInfo = getOrderInfo(param.getUni(), uid);
        UserBillDO userBillDO =  billService.getOne(new LambdaQueryWrapper<UserBillDO>().eq(UserBillDO::getUid,uid)
                .eq(UserBillDO::getExtendField,param.getUni()));

        if (ObjectUtil.isNull(orderInfo) && ObjectUtil.isNull(userBillDO)) {
            throw exception(STORE_ORDER_NOT_EXISTS);
        }
        if(ObjectUtil.isNotNull(orderInfo) && orderInfo.getPaid().equals(OrderInfoEnum.PAY_STATUS_1.getValue())) {
            throw exception(ORDER_PAY_FINISH);
        }
        if(ObjectUtil.isNotNull(userBillDO) && userBillDO.getStatus().equals(OrderInfoEnum.PAY_STATUS_1.getValue())) {
            throw exception(ORDER_PAY_FINISH);
        }

        MemberUserDO memberUserDO = userService.getUser(uid);
        Map<String, Object> map = new LinkedHashMap<>();
        BigDecimal price = BigDecimal.ZERO;
        String msg = "";
        String detailsId = "";
        if(orderInfo != null) {
            price = orderInfo.getPayPrice();
            msg = "商品购买";
        }else if(userBillDO != null){
            //todo 充值商业版本才有 官网购买：https://www.yixiang.co
        }
        switch (PayTypeEnum.toType(param.getPaytype())){
            case WEIXIN:
                if(AppFromEnum.H5.getValue().equals(param.getFrom())){
                    detailsId = PayIdEnum.WX_WECHAT.getValue();
                    //todo 如果启用微信H5支付充值 需要另外增加一个配置用于同步跳转页面 比如下面的增加了一个id=5的配置,微信支付公众号与H%配置是一样 基本
//                    if(orderInfo != null) {
//                        detailsId = "4";
//                    }else{
//                        detailsId = "5";
//                    }
                    MerchantPayOrder payOrder = new MerchantPayOrder(detailsId, "MWEB", msg,
                            msg, price, param.getUni());

                    Map<String, Object> payOrderInfo = manager.getOrderInfo(payOrder);
                    MerchantDetailsDO merchantDetailsDO = merchantDetailsService.getMerchantDetails(detailsId);
                    String url = merchantDetailsDO.getReturnUrl();

                    String newUrl = "";
                    try {
                        newUrl =  String.format("%s%s", payOrderInfo.get("mweb_url"), "&redirect_url=" + URLEncoder.encode(url,"UTF-8"));
                    } catch (UnsupportedEncodingException e) {
                        log.error(e.getMessage());
                    }
                    map.put("data",newUrl);
                    map.put("trade_type","MWEB");
                } else if(AppFromEnum.WECHAT.getValue().equals(param.getFrom())){//微信公众号
//                    MerchantPayOrder payOrder = new MerchantPayOrder("4", "JSAPI", msg,
//                            msg, price, param.getUni());
                    MerchantPayOrder payOrder = new MerchantPayOrder(PayIdEnum.WX_WECHAT.getValue(), "JSAPI", msg,
                            msg, price, param.getUni());
                    payOrder.setOpenid(memberUserDO.getOpenid());
                    map.put("data",manager.getOrderInfo(payOrder));
                    map.put("trade_type","W-JSAPI");
                } else {//微信小程序
                    MerchantPayOrder payOrder = new MerchantPayOrder(PayIdEnum.WX_MINIAPP.getValue(), "JSAPI", msg,
                            msg, price, param.getUni());
                    payOrder.setOpenid(memberUserDO.getRoutineOpenid());
                    map.put("data",manager.getOrderInfo(payOrder));
                    map.put("trade_type","JSAPI");

                }
                break;
            case YUE:
                self.yuePay(param.getUni(), uid);
                map.put("status","ok");
                break;
            case ALI:
                //h5支付
                detailsId = PayIdEnum.ALI_H5.getValue();
                //todo 如果启用支付宝H5支付充值 需要另外增加一个配置用于同步跳转页面 比如下面的增加了一个id=6的配置
//                if(orderInfo != null) {
//                    detailsId = "1";
//                }else{
//                    detailsId = "6";
//                }
                MerchantPayOrder payOrder = new MerchantPayOrder(detailsId, "WAP", msg,
                        msg, price, param.getUni());
                map.put("data",manager.toPay(payOrder));

            default:
        }
        return map;
    }

    /**
     * 余额支付
     *
     * @param orderId 订单号
     * @param uid     用户id
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, rollbackFor = Exception.class)
    public void yuePay(String orderId, Long uid) {
        AppStoreOrderQueryVo orderInfo = getOrderInfo(orderId, uid);
        if (ObjectUtil.isNull(orderInfo)) {
            throw exception(STORE_ORDER_NOT_EXISTS);
        }
        // 加锁后再读一次，避免重复支付
        StoreOrderDO locked = lockOrder(orderInfo.getOrderId(), uid);
        if (OrderInfoEnum.PAY_STATUS_1.getValue().equals(locked.getPaid())) {
            throw exception(ORDER_PAY_FINISH);
        }

        if (!userService.decPrice(uid, locked.getPayPrice())) {
            throw exception(PAY_YUE_NOT);
        }

        //支付成功后处理
        this.paySuccess(orderInfo.getOrderId(), PayTypeEnum.YUE.getValue());
    }


    /**
     * 支付成功后操作
     *
     * @param orderId 订单号
     * @param payType 支付方式
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, rollbackFor = Exception.class)
    @TenantIgnore
    public void paySuccess(String orderId, String payType) {
        //处理充值与会员卡订单
        UserBillDO userBillDO =  billService.getOne(new LambdaQueryWrapper<UserBillDO>()
                .eq(UserBillDO::getExtendField,orderId));
        if(userBillDO != null) {
            // 支付渠道会重复回调，只有第一次把状态改为已支付的回调才入账
            boolean first = billService.update(Wrappers.<UserBillDO>lambdaUpdate()
                    .set(UserBillDO::getStatus, ShopCommonEnum.IS_STATUS_1.getValue())
                    .eq(UserBillDO::getId, userBillDO.getId())
                    .and(i -> i.ne(UserBillDO::getStatus, ShopCommonEnum.IS_STATUS_1.getValue())
                            .or().isNull(UserBillDO::getStatus)));
            if(first && BillDetailEnum.TYPE_1.getValue().equals(userBillDO.getType())){
                //充值
                userService.incMoney(userBillDO.getUid(), userBillDO.getNumber());
            }

            return;
        }

        log.info("orderId:[{}]",orderId);
        AppStoreOrderQueryVo orderInfo = getOrderInfo(orderId, null);
        log.info("orderInfo:[{}]",orderInfo);
        if(orderInfo == null || Long.valueOf(0).equals(orderInfo.getUid())){
            return;
        }

        //更新订单状态
        LambdaQueryWrapper<StoreOrderDO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StoreOrderDO::getOrderId, orderId)
                .eq(StoreOrderDO::getPaid, OrderInfoEnum.PAY_STATUS_0.getValue());
        StoreOrderDO storeOrder = new StoreOrderDO();
        storeOrder.setPaid(OrderInfoEnum.PAY_STATUS_1.getValue());
        storeOrder.setPayType(payType);
        storeOrder.setPayTime(LocalDateTime.now());

        if (!this.update(storeOrder, wrapper)) {
            log.info("订单已支付，忽略重复通知 orderId:[{}]", orderId);
            return;
        }

        //增加用户购买次数
        userService.incPayCount(orderInfo.getUid());
        //增加状态
        storeOrderStatusService.create(orderInfo.getUid(),orderInfo.getId(), OrderLogEnum.PAY_ORDER_SUCCESS.getValue(),
                OrderLogEnum.PAY_ORDER_SUCCESS.getDesc());


        MemberUserDO userInfo = userService.getUser(orderInfo.getUid());
        //增加流水
        billService.expend(userInfo.getId(), "Mua hàng",
                BillDetailEnum.CATEGORY_1.getValue(),
                BillDetailEnum.TYPE_3.getValue(),
                orderInfo.getPayPrice().doubleValue(), userInfo.getNowMoney().doubleValue(),
                "Thanh toán đơn " + orderInfo.getOrderId());



        //发送消息队列进行推送消息,堂食不需要
        if(!OrderLogEnum.ORDER_TAKE_DESK.getValue().equals(orderInfo.getOrderType()) &&
                userInfo.getLoginType().equals(AppFromEnum.ROUNTINE.getValue())){
            List<StoreOrderCartInfoDO> storeOrderCartInfoDOList = storeOrderCartInfoService
                    .list(new LambdaQueryWrapper<StoreOrderCartInfoDO>()
                    .eq(StoreOrderCartInfoDO::getOid,orderInfo.getId()));
            List<String> names = storeOrderCartInfoDOList.stream().map(StoreOrderCartInfoDO::getTitle)
                    .collect(Collectors.toList());
            String productName = StrUtil.join(",",names);
            weixinNoticeProducer.sendNoticeMessage(orderInfo.getUid(),WechatTempateEnum.PAY_SUCCESS.getValue(),
                    WechatTempateEnum.SUBSCRIBE.getValue(),orderInfo.getOrderId(),
                    "","","","",orderInfo.getId(),orderInfo.getNumberId(),
                    productName,orderInfo.getShopName());
        }


    }

    /** 按固定顺序逐行扣减库存，库存不足时整单回滚 */
    private void deStockIncSale(List<OrderLine> lines) {
        lines.stream().sorted(Comparator.comparing(OrderLine::productId).thenComparing(OrderLine::sku))
                .forEach(line -> appStoreProductService.decProductStock(line.quantity(), line.productId(),
                        line.sku(), 0L, ""));
    }


    /**
     * 订单列表
     *
     * @param uid   用户id
     * @param type  OrderStatusEnum
     * @param page  page
     * @param limit limit
     * @return list
     */
    @Override
    public List<AppStoreOrderQueryVo> orderList(Long uid, int type, int page, int limit) {
        LambdaQueryWrapper<StoreOrderDO> wrapper = new LambdaQueryWrapper<>();
        if (uid != null) {
            wrapper.eq(StoreOrderDO::getUid, uid);
        }
        wrapper.eq(StoreOrderDO::getIsSystemDel,ShopCommonEnum.DELETE_0.getValue()).orderByDesc(StoreOrderDO::getId);
       // wrapper.eq(StoreOrderDO::getPaid, OrderInfoEnum.PAY_STATUS_1.getValue())
                //.eq(StoreOrderDO::getRefundStatus, OrderInfoEnum.REFUND_STATUS_0.getValue())
                //.eq(StoreOrderDO::getStatus, OrderInfoEnum.STATUS_0.getValue())
               // .orderByDesc(StoreOrderDO::getId);
        // 5退款中 6已退款 7退款
        if (type == 5 || type == 6) {
            wrapper.eq(StoreOrderDO::getRefundStatus, type == 5 ? OrderInfoEnum.REFUND_STATUS_1.getValue()
                    : OrderInfoEnum.REFUND_STATUS_2.getValue());
        }
        OrderStatusEnum status = type == 7 ? OrderStatusEnum.STATUS_MINUS_3 : OrderStatusEnum.toType(type);
        switch (status == null ? OrderStatusEnum.STATUS__1 : status) {
            case STATUS__1:
                break;
            //未支付
            case STATUS_0:
                wrapper.eq(StoreOrderDO::getPaid, OrderInfoEnum.PAY_STATUS_0.getValue())
                        .eq(StoreOrderDO::getRefundStatus, OrderInfoEnum.REFUND_STATUS_0.getValue())
                        .eq(StoreOrderDO::getStatus, OrderInfoEnum.STATUS_0.getValue());
                break;
            //已经支付
            case STATUS_1:
                wrapper.eq(StoreOrderDO::getPaid, OrderInfoEnum.PAY_STATUS_1.getValue())
                        .eq(StoreOrderDO::getRefundStatus, OrderInfoEnum.REFUND_STATUS_0.getValue())
                        .eq(StoreOrderDO::getStatus, OrderInfoEnum.STATUS_0.getValue());
                break;
            //待收货
            case STATUS_2:
                wrapper.eq(StoreOrderDO::getPaid, OrderInfoEnum.PAY_STATUS_1.getValue())
                        .eq(StoreOrderDO::getRefundStatus, OrderInfoEnum.REFUND_STATUS_0.getValue())
                        .eq(StoreOrderDO::getStatus, OrderInfoEnum.STATUS_1.getValue());
                break;
//            //待评价
//            case STATUS_3:
//                wrapper.eq(StoreOrderDO::getPaid, OrderInfoEnum.PAY_STATUS_1.getValue())
//                        .eq(StoreOrderDO::getRefundStatus, OrderInfoEnum.REFUND_STATUS_0.getValue())
//                        .eq(StoreOrderDO::getStatus, OrderInfoEnum.STATUS_2.getValue());
//                break;
            //已完成
            case STATUS_4:
                wrapper.eq(StoreOrderDO::getPaid, OrderInfoEnum.PAY_STATUS_1.getValue())
                        .eq(StoreOrderDO::getRefundStatus, OrderInfoEnum.REFUND_STATUS_0.getValue())
                        .ge(StoreOrderDO::getStatus, OrderInfoEnum.STATUS_2.getValue());
                break;
            //退款
            case STATUS_MINUS_3:
                String[] strs = {"1", "2"};
                wrapper.in(StoreOrderDO::getRefundStatus, Arrays.asList(strs));
                break;
            default:
        }

        Page<StoreOrderDO> pageModel = new Page<>(page, limit);
        IPage<StoreOrderDO> pageList = storeOrderMapper.selectPage(pageModel, wrapper);
        List<AppStoreOrderQueryVo> list = StoreOrderConvert.INSTANCE.convertList01(pageList.getRecords());

        return list.stream().map(this::handleOrder).collect(Collectors.toList());

    }


    /**
     * 处理订单返回的状态
     *
     * @param order order
     * @return YxStoreOrderQueryVo
     */
    @Override
    public AppStoreOrderQueryVo handleOrder(AppStoreOrderQueryVo order) {
        LambdaQueryWrapper<StoreOrderCartInfoDO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StoreOrderCartInfoDO::getOid, order.getId());
        List<StoreOrderCartInfoDO> cartInfos = storeOrderCartInfoService.list(wrapper);

        order.setCartInfo(cartInfos);

        StoreShopDO storeShopDO = appStoreShopService.getById(order.getShopId());
        order.setShop(StoreShopConvert.INSTANCE.convert02(storeShopDO));

        long count = storeOrderMapper.selectCount(new LambdaQueryWrapper<StoreOrderDO>()
                .eq(StoreOrderDO::getShopId,order.getShopId())
                .lt(StoreOrderDO::getCreateTime,order.getCreateTime())
                .eq(StoreOrderDO::getPaid, OrderInfoEnum.PAY_STATUS_1.getValue())
                .eq(StoreOrderDO::getRefundStatus, OrderInfoEnum.REFUND_STATUS_0.getValue())
                .eq(StoreOrderDO::getStatus, OrderInfoEnum.STATUS_0.getValue()));
        order.setPreNum(count);


        StatusDto statusDTO = new StatusDto();
        if (OrderStatusEnum.STATUS_0.getValue().equals(order.getPaid())) {
            //计算未支付到自动取消订 时间
            int offset = Integer.valueOf(String.valueOf(ShopConstants.ORDER_OUTTIME_UNPAY));
            //Date time = DateUtil.offsetMinute(order.getCreateTime()., offset);
            statusDTO.setYClass("nobuy");
            //statusDTO.setMsg(StrUtil.format("请在{}前完成支付", DateUtil.formatDateTime(time)));
            statusDTO.setType("0");
            statusDTO.setTitle("Chưa thanh toán");
        } else if (OrderInfoEnum.REFUND_STATUS_1.getValue().equals(order.getRefundStatus())) {
            statusDTO.setYClass("state-sqtk");
            statusDTO.setMsg("Quán đang xem xét yêu cầu");
            statusDTO.setType("-1");
            statusDTO.setTitle("Đang yêu cầu hoàn tiền");
        } else if (OrderInfoEnum.REFUND_STATUS_2.getValue().equals(order.getRefundStatus())) {
            statusDTO.setYClass("state-sqtk");
            statusDTO.setMsg("Quán đã hoàn tiền cho bạn");
            statusDTO.setType("-2");
            statusDTO.setTitle("Đã hoàn tiền");
        } else if (OrderInfoEnum.STATUS_0.getValue().equals(order.getStatus())) {
            // 拼团 todo
            if (order.getPinkId() > 0) {
            } else {
                statusDTO.setYClass("state-nfh");
                statusDTO.setMsg("Quán đang chuẩn bị món");
                statusDTO.setType("1");
                statusDTO.setTitle("Đang chuẩn bị");
            }

        } else if (OrderInfoEnum.STATUS_1.getValue().equals(order.getStatus())) {
            if(OrderLogEnum.ORDER_TAKE_OUT.getValue().equals(order.getOrderType())){
                statusDTO.setTitle("Đang giao");
            }else{
                statusDTO.setTitle("Chờ lấy món");
            }
            statusDTO.setYClass("state-ysh");
            statusDTO.setMsg("Món đã sẵn sàng");
            statusDTO.setType("2");

        } else if (OrderInfoEnum.STATUS_2.getValue().equals(order.getStatus())) {
            if(OrderLogEnum.ORDER_TAKE_OUT.getValue().equals(order.getOrderType())){
                statusDTO.setTitle("Đã nhận hàng");
            }else{
                statusDTO.setTitle("Đã lấy món");
            }
            statusDTO.setYClass("state-ypj");
            statusDTO.setMsg("Cảm ơn bạn đã ủng hộ quán");
            statusDTO.setType("3");
        } else if (OrderInfoEnum.STATUS_3.getValue().equals(order.getStatus())) {
            statusDTO.setYClass("state-ytk");
            statusDTO.setMsg("Cảm ơn bạn đã ủng hộ quán");
            statusDTO.setType("4");
            statusDTO.setTitle("Hoàn thành");
        }

        if (PayTypeEnum.WEIXIN.getValue().equals(order.getPayType())) {
            statusDTO.setPayType("WeChat Pay");
        } else if (PayTypeEnum.YUE.getValue().equals(order.getPayType())) {
            statusDTO.setPayType("Số dư tài khoản");
        } else if (PayTypeEnum.ALI.getValue().equals(order.getPayType())) {
            statusDTO.setPayType("Alipay");
        } else if (PayTypeEnum.INTEGRAL.getValue().equals(order.getPayType())) {
            statusDTO.setPayType("Đổi điểm");
        } else {
            statusDTO.setPayType("Tiền mặt");
        }

        order.setStatusDto(statusDTO);


        return order;
    }


    /**
     * 订单确认收货
     *
     * @param orderId 单号
     * @param uid     uid
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, rollbackFor = Exception.class)
    public void takeOrder(String orderId, Long uid) {
        this.finishOrder(orderId, uid, OrderInfoEnum.STATUS_1.getValue());
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRED, rollbackFor = Exception.class)
    public void completeOrder(String orderId, Long uid) {
        this.finishOrder(orderId, uid, OrderInfoEnum.STATUS_0.getValue());
    }

    /** 完成订单并发放积分，锁定订单行保证积分只发一次 */
    private void finishOrder(String orderId, Long uid, int minimumStatus) {
        StoreOrderDO locked = lockOrder(orderId, uid);
        if (OrderInfoEnum.STATUS_3.getValue().equals(locked.getStatus())) {
            throw exception(ORDER_STATUS_FINISH);
        }
        if (!OrderInfoEnum.PAY_STATUS_1.getValue().equals(locked.getPaid())
                || !OrderInfoEnum.REFUND_STATUS_0.getValue().equals(locked.getRefundStatus())
                || locked.getStatus() < minimumStatus) {
            throw exception(ORDER_STATUS_ERROR);
        }

        StoreOrderDO storeOrder = new StoreOrderDO();
        storeOrder.setStatus(OrderInfoEnum.STATUS_3.getValue());
        storeOrder.setId(locked.getId());
        this.updateById(storeOrder);

        //增加状态
        storeOrderStatusService.create(locked.getUid(), locked.getId(), OrderLogEnum.TAKE_ORDER_DELIVERY.getValue(), OrderLogEnum.TAKE_ORDER_DELIVERY.getDesc());

        //奖励积分
        this.gainUserIntegral(locked);


        //分销计算 todo

    }

    /**
     * 申请退款
     *
     * @param explain 退款备注
     * @param Img     图片
     * @param text    理由
     * @param orderId 订单号
     * @param uid     uid
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, rollbackFor = Exception.class)
    public void orderApplyRefund(String explain, String Img, String text, String orderId, Long uid) {
        StoreOrderDO order = lockOrder(orderId, uid);
        if (!OrderInfoEnum.PAY_STATUS_1.getValue().equals(order.getPaid())) {
            throw exception(ORDER_STATUS_ERROR);
        }

        if (OrderInfoEnum.REFUND_STATUS_2.getValue().equals(order.getRefundStatus())) {
            throw exception(ORDER_REFUNDED);
        }
        if (OrderInfoEnum.REFUND_STATUS_1.getValue().equals(order.getRefundStatus())) {
            throw exception(ORDER_REFUNDING);
        }


        StoreOrderDO storeOrder = new StoreOrderDO();
        storeOrder.setRefundStatus(OrderInfoEnum.REFUND_STATUS_1.getValue());
        storeOrder.setRefundReasonTime(LocalDateTime.now());
        storeOrder.setRefundReasonWapExplain(explain);
        storeOrder.setRefundReasonWapImg(Img);
        storeOrder.setRefundReasonWap(text);
        storeOrder.setId(order.getId());
        this.updateById(storeOrder);

        //增加状态
        storeOrderStatusService.create(order.getUid(),order.getId(),
                OrderLogEnum.REFUND_ORDER_APPLY.getValue(),
                "Khách yêu cầu hoàn tiền, lý do: " + text);

        //todo 消息推送

    }



    /**
     * 删除订单
     *
     * @param orderId 单号
     * @param uid     uid
     */
    @Override
    public void removeOrder(String orderId, Long uid) {
        AppStoreOrderQueryVo order = this.getOrderInfo(orderId,  uid);
        if (order == null) {
            throw exception(STORE_ORDER_NOT_EXISTS);
        }
        order = handleOrder(order);
        if (!OrderInfoEnum.STATUS_3.getValue().equals(order.getStatus())) {
            throw exception(ORDER_NOT_DELETE);
        }

        this.removeById(order.getId());

        //增加状态
        storeOrderStatusService.create(uid,order.getId(),
                OrderLogEnum.REMOVE_ORDER.getValue(),
                OrderLogEnum.REMOVE_ORDER.getDesc());
    }

    /**
     * 未付款取消订单
     *
     * @param orderId 订单号
     * @param uid     用户id
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, rollbackFor = Exception.class)
    public void cancelOrder(String orderId, Long uid) {
        log.info("订单取消：({})",orderId);
        lockOrder(orderId, uid);
        AppStoreOrderQueryVo order = this.getOrderInfo(orderId, uid);
        if (ObjectUtil.isNull(order)) {
            throw exception(STORE_ORDER_NOT_EXISTS);
        }
        if (order.getPaid() != 0) {
            throw exception(ORDER_NOT_CANCEL);
        }


        this.regressionStock(order);

        this.regressionCoupon(order, 0);

        storeOrderMapper.deleteById(order.getId());
    }


    /**
     * 退回优惠券
     *
     * @param order 订单 todo
     */
    private void regressionCoupon(AppStoreOrderQueryVo order, Integer type) {
        if (OrderInfoEnum.PAY_STATUS_1.getValue().equals(order.getPaid())
                || OrderStatusEnum.STATUS_MINUS_2.getValue().equals(order.getStatus())) {
            return;
        }

        if (order.getCouponId() != null && order.getCouponId() > 0) {

            CouponUserDO couponUser = appCouponUserService
                    .getOne(Wrappers.<CouponUserDO>lambdaQuery()
                            .eq(CouponUserDO::getId, order.getCouponId())
                            .eq(CouponUserDO::getStatus, ShopCommonEnum.IS_STATUS_1.getValue())
                            .eq(CouponUserDO::getUserId, order.getUid()));

            if (ObjectUtil.isNotNull(couponUser)) {
                couponUser.setStatus(ShopCommonEnum.IS_STATUS_0.getValue());
                appCouponUserService.updateById(couponUser);
            }
        }
    }

    /**
     * 退回库存
     *
     * @param order 订单
     */
    private void regressionStock(AppStoreOrderQueryVo order) {
        if (OrderInfoEnum.PAY_STATUS_1.getValue().equals(order.getPaid())
                || OrderStatusEnum.STATUS_MINUS_2.getValue().equals(order.getStatus())) {
            return;
        }

        LambdaQueryWrapper<StoreOrderCartInfoDO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StoreOrderCartInfoDO::getOid, order.getId());

        List<StoreOrderCartInfoDO> cartInfoList = storeOrderCartInfoService.list(wrapper);
        for (StoreOrderCartInfoDO cartInfo : cartInfoList) {
            String newSku = StrUtil.replace(cartInfo.getSpec(),"|",",");
            appStoreProductService.incProductStock(cartInfo.getNumber(), cartInfo.getProductId()
                    ,newSku, 0L, null);
        }
    }
    

    /**
     * 奖励积分
     *
     * @param order 订单
     */
    private void gainUserIntegral(StoreOrderDO order) {
        if (order.getGainIntegral() != null && order.getGainIntegral().compareTo(BigDecimal.ZERO) > 0) {
            // 只更新积分列，避免用旧数据覆盖用户余额
            userService.incScore(order.getUid(), order.getGainIntegral());
            MemberUserDO user = userService.getUser(order.getUid());
            BigDecimal newIntegral = user.getIntegral();

            //增加流水
            billService.income(user.getId(), "Điểm thưởng mua hàng", BillDetailEnum.CATEGORY_2.getValue(),
                    BillDetailEnum.TYPE_9.getValue(),
                    order.getGainIntegral().doubleValue(),
                    newIntegral.doubleValue(),
                    "Tặng " + order.getGainIntegral().stripTrailingZeros().toPlainString() + " điểm khi mua hàng", order.getId().toString());
        }
    }



    /**
     * 计算奖励的积分
     *
     * @param productIds
     * @return double
     */
    private BigDecimal getGainIntegral(List<String> productIds) {
        BigDecimal gainIntegral = BigDecimal.ZERO;
        for (int i = 0;i < productIds.size();i++){
            StoreProductDO storeProductDO = appStoreProductService.getById(productIds.get(i));
            if(storeProductDO.getGiveIntegral() == null || storeProductDO.getGiveIntegral().intValue() == 0){
                continue;
            }
            gainIntegral = NumberUtil.add(gainIntegral, storeProductDO.getGiveIntegral());
        }
        return gainIntegral;
    }













}
