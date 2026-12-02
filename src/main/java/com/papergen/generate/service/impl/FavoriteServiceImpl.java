package com.papergen.generate.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.papergen.generate.constant.FavoriteConstant;
import com.papergen.generate.constant.HttpStatus;
import com.papergen.generate.context.PapergenContext;
import com.papergen.generate.domain.entity.FavoriteFolder;
import com.papergen.generate.domain.entity.FavoriteQuestion;
import com.papergen.generate.domain.entity.Paper;
import com.papergen.generate.domain.entity.Question;
import com.papergen.generate.domain.model.PageResult;
import com.papergen.generate.domain.params.FavoriteQuestionAddParam;
import com.papergen.generate.domain.params.FavoriteQuestionQueryParam;
import com.papergen.generate.domain.vo.FavoriteFolderVO;
import com.papergen.generate.domain.vo.FavoriteQuestionVO;
import com.papergen.generate.domain.vo.FavoriteStatusVO;
import com.papergen.generate.domain.vo.QuestionVO;
import com.papergen.generate.exception.BusinessException;
import com.papergen.generate.service.FavoriteFolderService;
import com.papergen.generate.service.FavoriteQuestionService;
import com.papergen.generate.service.FavoriteService;
import com.papergen.generate.service.PaperExamService;
import com.papergen.generate.service.PaperService;
import com.papergen.generate.service.QuestionService;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 收藏夹：收藏夹列表、收藏题目分页、详情与取消收藏。
 */
@Service
public class FavoriteServiceImpl implements FavoriteService {

    @Autowired
    private FavoriteFolderService favoriteFolderService;

    @Autowired
    private FavoriteQuestionService favoriteQuestionService;

    @Autowired
    private QuestionService questionService;

    @Autowired
    private PaperService paperService;

