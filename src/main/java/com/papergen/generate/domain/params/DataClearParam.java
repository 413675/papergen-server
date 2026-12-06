package com.papergen.generate.domain.params;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 数据整合：按科目清理入参
 */
@Schema(description = "按科目清理数据入参")
@Data
public class DataClearParam {

    @Schema(description = "要清理的科目")
    @NotBlank(message = "请选择要清理的科目")
    @Size(max = 64, message = "科目名称过长")
    private String subject;
}
