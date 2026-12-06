package com.papergen.generate.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.papergen.generate.constant.HttpStatus;
import com.papergen.generate.context.PapergenContext;
import com.papergen.generate.domain.entity.AiChatMessage;
import com.papergen.generate.domain.entity.ExamAnswer;
import com.papergen.generate.domain.entity.ExamRecord;
import com.papergen.generate.domain.entity.FavoriteQuestion;
import com.papergen.generate.domain.entity.GenerationTask;
import com.papergen.generate.domain.entity.Paper;
import com.papergen.generate.domain.entity.PaperPart;
import com.papergen.generate.domain.entity.PaperQuestion;
import com.papergen.generate.domain.entity.Question;
import com.papergen.generate.domain.entity.QuestionBlank;
import com.papergen.generate.domain.entity.QuestionChoice;
import com.papergen.generate.domain.entity.QuestionComprehensive;
import com.papergen.generate.domain.entity.QuestionJudge;
import com.papergen.generate.domain.entity.QuestionShortAnswer;
import com.papergen.generate.domain.entity.WrongQuestion;
import com.papergen.generate.domain.vo.DataClearSummaryVO;
import com.papergen.generate.domain.vo.DataSubjectVO;
import com.papergen.generate.exception.BusinessException;
import com.papergen.generate.service.AiChatMessageService;
import com.papergen.generate.service.DataManageService;
import com.papergen.generate.service.ExamAnswerService;
import com.papergen.generate.service.ExamRecordService;
import com.papergen.generate.service.FavoriteQuestionService;
import com.papergen.generate.service.GenerationTaskService;
import com.papergen.generate.service.PaperPartService;
import com.papergen.generate.service.PaperQuestionService;
import com.papergen.generate.service.PaperService;
import com.papergen.generate.service.QuestionBlankService;
import com.papergen.generate.service.QuestionChoiceService;
import com.papergen.generate.service.QuestionComprehensiveService;
import com.papergen.generate.service.QuestionJudgeService;
import com.papergen.generate.service.QuestionService;
import com.papergen.generate.service.QuestionShortAnswerService;
import com.papergen.generate.service.WrongQuestionService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 数据整合：按科目查看并清理当前用户自己的数据。
 * 只处理 owner_id 为当前用户的数据，不涉及其他用户。
 */
@Service
public class DataManageServiceImpl implements DataManageService {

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

    @Autowired
    private ExamRecordService examRecordService;

    @Autowired
    private ExamAnswerService examAnswerService;

    @Autowired
    private WrongQuestionService wrongQuestionService;

    @Autowired
    private FavoriteQuestionService favoriteQuestionService;

    @Autowired
    private AiChatMessageService aiChatMessageService;

    @Autowired
    private GenerationTaskService generationTaskService;

    @Override
    public List<DataSubjectVO> listSubjects() {
        Long ownerId = currentUserId();
        Map<String, DataSubjectVO> subjects = new LinkedHashMap<>();

        // 先以试卷科目为主
        paperService.lambdaQuery()
                .eq(Paper::getOwnerId, ownerId)
                .isNotNull(Paper::getSubject)
                .ne(Paper::getSubject, "")
                .list()
                .forEach(paper -> subjectOf(subjects, paper.getSubject()).setPaperCount(
                        subjectOf(subjects, paper.getSubject()).getPaperCount() + 1));

        // 再补充只有题目、没有试卷的科目
        questionService.lambdaQuery()
                .eq(Question::getOwnerId, ownerId)
                .isNotNull(Question::getSubject)
                .ne(Question::getSubject, "")
                .list()
                .forEach(question -> subjectOf(subjects, question.getSubject()).setQuestionCount(
                        subjectOf(subjects, question.getSubject()).getQuestionCount() + 1));

        return subjects.values().stream()
                .sorted(Comparator.comparing(DataSubjectVO::getSubject))
                .toList();
    }

