package com.lovemaster.dto;

import java.util.List;
import java.util.Map;

/** 分析报告 */
public record AssessmentReport(
        String id,
        String createdAt,
        int totalScore,
        Map<String, Integer> dimensionScores,
        String analysis,
        List<String> strengths,
        List<String> risks,
        List<String> suggestions,
        List<String> books,
        List<String> activities,
        String relationshipStage
) {}
