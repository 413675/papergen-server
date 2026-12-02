package com.papergen.generate.controller;

import com.papergen.generate.domain.entity.Paper;
import com.papergen.generate.domain.model.PageResult;
import com.papergen.generate.domain.model.R;
import com.papergen.generate.domain.params.BatchDeleteParam;
import com.papergen.generate.domain.params.PaperQueryParam;
import com.papergen.generate.domain.params.PaperReassembleParam;
import com.papergen.generate.domain.vo.ExamDetailVO;
import com.papergen.generate.domain.vo.PaperListItemVO;
import com.papergen.generate.domain.vo.PaperOptionVO;
import com.papergen.generate.domain.vo.PaperReassembleVO;
import com.papergen.generate.service.PaperExamService;
import com.papergen.generate.service.PaperExportService;
import com.papergen.generate.service.PaperService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * 试卷管理：列表、进行中答题详情、已完成解析详情
 */
@Tag(name = "试卷管理", description = "试卷列表与答题/解析详情")
@RestController
@RequestMapping("/v1/papers")
public class PaperController {

    @Autowired
    private PaperExamService paperExamService;

    @Autowired
    private PaperExportService paperExportService;

    @Autowired
    private PaperService paperService;

    @Operation(summary = "我的试卷列表", description = "分页返回当前用户的试卷，可按科目精确、标题模糊筛选，status 为 not_started / doing / submitted")
    @GetMapping
    public R<PageResult<PaperListItemVO>> list(@ParameterObject @ModelAttribute PaperQueryParam param) {
        return R.ok(paperExamService.listMyPapers(param));
    }

    @Operation(summary = "试卷科目列表", description = "返回当前用户试卷中去重后的科目，空科目忽略")
    @GetMapping("/subjects")
    public R<List<String>> subjects() {
        return R.ok(paperExamService.listPaperSubjects());
    }

    @Operation(summary = "试卷精简选项", description = "返回当前用户试卷的 paperId/title/subject，按更新时间倒序")
    @GetMapping("/options")
    public R<List<PaperOptionVO>> options() {
        return R.ok(paperExamService.listPaperOptions());
    }

    @Operation(summary = "进行中答题详情", description = "只返回题干与用户已保存的作答，不含答案与解析")
    @GetMapping("/{paperId}/practice")
    public R<ExamDetailVO> practice(@PathVariable("paperId") Long paperId) {
        return R.ok(paperExamService.getPracticeDetail(paperId));
    }

    @Operation(summary = "已完成解析详情", description = "返回答案、解析、用户作答与判分结果")
    @GetMapping("/{paperId}/result")
    public R<ExamDetailVO> result(@PathVariable("paperId") Long paperId) {
        return R.ok(paperExamService.getResultDetail(paperId));
    }

    @Operation(summary = "练习模式试卷内容", description = "只读返回题目、答案与解析，不创建答卷、不写入任何数据")
    @GetMapping("/{paperId}/preview")
    public R<ExamDetailVO> preview(@PathVariable("paperId") Long paperId) {
        return R.ok(paperExamService.getPreviewDetail(paperId));
    }

    @Operation(summary = "删除试卷", description = "同时删除答题记录、错题记录与导入的题目")
    @DeleteMapping("/{paperId}")
    public R<Void> delete(@PathVariable("paperId") Long paperId) {
        paperExamService.deletePaper(paperId);
        return R.ok();
    }

    @Operation(summary = "导出试卷 Word", description = "answer=false 导出试卷，answer=true 导出答案与评分标准")
    @GetMapping("/{paperId}/export")
    public void export(@PathVariable("paperId") Long paperId,
                       @RequestParam(value = "answer", required = false, defaultValue = "false") boolean answer,
                       HttpServletResponse response) throws IOException {
        byte[] content = paperExportService.exportDocx(paperId, answer);
        Paper paper = paperService.getById(paperId);
        String title = paper != null && StringUtils.hasText(paper.getTitle()) ? paper.getTitle().trim() : "试卷";
        String fileName = title + (answer ? "-答案与评分.docx" : "-试卷.docx");
        String encoded = URLEncoder.encode(fileName, StandardCharsets.UTF_8).replace("+", "%20");

        response.setContentType("application/vnd.openxmlformats-officedocument.wordprocessingml.document");
        response.setCharacterEncoding("UTF-8");
        response.setHeader("Content-Disposition",
                "attachment; filename=\"" + encoded + "\"; filename*=UTF-8''" + encoded);
        response.setContentLength(content.length);
        response.getOutputStream().write(content);
        response.flushBuffer();
    }

    @Operation(summary = "批量删除试卷", description = "按 ID 列表批量删除，任一份不存在或无权限时整体回滚")
    @DeleteMapping("/batch")
    public R<Void> batchDelete(@RequestBody BatchDeleteParam param) {
        paperExamService.deletePapers(param.getIds());
        return R.ok();
    }

    @Operation(summary = "错题重组试卷", description = "按科目挑选错题生成一份新试卷，只使用同一科目的题目")
    @PostMapping("/reassemble")
    public R<PaperReassembleVO> reassemble(@RequestBody PaperReassembleParam param) {
        return R.ok(paperExamService.reassembleFromWrongQuestions(param));
    }
}
