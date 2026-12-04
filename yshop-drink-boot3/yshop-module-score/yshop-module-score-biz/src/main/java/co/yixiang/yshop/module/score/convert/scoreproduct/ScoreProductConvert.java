package co.yixiang.yshop.module.score.convert.scoreproduct;

import java.util.*;

import co.yixiang.yshop.framework.common.pojo.PageResult;
import co.yixiang.yshop.framework.common.util.json.JsonUtils;

import co.yixiang.yshop.module.score.controller.app.product.vo.AppScoreProductVO;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.factory.Mappers;
import co.yixiang.yshop.module.score.controller.admin.scoreproduct.vo.*;
import co.yixiang.yshop.module.score.dal.dataobject.scoreproduct.ScoreProductDO;

/**
 * 积分产品 Convert
 *
 * @author yshop
 */
@Mapper(imports = JsonUtils.class)
public interface ScoreProductConvert {

    ScoreProductConvert INSTANCE = Mappers.getMapper(ScoreProductConvert.class);

    ScoreProductDO convert(ScoreProductCreateReqVO bean);

    ScoreProductDO convert(ScoreProductUpdateReqVO bean);

    ScoreProductRespVO convert(ScoreProductDO bean);

    AppScoreProductVO convert01(ScoreProductDO bean);

    List<ScoreProductRespVO> convertList(List<ScoreProductDO> list);

    List<AppScoreProductVO> convertList01(List<ScoreProductDO> list);

    PageResult<ScoreProductRespVO> convertPage(PageResult<ScoreProductDO> page);

    @Mapping(target = "images", expression = "java(bean.getImages() == null ? null : JsonUtils.toJsonString(bean.getImages()))")
    ScoreProductExcelVO convertExcel(ScoreProductDO bean);


    List<ScoreProductExcelVO> convertList02(List<ScoreProductDO> list);

}
