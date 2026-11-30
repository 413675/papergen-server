package com.papergen.generate.domain.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 试卷精简选项，用于下拉选择
 */
@Schema(description = "试卷精简选项")
@Data
public class PaperOptionVO {

    @Schema(description = "试卷ID")
    private Long paperId;

    @Schema(description = "试卷标题")
    private String title;

    @Schema(description = "学科")
    private String subject;
}
