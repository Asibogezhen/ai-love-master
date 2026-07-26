package com.lovemaster.dto;

import java.util.List;

public record LoveReport(
        /** 情感状态综合评估 */
        String emotionalState,
        /** 当前关系阶段：暗恋/暧昧/热恋/磨合/稳定/危机 */
        String relationshipStage,
        /** 关系优势（3-5 条） */
        List<String> strengths,
        /** 潜在风险（3-5 条） */
        List<String> risks,
        /** 具体可操作建议（3-5 条） */
        List<String> suggestions,
        /** 综合评分 1-100 */
        int score,
        /** 一句话总结 */
        String summary
) {}
