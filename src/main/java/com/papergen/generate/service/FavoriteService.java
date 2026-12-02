package com.papergen.generate.service;

import com.papergen.generate.domain.model.PageResult;
import com.papergen.generate.domain.params.FavoriteQuestionAddParam;
import com.papergen.generate.domain.params.FavoriteQuestionQueryParam;
import com.papergen.generate.domain.vo.FavoriteFolderVO;
import com.papergen.generate.domain.vo.FavoriteQuestionVO;
import com.papergen.generate.domain.vo.FavoriteStatusVO;

import java.util.List;

/**
 * 收藏夹：收藏夹列表、收藏题目分页、详情与取消收藏。
 */
public interface FavoriteService {

    /** 收藏题目，重复收藏同一题时直接返回已有收藏记录ID */
    Long addFavorite(FavoriteQuestionAddParam param);

    /** 查询一组题目中当前用户已收藏的记录，用于展示收藏状态 */
    List<FavoriteStatusVO> listFavoriteStatus(List<Long> questionIds);

    /** 当前用户的收藏夹列表（默认收藏夹置顶），含各收藏夹题目数量 */
    List<FavoriteFolderVO> listFolders();

    /** 当前用户的收藏题目分页列表，含答案与解析，可按收藏夹、题干关键字筛选 */
    PageResult<FavoriteQuestionVO> listFavorites(FavoriteQuestionQueryParam param);

    /** 收藏题目详情，含完整题目、答案与解析 */
    FavoriteQuestionVO getFavoriteDetail(Long favoriteQuestionId);

    /** 取消收藏 */
    void removeFavorite(Long favoriteQuestionId);
}
