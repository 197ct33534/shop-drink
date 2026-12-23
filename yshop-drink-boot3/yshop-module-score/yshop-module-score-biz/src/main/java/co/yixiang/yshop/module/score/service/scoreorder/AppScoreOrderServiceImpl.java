package co.yixiang.yshop.module.score.service.scoreorder;

import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.NumberUtil;
import cn.hutool.core.util.StrUtil;
import co.yixiang.yshop.framework.common.constant.ShopConstants;
import co.yixiang.yshop.framework.common.enums.OrderInfoEnum;
import co.yixiang.yshop.framework.common.enums.ShopCommonEnum;
import co.yixiang.yshop.framework.common.util.servlet.ServletUtils;
import co.yixiang.yshop.framework.ip.core.utils.IPUtils;
import co.yixiang.yshop.module.member.dal.dataobject.useraddress.UserAddressDO;
import co.yixiang.yshop.module.member.enums.BillDetailEnum;
import co.yixiang.yshop.module.member.service.user.MemberUserService;
import co.yixiang.yshop.module.member.service.useraddress.AppUserAddressService;
import co.yixiang.yshop.module.member.service.userbill.UserBillService;
import co.yixiang.yshop.module.score.controller.app.order.param.AppScoreOrderParam;
import co.yixiang.yshop.module.score.controller.app.order.vo.AppScoreOrderVO;
import co.yixiang.yshop.module.score.convert.scoreorder.ScoreOrderConvert;
import co.yixiang.yshop.module.score.dal.dataobject.scoreorder.ScoreOrderDO;
import co.yixiang.yshop.module.score.dal.dataobject.scoreproduct.ScoreProductDO;
import co.yixiang.yshop.module.score.dal.mysql.scoreorder.ScoreOrderMapper;
import co.yixiang.yshop.module.score.dal.mysql.scoreproduct.ScoreProductMapper;
import co.yixiang.yshop.module.score.enums.OrderStatusEnum;
import co.yixiang.yshop.module.score.service.scoreproduct.AppScoreProductService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import jakarta.annotation.Resource;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import static co.yixiang.yshop.framework.common.exception.util.ServiceExceptionUtil.exception;
import static co.yixiang.yshop.module.score.enums.ErrorCodeConstants.*;

/**
 * 积分商城订单 Service 实现类
 *
 * @author yshop
 */
@Service
@Validated
public class AppScoreOrderServiceImpl extends ServiceImpl<ScoreOrderMapper, ScoreOrderDO> implements AppScoreOrderService {

    @Resource
    private ScoreOrderMapper orderMapper;
    @Resource
    private ScoreProductMapper scoreProductMapper;
    @Resource
    private AppScoreProductService appScoreProductService;
    @Resource
    private MemberUserService userService;
    @Resource
    private UserBillService billService;
    @Resource
    private  AppUserAddressService appUserAddressService;


