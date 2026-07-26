package com.lovemaster.controller;

import com.lovemaster.dto.LoveReport;
import com.lovemaster.service.LoveAppService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

@Tag(name = "恋爱分析报告", description = "生成结构化恋爱分析报告")
@RestController
@RequestMapping("/api/love")
public class ReportController {

    private final LoveAppService loveAppService;

    public ReportController(LoveAppService loveAppService) {
        this.loveAppService = loveAppService;
    }

    @Operation(summary = "生成恋爱分析报告")
    @GetMapping("/report")
    public LoveReport report(
            @Parameter(description = "恋爱情况描述，越详细报告越精准")
            @RequestParam String description) {
        return loveAppService.analyzeLove(description);
    }
}
