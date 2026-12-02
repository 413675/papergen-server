package com.papergen.generate.service;

/**
 * 试卷导出：生成 Word（docx）字节流
 */
public interface PaperExportService {

    /**
     * 导出试卷
     *
     * @param paperId    试卷ID
     * @param withAnswer true 导出答案与评分标准，false 只导出试卷
     * @return docx 文件字节
     */
    byte[] exportDocx(Long paperId, boolean withAnswer);
}
