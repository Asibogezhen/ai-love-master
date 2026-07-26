package com.lovemaster.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lovemaster.dto.AssessmentAnswer;
import com.lovemaster.dto.AssessmentReport;
import com.lovemaster.config.LoveMasterProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
public class AssessmentService {

    private static final Logger log = LoggerFactory.getLogger(AssessmentService.class);

    private static final String ASSESSMENT_PROMPT = """
            你是一位资深恋爱关系分析师，风格温暖而犀利。根据用户在6个维度的自评分数生成深度分析报告。

            ## 6个维度说明
            - 沟通质量：能否坦诚表达、倾听、避免冷暴力
            - 情感亲密度：是否感到被理解、被重视、有归属感
            - 信任程度：是否有安全感、不过度猜忌
            - 冲突处理：吵架后能否修复、不冷战
            - 价值观匹配：金钱/未来/家庭的看法是否一致
            - 个人成长：关系让你变好了还是消耗你

            ## 计分规则
            每题0-5分，每个维度4题，满分20分。各维度上限20分。总分满分120。

            ## 输出要求
            严格输出以下JSON格式（不要markdown代码块包裹）：

            {
              "analysis": "综合解读，2-3句话概述关系整体健康状况，要结合具体分数解读分数背后的真实关系状态，风格温暖有洞察力",
              "strengths": ["得分最高的2个维度，描述为什么这是优势、对你关系的意义"],
              "risks": ["得分最低的2个维度，分析风险的具体表现和深层原因"],
              "suggestions": ["3-5条针对低分维度的具体改善行动，每条都要有可操作的步骤"],
              "books": ["2-3本最适合当前关系阶段的书籍，说明为什么推荐"],
              "activities": ["2-3个适合改善低分维度的具体活动"],
              "relationshipStage": "热恋/磨合/稳定/危机 之一"
            }

            分析要求（非常重要）：
            - 每次分析都要根据分数分布的不同有所侧重，不要千篇一律
            - 如果各维度分数相近，侧重整体关系平衡性分析
            - 如果某个维度分数特别低（接近0），重点分析该维度的紧急风险
            - 如果分数整体偏高（总分>80），侧重如何保持和深化
            - 建议要具体可操作，每条建议写明「怎么做」而不只是「要做什么」
            - 书籍推荐从经典恋爱心理学书籍中选取，并说明推荐理由
            - 所有文字用中文，语气温暖但不油腻

            ## 参考知识库
            {knowledge}
            """;

    private final ChatModel dashScopeModel;
    private final VectorStore vectorStore;
    private final AssessmentStore store;
    private final List<Map<String, Object>> dimensions;
    private final ObjectMapper mapper = new ObjectMapper();

    @SuppressWarnings("unchecked")
    public AssessmentService(ObjectProvider<ChatModel> chatModels,
                             LoveMasterProperties properties,
                             VectorStore vectorStore,
                             AssessmentStore store) {
        this.vectorStore = vectorStore;
        this.store = store;
        ChatModel dash = null;
        for (ChatModel m : chatModels.stream().toList()) {
            if (m.getClass().getSimpleName().contains("DashScope")) dash = m;
        }
        this.dashScopeModel = dash;
        try (InputStream is = getClass().getResourceAsStream("/assessment/questions.json")) {
            Map<String, Object> root = mapper.readValue(is, new TypeReference<>() {});
            this.dimensions = (List<Map<String, Object>>) root.get("dimensions");
        } catch (Exception e) {
            throw new RuntimeException("加载测评题库失败", e);
        }
    }

    /** 获取问卷 */
    public Map<String, Object> getQuestions() {
        return Map.of("dimensions", dimensions);
    }

    /** 提交答案，生成报告（不保存） */
    public AssessmentReport assess(AssessmentAnswer answer) {
        return buildReport(answer);
    }

    /** 提交答案，生成并保存 */
    public AssessmentReport assessAndSave(AssessmentAnswer answer) {
        AssessmentReport report = buildReport(answer);
        store.save(report);
        return report;
    }