    /**
     * 提交
     * @param uid
     * @param appScoreOrderParam
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, rollbackFor = Exception.class)
    public void submit(Long uid,AppScoreOrderParam appScoreOrderParam) {
        String num = appScoreOrderParam.getNum();
        if (num == null || !num.matches("[1-9]\\d{0,2}") || !NumberUtil.isLong(appScoreOrderParam.getProductId())) {
            throw exception(ORDER_PARAM_ERROR);
        }
        int quantity = Integer.parseInt(num);
        ScoreProductDO scoreProductDO = appScoreProductService.getById(appScoreOrderParam.getProductId());
        if(scoreProductDO == null || !ShopCommonEnum.IS_STATUS_1.getValue().equals(scoreProductDO.getIsSwitch())){
            throw exception(PRODUCT_NOT_EXISTS);
        }
        UserAddressDO userAddressDO = appUserAddressService.requireOwned(uid, appScoreOrderParam.getAddressId());
        int totalScore = Math.multiplyExact(scoreProductDO.getScore(), quantity);
        // 条件更新保证并发兑换时库存和积分都不会变成负数
        if (scoreProductMapper.decStockIncSales(quantity, scoreProductDO.getId()) == 0) {
            throw exception(PRODUCT_NOT_STOCK);
        }
        if (!userService.decScore(uid, totalScore)) {
            throw exception(SCORE_NOT);
        }

        //生成分布式唯一值
        String orderSn = IdUtil.getSnowflake(0, 0).nextIdStr();
        ScoreOrderDO scoreOrderDO = ScoreOrderDO.builder()
                .havePaid(ShopCommonEnum.IS_STATUS_1.getValue())
                .customerAddress(userAddressDO.getAddress() + userAddressDO.getDetail())
                .customerName(userAddressDO.getRealName())
                .customerPhone(userAddressDO.getPhone())
                .ip(ServletUtils.getClientIP())
                .orderId(orderSn)
                .productId(scoreProductDO.getId())
                .number(quantity)
                .score(scoreProductDO.getScore())
                .totalScore(totalScore)
                .uid(uid)
                .build();
        //保存
        this.save(scoreOrderDO);

        //增加流水
        billService.expend(uid, "Đổi điểm",
                BillDetailEnum.CATEGORY_2.getValue(),
                BillDetailEnum.TYPE_3.getValue(),
                totalScore, userService.getById(uid).getIntegral().doubleValue(),
                "Dùng " + totalScore + " điểm đổi " + scoreProductDO.getTitle());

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
    public List<AppScoreOrderVO> orderList(Long uid, int type, int page, int limit) {
        LambdaQueryWrapper<ScoreOrderDO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ScoreOrderDO::getUid, uid);
        wrapper.orderByDesc(ScoreOrderDO::getId);
        switch (OrderStatusEnum.toType(type)) {
            case STATUS__1:
                break;
            //待发货
            case STATUS_0:
                wrapper.eq(ScoreOrderDO::getHavePaid, OrderInfoEnum.PAY_STATUS_1.getValue())
                        .eq(ScoreOrderDO::getHaveDelivered, OrderInfoEnum.STATUS_0.getValue())
                        .eq(ScoreOrderDO::getHaveReceived, OrderInfoEnum.STATUS_0.getValue());
                break;
            //待收货
            case STATUS_1:
                wrapper.eq(ScoreOrderDO::getHavePaid, OrderInfoEnum.PAY_STATUS_1.getValue())
                        .eq(ScoreOrderDO::getHaveDelivered, OrderInfoEnum.STATUS_1.getValue())
                        .eq(ScoreOrderDO::getHaveReceived, OrderInfoEnum.STATUS_0.getValue());
                break;
            //已完成
            case STATUS_2:
                wrapper.eq(ScoreOrderDO::getHavePaid, OrderInfoEnum.PAY_STATUS_1.getValue())
                        //.eq(ScoreOrderDO::getHaveDelivered, OrderInfoEnum.STATUS_1.getValue())
                        .eq(ScoreOrderDO::getHaveReceived, OrderInfoEnum.STATUS_1.getValue());
                break;
            default:
        }

        Page<ScoreOrderDO> pageModel = new Page<>(page, limit);
        IPage<ScoreOrderDO> pageList = orderMapper.selectPage(pageModel, wrapper);
        List<AppScoreOrderVO> list = ScoreOrderConvert.INSTANCE.convertList01(pageList.getRecords());

        return list.stream().map(this::handleOrder).collect(Collectors.toList());
    }

    /**
     * 订单详情
     * @param uid 用户id
     * @param id
     */
    @Override
    public AppScoreOrderVO orderDetail(Long uid, Long id) {
        LambdaQueryWrapper<ScoreOrderDO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ScoreOrderDO::getUid, uid).eq(ScoreOrderDO::getId,id);
        ScoreOrderDO scoreOrderDO = this.getOne(wrapper);

        if(scoreOrderDO == null){
            throw exception(ORDER_NOT_EXISTS);
        }
        AppScoreOrderVO appScoreOrderVO = ScoreOrderConvert.INSTANCE.convert01(scoreOrderDO);
        return this.handleOrder(appScoreOrderVO);
    }

    /**
     * 收货
     * @param uid
     * @param id
     */
    @Override
    public void take(Long uid, Long id) {
        LambdaQueryWrapper<ScoreOrderDO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ScoreOrderDO::getUid, uid).eq(ScoreOrderDO::getId,id);
        ScoreOrderDO scoreOrderDO = this.getOne(wrapper);
        if(scoreOrderDO == null){
            throw exception(ORDER_NOT_EXISTS);
        }
        if(!OrderInfoEnum.STATUS_1.getValue().equals(scoreOrderDO.getHaveDelivered())){
            throw exception(ORDER_NOT_DELIVERED);
        }
        scoreOrderDO.setHaveReceived(ShopCommonEnum.DEFAULT_1.getValue());
        this.updateById(scoreOrderDO);
    }

    /**
     * 处理订单
     * @param order
     * @return
     */
    private AppScoreOrderVO handleOrder(AppScoreOrderVO order) {
        order.setProduct(appScoreProductService.getDetail(order.getProductId()));
        if (OrderInfoEnum.PAY_STATUS_1.getValue().equals(order.getHavePaid())
                && OrderInfoEnum.STATUS_0.getValue().equals(order.getHaveDelivered())
                && OrderInfoEnum.STATUS_0.getValue().equals(order.getHaveReceived())) {
            order.setStatusText("Chờ gửi quà");
        } else if (OrderInfoEnum.PAY_STATUS_1.getValue().equals(order.getHavePaid())
                && OrderInfoEnum.STATUS_1.getValue().equals(order.getHaveDelivered())
                && OrderInfoEnum.STATUS_0.getValue().equals(order.getHaveReceived())) {
            order.setStatusText("Đang giao quà");
        } else if (OrderInfoEnum.PAY_STATUS_1.getValue().equals(order.getHavePaid())
                && OrderInfoEnum.STATUS_1.getValue().equals(order.getHaveReceived())) {
            order.setStatusText("Đã nhận quà");
        }
        return order;
    }

}
