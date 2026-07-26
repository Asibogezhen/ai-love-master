package com.lovemaster.controller;

import com.lovemaster.service.LoveAppService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

@Tag(name = "AI 恋爱大师", description = "对话、图片理解、会话管理")
@RestController
@RequestMapping("/api")
public class ChatController {

    private final LoveAppService loveAppService;

    public ChatController(LoveAppService loveAppService) {
        this.loveAppService = loveAppService;
    }

    @Operation(summary = "查看可用模型源")
    @GetMapping("/providers")
    public String providers() {
        return loveAppService.availableProviders();
    }

    @Operation(summary = "统一对话（自动融合知识库+工具调用，支持 Ollama/DashScope 切换）")
    @GetMapping("/chat")
    public String chat(
            @Parameter(description = "消息内容") @RequestParam String message,
            @Parameter(description = "模型源: dashscope / ollama") @RequestParam(defaultValue = "dashscope") String provider,
            @Parameter(description = "会话 ID，留空自动创建") @RequestParam(defaultValue = "") String sessionId) {
        String sid = sessionId.isEmpty() ? UUID.randomUUID().toString().substring(0, 8) : sessionId;
        String reply = loveAppService.chatUnified(sid, message, provider);
        String tag = "[provider:" + provider + "]";
        if (sessionId.isEmpty()) {
            return "[session:" + sid + "]" + tag + " " + reply;
        }
        return tag + " " + reply;
    }

    @Operation(summary = "清除会话记忆")
    @DeleteMapping("/sessions/{sessionId}")
    public String clearSession(@Parameter(description = "会话 ID") @PathVariable String sessionId) {
        loveAppService.clearSession(sessionId);
        return "会话 " + sessionId + " 已清除";
    }

    @Operation(summary = "RAG 增强对话（基于恋爱知识库）")
    @GetMapping("/chat/rag")
    public String chatRag(
            @Parameter(description = "消息内容") @RequestParam String message,
            @Parameter(description = "模型源: dashscope / ollama") @RequestParam(defaultValue = "dashscope") String provider,
            @Parameter(description = "会话 ID，留空自动创建") @RequestParam(defaultValue = "") String sessionId) {
        String sid = sessionId.isEmpty() ? UUID.randomUUID().toString().substring(0, 8) : sessionId;
        String reply = loveAppService.chatWithRag(sid, message, provider);
        if (sessionId.isEmpty()) {
            return "[session:" + sid + "] " + reply;
        }
        return reply;
    }

    @Operation(summary = "工具增强对话（AI 可自主搜索、查天气、抓网页、导出PDF）")
    @GetMapping("/chat/tools")
    public String chatTools(
            @Parameter(description = "消息内容") @RequestParam String message,
            @Parameter(description = "模型源: dashscope / ollama") @RequestParam(defaultValue = "dashscope") String provider,
            @Parameter(description = "会话 ID，留空自动创建") @RequestParam(defaultValue = "") String sessionId) {
        String sid = sessionId.isEmpty() ? UUID.randomUUID().toString().substring(0, 8) : sessionId;
        String reply = loveAppService.chatWithTools(sid, message, provider);
        if (sessionId.isEmpty()) {
            return "[session:" + sid + "] " + reply;
        }
        return reply;
    }

    @Operation(summary = "ReAct Agent 对话（可见推理过程：思考→调用工具→观察→回答）")
    @GetMapping("/agent")
    public String agent(
            @Parameter(description = "消息内容") @RequestParam String message,
            @Parameter(description = "模型源: dashscope / ollama") @RequestParam(defaultValue = "dashscope") String provider,
            @Parameter(description = "会话 ID，留空自动创建") @RequestParam(defaultValue = "") String sessionId) {
        String sid = sessionId.isEmpty() ? UUID.randomUUID().toString().substring(0, 8) : sessionId;
        String reply = loveAppService.chatWithAgent(sid, message, provider);
        if (sessionId.isEmpty()) {
            return "[session:" + sid + "]\n" + reply;
        }
        return reply;
    }

    @Operation(summary = "图片理解（多模态）")
    @PostMapping(value = "/vision", consumes = org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE)
    public String vision(
            @Parameter(description = "提示语") @RequestParam String message,
            @Parameter(description = "图片文件") @RequestParam("image") MultipartFile image) {
        return loveAppService.chatWithImage(message,
                image.getResource(),
                image.getContentType());
    }

    @Operation(summary = "聊天记录分析（上传截图 → 多模态识别 → 知识库融合 → 专业建议）")
    @PostMapping(value = "/chat/analyze-record", consumes = org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE)
    public String analyzeRecord(
            @Parameter(description = "附加说明或问题") @RequestParam(defaultValue = "请帮我分析这段聊天记录") String message,
            @Parameter(description = "聊天记录截图") @RequestParam("image") MultipartFile image) {
        return loveAppService.analyzeChatRecord(message,
                image.getResource(),
                image.getContentType());
    }
}
