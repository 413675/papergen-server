package com.papergen.generate.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.papergen.generate.domain.model.BaseModel;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 收藏题目表
 * @TableName favorite_question
 */
@Schema(description = "收藏题目表")
@TableName(value = "favorite_question")
@Data
public class FavoriteQuestion extends BaseModel {

    /**
     * 主键
     */
    @Schema(description = "主键")
    @TableId(type = IdType.AUTO)
    private Long favoriteQuestionId;

    /**
     * 所属用户ID
     */
    @Schema(description = "所属用户ID")
    private Long ownerId;

    /**
     * 收藏夹ID，为空表示默认收藏夹
     */
    @Schema(description = "收藏夹ID，为空表示默认收藏夹")
    private Long favoriteFolderId;

    /**
     * 题目ID
     */
    @Schema(description = "题目ID")
    private Long questionId;

    /**
     * 来源试卷ID
     */
    @Schema(description = "来源试卷ID")
    private Long paperId;

    /**
     * 收藏笔记
     */
    @Schema(description = "收藏笔记")
    private String note;
}
