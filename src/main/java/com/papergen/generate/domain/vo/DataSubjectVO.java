package com.papergen.generate.domain.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 数据整合：当前用户有数据的科目概览
 */
@Schema(description = "数据整合科目概览")
@Data
public class DataSubjectVO {

    @Schema(description = "科目")
    private String subject;

    @Schema(description = "试卷数量")
    private long paperCount;

    @Schema(description = "题目数量")
    private long questionCount;
}