    /** 列出历史报告 */
    public List<AssessmentReport> list() {
        return store.list();
    }

    /** 加载指定报告 */
    public AssessmentReport load(String id) {
        return store.load(id);
    }

    /** 删除报告 */
    public boolean delete(String id) {
        return store.delete(id);
    }

    private AssessmentReport buildReport(AssessmentAnswer answer) {
        Map<String, Integer> scores = calculateScores(answer);
        int total = scores.values().stream().mapToInt(Integer::intValue).sum();

        Map<String, Object> ai;
        try {
            ai = callAiAnalysis(scores);
        } catch (Exception e) {
            log.warn("AI 分析不可用，使用本地评分模式: {}", e.getMessage());
            ai = fallbackAnalysis(scores, total);
        }

        String id = UUID.randomUUID().toString().substring(0, 8);
        return new AssessmentReport(
                id,
                LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")),
                total,
                scores,
                (String) ai.getOrDefault("analysis", ""),
                (List<String>) ai.getOrDefault("strengths", List.of()),
                (List<String>) ai.getOrDefault("risks", List.of()),
                (List<String>) ai.getOrDefault("suggestions", List.of()),
                (List<String>) ai.getOrDefault("books", List.of()),
                (List<String>) ai.getOrDefault("activities", List.of()),
                (String) ai.getOrDefault("relationshipStage", "未知")
        );
    }

    private Map<String, Object> callAiAnalysis(Map<String, Integer> scores) {
        if (dashScopeModel == null) {
            throw new RuntimeException("DashScope 模型未配置");
        }

        String knowledge = "";
        try {
            List<Document> docs = vectorStore.similaritySearch(
                    SearchRequest.builder().query("恋爱关系评估 沟通 亲密 信任 冲突 价值观 成长").topK(5).build());
            knowledge = docs.stream()
                    .map(Document::getText)
                    .reduce((a, b) -> a + "\n---\n" + b)
                    .orElse("");
        } catch (Exception e) {
            log.warn("向量检索不可用，跳过知识库参考: {}", e.getMessage());
        }

        String prompt = ASSESSMENT_PROMPT.replace("{knowledge}", knowledge)
                + "\n\n## 用户分数\n" + scores.toString()
                + "\n\n请输出JSON：";

        String json = ChatClient.create(dashScopeModel)
                .prompt()
                .system(prompt)
                .user("请分析这份恋爱关系评估数据")
                .call()
                .content();

        return parseAiJson(json);
    }

