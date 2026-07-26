package com.lovemaster.dto;

import java.util.Map;

/** 用户提交的答案 */
public record AssessmentAnswer(Map<String, Integer> answers) {}
