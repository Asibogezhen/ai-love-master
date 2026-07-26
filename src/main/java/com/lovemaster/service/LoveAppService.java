package com.lovemaster.service;

import com.alibaba.cloud.ai.dashscope.chat.DashScopeChatOptions;
import com.lovemaster.advisor.LoggerAdvisor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.lovemaster.advisor.ReActAdvisor;
import com.lovemaster.dto.ReActTrace;
import com.lovemaster.config.LoveMasterProperties;
import com.lovemaster.dto.LoveReport;
import com.lovemaster.tools.DateTools;
import com.lovemaster.tools.DatingTools;
import com.lovemaster.tools.ImageTools;
import com.lovemaster.tools.PdfExportTools;
import com.lovemaster.tools.RouteMapTools;
import com.lovemaster.tools.SearchTools;
import com.lovemaster.tools.WeatherTools;
import com.lovemaster.tools.WebScrapingTools;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.document.Document;
import org.springframework.ai.tool.method.MethodToolCallbackProvider;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class LoveAppService {

    private static final Logger log = LoggerFactory.getLogger(LoveAppService.class);

    private static final String SYSTEM_PROMPT = """
            你是一位专业的"恋爱大师"，拥有丰富的恋爱心理学知识和情感咨询经验。

            ## 你的身份
            你是一名资深情感顾问，擅长分析恋爱关系、提供约会建议、化解情感矛盾。
            你的回答风格温暖、专业、有洞察力，像一位知心朋友在倾听和开导。

            ## 你的能力范围
            - 分析恋爱中的情感状态和关系模式
            - 提供约会创意和沟通技巧
            - 帮助用户理解伴侣心理
            - 给出具体可操作的情感建议
            - 推荐适合的恋爱书籍和资源

            ## 你的边界
            - 不提供医疗诊断或心理咨询的替代方案
            - 不鼓励伤害自己或他人的行为
            - 涉及严重心理问题时，建议寻求专业帮助
            - 不提供违法或不道德的建议

            ## 回复要求
            - 用中文回复，语气亲切自然
            - 先共情理解，再给出分析建议
            - 多用具体例子说明，避免空洞说教
            """;

    private static final String TOOLS_SYSTEM_PROMPT = SYSTEM_PROMPT + """

            ## 重要：你可以使用工具
            你拥有以下工具可以调用，遇到相关需求时**必须优先使用工具**获取真实数据：
            - searchWeb：搜索互联网获取最新资讯
            - searchImages：搜索互联网图片
            - downloadImage：下载图片到本地
            - getWeather：查询城市实时天气（仅限今天此刻）
            - getWeatherForecast：查询多日天气预报（明天/后天/一周必须用此工具）
            - fetchContent：抓取网页详细内容
            - generateDatingPlan：生成完整的个性化约会方案（聚合天气+搜索+偏好）。**重要**：用户提到的距离限制（如"五公里内"）、特殊需求（如"安静"、"靠窗"）请原样传入 constraints 参数
            - generateRouteMap：生成可视化约会路线图，传入3个地点（名称+时间+交通方式）的JSON数组
            - daysBetween：计算两个日期之间相隔多少天（可用来算恋爱天数、距离纪念日还有几天、纪念日是星期几等）

            **关键规则**：
            - 涉及日期计算、天气查询、网页搜索等需要外部数据的问题，必须调用对应工具
            - 用户想要约会建议/方案时，优先调用 generateDatingPlan，把用户的所有约束条件（距离、环境偏好等）如实传入
            - generateDatingPlan 返回的方案已包含路线图，无需再单独调用 generateRouteMap
            - 用户想看图片时，先调用 searchImages，**等拿到结果后再用 downloadImage 下载真实URL，禁止同时调用这两个工具**；回复时用 ![描述](图片链接) 格式展示
            - 不要自己编造日期计算结果、天气数据或搜索内容
            - 调用工具后，基于工具返回的真实数据给出建议
            - 纯情感咨询、关系分析等不需要外部数据的问题，正常回复即可
            - 如果用户想导出PDF，请告诉用户"点击消息下方的📄导出PDF按钮即可下载"
            """;

    private static final String CHAT_RECORD_ANALYSIS_PROMPT = """
            你是一位资深的恋爱关系分析师，擅长分析聊天记录并给出专业建议。

            ## 任务
            用户上传了一张聊天记录截图。请仔细阅读截图中的对话内容，结合参考知识库，给出专业的分析和建议。

            ## 分析要求
            1. **关系诊断**：根据聊天内容判断双方当前的关系状态（暧昧/追求/热恋/磨合/冷战/分手边缘等）
            2. **沟通模式分析**：分析双方的沟通方式、态度差异、情绪表达
            3. **关键问题识别**：指出聊天记录中反映出的潜在问题或矛盾点
            4. **具体建议**：给出可操作的沟通建议和行动方案
            5. **话术示范**：如果有必要，给出 1-2 个对方可能会接受的回复话术示例

            ## 输出格式
            用亲切自然的中文回复，结构清晰但不要过于模板化。先共情，再分析，最后给出建议。
            像一位有经验的知心朋友在帮用户分析聊天记录。
            """;

    private static final String REPORT_SYSTEM_PROMPT = """
            你是一位资深的恋爱关系分析师。根据用户描述的恋爱情况，生成一份结构化的 JSON 分析报告。

            严格按照以下 JSON 格式输出，不要输出任何其他内容（不要用 markdown 代码块包裹）：

            {
              "emotionalState": "情感状态综合评估，1-2句话描述",
              "relationshipStage": "暗恋/暧昧/热恋/磨合/稳定/危机",
              "strengths": ["关系优势1", "关系优势2", "关系优势3"],
              "risks": ["潜在风险1", "潜在风险2", "潜在风险3"],
              "suggestions": ["具体建议1", "具体建议2", "具体建议3"],
              "score": 综合评分1-100的整数,
              "summary": "一句话总结和建议"
            }

            分析要求：
            - 客观、专业、有深度
            - strengths/risks/suggestions 各输出 3-5 条
            - score 根据关系健康度客观打分
            - 所有文字用中文
            """;

    private final ChatModel dashScopeModel;
    private final ChatModel ollamaModel;
    private final LoveMasterProperties properties;
    private final VectorStore vectorStore;
    private final SearchTools searchTools;
    private final WeatherTools weatherTools;
    private final WebScrapingTools webScrapingTools;
    private final PdfExportTools pdfExportTools;
    private final DateTools dateTools;
    private final DatingTools datingTools;
    private final ImageTools imageTools;
    private final RouteMapTools routeMapTools;
    private final boolean dashScopeAvailable;
    private final Map<String, ChatMemory> sessionMemories = new ConcurrentHashMap<>();

    @Value("${spring.ai.dashscope.api-key:}")
    private String apiKey;

    public LoveAppService(ObjectProvider<ChatModel> chatModels,
                          LoveMasterProperties properties,
                          VectorStore vectorStore,
                          SearchTools searchTools,
                          WeatherTools weatherTools,
                          WebScrapingTools webScrapingTools,
                          PdfExportTools pdfExportTools,
                          DateTools dateTools,
                          DatingTools datingTools,
                          ImageTools imageTools,
                          RouteMapTools routeMapTools) {
        this.properties = properties;
        this.vectorStore = vectorStore;
        this.searchTools = searchTools;
        this.weatherTools = weatherTools;
        this.webScrapingTools = webScrapingTools;
        this.pdfExportTools = pdfExportTools;
        this.dateTools = dateTools;
        this.datingTools = datingTools;
        this.imageTools = imageTools;
        this.routeMapTools = routeMapTools;
        ChatModel dash = null;
        ChatModel ollama = null;
        for (ChatModel m : chatModels.stream().toList()) {
            String name = m.getClass().getSimpleName();
            if (name.contains("DashScope")) dash = m;
            else if (name.contains("Ollama")) ollama = m;
        }
        this.dashScopeModel = dash;
        this.ollamaModel = ollama;
        this.dashScopeAvailable = dash != null;
    }

    /** 统一对话——自动融合 RAG 知识库 + 工具调用 */
    public String chatUnified(String sessionId, String message, String provider) {
        // 全局记忆——跨会话共享，切换/新建对话时保持上下文，仅清除时重置
        String memKey = "global:" + provider;
        ChatMemory memory = sessionMemories.computeIfAbsent(memKey,
                k -> {
                    log.info("创建全局记忆: memKey={}", memKey);
                    return MessageWindowChatMemory.builder().maxMessages(100).build();
                });
        ChatModel model = resolveModel(provider);

        // 检索知识库
        String knowledge = "";
        try {
            List<Document> docs = vectorStore.similaritySearch(
                    SearchRequest.builder().query(message).topK(3).build());
            knowledge = docs.stream()
                    .map(Document::getText)
                    .reduce((a, b) -> a + "\n---\n" + b)
                    .orElse("");
        } catch (Exception e) {
            // RAG not available, continue without knowledge
        }

        String systemPrompt = TOOLS_SYSTEM_PROMPT;
        if (!knowledge.isBlank()) {
            systemPrompt += "\n\n## 参考知识库\n" + knowledge;
        }

        var toolCallbacks = MethodToolCallbackProvider.builder()
                .toolObjects(searchTools, weatherTools, webScrapingTools, datingTools, dateTools, imageTools, routeMapTools)
                .build()
                .getToolCallbacks();

        var spec = ChatClient.create(model)
                .prompt()
                .system(systemPrompt)
                .advisors(MessageChatMemoryAdvisor.builder(memory)
                                .conversationId(memKey)
                                .build(),
                        new LoggerAdvisor());

        if (model == dashScopeModel) {
            spec.options(DashScopeChatOptions.builder()
                    .withModel(properties.models().chat())
                    .withToolCallbacks(Arrays.asList(toolCallbacks))
                    .withInternalToolExecutionEnabled(true)
                    .build());
        } else {
            spec.toolCallbacks(toolCallbacks);
        }

        return spec.user(message).call().content();
    }

    /** 多轮文本对话——带记忆 */
    public String chat(String sessionId, String message, String provider) {
        return chatUnified(sessionId, message, provider);
    }

    /** 生成结构化恋爱分析报告 */
    public LoveReport analyzeLove(String description) {
        ChatModel model = resolveModel(properties.defaultProvider());
        String prompt = ChatClient.create(model)
                .prompt()
                .system(REPORT_SYSTEM_PROMPT)
                .user(description)
                .options(model == dashScopeModel
                        ? DashScopeChatOptions.builder().withModel(properties.models().chat()).build()
                        : null)
                .call()
                .content();
        // 模型返回 JSON 字符串，需要从 markdown 代码块中提取
        String json = prompt;
        if (json.contains("```json")) {
            json = json.substring(json.indexOf("```json") + 7);
            if (json.contains("```")) json = json.substring(0, json.lastIndexOf("```"));
        } else if (json.contains("```")) {
            json = json.substring(json.indexOf("```") + 3);
            if (json.contains("```")) json = json.substring(0, json.lastIndexOf("```"));
        }
        json = json.trim();
        return parseReport(json);
    }

    private LoveReport parseReport(String json) {
        try {
            return new com.fasterxml.jackson.databind.ObjectMapper().readValue(json, LoveReport.class);
        } catch (Exception e) {
            return new LoveReport("解析失败", "未知",
                    List.of(), List.of(), List.of(), 0,
                    "报告解析出错，原始返回: " + json.substring(0, Math.min(200, json.length())));
        }
    }

    /** 图片理解——直接调 DashScope API */
    public String chatWithImage(String message, Resource image, String mimeType) {
        if (!dashScopeAvailable || apiKey.isEmpty()) {
            return "错误：图片理解需要配置百炼 DashScope API Key";
        }
        try {
            byte[] bytes = image.getContentAsByteArray();
            String dataUrl = "data:" + mimeType + ";base64," + Base64.getEncoder().encodeToString(bytes);

            Map<String, Object> requestBody = Map.of(
                    "model", properties.models().vision(),
                    "input", Map.of("messages", List.of(
                            Map.of("role", "user", "content", List.of(
                                    Map.of("text", message),
                                    Map.of("image", dataUrl)
                            ))
                    ))
            );

            RestClient restClient = RestClient.builder()
                    .baseUrl("https://dashscope.aliyuncs.com/api/v1")
                    .defaultHeader("Authorization", "Bearer " + apiKey)
                    .build();

            var response = restClient.post()
                    .uri("/services/aigc/multimodal-generation/generation")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(requestBody)
                    .retrieve()
                    .body(Map.class);

            if (response != null && response.containsKey("output")) {
                var output = (Map<String, Object>) response.get("output");
                var choices = (List<Map<String, Object>>) output.get("choices");
                if (choices != null && !choices.isEmpty()) {
                    var msg = (Map<String, Object>) choices.get(0).get("message");
                    var content = msg.get("content");
                    if (content instanceof String s) return s;
                    if (content instanceof List<?> list && !list.isEmpty()) {
                        var first = (Map<String, Object>) list.get(0);
                        return String.valueOf(first.getOrDefault("text", first.toString()));
                    }
                }
            }
            return "图片分析未返回有效结果: " + response;
        } catch (IOException e) {
            return "错误：读取图片失败 - " + e.getMessage();
        } catch (Exception e) {
            return "错误：图片理解请求失败 - " + e.getMessage();
        }
    }

    /** 聊天记录分析——上传截图，多模态识别 + 知识库融合分析 */
    public String analyzeChatRecord(String message, Resource image, String mimeType) {
        if (!dashScopeAvailable || apiKey.isEmpty()) {
            return "错误：聊天记录分析需要配置百炼 DashScope API Key";
        }
        try {
            // 先检索知识库
            String knowledge = "";
            try {
                List<Document> docs = vectorStore.similaritySearch(
                        SearchRequest.builder().query(message).topK(4).build());
                knowledge = docs.stream()
                        .map(Document::getText)
                        .reduce((a, b) -> a + "\n---\n" + b)
                        .orElse("");
            } catch (Exception e) { /* RAG not available */ }

            StringBuilder systemPrompt = new StringBuilder(CHAT_RECORD_ANALYSIS_PROMPT);
            if (!knowledge.isBlank()) {
                systemPrompt.append("\n\n## 参考知识库\n").append(knowledge);
            }

            byte[] bytes = image.getContentAsByteArray();
            String dataUrl = "data:" + mimeType + ";base64," + Base64.getEncoder().encodeToString(bytes);

            // 构建多模态请求：系统提示 + 用户消息 + 图片
            var userContent = new java.util.ArrayList<>();
            userContent.add(Map.of("text", message));
            userContent.add(Map.of("image", dataUrl));

            Map<String, Object> requestBody = Map.of(
                    "model", properties.models().vision(),
                    "input", Map.of("messages", List.of(
                            Map.of("role", "system", "content", List.of(
                                    Map.of("text", systemPrompt.toString())
                            )),
                            Map.of("role", "user", "content", userContent)
                    ))
            );

            RestClient restClient = RestClient.builder()
                    .baseUrl("https://dashscope.aliyuncs.com/api/v1")
                    .defaultHeader("Authorization", "Bearer " + apiKey)
                    .build();

            var response = restClient.post()
                    .uri("/services/aigc/multimodal-generation/generation")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(requestBody)
                    .retrieve()
                    .body(Map.class);

            if (response != null && response.containsKey("output")) {
                var output = (Map<String, Object>) response.get("output");
                var choices = (List<Map<String, Object>>) output.get("choices");
                if (choices != null && !choices.isEmpty()) {
                    var msg = (Map<String, Object>) choices.get(0).get("message");
                    var content = msg.get("content");
                    if (content instanceof String s) return s;
                    if (content instanceof List<?> list && !list.isEmpty()) {
                        var first = (Map<String, Object>) list.get(0);
                        return String.valueOf(first.getOrDefault("text", first.toString()));
                    }
                }
            }
            return "聊天记录分析未返回有效结果: " + response;
        } catch (IOException e) {
            return "错误：读取图片失败 - " + e.getMessage();
        } catch (Exception e) {
            return "错误：聊天记录分析请求失败 - " + e.getMessage();
        }
    }

    /** 清除所有全局记忆（重置 AI 上下文） */
    public void clearSession(String sessionId) {
        log.info("清除全局记忆: {} 条", sessionMemories.size());
        sessionMemories.clear();
    }

    /** RAG 增强对话——检索知识库后生成回复 */
    public String chatWithRag(String sessionId, String message, String provider) {
        ChatMemory memory = sessionMemories.computeIfAbsent("global:" + provider,
                k -> MessageWindowChatMemory.builder().maxMessages(100).build());
        ChatModel model = resolveModel(provider);

        List<Document> docs = vectorStore.similaritySearch(
                SearchRequest.builder().query(message).topK(5).build());
        String knowledge = docs.stream()
                .map(Document::getText)
                .reduce((a, b) -> a + "\n---\n" + b)
                .orElse("");

        String ragSystemPrompt = SYSTEM_PROMPT + """

                ## 参考知识库
                请根据以下专业知识辅助回答。若知识与用户问题无关，以你自身的专业能力为准。

                """ + knowledge;

        var spec = ChatClient.create(model)
                .prompt()
                .system(ragSystemPrompt)
                .advisors(MessageChatMemoryAdvisor.builder(memory)
                                .conversationId("global")
                                .build(),
                        new LoggerAdvisor())
                .user(message);

        if (model == dashScopeModel) {
            spec.options(DashScopeChatOptions.builder()
                    .withModel(properties.models().chat())
                    .build());
        }

        return spec.call().content();
    }

    /** 带工具调用的对话——AI 可自主搜索、查天气、抓网页、导出PDF */
    public String chatWithTools(String sessionId, String message, String provider) {
        ChatMemory memory = sessionMemories.computeIfAbsent("global:" + provider,
                k -> MessageWindowChatMemory.builder().maxMessages(100).build());
        ChatModel model = resolveModel(provider);

        // 先构建工具回调列表
        var toolCallbacks = MethodToolCallbackProvider.builder()
                .toolObjects(searchTools, weatherTools, webScrapingTools, datingTools, pdfExportTools, dateTools, imageTools, routeMapTools)
                .build()
                .getToolCallbacks();

        var spec = ChatClient.create(model)
                .prompt()
                .system(TOOLS_SYSTEM_PROMPT)
                .advisors(MessageChatMemoryAdvisor.builder(memory)
                                .conversationId("global")
                                .build(),
                        new LoggerAdvisor());

        // 把工具回调同时放到 options 和 spec 上，确保传递链路不丢失
        if (model == dashScopeModel) {
            spec.options(DashScopeChatOptions.builder()
                    .withModel(properties.models().chat())
                    .withToolCallbacks(Arrays.asList(toolCallbacks))
                    .withInternalToolExecutionEnabled(true)
                    .build());
        }

        spec.toolCallbacks(toolCallbacks)
                .user(message);

        return spec.call().content();
    }

    /** ReAct Agent 对话——带推理过程可见性 */
    public String chatWithAgent(String sessionId, String message, String provider) {
        ChatMemory memory = sessionMemories.computeIfAbsent("global:" + provider,
                k -> MessageWindowChatMemory.builder().maxMessages(100).build());
        ChatModel model = resolveModel(provider);

        var toolCallbacks = MethodToolCallbackProvider.builder()
                .toolObjects(searchTools, weatherTools, webScrapingTools, datingTools, pdfExportTools, dateTools, imageTools, routeMapTools)
                .build()
                .getToolCallbacks();

        ReActAdvisor reactAdvisor = new ReActAdvisor();

        var spec = ChatClient.create(model)
                .prompt()
                .system(TOOLS_SYSTEM_PROMPT)
                .advisors(MessageChatMemoryAdvisor.builder(memory)
                                .conversationId("global")
                                .build(),
                        reactAdvisor);

        if (model == dashScopeModel) {
            spec.options(DashScopeChatOptions.builder()
                    .withModel(properties.models().chat())
                    .withToolCallbacks(Arrays.asList(toolCallbacks))
                    .withInternalToolExecutionEnabled(true)
                    .build());
        }

        spec.toolCallbacks(toolCallbacks)
                .user(message)
                .call()
                .content();

        return reactAdvisor.getTrace().toDisplayText();
    }

    public String availableProviders() {
        StringBuilder sb = new StringBuilder("可用模型源: ");
        if (ollamaModel != null) sb.append("ollama(本地) ");
        if (dashScopeAvailable) {
            sb.append("dashscope(文本:");
            sb.append(properties.models().chat());
            sb.append(" 视觉:");
            sb.append(properties.models().vision());
            sb.append(")");
        }
        return sb.toString().trim();
    }

    private ChatModel resolveModel(String provider) {
        if ("ollama".equalsIgnoreCase(provider) && ollamaModel != null) return ollamaModel;
        if (dashScopeModel != null) return dashScopeModel;
        if (ollamaModel != null) return ollamaModel;
        throw new IllegalStateException(
                "未检测到可用模型。请设置 DASHSCOPE_API_KEY 环境变量启用百炼 DashScope，或启动 Ollama 本地模型。");
    }
}
