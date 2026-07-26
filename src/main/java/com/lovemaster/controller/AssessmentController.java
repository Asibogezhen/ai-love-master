package com.lovemaster.controller;

import com.lovemaster.dto.AssessmentAnswer;
import com.lovemaster.dto.AssessmentReport;
import com.lovemaster.service.AssessmentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Tag(name = "恋爱关系测评", description = "结构化问卷 → 自动计分 → AI 深度解读")
@RestController
@RequestMapping("/api/love/assessment")
public class AssessmentController {

    private final AssessmentService assessmentService;

    public AssessmentController(AssessmentService assessmentService) {
        this.assessmentService = assessmentService;
    }

    @Operation(summary = "获取测评问卷")
    @GetMapping
    public Map<String, Object> getQuestions() {
        return assessmentService.getQuestions();
    }

    @Operation(summary = "提交答案，生成分析报告（不保存）")
    @PostMapping
    public AssessmentReport assess(@RequestBody AssessmentAnswer answer) {
        return assessmentService.assess(answer);
    }

    @Operation(summary = "提交答案并保存报告")
    @PostMapping("/save")
    public AssessmentReport assessAndSave(@RequestBody AssessmentAnswer answer) {
        return assessmentService.assessAndSave(answer);
    }

    @Operation(summary = "历史报告列表")
    @GetMapping("/list")
    public List<AssessmentReport> list() {
        return assessmentService.list();
    }

    @Operation(summary = "加载指定报告")
    @GetMapping("/{id}")
    public AssessmentReport load(@Parameter(description = "报告 ID") @PathVariable String id) {
        return assessmentService.load(id);
    }

    @Operation(summary = "删除报告")
    @DeleteMapping("/{id}")
    public Map<String, Object> delete(@Parameter(description = "报告 ID") @PathVariable String id) {
        boolean ok = assessmentService.delete(id);
        return Map.of("success", ok, "id", id);
    }
}
