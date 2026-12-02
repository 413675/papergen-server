package com.papergen.generate.domain.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 题目收藏状态
 */
@Schema(description = "题目收藏状态")
@Data
public class FavoriteStatusVO {

    @Schema(description = "题目ID")
    private Long questionId;

    @Schema(description = "收藏记录ID")
    private Long favoriteQuestionId;
}
