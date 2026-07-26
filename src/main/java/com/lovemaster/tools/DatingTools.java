package com.lovemaster.tools;

import cn.hutool.http.HttpRequest;
import cn.hutool.http.HttpResponse;
import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.lovemaster.config.LoveMasterProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

@Component
public class DatingTools {

    private static final Logger log = LoggerFactory.getLogger(DatingTools.class);
    private static final String TAVILY_API = "https://api.tavily.com/search";
    private static final String API_HOST = "https://kw5ctx436f.re.qweatherapi.com";

    private final ObjectProvider<ChatModel> chatModels;
    private final RouteMapTools routeMapTools;
    private final String tavilyKey;
    private final String hefengKey;

    public DatingTools(ObjectProvider<ChatModel> chatModels, LoveMasterProperties properties,
                       RouteMapTools routeMapTools) {
        this.chatModels = chatModels;
        this.routeMapTools = routeMapTools;
        this.tavilyKey = properties.tavily() != null ? properties.tavily().apiKey() : "";
        this.hefengKey = properties.hefeng() != null ? properties.hefeng().apiKey() : "";
    }

    private ChatModel getChatModel() {
        for (ChatModel m : chatModels.stream().toList()) {
            if (m.getClass().getSimpleName().contains("DashScope")) return m;
        }
        return null;
    }