    @Autowired
    private PaperExamService paperExamService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long addFavorite(FavoriteQuestionAddParam param) {
        Long userId = currentUserId();
        Question question = questionService.getById(param.getQuestionId());
        if (question == null || !Objects.equals(question.getOwnerId(), userId)) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "题目不存在");
        }
        // 同一题只保留一条收藏记录，重复收藏时直接返回已有记录
        FavoriteQuestion existing = findFavorite(userId, param.getQuestionId());
        if (existing != null) {
            return existing.getFavoriteQuestionId();
        }
        Long folderId = param.getFavoriteFolderId();
        if (folderId != null) {
            FavoriteFolder folder = favoriteFolderService.getById(folderId);
            if (folder == null || !Objects.equals(folder.getOwnerId(), userId)) {
                throw new BusinessException(HttpStatus.NOT_FOUND, "收藏夹不存在");
            }
        }
        Long paperId = param.getPaperId();
        if (paperId != null) {
            Paper paper = paperService.getById(paperId);
            if (paper == null || !Objects.equals(paper.getOwnerId(), userId)) {
                throw new BusinessException(HttpStatus.NOT_FOUND, "来源试卷不存在");
            }
        }
        FavoriteQuestion favorite = new FavoriteQuestion();
        favorite.setOwnerId(userId);
        favorite.setFavoriteFolderId(folderId);
        favorite.setQuestionId(param.getQuestionId());
        favorite.setPaperId(paperId);
        favorite.setNote(param.getNote());
        try {
            favoriteQuestionService.save(favorite);
            return favorite.getFavoriteQuestionId();
        } catch (DuplicateKeyException e) {
            // 并发收藏同一题时唯一索引冲突，回查已创建的记录
            FavoriteQuestion created = findFavorite(userId, param.getQuestionId());
            if (created == null) {
                throw e;
            }
            return created.getFavoriteQuestionId();
        }
    }

    @Override
    public List<FavoriteStatusVO> listFavoriteStatus(List<Long> questionIds) {
        if (questionIds == null || questionIds.isEmpty()) {
            return List.of();
        }
        Long userId = currentUserId();
        List<Long> ids = questionIds.stream().filter(Objects::nonNull).distinct().toList();
        if (ids.isEmpty()) {
            return List.of();
        }
        return favoriteQuestionService.lambdaQuery()
                .select(FavoriteQuestion::getFavoriteQuestionId, FavoriteQuestion::getQuestionId)
                .eq(FavoriteQuestion::getOwnerId, userId)
                .in(FavoriteQuestion::getQuestionId, ids)
                .list()
                .stream()
                .map(favorite -> {
                    FavoriteStatusVO vo = new FavoriteStatusVO();
                    vo.setQuestionId(favorite.getQuestionId());
                    vo.setFavoriteQuestionId(favorite.getFavoriteQuestionId());
                    return vo;
                })
                .toList();
    }

    @Override
    public List<FavoriteFolderVO> listFolders() {        Long userId = currentUserId();
        // 默认收藏夹不存在时自动创建，保证每个用户至少有一个收藏夹
        FavoriteFolder defaultFolder = ensureDefaultFolder(userId);
        List<FavoriteFolder> folders = new ArrayList<>(favoriteFolderService.lambdaQuery()
                .eq(FavoriteFolder::getOwnerId, userId)
                .orderByAsc(FavoriteFolder::getSortOrder)
                .orderByAsc(FavoriteFolder::getFavoriteFolderId)
                .list());
        // 默认收藏夹始终置顶
        folders.sort(Comparator.comparing((FavoriteFolder folder) ->
                !Objects.equals(folder.getFavoriteFolderId(), defaultFolder.getFavoriteFolderId())));

        List<FavoriteQuestion> favorites = favoriteQuestionService.lambdaQuery()
                .eq(FavoriteQuestion::getOwnerId, userId)
                .list();
        Map<Long, Long> folderCounts = new HashMap<>();
        long defaultExtraCount = 0;
        for (FavoriteQuestion favorite : favorites) {
            if (favorite.getFavoriteFolderId() == null) {
                // 未指定收藏夹的收藏归入默认收藏夹
                defaultExtraCount++;
            } else {
                folderCounts.merge(favorite.getFavoriteFolderId(), 1L, Long::sum);
            }
        }

        List<FavoriteFolderVO> result = new ArrayList<>(folders.size());
        for (FavoriteFolder folder : folders) {
            boolean isDefault = Objects.equals(folder.getFavoriteFolderId(), defaultFolder.getFavoriteFolderId());
            FavoriteFolderVO vo = new FavoriteFolderVO();
            BeanUtils.copyProperties(folder, vo);
            vo.setDefaultFolder(isDefault);
            long count = folderCounts.getOrDefault(folder.getFavoriteFolderId(), 0L);
            vo.setQuestionCount(isDefault ? count + defaultExtraCount : count);
            result.add(vo);
        }
        return result;
    }

    @Override
    public PageResult<FavoriteQuestionVO> listFavorites(FavoriteQuestionQueryParam param) {
        Long userId = currentUserId();
        int pageNum = param.getPageNum();
        int pageSize = param.getPageSize();
        FavoriteFolder defaultFolder = ensureDefaultFolder(userId);

        LambdaQueryWrapper<FavoriteQuestion> wrapper = Wrappers.lambdaQuery(FavoriteQuestion.class)
                .eq(FavoriteQuestion::getOwnerId, userId)
                .orderByDesc(FavoriteQuestion::getFavoriteQuestionId);
        Long folderId = param.getFavoriteFolderId();
        if (folderId != null) {
            if (Objects.equals(folderId, defaultFolder.getFavoriteFolderId())) {
                // 默认收藏夹同时包含未指定收藏夹的历史数据
                wrapper.and(query -> query.isNull(FavoriteQuestion::getFavoriteFolderId)
                        .or().eq(FavoriteQuestion::getFavoriteFolderId, folderId));
            } else {
                wrapper.eq(FavoriteQuestion::getFavoriteFolderId, folderId);
            }
        }
        String keyword = StringUtils.hasText(param.getKeyword()) ? param.getKeyword().trim() : null;
        if (keyword != null) {
            List<Long> matchedQuestionIds = questionService.lambdaQuery()
                    .select(Question::getQuestionId)
                    .eq(Question::getOwnerId, userId)
                    .like(Question::getStemText, keyword)
                    .list()
                    .stream()
                    .map(Question::getQuestionId)
                    .toList();
            if (matchedQuestionIds.isEmpty()) {
                return PageResult.of(List.of(), 0L, pageNum, pageSize);
            }
            wrapper.in(FavoriteQuestion::getQuestionId, matchedQuestionIds);
        }

        Page<FavoriteQuestion> page = favoriteQuestionService.page(new Page<>(pageNum, pageSize), wrapper);
        List<FavoriteQuestion> favorites = page.getRecords();
        if (favorites.isEmpty()) {
            return PageResult.of(List.of(), page.getTotal(), pageNum, pageSize);
        }

        List<Long> questionIds = favorites.stream()
                .map(FavoriteQuestion::getQuestionId)
                .distinct()
                .toList();
        Map<Long, QuestionVO> questionMap = paperExamService.loadQuestionVOs(questionIds).stream()
                .collect(Collectors.toMap(QuestionVO::getQuestionId, Function.identity()));

        Set<Long> folderIds = favorites.stream()
                .map(FavoriteQuestion::getFavoriteFolderId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, FavoriteFolder> folderMap = folderIds.isEmpty()
                ? Map.of()
                : favoriteFolderService.listByIds(folderIds).stream()
                        .collect(Collectors.toMap(FavoriteFolder::getFavoriteFolderId, Function.identity()));

        Set<Long> paperIds = favorites.stream()
                .map(FavoriteQuestion::getPaperId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, Paper> paperMap = paperIds.isEmpty()
                ? Map.of()
                : paperService.listByIds(paperIds).stream()
                        .collect(Collectors.toMap(Paper::getPaperId, Function.identity()));

        List<FavoriteQuestionVO> result = new ArrayList<>(favorites.size());
        for (FavoriteQuestion favorite : favorites) {
            QuestionVO questionVO = questionMap.get(favorite.getQuestionId());
            if (questionVO == null) {
                // 题目已被删除，跳过该收藏记录
                continue;
            }
            result.add(toFavoriteVO(favorite, questionVO, folderMap, paperMap));
        }
        return PageResult.of(result, page.getTotal(), pageNum, pageSize);
    }

    @Override
    public FavoriteQuestionVO getFavoriteDetail(Long favoriteQuestionId) {
        Long userId = currentUserId();
        FavoriteQuestion favorite = requireFavorite(favoriteQuestionId, userId);
        QuestionVO questionVO = paperExamService.loadQuestionVOs(List.of(favorite.getQuestionId()))
                .stream()
                .findFirst()
                .orElse(null);
        if (questionVO == null) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "题目不存在或已删除");
        }
        Map<Long, FavoriteFolder> folderMap = new HashMap<>();
        if (favorite.getFavoriteFolderId() != null) {
            FavoriteFolder folder = favoriteFolderService.getById(favorite.getFavoriteFolderId());
            if (folder != null) {
                folderMap.put(folder.getFavoriteFolderId(), folder);
            }
        }
        Map<Long, Paper> paperMap = new HashMap<>();
        if (favorite.getPaperId() != null) {
            Paper paper = paperService.getById(favorite.getPaperId());
            if (paper != null) {
                paperMap.put(paper.getPaperId(), paper);
            }
        }
        return toFavoriteVO(favorite, questionVO, folderMap, paperMap);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void removeFavorite(Long favoriteQuestionId) {
        Long userId = currentUserId();
        requireFavorite(favoriteQuestionId, userId);
        favoriteQuestionService.removeById(favoriteQuestionId);
    }

    private FavoriteQuestionVO toFavoriteVO(FavoriteQuestion favorite, QuestionVO questionVO,
                                            Map<Long, FavoriteFolder> folderMap, Map<Long, Paper> paperMap) {
        FavoriteQuestionVO vo = new FavoriteQuestionVO();
        BeanUtils.copyProperties(questionVO, vo);
        vo.setFavoriteQuestionId(favorite.getFavoriteQuestionId());
        vo.setFavoriteFolderId(favorite.getFavoriteFolderId());
        FavoriteFolder folder = favorite.getFavoriteFolderId() == null
                ? null
                : folderMap.get(favorite.getFavoriteFolderId());
        vo.setFolderName(favorite.getFavoriteFolderId() == null
                ? FavoriteConstant.DEFAULT_FOLDER_NAME
                : (folder == null ? null : folder.getName()));
        vo.setPaperId(favorite.getPaperId());
        Paper paper = favorite.getPaperId() == null ? null : paperMap.get(favorite.getPaperId());
        vo.setPaperTitle(paper == null ? null : paper.getTitle());
        vo.setNote(favorite.getNote());
        vo.setFavoriteTime(favorite.getCreateTime());
        return vo;
    }

    private FavoriteQuestion findFavorite(Long userId, Long questionId) {
        return favoriteQuestionService.lambdaQuery()
                .eq(FavoriteQuestion::getOwnerId, userId)
                .eq(FavoriteQuestion::getQuestionId, questionId)
                .last("LIMIT 1")
                .one();
    }

    private FavoriteQuestion requireFavorite(Long favoriteQuestionId, Long userId) {        FavoriteQuestion favorite = favoriteQuestionService.getById(favoriteQuestionId);
        if (favorite == null) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "收藏记录不存在");
        }
        if (!Objects.equals(favorite.getOwnerId(), userId)) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "无权操作该收藏");
        }
        return favorite;
    }

    /** 获取默认收藏夹，不存在时创建 */
    private FavoriteFolder ensureDefaultFolder(Long userId) {
        FavoriteFolder folder = findDefaultFolder(userId);
        if (folder != null) {
            return folder;
        }
        FavoriteFolder created = new FavoriteFolder();
        created.setOwnerId(userId);
        created.setName(FavoriteConstant.DEFAULT_FOLDER_NAME);
        created.setSortOrder(0);
        try {
            favoriteFolderService.save(created);
            return created;
        } catch (DuplicateKeyException e) {
            // 并发首次访问时唯一索引冲突，回查已创建的默认收藏夹
            FavoriteFolder existing = findDefaultFolder(userId);
            if (existing == null) {
                throw e;
            }
            return existing;
        }
    }

    private FavoriteFolder findDefaultFolder(Long userId) {
        return favoriteFolderService.lambdaQuery()
                .eq(FavoriteFolder::getOwnerId, userId)
                .eq(FavoriteFolder::getName, FavoriteConstant.DEFAULT_FOLDER_NAME)
                .last("LIMIT 1")
                .one();
    }

    private Long currentUserId() {
        Long userId = PapergenContext.getUserId();
        if (userId == null) {
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "请先登录");
        }
        return userId;
    }
}
