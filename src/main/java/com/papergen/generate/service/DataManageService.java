package com.papergen.generate.service;

import com.papergen.generate.domain.vo.DataClearSummaryVO;
import com.papergen.generate.domain.vo.DataSubjectVO;

import java.util.List;

/**
 * 数据整合：查看当前用户各科目的数据量，并按科目清理属于自己的数据
 */
public interface DataManageService {

    /**
     * 当前用户有数据的科目及数量
     */
    List<DataSubjectVO> listSubjects();

    /**
     * 预览清理某个科目会删除的数据量
     */
    DataClearSummaryVO preview(String subject);

    /**
     * 清理当前用户在指定科目下的试卷、题目、答卷、错题、收藏等数据
     */
    DataClearSummaryVO clear(String subject);
}
