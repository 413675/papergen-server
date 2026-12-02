package com.papergen.generate.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.papergen.generate.domain.model.BaseModel;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 收藏夹表
 * @TableName favorite_folder
 */
@Schema(description = "收藏夹表")
@TableName(value = "favorite_folder")
@Data
public class FavoriteFolder extends BaseModel {

    /**
     * 主键
     */
    @Schema(description = "主键")
    @TableId(type = IdType.AUTO)
    private Long favoriteFolderId;

    /**
     * 所属用户ID
     */
    @Schema(description = "所属用户ID")
    private Long ownerId;

    /**
     * 收藏夹名称
     */
    @Schema(description = "收藏夹名称")
    private String name;

    /**
     * 收藏夹说明
     */
    @Schema(description = "收藏夹说明")
    private String description;

    /**
     * 排序号
     */
    @Schema(description = "排序号")
    private Integer sortOrder;
}
