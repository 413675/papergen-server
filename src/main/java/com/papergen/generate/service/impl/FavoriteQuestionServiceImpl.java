package com.papergen.generate.service.impl;

import com.github.yulichang.base.MPJBaseServiceImpl;
import com.papergen.generate.domain.entity.FavoriteQuestion;
import com.papergen.generate.mapper.FavoriteQuestionMapper;
import com.papergen.generate.service.FavoriteQuestionService;
import org.springframework.stereotype.Service;

/**
 * @description 针对表【favorite_question(收藏题目表)】的数据库操作Service实现
 */
@Service
public class FavoriteQuestionServiceImpl extends MPJBaseServiceImpl<FavoriteQuestionMapper, FavoriteQuestion>
        implements FavoriteQuestionService {

}
