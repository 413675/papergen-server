package com.papergen.generate.domain.params;

import com.papergen.generate.domain.model.PageQuery;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 试卷列表查询参数
 */
@Schema(description = "试卷列表查询参数")
@Data
@EqualsAndHashCode(callSuper = true)
public class PaperQueryParam extends PageQuery {

    @Schema(description = "科目，精确匹配")
    private String subject;

    @Schema(description = "试卷标题，模糊匹配")
    private String title;
}
