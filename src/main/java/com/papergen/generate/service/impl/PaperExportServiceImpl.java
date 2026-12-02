package com.papergen.generate.service.impl;

import com.papergen.generate.constant.HttpStatus;
import com.papergen.generate.constant.QuestionConstant;
import com.papergen.generate.context.PapergenContext;
import com.papergen.generate.domain.entity.Paper;
import com.papergen.generate.domain.entity.PaperPart;
import com.papergen.generate.domain.entity.PaperQuestion;
import com.papergen.generate.domain.entity.Question;
import com.papergen.generate.domain.entity.QuestionBlank;
import com.papergen.generate.domain.entity.QuestionChoice;
import com.papergen.generate.domain.entity.QuestionComprehensive;
import com.papergen.generate.domain.entity.QuestionJudge;
import com.papergen.generate.domain.entity.QuestionShortAnswer;
import com.papergen.generate.exception.BusinessException;
import com.papergen.generate.service.PaperExportService;
import com.papergen.generate.service.PaperPartService;
import com.papergen.generate.service.PaperQuestionService;
import com.papergen.generate.service.PaperService;
import com.papergen.generate.service.QuestionBlankService;
import com.papergen.generate.service.QuestionChoiceService;
import com.papergen.generate.service.QuestionComprehensiveService;
import com.papergen.generate.service.QuestionJudgeService;
import com.papergen.generate.service.QuestionService;
import com.papergen.generate.service.QuestionShortAnswerService;
import org.apache.poi.xwpf.usermodel.ParagraphAlignment;
import org.apache.poi.xwpf.usermodel.TableRowAlign;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.apache.poi.xwpf.usermodel.XWPFTableCell;
import org.apache.poi.xwpf.usermodel.XWPFTableRow;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTPageMar;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTPageSz;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTSectPr;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 试卷导出 Word：试卷模式只输出题干与留白，答案模式输出答案、解析与评分标准。
 */
@Service
public class PaperExportServiceImpl implements PaperExportService {

    /** 黑体：标题 */
    private static final String FONT_HEI = "黑体";
    /** 宋体：中文正文 */
    private static final String FONT_SONG = "宋体";
    /** Times New Roman：西文与数字 */
    private static final String FONT_TIMES = "Times New Roman";

    /** A4 纸宽度（缇） */
    private static final int PAGE_WIDTH = 11906;
    /** A4 纸高度（缇） */
    private static final int PAGE_HEIGHT = 16838;
    /** 上下页边距 2.54cm（缇） */
    private static final int MARGIN_TB = 1440;
    /** 左右页边距 3.18cm（缇） */
    private static final int MARGIN_LR = 1803;
    /** 每题最多 10 个题号列 */
    private static final int ANSWER_TABLE_CHUNK = 10;

    @Autowired
    private PaperService paperService;

    @Autowired
    private PaperPartService paperPartService;

    @Autowired
    private PaperQuestionService paperQuestionService;

    @Autowired
    private QuestionService questionService;

    @Autowired
    private QuestionChoiceService questionChoiceService;

    @Autowired
    private QuestionBlankService questionBlankService;

    @Autowired
    private QuestionJudgeService questionJudgeService;

    @Autowired
    private QuestionShortAnswerService questionShortAnswerService;

    @Autowired
    private QuestionComprehensiveService questionComprehensiveService;

