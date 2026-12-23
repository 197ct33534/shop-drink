package co.yixiang.yshop.module.shop.enums;

import co.yixiang.yshop.framework.common.exception.ErrorCode;

/**
 * Product 错误码枚举类
 *
 * product 系统，使用 1-008-000-000 段
 */
public interface ErrorCodeConstants {

    // ========== 素材相关 1009001000 ============
    ErrorCode MATERIAL_NOT_EXISTS = new ErrorCode(1009001000, "Không tìm thấy thư viện tư liệu");
    ErrorCode MATERIAL_GROUP_NOT_EXISTS = new ErrorCode(1009001001, "Không tìm thấy nhóm tư liệu");
    ErrorCode ADS_NOT_EXISTS = new ErrorCode(1008017000, "Không tìm thấy ảnh quảng cáo");
    ErrorCode SERVICE_NOT_EXISTS = new ErrorCode(1008017001, "Không tìm thấy dịch vụ của bạn");
    ErrorCode RECHARGE_NOT_EXISTS = new ErrorCode(1008017002, "Không tìm thấy mệnh giá nạp");

    // ========== 商品规则值(规格)  ==========


}
