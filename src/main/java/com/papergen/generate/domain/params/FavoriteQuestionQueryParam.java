package com.papergen.generate.domain.params;

import com.papergen.generate.domain.model.PageQuery;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 收藏题目列表查询参数
 */
@Schema(description = "收藏题目列表查询参数")
@Data
@EqualsAndHashCode(callSuper = true)
public class FavoriteQuestionQueryParam extends PageQuery {

    @Schema(description = "收藏夹ID，为空表示全部收藏")
    private Long favoriteFolderId;

    @Schema(description = "题干关键字，模糊匹配")
    private String keyword;
}