    private Map<String, Object> fallbackAnalysis(Map<String, Integer> scores, int total) {
        int maxScore = dimensions.size() * 20;
        double ratio = (double) total / maxScore;

        // 排序维度
        var sorted = scores.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .toList();
        String highest = sorted.get(0).getKey();
        String second = sorted.size() > 1 ? sorted.get(1).getKey() : highest;
        String lowest = sorted.get(sorted.size() - 1).getKey();
        String secondLowest = sorted.size() > 1 ? sorted.get(sorted.size() - 2).getKey() : lowest;

        String stage;
        String stageNote;
        if (ratio >= 0.8) { stage = "稳定"; stageNote = "你们的关系基础扎实，保持并继续深化即可"; }
        else if (ratio >= 0.65) { stage = "稳定"; stageNote = "整体不错，但仍有提升空间"; }
        else if (ratio >= 0.5) { stage = "磨合"; stageNote = "处于关键的磨合阶段，需要双方共同努力"; }
        else if (ratio >= 0.35) { stage = "磨合"; stageNote = "关系面临较多挑战，建议聚焦最薄弱的维度优先改善"; }
        else { stage = "危机"; stageNote = "多项指标亮红灯，建议认真审视关系并考虑寻求专业帮助"; }

        Map<String, String> dimAdvice = Map.of(
                "沟通质量", "每天留出15分钟专注倾听对方的感受，不打断、不评判，用「我感受到…」开头表达",
                "情感亲密度", "每周安排一次不带手机的二人时光，表达具体的感谢和欣赏，而非笼统的「你真好」",
                "信任程度", "说到做到、保持透明。如果答应了7点回家就不要8点到，小事的可靠性积累大信任",
                "冲突处理", "争吵时主动暂停5分钟冷静，回来后用「我觉得…因为…」句式代替「你总是…」指责",
                "价值观匹配", "坦诚讨论对未来、金钱、家庭的真实期待。不要求完全一致，但要互相尊重差异",
                "个人成长", "互相鼓励追求个人目标。关系应该是加油站不是停车场——两个人都在成长的关系才健康"
        );

        // 根据分数分布动态生成分析
        String analysis;
        int range = sorted.get(0).getValue() - sorted.get(sorted.size()-1).getValue();
        if (range <= 5) {
            analysis = String.format("综合评分 %d/%d（%.0f%%）。各维度得分较为均衡，说明你们的关系各方面发展比较同步。"
                    + "「%s」略高、「%s」略低，差距不大。%s",
                    total, maxScore, ratio * 100, highest, lowest, stageNote);
        } else {
            analysis = String.format("综合评分 %d/%d（%.0f%%）。维度间差异较大——「%s」是你的优势区（%d分），"
                    + "而「%s」得分明显偏低（%d分），存在显著短板。%s",
                    total, maxScore, ratio * 100, highest, sorted.get(0).getValue(),
                    lowest, sorted.get(sorted.size()-1).getValue(), stageNote);
        }

        return Map.of(
                "analysis", analysis,
                "strengths", List.of(
                        String.format("「%s」得分 %d/20，继续保持你在这一维度的良好状态", highest, scores.get(highest)),
                        String.format("「%s」得分 %d/20，这也是你的相对优势", second, scores.get(second))
                ),
                "risks", List.of(
                        String.format("「%s」仅 %d/20，这个短板如果不改善，会持续侵蚀关系质量", lowest, scores.get(lowest)),
                        String.format("「%s」得分 %d/20 也需关注，它与主要风险维度相互关联", secondLowest, scores.get(secondLowest))
                ),
                "suggestions", List.of(
                        dimAdvice.getOrDefault(lowest, "优先改善得分最低的维度"),
                        dimAdvice.getOrDefault(secondLowest, "同时关注次低维度"),
                        "每周安排一次深度交流，坦诚分享本周的感受和需求",
                        "记录一个「关系日记」，每天写下1件对方让你感激的事"
                ),
                "books", List.of("《爱的五种语言》", "《亲密关系》", "《非暴力沟通》"),
                "activities", List.of("每周一次无手机深度对话", "一起完成一件需要协作的事（做饭/拼图/徒步）"),
                "relationshipStage", stage
        );
    }

    @SuppressWarnings("unchecked")
    private Map<String, Integer> calculateScores(AssessmentAnswer answer) {
        Map<String, Integer> scores = new LinkedHashMap<>();
        for (var dim : dimensions) {
            String name = (String) dim.get("name");
            List<Map<String, Object>> questions = (List<Map<String, Object>>) dim.get("questions");
            int total = 0;
            for (var q : questions) {
                String qid = (String) q.get("id");
                Integer userScore = answer.answers().getOrDefault(qid, 0);
                total += userScore;
            }
            scores.put(name, total);
        }
        return scores;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> parseAiJson(String raw) {
        String json = raw;
        if (json.contains("```json")) {
            json = json.substring(json.indexOf("```json") + 7);
            if (json.contains("```")) json = json.substring(0, json.lastIndexOf("```"));
        } else if (json.contains("```")) {
            json = json.substring(json.indexOf("```") + 3);
            if (json.contains("```")) json = json.substring(0, json.lastIndexOf("```"));
        }
        try {
            return mapper.readValue(json.trim(), new TypeReference<>() {});
        } catch (Exception e) {
            return Map.of("analysis", "报告解析失败: " + e.getMessage(),
                    "strengths", List.of(), "risks", List.of(), "suggestions", List.of(),
                    "books", List.of(), "activities", List.of(), "relationshipStage", "未知");
        }
    }
}