    @Override
    public byte[] exportDocx(Long paperId, boolean withAnswer) {
        Long userId = PapergenContext.getUserId();
        if (userId == null) {
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "请先登录");
        }
        Paper paper = paperService.getById(paperId);
        if (paper == null) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "试卷不存在");
        }
        if (!Objects.equals(paper.getCreateBy(), userId)) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "无权导出该试卷");
        }

        PaperData data = loadPaperData(paper);
        try (XWPFDocument document = new XWPFDocument();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            configurePage(document);
            if (withAnswer) {
                renderAnswerDocument(document, data);
            } else {
                renderPaperDocument(document, data);
            }
            document.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new BusinessException(HttpStatus.ERROR, "导出 Word 失败");
        }
    }

    // ------------------------------------------------------------------ 数据加载

    private PaperData loadPaperData(Paper paper) {
        Long paperId = paper.getPaperId();
        List<PaperPart> parts = paperPartService.lambdaQuery()
                .eq(PaperPart::getPaperId, paperId)
                .orderByAsc(PaperPart::getSortOrder)
                .list();
        List<PaperQuestion> paperQuestions = paperQuestionService.lambdaQuery()
                .eq(PaperQuestion::getPaperId, paperId)
                .orderByAsc(PaperQuestion::getSortOrder)
                .list();
        Map<Long, List<PaperQuestion>> questionsByPart = paperQuestions.stream()
                .filter(item -> item.getPaperPartId() != null)
                .collect(Collectors.groupingBy(PaperQuestion::getPaperPartId,
                        LinkedHashMap::new, Collectors.toList()));

        List<Long> questionIds = paperQuestions.stream()
                .map(PaperQuestion::getQuestionId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        Map<Long, Question> questions = questionIds.isEmpty()
                ? Map.of()
                : questionService.listByIds(questionIds).stream()
                        .collect(Collectors.toMap(Question::getQuestionId, Function.identity()));
        Map<Long, QuestionChoice> choices = questionIds.isEmpty()
                ? Map.of()
                : questionChoiceService.lambdaQuery()
                        .in(QuestionChoice::getQuestionId, questionIds)
                        .list()
                        .stream()
                        .collect(Collectors.toMap(QuestionChoice::getQuestionId, Function.identity()));
        Map<Long, QuestionBlank> blanks = questionIds.isEmpty()
                ? Map.of()
                : questionBlankService.lambdaQuery()
                        .in(QuestionBlank::getQuestionId, questionIds)
                        .list()
                        .stream()
                        .collect(Collectors.toMap(QuestionBlank::getQuestionId, Function.identity()));
        Map<Long, QuestionJudge> judges = questionIds.isEmpty()
                ? Map.of()
                : questionJudgeService.lambdaQuery()
                        .in(QuestionJudge::getQuestionId, questionIds)
                        .list()
                        .stream()
                        .collect(Collectors.toMap(QuestionJudge::getQuestionId, Function.identity()));
        Map<Long, QuestionShortAnswer> shortAnswers = questionIds.isEmpty()
                ? Map.of()
                : questionShortAnswerService.lambdaQuery()
                        .in(QuestionShortAnswer::getQuestionId, questionIds)
                        .list()
                        .stream()
                        .collect(Collectors.toMap(QuestionShortAnswer::getQuestionId, Function.identity()));
        Map<Long, QuestionComprehensive> comprehensives = questionIds.isEmpty()
                ? Map.of()
                : questionComprehensiveService.lambdaQuery()
                        .in(QuestionComprehensive::getQuestionId, questionIds)
                        .list()
                        .stream()
                        .collect(Collectors.toMap(QuestionComprehensive::getQuestionId, Function.identity()));
        return new PaperData(paper, parts, questionsByPart, questions,
                choices, blanks, judges, shortAnswers, comprehensives);
    }

    // ------------------------------------------------------------------ 页面与字体

    private void configurePage(XWPFDocument document) {
        CTSectPr sectPr = document.getDocument().getBody().isSetSectPr()
                ? document.getDocument().getBody().getSectPr()
                : document.getDocument().getBody().addNewSectPr();
        CTPageSz pageSize = sectPr.isSetPgSz() ? sectPr.getPgSz() : sectPr.addNewPgSz();
        pageSize.setW(BigInteger.valueOf(PAGE_WIDTH));
        pageSize.setH(BigInteger.valueOf(PAGE_HEIGHT));

        CTPageMar margin = sectPr.isSetPgMar() ? sectPr.getPgMar() : sectPr.addNewPgMar();
        margin.setTop(BigInteger.valueOf(MARGIN_TB));
        margin.setBottom(BigInteger.valueOf(MARGIN_TB));
        margin.setLeft(BigInteger.valueOf(MARGIN_LR));
        margin.setRight(BigInteger.valueOf(MARGIN_LR));
    }

    /** 同时设置西文/中文字体，避免中文回退成默认字体 */
    private void applyFont(XWPFRun run, String asciiFont, String eastAsiaFont, double sizePt, boolean bold) {
        run.setFontFamily(asciiFont, XWPFRun.FontCharRange.ascii);
        run.setFontFamily(asciiFont, XWPFRun.FontCharRange.hAnsi);
        run.setFontFamily(eastAsiaFont, XWPFRun.FontCharRange.eastAsia);
        // POI 的 setFontSize 入参是磅值，内部会换算成半磅，这里不要再乘 2
        run.setFontSize(sizePt);
        run.setBold(bold);
    }

    private XWPFRun addRun(XWPFParagraph paragraph, String text, String asciiFont,
                           String eastAsiaFont, double sizePt, boolean bold) {
        XWPFRun run = paragraph.createRun();
        applyFont(run, asciiFont, eastAsiaFont, sizePt, bold);
        run.setText(text == null ? "" : text);
        return run;
    }

    private XWPFRun addRun(XWPFParagraph paragraph, String text, String font, double sizePt, boolean bold) {
        return addRun(paragraph, text, font, font, sizePt, bold);
    }

    private void addCenteredTitle(XWPFDocument document, String text, double sizePt, int spacingAfter) {
        XWPFParagraph paragraph = document.createParagraph();
        paragraph.setAlignment(ParagraphAlignment.CENTER);
        paragraph.setSpacingBefore(0);
        paragraph.setSpacingAfter(spacingAfter);
        paragraph.setSpacingBetween(1.0);
        addRun(paragraph, text, FONT_HEI, sizePt, true);
    }

    private void addPartTitle(XWPFDocument document, String text) {
        XWPFParagraph paragraph = document.createParagraph();
        paragraph.setSpacingBefore(120);
        paragraph.setSpacingAfter(60);
        paragraph.setSpacingBetween(1.25);
        addRun(paragraph, text, FONT_HEI, 12, true);
    }

    /** 正文：宋体 10.5pt，行距 1.25 */
    private XWPFParagraph addBodyParagraph(XWPFDocument document, String text, double sizePt) {
        XWPFParagraph paragraph = document.createParagraph();
        paragraph.setSpacingBetween(1.25);
        addRun(paragraph, text, FONT_TIMES, FONT_SONG, sizePt, false);
        return paragraph;
    }

    private XWPFParagraph addBodyParagraph(XWPFDocument document, String text) {
        return addBodyParagraph(document, text, 10.5);
    }

    private void addBoldParagraph(XWPFDocument document, String text, double sizePt) {
        XWPFParagraph paragraph = document.createParagraph();
        paragraph.setSpacingBetween(1.25);
        addRun(paragraph, text, FONT_TIMES, FONT_SONG, sizePt, true);
    }

    private void addAnalysisParagraph(XWPFDocument document, String text) {
        XWPFParagraph paragraph = document.createParagraph();
        paragraph.setSpacingBetween(1.25);
        addRun(paragraph, text, FONT_TIMES, FONT_SONG, 9.5, false);
    }

    private void addSubjectiveHeading(XWPFDocument document, String text) {
        XWPFParagraph paragraph = document.createParagraph();
        paragraph.setSpacingBefore(60);
        paragraph.setSpacingAfter(30);
        paragraph.setSpacingBetween(1.25);
        addRun(paragraph, text, FONT_HEI, 10.5, true);
    }

    private void addSubQuestionHeading(XWPFDocument document, String text) {
        XWPFParagraph paragraph = document.createParagraph();
        paragraph.setSpacingBetween(1.25);
        addRun(paragraph, text, FONT_TIMES, FONT_SONG, 10.5, true);
    }

    // ------------------------------------------------------------------ 试卷模式

    private void renderPaperDocument(XWPFDocument document, PaperData data) {
        Paper paper = data.paper();
        addCenteredTitle(document, bookTitle(titleOf(paper)), 16, 120);

        XWPFParagraph subtitle = document.createParagraph();
        subtitle.setAlignment(ParagraphAlignment.CENTER);
        subtitle.setSpacingAfter(180);
        subtitle.setSpacingBetween(1.25);
        addRun(subtitle, "考试时间：120 分钟　　满分：" + formatScore(paper.getTotalScore()) + " 分",
                FONT_TIMES, FONT_SONG, 10.5, false);

        if (StringUtils.hasText(paper.getDescription())) {
            XWPFParagraph description = document.createParagraph();
            description.setSpacingBetween(1.25);
            addRun(description, "说明：", FONT_TIMES, FONT_SONG, 9, true);
            addRun(description, paper.getDescription().trim(), FONT_TIMES, FONT_SONG, 9, false);
        }

        for (PaperPart part : data.parts()) {
            List<PaperQuestion> partQuestions = data.questionsByPart().getOrDefault(part.getPaperPartId(), List.of());
            addPartTitle(document, part.getTitle());
            boolean judgeHintAdded = false;
            int number = 0;
            for (PaperQuestion paperQuestion : partQuestions) {
                Question question = data.questions().get(paperQuestion.getQuestionId());
                if (question == null) {
                    continue;
                }
                number++;
                String type = question.getType();
                switch (type == null ? "" : type) {
                    case QuestionConstant.TYPE_CHOICE ->
                            renderChoiceQuestion(document, number, question, data.choices().get(question.getQuestionId()));
                    case QuestionConstant.TYPE_BLANK -> addBodyParagraph(document, number + ". " + stemOf(question));
                    case QuestionConstant.TYPE_JUDGE -> {
                        if (!judgeHintAdded) {
                            if (part.getTitle() == null || !part.getTitle().contains("正确")) {
                                addBodyParagraph(document, "正确的写 √，错误的写 ×");
                            }
                            judgeHintAdded = true;
                        }
                        addBodyParagraph(document, number + ".（　　）" + stemOf(question));
                    }
                    case QuestionConstant.TYPE_SHORT_ANSWER -> {
                        addBodyParagraph(document, number + ". " + stemOf(question));
                        addAnswerLines(document);
                    }
                    case QuestionConstant.TYPE_COMPREHENSIVE ->
                            renderComprehensiveQuestion(document, question,
                                    data.comprehensives().get(question.getQuestionId()));
                    default -> addBodyParagraph(document, number + ". " + stemOf(question));
                }
            }
        }
    }

    private void renderChoiceQuestion(XWPFDocument document, int number, Question question, QuestionChoice choice) {
        String stem = stemOf(question);
        // 题干里已经带括号时不再重复追加
        boolean hasBracket = stem.contains("（　") || stem.contains("（）") || stem.contains("()");
        addBodyParagraph(document, number + ". " + stem + (hasBracket ? "" : "（　　）"));
        List<Map<String, Object>> options = choice == null ? List.of() : mapList(choice.getOptions());
        for (int i = 0; i < options.size(); i += 2) {
            StringBuilder line = new StringBuilder();
            line.append(optionText(options.get(i), i));
            if (i + 1 < options.size()) {
                line.append("　　　　").append(optionText(options.get(i + 1), i + 1));
            }
            addBodyParagraph(document, line.toString());
        }
    }

    private String optionText(Map<String, Object> option, int index) {
        String key = textOf(option.get("key"));
        if (!StringUtils.hasText(key)) {
            key = String.valueOf((char) ('A' + index));
        }
        return key.trim() + ". " + textOf(option.get("content"));
    }

    private void renderComprehensiveQuestion(XWPFDocument document, Question question, QuestionComprehensive comprehensive) {
        if (comprehensive == null) {
            addBodyParagraph(document, "　　" + stemOf(question));
            addAnswerLines(document);
            return;
        }
        String material = textOf(comprehensive.getMaterial());
        if (StringUtils.hasText(material)) {
            addBodyParagraph(document, material);
        }
        List<Map<String, Object>> subQuestions = mapList(comprehensive.getSubQuestions());
        for (int i = 0; i < subQuestions.size(); i++) {
            Map<String, Object> sub = subQuestions.get(i);
            StringBuilder line = new StringBuilder("（").append(i + 1).append("）")
                    .append(textOf(sub.get("stem")));
            Object score = sub.get("score");
            if (score != null) {
                line.append("  （").append(formatScore(score)).append(" 分）");
            }
            addBodyParagraph(document, line.toString());
        }
        addAnswerLines(document);
    }

    /** 主观题留白：答：+ 空行 */
    private void addAnswerLines(XWPFDocument document) {
        addBodyParagraph(document, "答：");
        XWPFParagraph blank = document.createParagraph();
        blank.setSpacingBetween(1.25);
    }

    // ------------------------------------------------------------------ 答案模式

    private void renderAnswerDocument(XWPFDocument document, PaperData data) {
        addCenteredTitle(document, bookTitle(titleOf(data.paper())), 15, 60);
        addCenteredTitle(document, "答 案 与 评 分 标 准", 15, 180);

        for (PaperPart part : data.parts()) {
            List<PaperQuestion> partQuestions = data.questionsByPart().getOrDefault(part.getPaperPartId(), List.of());
            if (partQuestions.isEmpty()) {
                continue;
            }
            addPartTitle(document, part.getTitle());
            String type = firstQuestionType(partQuestions, data.questions());
            switch (type) {
                case QuestionConstant.TYPE_CHOICE -> renderChoiceAnswers(document, partQuestions, data);
                case QuestionConstant.TYPE_JUDGE -> renderJudgeAnswers(document, partQuestions, data);
                case QuestionConstant.TYPE_BLANK -> renderBlankAnswers(document, partQuestions, data);
                default -> {
                    int number = 0;
                    for (PaperQuestion paperQuestion : partQuestions) {
                        Question question = data.questions().get(paperQuestion.getQuestionId());
                        if (question == null) {
                            continue;
                        }
                        number++;
                        renderQuestionAnswer(document, number, paperQuestion, question, data);
                    }
                }
            }
        }
    }

    private String firstQuestionType(List<PaperQuestion> partQuestions, Map<Long, Question> questions) {
        for (PaperQuestion paperQuestion : partQuestions) {
            Question question = questions.get(paperQuestion.getQuestionId());
            if (question != null && StringUtils.hasText(question.getType())) {
                return question.getType();
            }
        }
        return "";
    }

    private void renderChoiceAnswers(XWPFDocument document, List<PaperQuestion> partQuestions, PaperData data) {
        int total = partQuestions.size();
        for (int start = 0; start < total; start += ANSWER_TABLE_CHUNK) {
            int count = Math.min(ANSWER_TABLE_CHUNK, total - start);
            XWPFTable table = createAnswerTable(document, count);
            XWPFTableRow header = table.getRow(0);
            XWPFTableRow answerRow = table.getRow(1);
            setCellText(header.getCell(0), "题号", true);
            setCellText(answerRow.getCell(0), "答案", true);
            for (int i = 0; i < count; i++) {
                PaperQuestion paperQuestion = partQuestions.get(start + i);
                Question question = data.questions().get(paperQuestion.getQuestionId());
                QuestionChoice choice = question == null ? null : data.choices().get(question.getQuestionId());
                setCellText(header.getCell(i + 1), String.valueOf(start + i + 1), true);
                setCellText(answerRow.getCell(i + 1), choiceAnswer(choice == null ? null : choice.getAnswer()), false);
            }
            addTableSpacer(document);
        }

        if (hasAnyAnalysis(partQuestions, data.questions())) {
            addBoldParagraph(document, "关键解析：", 10);
            for (int i = 0; i < total; i++) {
                Question question = data.questions().get(partQuestions.get(i).getQuestionId());
                if (question != null && StringUtils.hasText(question.getAnalysis())) {
                    addAnalysisParagraph(document, (i + 1) + ". " + question.getAnalysis().trim());
                }
            }
        }
    }

    private void renderJudgeAnswers(XWPFDocument document, List<PaperQuestion> partQuestions, PaperData data) {
        int total = partQuestions.size();
        for (int start = 0; start < total; start += ANSWER_TABLE_CHUNK) {
            int count = Math.min(ANSWER_TABLE_CHUNK, total - start);
            XWPFTable table = createAnswerTable(document, count);
            XWPFTableRow header = table.getRow(0);
            XWPFTableRow answerRow = table.getRow(1);
            setCellText(header.getCell(0), "题号", true);
            setCellText(answerRow.getCell(0), "答案", true);
            for (int i = 0; i < count; i++) {
                PaperQuestion paperQuestion = partQuestions.get(start + i);
                Question question = data.questions().get(paperQuestion.getQuestionId());
                QuestionJudge judge = question == null ? null : data.judges().get(question.getQuestionId());
                setCellText(header.getCell(i + 1), String.valueOf(start + i + 1), true);
                setCellText(answerRow.getCell(i + 1), judgeAnswer(judge == null ? null : judge.getAnswer()), false);
            }
            addTableSpacer(document);
        }

        if (hasAnyAnalysis(partQuestions, data.questions())) {
            addBoldParagraph(document, "解析：", 10);
            for (int i = 0; i < total; i++) {
                Question question = data.questions().get(partQuestions.get(i).getQuestionId());
                if (question != null && StringUtils.hasText(question.getAnalysis())) {
                    addAnalysisParagraph(document, (i + 1) + ". " + question.getAnalysis().trim());
                }
            }
        }
    }

    private void renderBlankAnswers(XWPFDocument document, List<PaperQuestion> partQuestions, PaperData data) {
        for (int i = 0; i < partQuestions.size(); i++) {
            PaperQuestion paperQuestion = partQuestions.get(i);
            Question question = data.questions().get(paperQuestion.getQuestionId());
            QuestionBlank blank = question == null ? null : data.blanks().get(question.getQuestionId());
            String answer = blank == null ? "" : blankAnswer(blank.getAnswer());
            addBodyParagraph(document, (i + 1) + ". " + (StringUtils.hasText(answer) ? answer : "（无答案）"));
        }
    }

    private void renderQuestionAnswer(XWPFDocument document, int number, PaperQuestion paperQuestion,
                                      Question question, PaperData data) {
        String type = question.getType() == null ? "" : question.getType();
        switch (type) {
            case QuestionConstant.TYPE_BLANK -> {
                QuestionBlank blank = data.blanks().get(question.getQuestionId());
                String answer = blank == null ? "" : blankAnswer(blank.getAnswer());
                addBodyParagraph(document, number + ". " + (StringUtils.hasText(answer) ? answer : "（无答案）"));
            }
            case QuestionConstant.TYPE_CHOICE -> {
                QuestionChoice choice = data.choices().get(question.getQuestionId());
                addBodyParagraph(document, number + ". " + choiceAnswer(choice == null ? null : choice.getAnswer()));
            }
            case QuestionConstant.TYPE_JUDGE -> {
                QuestionJudge judge = data.judges().get(question.getQuestionId());
                addBodyParagraph(document, number + ". " + judgeAnswer(judge == null ? null : judge.getAnswer()));
            }
            case QuestionConstant.TYPE_SHORT_ANSWER ->
                    renderShortAnswer(document, number, paperQuestion, question, data);
            case QuestionConstant.TYPE_COMPREHENSIVE ->
                    renderComprehensiveAnswer(document, number, paperQuestion, question, data);
            default -> {
                // 未知题型没有可输出内容
            }
        }
    }

    private void renderShortAnswer(XWPFDocument document, int number, PaperQuestion paperQuestion,
                                   Question question, PaperData data) {
        addSubjectiveHeading(document, "第 " + number + " 题（" + formatScore(resolveScore(paperQuestion, question)) + " 分）");
        QuestionShortAnswer shortAnswer = data.shortAnswers().get(question.getQuestionId());
        String reference = shortAnswer == null ? null : shortAnswer.getReferenceAnswer();
        addBodyParagraph(document, StringUtils.hasText(reference) ? reference.trim() : "（无参考答案）");

        List<String> points = shortAnswer == null ? List.of() : scoringPointList(shortAnswer.getScoringPoints());
        if (!points.isEmpty()) {
            addBoldParagraph(document, "评分要点：", 10.5);
            for (int i = 0; i < points.size(); i++) {
                addBodyParagraph(document, (i + 1) + ". " + points.get(i));
            }
        }
    }

    private void renderComprehensiveAnswer(XWPFDocument document, int number, PaperQuestion paperQuestion,
                                           Question question, PaperData data) {
        addSubjectiveHeading(document, "第 " + number + " 题（" + formatScore(resolveScore(paperQuestion, question)) + " 分）");
        QuestionComprehensive comprehensive = data.comprehensives().get(question.getQuestionId());
        String reference = comprehensive == null ? null : comprehensive.getReferenceAnswer();
        addBodyParagraph(document, StringUtils.hasText(reference) ? reference.trim() : "（无参考答案）");

        if (comprehensive == null) {
            return;
        }
        List<Map<String, Object>> subQuestions = mapList(comprehensive.getSubQuestions());
        for (int i = 0; i < subQuestions.size(); i++) {
            Map<String, Object> sub = subQuestions.get(i);
            StringBuilder line = new StringBuilder("（").append(i + 1).append("）")
                    .append(textOf(sub.get("stem")));
            Object score = sub.get("score");
            if (score != null) {
                line.append("（").append(formatScore(score)).append(" 分）");
            }
            addSubQuestionHeading(document, line.toString());
            String answer = textOf(sub.get("answer"));
            addBodyParagraph(document, StringUtils.hasText(answer) ? "参考答案：" + answer : "参考答案：（无参考答案）");
        }
    }

    // ------------------------------------------------------------------ 表格

    private XWPFTable createAnswerTable(XWPFDocument document, int questionCount) {
        XWPFTable table = document.createTable(2, questionCount + 1);
        table.setWidth("100%");
        table.setTableAlignment(TableRowAlign.CENTER);
        table.setTopBorder(XWPFTable.XWPFBorderType.SINGLE, 8, 0, "000000");
        table.setBottomBorder(XWPFTable.XWPFBorderType.SINGLE, 8, 0, "000000");
        table.setLeftBorder(XWPFTable.XWPFBorderType.SINGLE, 8, 0, "000000");
        table.setRightBorder(XWPFTable.XWPFBorderType.SINGLE, 8, 0, "000000");
        table.setInsideHBorder(XWPFTable.XWPFBorderType.SINGLE, 8, 0, "000000");
        table.setInsideVBorder(XWPFTable.XWPFBorderType.SINGLE, 8, 0, "000000");
        return table;
    }

    private void setCellText(XWPFTableCell cell, String text, boolean bold) {
        cell.setVerticalAlignment(XWPFTableCell.XWPFVertAlign.CENTER);
        XWPFParagraph paragraph = cell.getParagraphs().isEmpty() ? cell.addParagraph() : cell.getParagraphs().get(0);
        paragraph.setAlignment(ParagraphAlignment.CENTER);
        paragraph.setSpacingBetween(1.0);
        XWPFRun run = paragraph.createRun();
        applyFont(run, FONT_TIMES, FONT_SONG, 10.5, bold);
        run.setText(text == null ? "" : text);
    }

    private void addTableSpacer(XWPFDocument document) {
        XWPFParagraph paragraph = document.createParagraph();
        paragraph.setSpacingAfter(60);
        paragraph.setSpacingBetween(1.0);
    }

    // ------------------------------------------------------------------ 文本与类型适配

    private String titleOf(Paper paper) {
        return StringUtils.hasText(paper.getTitle()) ? paper.getTitle().trim() : "未命名试卷";
    }

    /** 标题已带书名号时不再重复包裹 */
    private String bookTitle(String title) {
        return title.startsWith("《") ? title : "《" + title + "》";
    }

    private String stemOf(Question question) {
        String stem = textOf(question.getStem());
        if (StringUtils.hasText(stem)) {
            return stem;
        }
        return question.getStemText() == null ? "" : question.getStemText().trim();
    }

    /** 兼容字符串、数组、{text} 对象等 JSON 结构 */
    private String textOf(Object value) {
        if (value == null) {
            return "";
        }
        if (value instanceof Map<?, ?> map) {
            for (String key : List.of("text", "content", "stem", "answer", "value")) {
                Object nested = map.get(key);
                if (nested != null) {
                    return textOf(nested);
                }
            }
            return "";
        }
        if (value instanceof Collection<?> collection) {
            return collection.stream()
                    .map(this::textOf)
                    .filter(StringUtils::hasText)
                    .collect(Collectors.joining("；"));
        }
        return String.valueOf(value).trim();
    }

    private List<Map<String, Object>> mapList(Object value) {
        if (!(value instanceof Collection<?> collection)) {
            return List.of();
        }
        List<Map<String, Object>> result = new ArrayList<>(collection.size());
        for (Object item : collection) {
            if (item instanceof Map<?, ?> map) {
                Map<String, Object> copy = new LinkedHashMap<>();
                map.forEach((key, val) -> copy.put(String.valueOf(key), val));
                result.add(copy);
            }
        }
        return result;
    }

    private List<String> toStringList(Object value) {
        if (value == null) {
            return List.of();
        }
        if (value instanceof Collection<?> collection) {
            return collection.stream()
                    .map(this::textOf)
                    .filter(StringUtils::hasText)
                    .toList();
        }
        String text = textOf(value);
        return StringUtils.hasText(text) ? List.of(text) : List.of();
    }

    private List<String> scoringPointList(Object value) {
        if (value instanceof String text) {
            return Arrays.stream(text.split("\\r?\\n"))
                    .map(String::trim)
                    .filter(StringUtils::hasText)
                    .toList();
        }
        return toStringList(value);
    }

    /** 选择题答案：多选题直接拼成字母串 */
    private String choiceAnswer(Object value) {
        List<String> answers = toStringList(value);
        return String.join("", answers).replace(" ", "").toUpperCase(Locale.ROOT);
    }

    /** 填空题答案：多空用分号分隔 */
    private String blankAnswer(Object value) {
        return String.join("；", toStringList(value));
    }

    private String judgeAnswer(Boolean value) {
        if (value == null) {
            return "";
        }
        return value ? "√" : "×";
    }

    private boolean hasAnyAnalysis(List<PaperQuestion> partQuestions, Map<Long, Question> questions) {
        for (PaperQuestion paperQuestion : partQuestions) {
            Question question = questions.get(paperQuestion.getQuestionId());
            if (question != null && StringUtils.hasText(question.getAnalysis())) {
                return true;
            }
        }
        return false;
    }

    private BigDecimal resolveScore(PaperQuestion paperQuestion, Question question) {
        if (paperQuestion != null && paperQuestion.getScore() != null) {
            return paperQuestion.getScore();
        }
        if (question != null && question.getDefaultScore() != null) {
            return question.getDefaultScore();
        }
        return BigDecimal.ZERO;
    }

    private String formatScore(Object value) {
        if (value == null) {
            return "0";
        }
        try {
            return new BigDecimal(String.valueOf(value).trim()).stripTrailingZeros().toPlainString();
        } catch (NumberFormatException e) {
            return String.valueOf(value).trim();
        }
    }

    /** 已加载的试卷与题目数据 */
    private record PaperData(Paper paper,
                             List<PaperPart> parts,
                             Map<Long, List<PaperQuestion>> questionsByPart,
                             Map<Long, Question> questions,
                             Map<Long, QuestionChoice> choices,
                             Map<Long, QuestionBlank> blanks,
                             Map<Long, QuestionJudge> judges,
                             Map<Long, QuestionShortAnswer> shortAnswers,
                             Map<Long, QuestionComprehensive> comprehensives) {
    }
}
