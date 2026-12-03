package co.yixiang.yshop.module.store.dal.mysql.storetable;

import co.yixiang.yshop.framework.mybatis.core.mapper.BaseMapperX;
import co.yixiang.yshop.module.store.dal.dataobject.storetable.StoreTableDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface StoreTableMapper extends BaseMapperX<StoreTableDO> {
    @Select("SELECT id, shop_id, label, enabled, token FROM yshop_store_table WHERE id = #{id} FOR UPDATE")
    StoreTableDO selectForUpdate(@Param("id") Long id);
}
