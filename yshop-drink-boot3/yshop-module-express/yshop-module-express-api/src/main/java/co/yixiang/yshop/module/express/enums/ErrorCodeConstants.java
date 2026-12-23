package co.yixiang.yshop.module.express.enums;

import co.yixiang.yshop.framework.common.exception.ErrorCode;

public interface ErrorCodeConstants {
    // ========== 快递公司 1008008000 ==========
    ErrorCode EXPRESS_NOT_EXISTS = new ErrorCode(1008008000, "Không tìm thấy đơn vị vận chuyển");
    // ========== 电子面单  ==========
    ErrorCode ELECTRONICS_ORDER_NOT_EXISTS = new ErrorCode(1008009000, "Không tìm thấy vận đơn điện tử");
}

