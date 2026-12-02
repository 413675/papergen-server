package com.papergen.generate.domain.params;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 收藏题目参数
 */
@Schema(description = "收藏题目参数")
@Data
public class FavoriteQuestionAddParam {

    @Schema(description = "题目ID", required = true)
    @NotNull(message = "题目ID不能为空")
    private Long questionId;

    @Schema(description = "收藏夹ID，为空表示默认收藏夹")
    private Long favoriteFolderId;

    @Schema(description = "来源试卷ID")
    private Long paperId;

    @Schema(description = "收藏笔记")
    private String note;
}
