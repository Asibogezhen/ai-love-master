package com.lovemaster.dto;

import java.util.List;

/** 测评问题 */
public record AssessmentQuestion(
        String id,
        String text,
        List<Option> options
) {
    public record Option(String label, int score) {}
}