    @Override
    public DataClearSummaryVO preview(String subject) {
        String normalized = normalize(subject);
        CleanupPlan plan = buildPlan(currentUserId(), normalized);
        return toSummary(normalized, plan);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public DataClearSummaryVO clear(String subject) {
        String normalized = normalize(subject);
        CleanupPlan plan = buildPlan(currentUserId(), normalized);
        execute(plan);
        return toSummary(normalized, plan);
    }

    /**
     * 收集某科目下属于当前用户、且可以安全删除的数据 ID。
     * 被其他科目试卷继续引用的题目会保留，避免误删共享题目。
     */
    private CleanupPlan buildPlan(Long ownerId, String subject) {
        List<Long> paperIds = paperService.lambdaQuery()
                .eq(Paper::getOwnerId, ownerId)
                .eq(Paper::getSubject, subject)
                .list()
                .stream()
                .map(Paper::getPaperId)
                .toList();

        Set<Long> questionIdSet = new LinkedHashSet<>();
        questionService.lambdaQuery()
                .eq(Question::getOwnerId, ownerId)
                .eq(Question::getSubject, subject)
                .list()
                .forEach(question -> questionIdSet.add(question.getQuestionId()));

        if (!paperIds.isEmpty()) {
            paperQuestionService.lambdaQuery()
                    .in(PaperQuestion::getPaperId, paperIds)
                    .list()
                    .forEach(link -> questionIdSet.add(link.getQuestionId()));

            // 仍被其他试卷引用的题目不删
            if (!questionIdSet.isEmpty()) {
                Set<Long> stillUsed = new LinkedHashSet<>(paperQuestionService.lambdaQuery()
                        .in(PaperQuestion::getQuestionId, questionIdSet)
                        .notIn(PaperQuestion::getPaperId, paperIds)
                        .list()
                        .stream()
                        .map(PaperQuestion::getQuestionId)
                        .toList());
                questionIdSet.removeAll(stillUsed);
            }
        }
        List<Long> questionIds = new ArrayList<>(questionIdSet);

        List<Long> examRecordIds = paperIds.isEmpty() ? List.of()
                : examRecordService.lambdaQuery()
                .eq(ExamRecord::getOwnerId, ownerId)
                .in(ExamRecord::getPaperId, paperIds)
                .list()
                .stream()
                .map(ExamRecord::getExamRecordId)
                .toList();

        Set<Long> wrongIds = new LinkedHashSet<>();
        if (!paperIds.isEmpty()) {
            wrongQuestionService.lambdaQuery()
                    .eq(WrongQuestion::getOwnerId, ownerId)
                    .in(WrongQuestion::getPaperId, paperIds)
                    .list()
                    .forEach(item -> wrongIds.add(item.getWrongQuestionId()));
        }
        if (!questionIds.isEmpty()) {
            wrongQuestionService.lambdaQuery()
                    .eq(WrongQuestion::getOwnerId, ownerId)
                    .in(WrongQuestion::getQuestionId, questionIds)
                    .list()
                    .forEach(item -> wrongIds.add(item.getWrongQuestionId()));
        }

        Set<Long> favoriteIds = new LinkedHashSet<>();
        if (!paperIds.isEmpty()) {
            favoriteQuestionService.lambdaQuery()
                    .eq(FavoriteQuestion::getOwnerId, ownerId)
                    .in(FavoriteQuestion::getPaperId, paperIds)
                    .list()
                    .forEach(item -> favoriteIds.add(item.getFavoriteQuestionId()));
        }
        if (!questionIds.isEmpty()) {
            favoriteQuestionService.lambdaQuery()
                    .eq(FavoriteQuestion::getOwnerId, ownerId)
                    .in(FavoriteQuestion::getQuestionId, questionIds)
                    .list()
                    .forEach(item -> favoriteIds.add(item.getFavoriteQuestionId()));
        }

        List<Long> chatIds = paperIds.isEmpty() ? List.of()
                : aiChatMessageService.lambdaQuery()
                .eq(AiChatMessage::getOwnerId, ownerId)
                .in(AiChatMessage::getPaperId, paperIds)
                .list()
                .stream()
                .map(AiChatMessage::getAiChatMessageId)
                .toList();

        List<Long> taskIds = paperIds.isEmpty() ? List.of()
                : generationTaskService.lambdaQuery()
                .eq(GenerationTask::getOwnerId, ownerId)
                .in(GenerationTask::getPaperId, paperIds)
                .list()
                .stream()
                .map(GenerationTask::getGenerationTaskId)
                .toList();

        return new CleanupPlan(
                paperIds,
                questionIds,
                examRecordIds,
                List.copyOf(wrongIds),
                List.copyOf(favoriteIds),
                chatIds,
                taskIds);
    }

    /**
     * 按子表到主表的顺序删除，避免留下孤儿数据
     */
    private void execute(CleanupPlan plan) {
        if (!plan.examRecordIds().isEmpty()) {
            examAnswerService.remove(Wrappers.<ExamAnswer>lambdaQuery()
                    .in(ExamAnswer::getExamRecordId, plan.examRecordIds()));
            examRecordService.removeByIds(plan.examRecordIds());
        }
        if (!plan.wrongQuestionIds().isEmpty()) {
            wrongQuestionService.removeByIds(plan.wrongQuestionIds());
        }
        if (!plan.favoriteQuestionIds().isEmpty()) {
            favoriteQuestionService.removeByIds(plan.favoriteQuestionIds());
        }
        if (!plan.chatMessageIds().isEmpty()) {
            aiChatMessageService.removeByIds(plan.chatMessageIds());
        }
        if (!plan.taskIds().isEmpty()) {
            generationTaskService.removeByIds(plan.taskIds());
        }
        if (!plan.paperIds().isEmpty()) {
            paperQuestionService.remove(Wrappers.<PaperQuestion>lambdaQuery()
                    .in(PaperQuestion::getPaperId, plan.paperIds()));
            paperPartService.remove(Wrappers.<PaperPart>lambdaQuery()
                    .in(PaperPart::getPaperId, plan.paperIds()));
            paperService.removeByIds(plan.paperIds());
        }
        if (!plan.questionIds().isEmpty()) {
            questionChoiceService.remove(Wrappers.<QuestionChoice>lambdaQuery()
                    .in(QuestionChoice::getQuestionId, plan.questionIds()));
            questionBlankService.remove(Wrappers.<QuestionBlank>lambdaQuery()
                    .in(QuestionBlank::getQuestionId, plan.questionIds()));
            questionJudgeService.remove(Wrappers.<QuestionJudge>lambdaQuery()
                    .in(QuestionJudge::getQuestionId, plan.questionIds()));
            questionShortAnswerService.remove(Wrappers.<QuestionShortAnswer>lambdaQuery()
                    .in(QuestionShortAnswer::getQuestionId, plan.questionIds()));
            questionComprehensiveService.remove(Wrappers.<QuestionComprehensive>lambdaQuery()
                    .in(QuestionComprehensive::getQuestionId, plan.questionIds()));
            questionService.removeByIds(plan.questionIds());
        }
    }

    private DataClearSummaryVO toSummary(String subject, CleanupPlan plan) {
        DataClearSummaryVO summary = new DataClearSummaryVO();
        summary.setSubject(subject);
        summary.setPaperCount(plan.paperIds().size());
        summary.setQuestionCount(plan.questionIds().size());
        summary.setExamRecordCount(plan.examRecordIds().size());
        summary.setWrongQuestionCount(plan.wrongQuestionIds().size());
        summary.setFavoriteQuestionCount(plan.favoriteQuestionIds().size());
        summary.setChatMessageCount(plan.chatMessageIds().size());
        summary.setTaskCount(plan.taskIds().size());
        return summary;
    }

    private DataSubjectVO subjectOf(Map<String, DataSubjectVO> subjects, String subject) {
        return subjects.computeIfAbsent(subject, key -> {
            DataSubjectVO vo = new DataSubjectVO();
            vo.setSubject(key);
            return vo;
        });
    }

    private String normalize(String subject) {
        return Objects.toString(subject, "").trim();
    }

    private Long currentUserId() {
        Long userId = PapergenContext.getUserId();
        if (userId == null) {
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "请先登录");
        }
        return userId;
    }

    /**
     * 一次清理涉及的数据 ID 集合
     */
    private record CleanupPlan(
            List<Long> paperIds,
            List<Long> questionIds,
            List<Long> examRecordIds,
            List<Long> wrongQuestionIds,
            List<Long> favoriteQuestionIds,
            List<Long> chatMessageIds,
            List<Long> taskIds) {
    }
}
