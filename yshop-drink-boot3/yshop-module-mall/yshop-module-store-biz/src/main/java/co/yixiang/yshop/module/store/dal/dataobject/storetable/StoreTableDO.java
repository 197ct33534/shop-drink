package co.yixiang.yshop.module.store.dal.dataobject.storetable;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

@Data
@TableName("yshop_store_table")
public class StoreTableDO {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long shopId;
    private String label;
    private Boolean enabled;
    private String token;
}
