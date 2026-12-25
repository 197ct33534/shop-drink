package co.yixiang.yshop.module.product.dal.mysql.storeproductattrvalue;

import co.yixiang.yshop.framework.mybatis.core.mapper.BaseMapperX;
import co.yixiang.yshop.module.product.dal.dataobject.storeproductattrvalue.StoreProductAttrValueDO;
import co.yixiang.yshop.module.product.enums.product.DefaultOption;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/**
 * 商品属性值 Mapper
 *
 * @author yshop
 */
@Mapper
public interface StoreProductAttrValueMapper extends BaseMapperX<StoreProductAttrValueDO> {

    /**
     * 普通商品 减库存 加销量
     * @param num
     * @param productId
     * @param unique
     * @return
     */
    @Update("update yshop_store_product_attr_value set stock=stock-#{num}, sales=sales+#{num}" +
            " where product_id=#{productId} and `sku`=#{unique} and stock >= #{num}")
    int decStockIncSales(@Param("num") Integer num, @Param("productId") Long productId,
                         @Param("unique")  String unique);

    /**
     * 正常商品 加库存 减销量
     * @param num
     * @param productId
     * @param unique
     * @return
     */
    @Update("update yshop_store_product_attr_value set stock=stock+#{num}, sales=sales-#{num}" +
            " where product_id=#{productId} and `sku`=#{unique}")
    int incStockDecSales(@Param("num") Integer num,@Param("productId") Long productId,
                         @Param("unique")  String unique);

    /**
     * Dòng giá theo SKU khách gửi. SKU trống hoặc giá trị giữ chỗ là món không có tùy chọn:
     * lấy dòng giá duy nhất của món, dù nó đang lưu tên cũ hay tên mới.
     */
    default StoreProductAttrValueDO selectBySku(Long productId, String sku) {
        boolean plain = DefaultOption.matches(sku);
        List<StoreProductAttrValueDO> values = selectList(Wrappers.<StoreProductAttrValueDO>lambdaQuery()
                .eq(StoreProductAttrValueDO::getProductId, productId)
                .eq(!plain, StoreProductAttrValueDO::getSku, sku));
        if (!plain) {
            return values.isEmpty() ? null : values.get(0);
        }
        if (values.size() == 1 && DefaultOption.matches(values.get(0).getSku())) {
            return values.get(0);
        }
        // Món có nhiều lựa chọn mà một lựa chọn trùng tên giá trị giữ chỗ: chỉ nhận khi khách gửi đúng tên đó
        return values.stream().filter(value -> sku != null && sku.equals(value.getSku())).findFirst().orElse(null);
    }

}
