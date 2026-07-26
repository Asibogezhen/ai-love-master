package com.lovemaster.tools;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;

@Component
public class DateTools {

    private static final Logger log = LoggerFactory.getLogger(DateTools.class);
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    @Tool(description = "计算两个日期之间相隔多少天，用于算恋爱天数、距离纪念日还有几天等")
    public String daysBetween(
            @ToolParam(description = "起始日期，格式 yyyy-MM-dd") String startDate,
            @ToolParam(description = "结束日期，格式 yyyy-MM-dd") String endDate) {
        try {
            LocalDate start = LocalDate.parse(startDate, FMT);
            LocalDate end = LocalDate.parse(endDate, FMT);
            long days = ChronoUnit.DAYS.between(start, end);
            long months = ChronoUnit.MONTHS.between(start, end);
            long years = months / 12;
            long remainMonths = months % 12;

            StringBuilder sb = new StringBuilder();
            sb.append(startDate).append(" 到 ").append(endDate).append("：\n");
            sb.append("- 共 ").append(days).append(" 天\n");
            if (years > 0) sb.append("- 约 ").append(years).append(" 年 ").append(remainMonths).append(" 个月\n");
            sb.append("- 起始那天是 ").append(dayOfWeekName(start.getDayOfWeek())).append("\n");
            sb.append("- 结束那天是 ").append(dayOfWeekName(end.getDayOfWeek()));
            return sb.toString();
        } catch (Exception e) {
            log.error("日期计算失败", e);
            return "日期计算失败，请使用 yyyy-MM-dd 格式，如 2025-01-15";
        }
    }

    private String dayOfWeekName(DayOfWeek dow) {
        return switch (dow) {
            case MONDAY -> "周一";
            case TUESDAY -> "周二";
            case WEDNESDAY -> "周三";
            case THURSDAY -> "周四";
            case FRIDAY -> "周五";
            case SATURDAY -> "周六";
            case SUNDAY -> "周日";
        };
    }
}
