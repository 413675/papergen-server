package com.papergen.generate.domain.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 数据整合：按科目清理的预览与结果统计
 */
@Schema(description = "数据清理统计")
@Data
public class DataClearSummaryVO {

    @Schema(description = "科目")
    private String subject;

    @Schema(description = "试卷数量")
    private long paperCount;

    @Schema(description = "题目数量")
    private long questionCount;

    @Schema(description = "答题记录数量")
    private long examRecordCount;

    @Schema(description = "错题数量")
    private long wrongQuestionCount;

    @Schema(description = "收藏题目数量")
    private long favoriteQuestionCount;

    @Schema(description = "AI 对话消息数量")
    private long chatMessageCount;

    @Schema(description = "生成任务数量")
    private long taskCount;
}
