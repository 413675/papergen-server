package com.papergen.generate.domain.vo;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 收藏夹及其收藏数量
 */
@Schema(description = "收藏夹")
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
public class FavoriteFolderVO {

    @Schema(description = "收藏夹ID")
    private Long favoriteFolderId;

    @Schema(description = "收藏夹名称")
    private String name;

    @Schema(description = "收藏夹说明")
    private String description;

    @Schema(description = "排序号")
    private Integer sortOrder;

    @Schema(description = "收藏题目数量")
    private Long questionCount;

    @Schema(description = "是否默认收藏夹")
    private Boolean defaultFolder;
}
