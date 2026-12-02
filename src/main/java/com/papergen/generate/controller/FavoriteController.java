package com.papergen.generate.controller;

import com.papergen.generate.domain.model.PageResult;
import com.papergen.generate.domain.model.R;
import com.papergen.generate.domain.params.FavoriteQuestionAddParam;
import com.papergen.generate.domain.params.FavoriteQuestionQueryParam;
import com.papergen.generate.domain.vo.FavoriteFolderVO;
import com.papergen.generate.domain.vo.FavoriteQuestionVO;
import com.papergen.generate.domain.vo.FavoriteStatusVO;
import com.papergen.generate.service.FavoriteService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 收藏夹：收藏夹列表、收藏题目分页、详情与取消收藏
 */
@Tag(name = "收藏夹", description = "收藏夹列表、收藏题目分页、详情与取消收藏")
@RestController
@RequestMapping("/v1/favorites")
public class FavoriteController {

    @Autowired
    private FavoriteService favoriteService;

    @Operation(summary = "收藏夹列表", description = "返回当前用户的收藏夹，默认收藏夹置顶，含各收藏夹题目数量")
    @GetMapping("/folders")
    public R<List<FavoriteFolderVO>> listFolders() {
        return R.ok(favoriteService.listFolders());
    }

    @Operation(summary = "收藏题目", description = "收藏一道题目，重复收藏同一题时直接返回已有收藏记录ID")
    @PostMapping("/questions")
    public R<Long> add(@Valid @RequestBody FavoriteQuestionAddParam param) {
        return R.ok(favoriteService.addFavorite(param));
    }

    @Operation(summary = "题目收藏状态", description = "查询一组题目中当前用户已收藏的记录，用于展示收藏图标状态")
    @GetMapping("/status")
    public R<List<FavoriteStatusVO>> status(@RequestParam("questionIds") List<Long> questionIds) {
        return R.ok(favoriteService.listFavoriteStatus(questionIds));
    }

    @Operation(summary = "收藏题目列表", description = "分页返回收藏的题目及正确答案与解析，可按收藏夹、题干关键字筛选")
    @GetMapping("/questions")
    public R<PageResult<FavoriteQuestionVO>> listFavorites(
            @ParameterObject @ModelAttribute FavoriteQuestionQueryParam param) {
        return R.ok(favoriteService.listFavorites(param));
    }

    @Operation(summary = "收藏题目详情", description = "返回单条收藏的完整题目、答案与解析")
    @GetMapping("/questions/{favoriteQuestionId}")
    public R<FavoriteQuestionVO> detail(@PathVariable("favoriteQuestionId") Long favoriteQuestionId) {
        return R.ok(favoriteService.getFavoriteDetail(favoriteQuestionId));
    }

    @Operation(summary = "取消收藏", description = "删除一条收藏记录")
    @DeleteMapping("/questions/{favoriteQuestionId}")
    public R<Void> remove(@PathVariable("favoriteQuestionId") Long favoriteQuestionId) {
        favoriteService.removeFavorite(favoriteQuestionId);
        return R.ok();
    }
}