    @Tool(description = "根据地点、偏好、预算和用户约束生成一份完整的约会方案。聚合天气、搜索热门约会地点、结合用户偏好，由AI生成个性化的约会计划。用户提到的距离限制（如五公里内）、特殊需求（如安静、靠窗）等，都应传入 constraints 参数")
    public String generateDatingPlan(
            @ToolParam(description = "约会城市，如北京、上海、杭州") String city,
            @ToolParam(description = "约会偏好，如浪漫、文艺、户外、美食等") String preference,
            @ToolParam(description = "预算范围，如低/中/高", required = false) String budget,
            @ToolParam(description = "用户额外约束，如五公里内、安静一点、有包间、靠窗座位等，原样传入", required = false) String constraints) {

        StringBuilder context = new StringBuilder();

        // 1. 天气
        try {
            HttpResponse geoResp = HttpRequest.get(API_HOST + "/geo/v2/city/lookup")
                    .header("X-QW-Api-Key", hefengKey)
                    .form("location", city)
                    .execute();
            JSONObject geoJson = JSONUtil.parseObj(geoResp.body());
            JSONArray location = geoJson.getJSONArray("location");
            if (location != null && !location.isEmpty()) {
                String cityId = location.getJSONObject(0).getStr("id");
                String cityName = location.getJSONObject(0).getStr("name");
                HttpResponse weatherResp = HttpRequest.get(API_HOST + "/v7/weather/now")
                        .header("X-QW-Api-Key", hefengKey)
                        .form("location", cityId)
                        .execute();
                JSONObject now = JSONUtil.parseObj(weatherResp.body()).getJSONObject("now");
                if (now != null) {
                    context.append("天气：").append(cityName).append(" ")
                            .append(now.getStr("text")).append("，温度")
                            .append(now.getStr("temp")).append("°C，湿度")
                            .append(now.getStr("humidity")).append("%\n");
                }
            }
        } catch (Exception e) {
            log.warn("天气查询失败: {}", e.getMessage());
        }

        // 2. 搜索（将用户约束融入搜索词）
        if (!tavilyKey.isEmpty()) {
            try {
                String constraintPart = constraints != null && !constraints.isEmpty() ? " " + constraints : "";
                String query = city + " " + preference + " 约会地点推荐" + constraintPart;
                JSONObject reqBody = JSONUtil.createObj()
                        .set("api_key", tavilyKey)
                        .set("query", query)
                        .set("search_depth", "basic")
                        .set("max_results", 5);
                HttpResponse resp = HttpRequest.post(TAVILY_API)
                        .header("Content-Type", "application/json")
                        .body(reqBody.toString())
                        .execute();
                JSONArray results = JSONUtil.parseObj(resp.body()).getJSONArray("results");
                if (results != null && !results.isEmpty()) {
                    context.append("\n热门推荐：\n");
                    for (int i = 0; i < Math.min(results.size(), 5); i++) {
                        JSONObject r = results.getJSONObject(i);
                        context.append("- ").append(r.getStr("title"))
                                .append(": ").append(r.getStr("content")).append("\n");
                    }
                }
            } catch (Exception e) {
                log.warn("搜索失败: {}", e.getMessage());
            }
        }

        // 3. LLM 生成方案
        String budgetHint = budget != null && !budget.isEmpty() ? "预算：" + budget : "";
        String constraintHint = constraints != null && !constraints.isEmpty()
                ? "用户特殊要求：" + constraints : "";
        String prompt = String.format("""
                你是一位约会策划专家。根据以下信息，为用户生成一份详细的约会方案。

                ## 用户需求
                - 城市：%s
                - 偏好：%s
                - %s
                - %s

                ## 参考信息
                %s

                ## 核心规则（必须遵守）
                1. **地理聚集**：3个地点必须在同一个商圈或步行可达范围内（≤2公里），地点之间的交通时间不能超过20分钟。优先选择同一购物中心、同一街区的地点。
                2. **距离合理**：如果提到了距离限制，严格遵守。地图上查不到确切距离时，按常识判断——两个地点如果不在同一片区，就不选。
                3. **约束优先**：用户的特殊要求（如五公里内、安静、靠窗等）必须全部满足，不可忽略。

                ## 输出要求
                生成一份完整的约会方案，包含：
                1. 约会主题（一句话概括）
                2. 时间安排（下午到晚上，按时间线排列，每个地点标注到达时间和交通方式）
                3. 地点推荐（3个具体地点，附选择理由，**必须说明各地点之间的距离关系**）
                4. 穿着建议（根据天气）
                5. 预算估算（各项大致花费）
                6. 加分细节（3个小惊喜建议）

                用中文输出，格式清晰，语气活泼温暖。

                ## 重要
                在方案最后，附一段 JSON 路线数据（不要 markdown 代码块，直接输出）：
                {"routeTitle":"💝 XXX约会路线","stops":[{"name":"地点1","time":"14:00","transport":"步行","duration":"约1小时"},{"name":"地点2","time":"15:30","transport":"步行8分钟","duration":"约2小时"},{"name":"地点3","time":"18:00","transport":"步行5分钟","duration":"约2.5小时"}]}
                """, city, preference, budgetHint, constraintHint, context.toString());

        try {
            String plan = ChatClient.create(getChatModel())
                    .prompt()
                    .user(prompt)
                    .call()
                    .content();

            // 从方案末尾提取路线JSON并生成路线图
            String routeMd = "";
            String capturedRouteJson = null;  // 暂存，后续用于地点图片搜索
            try {
                String routeJson = extractRouteJson(plan);
                if (routeJson != null) {
                    capturedRouteJson = routeJson;
                    JSONObject route = JSONUtil.parseObj(routeJson);
                    String routeTitle = route.getStr("routeTitle", "约会路线");
                    String stopsJson = route.getJSONArray("stops").toString();
                    int stopCount = route.getJSONArray("stops").size();
                    log.info("路线数据已提取: {} {}个地点", routeTitle, stopCount);
                    routeMd = "\n\n" + routeMapTools.generateRouteMap(routeTitle, stopsJson);
                    // 从方案中移除路线JSON部分
                    int idx = plan.lastIndexOf(routeJson);
                    if (idx >= 0) {
                        plan = plan.substring(0, idx).trim();
                    }
                } else {
                    log.info("方案中未找到路线JSON数据，用LLM重试提取...");
                    routeJson = extractRouteJsonViaLLM(plan);
                    if (routeJson != null) {
                        capturedRouteJson = routeJson;
                        JSONObject route = JSONUtil.parseObj(routeJson);
                        String routeTitle = route.getStr("routeTitle", "约会路线");
                        String stopsJson = route.getJSONArray("stops").toString();
                        log.info("LLM重试提取成功: {} {}个地点", routeTitle, route.getJSONArray("stops").size());
                        routeMd = "\n\n" + routeMapTools.generateRouteMap(routeTitle, stopsJson);
                        int idx = plan.lastIndexOf(routeJson);
                        if (idx >= 0) {
                            plan = plan.substring(0, idx).trim();
                        }
                    } else {
                        log.info("LLM重试也未能提取路线数据");
                    }
                }
            } catch (Exception e) {
                log.warn("路线图生成失败: {}", e.getMessage());
            }

            // 4. 为每个地点搜索匹配图片
            String venueImages = "";
            if (capturedRouteJson != null) {
                try {
                    venueImages = searchVenueImages(city, capturedRouteJson);
                } catch (Exception e) {
                    log.warn("地点图片搜索失败: {}", e.getMessage());
                }
            }

            return plan + routeMd + venueImages;
        } catch (Exception e) {
            log.error("生成约会方案失败", e);
            return "生成约会方案时出错: " + e.getMessage();
        }
    }

