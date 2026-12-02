package com.papergen.generate.service.impl;

import com.github.yulichang.base.MPJBaseServiceImpl;
import com.papergen.generate.domain.entity.FavoriteFolder;
import com.papergen.generate.mapper.FavoriteFolderMapper;
import com.papergen.generate.service.FavoriteFolderService;
import org.springframework.stereotype.Service;

/**
 * @description 针对表【favorite_folder(收藏夹表)】的数据库操作Service实现
 */
@Service
public class FavoriteFolderServiceImpl extends MPJBaseServiceImpl<FavoriteFolderMapper, FavoriteFolder>
        implements FavoriteFolderService {

}
