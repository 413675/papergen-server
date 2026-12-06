package com.papergen.generate.controller;

import com.papergen.generate.domain.model.R;
import com.papergen.generate.domain.params.DataClearParam;
import com.papergen.generate.domain.vo.DataClearSummaryVO;
import com.papergen.generate.domain.vo.DataSubjectVO;
import com.papergen.generate.service.DataManageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 数据整合：查看当前用户各科目数据量，并按科目一键清理自己的数据
 */
@Tag(name = "数据整合", description = "按科目查看并清理当前用户自己的数据")
@RestController
@RequestMapping("/v1/data")
public class DataManageController {

    @Autowired
    private DataManageService dataManageService;

    @Operation(summary = "科目概览", description = "返回当前用户有数据的科目及其试卷、题目数量")
    @GetMapping("/subjects")
    public R<List<DataSubjectVO>> listSubjects() {
        return R.ok(dataManageService.listSubjects());
    }

    @Operation(summary = "清理预览", description = "预览清理指定科目会删除的数据量，不执行删除")
    @GetMapping("/clear/preview")
    public R<DataClearSummaryVO> preview(@RequestParam("subject") String subject) {
        return R.ok(dataManageService.preview(subject));
    }

    @Operation(summary = "按科目清理", description = "删除当前用户在指定科目下的试卷、题目、答题记录、错题、收藏及相关数据")
    @PostMapping("/clear")
    public R<DataClearSummaryVO> clear(@Valid @RequestBody DataClearParam param) {
        return R.ok(dataManageService.clear(param.getSubject()));
    }
}
