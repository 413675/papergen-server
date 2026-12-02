package com.papergen.generate.domain.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.Date;

/**
 * 收藏题目：在完整题目信息上补充收藏记录字段
 */
@Schema(description = "收藏题目")
@Data
@EqualsAndHashCode(callSuper = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class FavoriteQuestionVO extends QuestionVO {

    @Schema(description = "收藏记录ID")
    private Long favoriteQuestionId;

    @Schema(description = "收藏夹ID，为空表示默认收藏夹")
    private Long favoriteFolderId;

    @Schema(description = "收藏夹名称")
    private String folderName;

    @Schema(description = "来源试卷ID")
    private Long paperId;

    @Schema(description = "来源试卷名称")
    private String paperTitle;

    @Schema(description = "收藏笔记")
    private String note;

    @Schema(description = "收藏时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private Date favoriteTime;
}