    /** 以 "routeTitle" 为锚点精确提取路线 JSON，避免嵌套括号误匹配 */
    private String extractRouteJson(String text) {
        int anchor = text.indexOf("\"routeTitle\"");
        if (anchor < 0) return null;
        // 向前找最近的花括号
        int start = text.lastIndexOf('{', anchor);
        if (start < 0) return null;
        // 从 start 开始向后数括号配对
        int depth = 0;
        int end = -1;
        for (int i = start; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '{') depth++;
            else if (c == '}') { depth--; if (depth == 0) { end = i; break; } }
        }
        if (end < 0) return null;
        String candidate = text.substring(start, end + 1);
        // 清理可能的 markdown 代码块包裹
        candidate = candidate.replaceAll("^```(?:json)?\\s*", "").replaceAll("\\s*```$", "");
        return candidate;
    }

    /** LLM 二次提取路线 JSON，仅当 main LLM 未输出时触发 */
    private String extractRouteJsonViaLLM(String plan) {
        String extractPrompt = String.format("""
                从以下约会方案中提取3个地点，输出纯JSON（不要markdown）：
                {"routeTitle":"💝 XXX约会路线","stops":[{"name":"地点1","time":"14:00","transport":"步行","duration":"约1小时"},{"name":"地点2","time":"15:30","transport":"打车15分钟","duration":"约2小时"},{"name":"地点3","time":"18:00","transport":"步行10分钟","duration":"约2.5小时"}]}

                方案内容：
                %s
                """, plan.length() > 3000 ? plan.substring(0, 3000) : plan);
        try {
            String result = ChatClient.create(getChatModel())
                    .prompt()
                    .user(extractPrompt)
                    .call()
                    .content();
            if (result != null) {
                String json = extractRouteJson(result);
                if (json == null) {
                    // 尝试把整个响应当作 JSON 解析
                    String trimmed = result.trim();
                    if (trimmed.startsWith("{")) json = extractRouteJson(trimmed);
                }
                return json;
            }
        } catch (Exception e) {
            log.warn("LLM路线提取失败: {}", e.getMessage());
        }
        return null;
    }

    /** 为每个约会地点并行搜索匹配图片，大幅缩短总耗时 */
    private String searchVenueImages(String city, String routeJson) {
        if (tavilyKey.isEmpty()) return "";
        JSONObject route = JSONUtil.parseObj(routeJson);
        JSONArray stops = route.getJSONArray("stops");
        if (stops == null || stops.isEmpty()) return "";

        var futures = new java.util.ArrayList<java.util.concurrent.CompletableFuture<String>>();
        for (int i = 0; i < Math.min(stops.size(), 3); i++) {
            String name = stops.getJSONObject(i).getStr("name", "");
            if (!name.isBlank()) {
                futures.add(java.util.concurrent.CompletableFuture.supplyAsync(
                        () -> searchSingleVenueImage(city, name)));
            }
        }

        StringBuilder sb = new StringBuilder("\n\n## 📸 地点实景\n");
        for (var f : futures) {
            try {
                String r = f.get(20, java.util.concurrent.TimeUnit.SECONDS);
                if (!r.isEmpty()) sb.append(r);
            } catch (Exception e) {
                log.debug("地点图片搜索超时: {}", e.getMessage());
            }
        }
        return sb.length() > 20 ? sb.toString() : "";
    }

    /** 搜索单张地点图片（含重试） */
    private String searchSingleVenueImage(String city, String name) {
        String[] queries = { city + " " + name + " 环境 实景图", city + " " + name };
        for (String query : queries) {
            try {
                JSONObject reqBody = JSONUtil.createObj()
                        .set("api_key", tavilyKey).set("query", query)
                        .set("search_depth", "basic").set("max_results", 1)
                        .set("include_images", true).set("include_image_descriptions", true);
                HttpResponse resp = HttpRequest.post(TAVILY_API)
                        .header("Content-Type", "application/json")
                        .body(reqBody.toString()).timeout(12000).execute();
                JSONArray images = JSONUtil.parseObj(resp.body()).getJSONArray("images");
                if (images != null && !images.isEmpty()) {
                    Object img = images.get(0);
                    String imgUrl = img instanceof JSONObject j ? j.getStr("url", "") : img.toString();
                    if (!imgUrl.isBlank()) return "![参观—" + name + "](" + imgUrl + ")\n";
                }
            } catch (Exception e) {
                log.debug("地点图片搜索失败: {} - {}", name, e.getMessage());
            }
        }
        return "";
    }
}